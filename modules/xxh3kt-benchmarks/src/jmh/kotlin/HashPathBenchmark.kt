package dev.adamko.xxh3kt

import java.nio.file.Path
import java.util.concurrent.TimeUnit
import kotlin.io.path.createTempFile
import kotlin.io.path.deleteIfExists
import kotlin.io.path.writeBytes
import kotlin.random.Random
import org.openjdk.jmh.annotations.*

/**
 * One-shot `Xxh3.hash(path)` of a single file, as a per-file hash would call it. Each call creates a hasher, so this
 * includes its read buffer. The file is in the OS page cache after the first read.
 */
@State(Scope.Benchmark)
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
open class HashPathBenchmark {
  /** The median and 90th percentile file sizes in a real node_modules, then one and two read buffers. */
  @Param("814", "6267", "65536", "131072")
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
  fun hash(): String = Xxh3.hash(file)
}
