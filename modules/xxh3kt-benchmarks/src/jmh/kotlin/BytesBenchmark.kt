package dev.adamko.xxh3kt

import java.util.concurrent.TimeUnit
import kotlin.random.Random
import org.openjdk.jmh.annotations.Benchmark
import org.openjdk.jmh.annotations.BenchmarkMode
import org.openjdk.jmh.annotations.Mode
import org.openjdk.jmh.annotations.OutputTimeUnit
import org.openjdk.jmh.annotations.Param
import org.openjdk.jmh.annotations.Scope
import org.openjdk.jmh.annotations.Setup
import org.openjdk.jmh.annotations.State

/** Checksum of a single in-memory byte array. */
@State(Scope.Benchmark)
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.NANOSECONDS)
open class BytesBenchmark {
  @Param(XXH3_ALGORITHM, "MD5", "SHA-256")
  @JvmField
  var algorithm: String = ""

  @Param("16", "64", "1024", "65536", "1048576")
  @JvmField
  var size: Int = 0

  private lateinit var bytes: ByteArray

  @Setup
  fun setUp() {
    bytes = Random(size).nextBytes(size)
  }

  @Benchmark
  fun checksum(): String =
    if (algorithm == XXH3_ALGORITHM) {
      Xxh3.buildChecksum { checksum(bytes) }
    } else {
      buildDigestChecksum(algorithm) { update(bytes) }
    }
}
