package dev.adamko.xxh3kt

import java.nio.ByteBuffer
import java.nio.channels.Channels
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.nio.file.StandardOpenOption
import java.nio.file.attribute.BasicFileAttributes
import java.util.concurrent.*
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.io.path.invariantSeparatorsPathString
import kotlin.io.path.readAttributes

/*
 * How the parallel checksum is structured:
 *
 * - The calling thread owns all the state: the lists of directories and files, the order of reads, and the hasher.
 * - Tasks on the executor are plain functions: list one directory, or read some bytes. They share nothing but the
 *   chunk buffer pool, which is a concurrent queue.
 * - All the concurrency is in [PrefetchInOrder]: it runs tasks ahead on the executor and hands their results to the
 *   calling thread in order.
 */

/** [checksumDirectoryContentsParallel] on a new pool of [parallelism] threads, shut down afterwards. */
internal fun checksumDirectoryContentsParallel(
  builder: Xxh3ChecksumBuilder,
  dir: Path,
  parallelism: Int,
  filter: (relativePath: Path) -> Boolean,
) {
  val pool = Executors.newFixedThreadPool(parallelism)
  try {
    checksumDirectoryContentsParallel(builder, dir, pool, parallelism, filter)
  } finally {
    pool.shutdownNow()
  }
}

/**
 * [checksumDirectoryContents] with at most [parallelism] tasks on [executor] at once: a parallel walk, then files
 * read ahead on [executor] and hashed in order on the calling thread, so the checksum is the same as the sequential one.
 *
 * Tasks never wait for other tasks, only the calling thread does, so any executor works, even one with a single thread.
 */
internal fun checksumDirectoryContentsParallel(
  builder: Xxh3ChecksumBuilder,
  dir: Path,
  executor: Executor,
  parallelism: Int,
  filter: (relativePath: Path) -> Boolean,
) {
  val files = walk(dir, executor, parallelism, filter).sortedBy { it.relativePath }
  hashInOrder(builder, files, executor, parallelism)
}

//region Walk

private class WalkedFile(
  val relativePath: String,
  val path: Path,
  val size: Long,
)

private class Listing(
  val directories: List<Path>,
  val files: List<WalkedFile>,
)

/**
 * Lists the tree under [base] one level at a time: all directories at one depth are listed in parallel, and their
 * subdirectories make up the next level.
 */
private fun walk(
  base: Path,
  executor: Executor,
  parallelism: Int,
  filter: (relativePath: Path) -> Boolean,
): List<WalkedFile> {
  fun listAll(directories: List<Path>): List<Listing> =
    PrefetchInOrder(directories, executor, parallelism) { directory ->
      list(base, directory, filter)
    }
      .use { listings -> listings.asSequence().toList() }

  val levels = generateSequence(listAll(listOf(base))) { listings ->
    listings.flatMap { it.directories }.ifEmpty { null }?.let(::listAll)
  }
  return levels.flatten().flatMap { it.files }.toList()
}

private class Entry(
  val path: Path,
  val relativePath: Path,
  val attrs: BasicFileAttributes,
)

/**
 * The directories and regular files in [directory] that pass [filter].
 *
 * One `lstat` per entry, without following links, so links are neither followed nor hashed, like the sequential walk.
 */
private fun list(
  base: Path,
  directory: Path,
  filter: (relativePath: Path) -> Boolean,
): Listing {
  val entries = Files.newDirectoryStream(directory)
    .use { stream ->
      stream.map { path ->
        Entry(path, base.relativize(path), path.readAttributes<BasicFileAttributes>(LinkOption.NOFOLLOW_LINKS))
      }
    }
    .filter { (it.attrs.isDirectory || it.attrs.isRegularFile) && filter(it.relativePath) }
  return Listing(
    directories = entries.filter { it.attrs.isDirectory }.map { it.path },
    files = entries.filter { it.attrs.isRegularFile }.map { entry ->
      WalkedFile(entry.relativePath.invariantSeparatorsPathString, entry.path, entry.attrs.size())
    },
  )
}

//endregion

//region Hash

/**
 * Some of a file's content: the whole file, or one chunk of a big file.
 *
 * @param[isLast] whether this is the file's last piece.
 * @param[pooled] whether [bytes] came from [ChunkBuffers], and goes back once hashed.
 */
private class Piece(
  val bytes: ByteArray,
  val length: Int,
  val isLast: Boolean,
  val pooled: Boolean,
)

/**
 * Reads [files] on [executor], at most [maxReadsInFlight] reads at once, and hashes them in order on the calling thread.
 *
 * Small files are read whole, in batches. A file bigger than [CHUNK_SIZE] is read in chunks, each its own read, so big
 * files are read in parallel too.
 */
private fun hashInOrder(
  builder: Xxh3ChecksumBuilder,
  files: List<WalkedFile>,
  executor: Executor,
  maxReadsInFlight: Int,
) {
  when (builder) {
    is Xxh3ChecksumBuilderImpl -> {
      val buffers = ChunkBuffers()
      PrefetchInOrder(plannedReads(files, buffers), executor, maxReadsInFlight) { read -> read() }.use { reads ->
        val pieces = reads.asSequence().flatten().iterator()
        builder.checksum(files.size)
        files.forEach { file ->
          builder.checksum(file.relativePath)
          // One value fed piece by piece: the length is hashed after the content, so this equals hashing it whole.
          builder.checksumValue { hasher ->
            var length = 0L
            do {
              val piece = pieces.next()
              hasher.update(piece.bytes, 0, piece.length)
              length += piece.length
              if (piece.pooled) buffers.release(piece.bytes)
            } while (!piece.isLast)
            length
          }
        }
      }
    }
  }
}

/**
 * The reads for [files], in order. Each read gives the pieces of one or more files: small files in batches of at most
 * [BATCH_MAX_FILES] files and [CHUNK_SIZE] bytes, and each chunk of a big file on its own.
 */
private fun plannedReads(files: List<WalkedFile>, buffers: ChunkBuffers): List<() -> List<Piece>> =
  files
    // A big file is heavier than a whole batch, so it always ends up in a batch of its own.
    .chunkedBy(maxCount = BATCH_MAX_FILES, maxWeight = CHUNK_SIZE) { it.size }
    .flatMap { batch ->
      val single = batch.singleOrNull()
      if (single != null && single.size > CHUNK_SIZE) {
        chunkReads(single, buffers)
      } else {
        listOf { batch.map { readWhole(it.path) } }
      }
    }

/** One read per [CHUNK_SIZE] chunk of [file]. */
private fun chunkReads(file: WalkedFile, buffers: ChunkBuffers): List<() -> List<Piece>> {
  val chunks = (file.size + CHUNK_SIZE - 1) / CHUNK_SIZE
  return (0 until chunks).map { i ->
    { listOf(readChunk(file.path, position = i * CHUNK_SIZE, isLast = i == chunks - 1, buffers)) }
  }
}

/**
 * Splits this list into consecutive chunks of at most [maxCount] elements and at most [maxWeight] total [weight].
 *
 * An element heavier than [maxWeight] gets a chunk of its own.
 */
private fun <T> List<T>.chunkedBy(maxCount: Int, maxWeight: Long, weight: (T) -> Long): List<List<T>> {
  val chunks = mutableListOf<List<T>>()
  var chunk = mutableListOf<T>()
  var chunkWeight = 0L
  forEach { element ->
    val elementWeight = weight(element)
    if (chunk.isNotEmpty() && (chunk.size >= maxCount || chunkWeight + elementWeight > maxWeight)) {
      chunks.add(chunk)
      chunk = mutableListOf()
      chunkWeight = 0L
    }
    chunk.add(element)
    chunkWeight += elementWeight
  }
  if (chunk.isNotEmpty()) chunks.add(chunk)
  return chunks
}

private fun readWhole(path: Path): Piece {
  val bytes = Files.readAllBytes(path)
  return Piece(bytes, bytes.size, isLast = true, pooled = false)
}

/**
 * Reads [CHUNK_SIZE] bytes of [path] from [position], or fewer at the end of the file.
 *
 * The last chunk reads to the end of the file, so a file that grew since the walk is still read to the end, like the
 * sequential checksum.
 */
private fun readChunk(
  path: Path,
  position: Long,
  isLast: Boolean,
  buffers: ChunkBuffers,
): Piece {
  val bytes = buffers.take()
  FileChannel.open(path, StandardOpenOption.READ).use { channel ->
    val buffer = ByteBuffer.wrap(bytes)
    while (buffer.hasRemaining()) {
      val read = channel.read(buffer, position + buffer.position())
      if (read < 0) break // end of file
    }
    return if (!isLast || buffer.hasRemaining()) {
      Piece(bytes, buffer.position(), isLast, pooled = true)
    } else {
      // Rare: the file grew after the walk.
      val rest = Channels.newInputStream(channel.position(position + buffer.position())).readBytes()
      val all = bytes + rest
      buffers.release(bytes)
      Piece(all, all.size, isLast = true, pooled = false)
    }
  }
}

/**
 * Chunk-sized buffers, reused once hashed, so reading big files doesn't allocate a new buffer per chunk.
 *
 * Used from the calling thread and from read tasks.
 */
private class ChunkBuffers {
  private val free = ConcurrentLinkedQueue<ByteArray>()

  fun take(): ByteArray = free.poll() ?: ByteArray(CHUNK_SIZE.toInt())

  fun release(bytes: ByteArray) {
    free.add(bytes)
  }
}

//endregion

//region Prefetch

/**
 * Runs [task] for each of [items] on [executor], at most [maxInFlight] at once, and gives the results in the order of
 * [items].
 *
 * Only the calling thread uses this iterator. A task that failed rethrows its exception from [next].
 * [close] stops tasks that haven't started yet, so they don't keep running on the caller's executor after the caller
 * stopped, e.g. because another task failed.
 */
private class PrefetchInOrder<T, R>(
  items: Iterable<T>,
  private val executor: Executor,
  private val maxInFlight: Int,
  private val task: (T) -> R,
) : Iterator<R>, AutoCloseable {
  private val items = items.iterator()
  private val inFlight = ArrayDeque<Future<R>>()
  private val closed = AtomicBoolean(false)

  override fun hasNext(): Boolean {
    startTasks()
    return inFlight.isNotEmpty()
  }

  override fun next(): R {
    startTasks()
    val result = inFlight.removeFirst()
    // Keep maxInFlight tasks running while waiting for this one.
    startTasks()
    return result.getUnwrapped()
  }

  override fun close() {
    closed.set(true)
  }

  private fun startTasks() {
    while (inFlight.size < maxInFlight && items.hasNext()) {
      val item = items.next()
      inFlight.addLast(
        CompletableFuture.supplyAsync({
          check(!closed.get()) { "checksum stopped" }
          task(item)
        }, executor)
      )
    }
  }
}

/** [Future.get], rethrowing the task's own exception rather than an [ExecutionException]. */
private fun <T> Future<T>.getUnwrapped(): T =
  try {
    get()
  } catch (e: ExecutionException) {
    throw e.cause ?: e
  }

//endregion

/** Files up to this size are read whole, in batches. Bigger files are read in chunks of this size. */
private const val CHUNK_SIZE: Long = 4 * 1024 * 1024L

/** The fastest of 1, 32 and 256 files per task in NodeModulesParallelBenchmark. */
private const val BATCH_MAX_FILES: Int = 256
