package dev.adamko.xxh3kt

import de.infix.testBalloon.framework.core.testSuite
import io.kotest.matchers.shouldBe

/** The one-shot `Xxh3.hash` functions have no framing, so they must equal `xxhsum -H2` of the raw bytes. */
val HashTest by testSuite {
  CONFORMANCE_SEEDS.forEach { seed ->
    test("seed=${seed.toULong()}") {
      val xxh3 = Xxh3 { this.seed = seed }
      val actual = HASH_TEST_INPUTS.map { input -> xxh3.hash(input) }
      val expected = expectedXxhsumOutputs(seed, HASH_TEST_INPUTS)
      actual shouldBe expected
    }
  }
}

/** Empty, short, long, and large enough to need several reads. */
val HASH_TEST_INPUTS: List<ByteArray> = listOf(0, 1, 100, 240, 241, 1025, (1 shl 20) + 7).map { randomBytes(it) }
