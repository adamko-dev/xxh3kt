package dev.adamko.xxh3kt

import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.file.Path
import java.util.concurrent.TimeUnit
import kotlin.io.path.createTempFile
import kotlin.io.path.deleteIfExists
import kotlin.io.path.writeBytes
import kotlin.random.Random
import org.openjdk.jmh.annotations.*
import org.openjdk.jmh.infra.Blackhole

/**
 * Reading a file without hashing it, to separate read cost from hashing cost in [FileBenchmark].
 * [heap64k] reads the way xxh3 does now, the others are alternatives.
 */
@State(Scope.Benchmark)
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
open class FileReadBenchmark {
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
  fun heap64k(blackhole: Blackhole) = read(ByteBuffer.allocate(64 * 1024), blackhole)

  /** Heap buffer no larger than the file (plus one byte, to see end of file in the same read). */
  @Benchmark
  fun heapSizedToFile(blackhole: Blackhole) = FileChannel.open(file).use { channel ->
    val bufferSize = minOf(channel.size() + 1, 64L * 1024).toInt()
    read(channel, ByteBuffer.allocate(bufferSize), blackhole)
  }

  @Benchmark
  fun heap1m(blackhole: Blackhole) = read(ByteBuffer.allocate(1024 * 1024), blackhole)

  /** Skips the JDK's copy from its temporary direct buffer into the heap array. */
  @Benchmark
  fun direct64k(blackhole: Blackhole) = read(ByteBuffer.allocateDirect(64 * 1024), blackhole)

  private fun read(buffer: ByteBuffer, blackhole: Blackhole) =
    FileChannel.open(file).use { channel ->
      read(channel, buffer, blackhole)
    }

  private fun read(channel: FileChannel, buffer: ByteBuffer, blackhole: Blackhole) {
    while (channel.read(buffer.clear()) >= 0) {
      blackhole.consume(buffer.get(0))
    }
  }
}
