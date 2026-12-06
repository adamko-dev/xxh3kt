package dev.adamko.xxh3kt

import java.util.concurrent.TimeUnit
import kotlin.random.Random
import org.openjdk.jmh.annotations.*

/**
 * Cost of a non-zero seed. Inputs up to 240 bytes (a cache key) don't use the seed-derived secret,
 * longer ones (a small file's content) do.
 * The [Xxh3] is created once and shared, as callers are expected to.
 */
@State(Scope.Benchmark)
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.NANOSECONDS)
open class SeedBenchmark {
  @Param("0", "42")
  @JvmField
  var seed: Long = 0

  @Param("40", "1024")
  @JvmField
  var size: Int = 0

  private lateinit var bytes: ByteArray
  private lateinit var xxh3: Xxh3

  @Setup
  fun setUp() {
    bytes = Random(size).nextBytes(size)
    xxh3 = Xxh3 { seed = this@SeedBenchmark.seed }
  }

  @Benchmark
  fun checksum(): String = xxh3.buildChecksum { checksum(bytes) }
}
