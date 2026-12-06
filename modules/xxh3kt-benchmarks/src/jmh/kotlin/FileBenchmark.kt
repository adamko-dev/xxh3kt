package dev.adamko.xxh3kt

import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.file.Path
import java.util.concurrent.TimeUnit
import kotlin.io.path.createTempFile
import kotlin.io.path.deleteIfExists
import kotlin.io.path.writeBytes
import kotlin.random.Random
import org.openjdk.jmh.annotations.Benchmark
import org.openjdk.jmh.annotations.BenchmarkMode
import org.openjdk.jmh.annotations.Mode
import org.openjdk.jmh.annotations.OutputTimeUnit
import org.openjdk.jmh.annotations.Param
import org.openjdk.jmh.annotations.Scope
import org.openjdk.jmh.annotations.Setup
import org.openjdk.jmh.annotations.State
import org.openjdk.jmh.annotations.TearDown

/**
 * Checksum of a file's content. The file is in the OS page cache after the first read, so this measures
 * hashing plus read overhead, not disk speed.
 */
@State(Scope.Benchmark)
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
open class FileBenchmark {
  @Param(XXH3_ALGORITHM, "MD5", "SHA-256")
  @JvmField
  var algorithm: String = ""

  @Param("4096", "1048576", "67108864")
  @JvmField
  var size: Int = 0

  private lateinit var file: Path

  @Setup
  fun setUp() {
    file = createTempFile("xxh3-benchmark")
    file.writeBytes(Random(size).nextBytes(size))
  }

  @TearDown
  fun tearDown() {
    file.deleteIfExists()
  }

  @Benchmark
  fun checksum(): String =
    if (algorithm == XXH3_ALGORITHM) {
      Xxh3.buildChecksum { checksumContent(file) }
    } else {
      // Same reads as xxh3: a new 64 KiB heap buffer per checksum, filled from a FileChannel.
      buildDigestChecksum(algorithm) {
        val buffer = ByteBuffer.allocate(64 * 1024)
        FileChannel.open(file).use { channel ->
          while (channel.read(buffer.clear()) >= 0) {
            update(buffer.array(), 0, buffer.position())
          }
        }
      }
    }
}
