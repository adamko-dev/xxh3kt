package dev.adamko.xxh3kt

import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.attribute.BasicFileAttributes
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.ForkJoinPool
import java.util.concurrent.Future
import java.util.concurrent.RecursiveTask
import java.util.concurrent.TimeUnit
import kotlin.io.path.Path
import kotlin.io.path.invariantSeparatorsPathString
import kotlin.io.path.readBytes
import org.openjdk.jmh.annotations.*
import org.openjdk.jmh.infra.Blackhole

// Experiments for a faster node_modules checksum. Not a library feature: each variant is measured against
// NodeModulesBenchmark's xxh3 result.

private fun nodeModulesDir(): Path =
  Path(checkNotNull(System.getProperty("benchmark.nodeModules")) { "benchmark.nodeModules not set" })

/** The regular files under [dir], as `relative path to file`, sorted like [checksumDirectoryContents]. */
private fun sortedFiles(dir: Path, filter: (Path) -> Boolean = { true }): List<Pair<String, Path>> {
  val files = mutableListOf<Pair<String, Path>>()
  Files.walkFileTree(dir, object : SimpleFileVisitor<Path>() {
    override fun preVisitDirectory(directory: Path, attrs: BasicFileAttributes): FileVisitResult =
      if (directory == dir || filter(dir.relativize(directory))) {
        FileVisitResult.CONTINUE
      } else {
        FileVisitResult.SKIP_SUBTREE
      }

    override fun visitFile(file: Path, attrs: BasicFileAttributes): FileVisitResult {
      val relative = dir.relativize(file)
      if (attrs.isRegularFile && filter(relative)) {
        files.add(relative.invariantSeparatorsPathString to file)
      }
      return FileVisitResult.CONTINUE
    }
  })
  return files.sortedBy { (relative, _) -> relative }
}

/** Where the time goes in the single-threaded checksum. */
@State(Scope.Benchmark)
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MILLISECONDS)
open class NodeModulesCostBenchmark {
  private val dir = nodeModulesDir()

  /** Walk and sort only. */
  @Benchmark
  fun walk(): List<Pair<String, Path>> = sortedFiles(dir)

  /** Walk, then read every file into memory, without hashing. */
  @Benchmark
  fun walkAndRead(blackhole: Blackhole) {
    sortedFiles(dir).forEach { (_, file) ->
      blackhole.consume(file.readBytes())
    }
  }

  /** The library's checksum, for reference. */
  @Benchmark
  fun library(): String = Xxh3.buildChecksum {
    checksumDirectoryContents(dir)
  }

  /** The library's checksum with 8 threads: the same checksum as [library]. */
  @Benchmark
  fun libraryParallel(): String = Xxh3.buildChecksum {
    checksumDirectoryContents(dir, parallelism = 8)
  }

  /** Skipping docs: `*.md`, LICENSE-like files, and docs, test and example directories. */
  @Benchmark
  fun libraryWithoutDocs(): String = Xxh3.buildChecksum {
    checksumDirectoryContents(dir, filter = ::isNotDocs)
  }
}

/**
 * Multithreaded variants, each with [threads] threads that each handle [filesPerTask] files at a time.
 *
 * - [prefetch] reads files on the pool and hashes them in order on the calling thread, so its checksum equals the
 *   library's [checksumDirectoryContents].
 * - [perFileHashes] hashes each file on the pool, then hashes the list of paths and file hashes. A different format,
 *   but nothing is sequential except the final, small hash.
 */
@State(Scope.Benchmark)
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MILLISECONDS)
open class NodeModulesParallelBenchmark {
  @Param("1", "4", "8", "12")
  @JvmField
  var threads: Int = 0

  @Param("1", "32", "256")
  @JvmField
  var filesPerTask: Int = 0

  private val dir = nodeModulesDir()
  private lateinit var pool: ExecutorService

  @Setup
  fun setUp() {
    pool = Executors.newFixedThreadPool(threads)
    val expected = Xxh3.buildChecksum {
      checksumDirectoryContents(dir)
    }
    check(prefetch() == expected) {
      "prefetch must equal checksumDirectoryContents"
    }
  }

  @TearDown
  fun tearDown() {
    pool.shutdownNow()
  }

  @Benchmark
  fun prefetch(): String {
    val chunks = sortedFiles(dir).chunked(filesPerTask)
    // At most 2 chunks per thread in flight, so memory stays bounded.
    val maxInFlight = 2 * threads
    val inFlight = ArrayDeque<Future<List<Pair<String, ByteArray>>>>()
    var next = 0
    return Xxh3.buildChecksum {
      checksum(chunks.sumOf { it.size })
      while (next < chunks.size || inFlight.isNotEmpty()) {
        while (next < chunks.size && inFlight.size < maxInFlight) {
          val chunk = chunks[next]
          inFlight.addLast(
            pool.submit<List<Pair<String, ByteArray>>> {
              chunk.map { (relative, file) -> relative to file.readBytes() }
            }
          )
          next += 1
        }
        inFlight.removeFirst().get().forEach { (relative, bytes) ->
          checksum(relative)
          checksum(bytes)
        }
      }
    }
  }

  @Benchmark
  fun perFileHashes(): String {
    val files = sortedFiles(dir)
    val hashes = files.chunked(filesPerTask)
      .map { chunk ->
        pool.submit<List<String>> {
          chunk.map { (_, file) -> Xxh3.hash(file) }
        }
      }
      .flatMap { it.get() }
    return Xxh3.buildChecksum {
      checksum(files.size)
      files.zip(hashes).forEach { (file, hash) ->
        checksum(file.first)
        checksum(hash)
      }
    }
  }
}

/**
 * The experiment's fastest variants: a parallel walk, and files opened directly, with no stat beyond the walk's one
 * per entry. The library instead checks `isRegularFile` again before each read.
 *
 * - [walk]: the parallel walk alone, to compare with [NodeModulesCostBenchmark.walk].
 * - [prefetch]: parallel walk, then [NodeModulesParallelBenchmark.prefetch]'s reads. Equals the library's checksum.
 * - [onePass]: each walk task reads and hashes its files as it finds them, so walking, reading and hashing all overlap.
 *   Hashes paths and per-file hashes, like [NodeModulesParallelBenchmark.perFileHashes].
 */
@State(Scope.Benchmark)
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MILLISECONDS)
open class NodeModulesFastBenchmark {
  @Param("4", "8", "16", "32")
  @JvmField
  var threads: Int = 0

  private val dir = nodeModulesDir()
  private lateinit var pool: ForkJoinPool

  @Setup
  fun setUp() {
    pool = ForkJoinPool(threads)
    check(walk() == sortedFiles(dir)) {
      "the parallel walk must find the same files"
    }
    val expected = Xxh3.buildChecksum {
      checksumDirectoryContents(dir)
    }
    check(prefetch() == expected) {
      "prefetch must equal checksumDirectoryContents"
    }
  }

  @TearDown
  fun tearDown() {
    pool.shutdownNow()
  }

  @Benchmark
  fun walk(): List<Pair<String, Path>> =
    pool.invoke(WalkTask(dir, dir) { relative, file -> relative to file })
      .sortedBy { (relative, _) -> relative }

  @Benchmark
  fun prefetch(): String {
    val chunks = walk().chunked(FILES_PER_TASK)
    val maxInFlight = 2 * threads
    val inFlight = ArrayDeque<Future<List<Pair<String, ByteArray>>>>()
    var next = 0
    return Xxh3.buildChecksum {
      checksum(chunks.sumOf { it.size })
      while (next < chunks.size || inFlight.isNotEmpty()) {
        while (next < chunks.size && inFlight.size < maxInFlight) {
          val chunk = chunks[next]
          inFlight.addLast(
            pool.submit<List<Pair<String, ByteArray>>> {
              chunk.map { (relative, file) -> relative to Files.readAllBytes(file) }
            }
          )
          next += 1
        }
        inFlight.removeFirst().get().forEach { (relative, bytes) ->
          checksum(relative)
          checksum(bytes)
        }
      }
    }
  }

  @Benchmark
  fun onePass(): String {
    // Xxh3.hash(bytes), not Xxh3.hash(path): hash(path) checks isRegularFile and allocates a 64 KiB read buffer per file.
    val hashes = pool.invoke(WalkTask(dir, dir) { relative, file -> relative to Xxh3.hash(Files.readAllBytes(file)) })
      .sortedBy { (relative, _) -> relative }
    return Xxh3.buildChecksum {
      checksum(hashes.size)
      hashes.forEach { (relative, hash) ->
        checksum(relative)
        checksum(hash)
      }
    }
  }

  /**
   * Lists [directory], forks a task per subdirectory, and calls [onFile] for each regular file. One `lstat` per
   * entry: links are neither followed nor included, like [checksumDirectoryContents].
   */
  private class WalkTask<T>(
    private val base: Path,
    private val directory: Path,
    private val onFile: (relative: String, file: Path) -> T,
  ) : RecursiveTask<List<T>>() {
    override fun compute(): List<T> {
      val results = mutableListOf<T>()
      val subtasks = mutableListOf<WalkTask<T>>()
      Files.newDirectoryStream(directory).use { entries ->
        entries.forEach { entry ->
          val attrs = Files.readAttributes(entry, BasicFileAttributes::class.java, LinkOption.NOFOLLOW_LINKS)
          when {
            attrs.isDirectory   -> {
              val subtask = WalkTask(base, entry, onFile)
              subtask.fork()
              subtasks += subtask
            }

            attrs.isRegularFile -> {
              results += onFile(base.relativize(entry).invariantSeparatorsPathString, entry)
            }
          }
        }
      }
      subtasks.forEach { subtask ->
        results += subtask.join()
      }
      return results
    }
  }

  private companion object {
    /** The best of 1, 32 and 256 in [NodeModulesParallelBenchmark]. */
    const val FILES_PER_TASK = 256
  }
}

private val docsDirNames = setOf("docs", "doc", "example", "examples", "test", "tests", "__tests__", ".github")
private val docsFileName = Regex("""(?i)(license|licence|copying|notice|authors|changelog|changes|history)(\..*)?|.*\.(md|markdown)""")

private fun isNotDocs(relativePath: Path): Boolean {
  val name = relativePath.fileName.toString()
  return name !in docsDirNames && !docsFileName.matches(name)
}
