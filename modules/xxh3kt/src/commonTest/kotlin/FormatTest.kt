package dev.adamko.xxh3kt

import de.infix.testBalloon.framework.core.testSuite
import io.kotest.matchers.shouldBe

/**
 * Fixed checksums that freeze the checksum format. If these fail, the encoding of values changed, which
 * changes every checksum ever produced.
 *
 * Expected values were computed with `xxhsum -H2` on the encoded bytes.
 */
val FormatTest by testSuite {
  test("no values") {
    val checksum = Xxh3.buildChecksum {}
    checksum shouldBe "99aa06d3014798d86001c324468d497f"
  }

  test("string") {
    val checksum = Xxh3.buildChecksum { checksum("hello") }
    checksum shouldBe "e6e0b4d6bf9f54eceb42669616cff2d9"
  }

  test("mixed values with seed") {
    val checksum = Xxh3 { seed = 42 }.buildChecksum {
      checksum("path/to/file.txt")
      checksum(123)
      checksum(456L)
      checksum(ByteArray(300) { (it % 251).toByte() })
    }
    checksum shouldBe "8115b11aa1b61fc7d3e7e64cd4e42e06"
  }
}
