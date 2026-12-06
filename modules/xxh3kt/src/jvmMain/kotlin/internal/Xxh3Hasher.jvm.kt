package dev.adamko.xxh3kt.internal

import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.file.Path
import java.nio.file.StandardOpenOption

/**
 * Hashes the remaining content of [input]. Does not close it.
 *
 * @return number of bytes read.
 */
internal fun Xxh3Hasher.update(input: InputStream): Long {
  val chunk = newReadBuffer()
  return generateSequence { input.read(chunk) }
    .takeWhile { it >= 0 }
    .sumOf { read ->
      update(chunk, 0, read)
      read.toLong()
    }
}

/**
 * Hashes the content of [file], reading it through [chunk]. Pass the same [chunk] when hashing many files, to avoid
 * allocating a buffer per file. Without one, the buffer is sized to the file, up to [READ_BUFFER_SIZE], because most
 * files are much smaller than that.
 *
 * @return number of bytes read.
 */
internal fun Xxh3Hasher.update(file: Path, chunk: ByteArray? = null): Long {
  // Read via FileChannel, never memory-map: on Windows a mapped file can't be deleted or
  // overwritten until the mapping is GC'd.
  FileChannel.open(file, StandardOpenOption.READ).use { channel ->
    // At least 1 byte: reading into an empty buffer returns 0, never -1, so the loop wouldn't end.
    // The size is only a hint: a file that grows while it's read is still read to the end.
    val buffer = chunk ?: ByteArray(channel.size().coerceIn(1, READ_BUFFER_SIZE.toLong()).toInt())
    val chunkBuffer = ByteBuffer.wrap(buffer)
    return generateSequence { channel.read(chunkBuffer.clear()) }
      .takeWhile { it >= 0 }
      .sumOf { read ->
        update(buffer, 0, read)
        read.toLong()
      }
  }
}

/** Chunk size for streams and files. A multiple of the 1024-byte XXH3 block. */
private const val READ_BUFFER_SIZE = 64 * 1024

/** A buffer for [Xxh3Hasher.update] of a file or stream. */
internal fun newReadBuffer(): ByteArray = ByteArray(READ_BUFFER_SIZE)
