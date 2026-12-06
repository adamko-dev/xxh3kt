package dev.adamko.xxh3kt

import de.infix.testBalloon.framework.core.TestConfig
import de.infix.testBalloon.framework.core.disable
import de.infix.testBalloon.framework.core.testSuite
import io.kotest.matchers.shouldBe

private const val ABC_H2 = "06b05ab6733a618578af5f94892f3950"
private const val EMPTY_H2 = "99aa06d3014798d86001c324468d497f"

/** Sanity checks that the harness talks to xxhsum correctly. Only runs when regenerating outputs. */
val XxhsumSelfTest by testSuite(
  testConfig = if (regenerateXxhsumOutputs) TestConfig else TestConfig.disable(),
) {
  val abc = "abc".encodeToByteArray()

  test("known digests") {
    val abcHash = xxhsum128(0, abc)
    val emptyHash = xxhsum128(0, ByteArray(0))
    abcHash shouldBe ABC_H2
    emptyHash shouldBe EMPTY_H2
  }

  test("batch preserves order") {
    val hashes = xxhsum128(0, listOf(abc, ByteArray(0), abc))
    hashes shouldBe listOf(ABC_H2, EMPTY_H2, ABC_H2)
  }

  test("large seeds are unsigned") {
    // 2^63 must be passed as unsigned decimal, not as Long.MIN_VALUE.
    val hash = xxhsum128(Long.MIN_VALUE, abc)
    hash shouldBe "3024a4fd0074efb0581a650a400a5b1c"
  }
}
