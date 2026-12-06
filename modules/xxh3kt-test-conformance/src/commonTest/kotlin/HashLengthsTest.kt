package dev.adamko.xxh3kt

import de.infix.testBalloon.framework.core.testSuite
import io.kotest.matchers.shouldBe

/**
 * `Xxh3.hash` of every short length and the block boundaries, against `xxhsum`. Covers what checksums can't reach:
 * framed checksums are always at least 8 bytes, so shorter inputs are only hashed here.
 */
val HashLengthsTest by testSuite {
  val inputs = ((0..256) + listOf(1023, 1024, 1025, 100_000)).map { randomBytes(it) }

  CONFORMANCE_SEEDS.forEach { seed ->
    test("seed=${seed.toULong()}") {
      val xxh3 = Xxh3 { this.seed = seed }
      val actual = inputs.map { input -> xxh3.hash(input) }
      val expected = expectedXxhsumOutputs(seed, inputs)
      actual shouldBe expected
    }
  }
}
