package dev.adamko.xxh3kt

import java.nio.ByteBuffer
import java.util.concurrent.TimeUnit
import org.openjdk.jmh.annotations.*

/** Checksum of a few small values, like a cache key: a path, a version and a timestamp. */
@State(Scope.Benchmark)
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.NANOSECONDS)
open class ValuesBenchmark {
  @Param(XXH3_ALGORITHM, "MD5", "SHA-256")
  @JvmField
  var algorithm: String = ""

  // Non-final, as JMH advises, so the JIT can't treat the inputs as constants.
  private var path = "src/main/kotlin/com/example/SomeFile.kt"
  private var version = 3
  private var timestamp = 1_762_473_600_000L

  @Benchmark
  fun checksum(): String =
    if (algorithm == XXH3_ALGORITHM) {
      Xxh3.buildChecksum {
        checksum(path)
        checksum(version)
        checksum(timestamp)
      }
    } else {
      buildDigestChecksum(algorithm) {
        val buffer = ByteBuffer.allocate(Long.SIZE_BYTES)
        update(path.encodeToByteArray())
        update(buffer.putInt(0, version).array(), 0, Int.SIZE_BYTES)
        update(buffer.putLong(0, timestamp).array(), 0, Long.SIZE_BYTES)
      }
    }
}
