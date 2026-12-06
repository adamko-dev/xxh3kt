package dev.adamko.xxh3kt

import de.infix.testBalloon.framework.core.testSuite
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe

val StringTest by testSuite {
  // Documented: UTF-8 can't encode unpaired surrogates, so each is replaced with `?`.
  testSuite("unpaired surrogates are replaced with question marks") {
    listOf(
      "lone high" to ("a\uD800" to "a?"),
      "lone low" to ("a\uDC00" to "a?"),
      "reversed pair" to ("\uDC00\uD800" to "??"),
      "next to a valid pair" to ("\uD800𝄞" to "?𝄞"),
    ).forEach { (desc, case) ->
      test(desc) {
        val (malformed, replaced) = case
        val malformedChecksum = Xxh3.buildChecksum { checksum(malformed) }
        val replacedChecksum = Xxh3.buildChecksum { checksum(replaced) }
        malformedChecksum shouldBe replacedChecksum
      }
    }
  }

  // A valid surrogate pair is one code point, encoded as 4 UTF-8 bytes, not replaced.
  testSuite("valid pairs are not replaced") {
    listOf(
      "pair" to ("𝄞" to "??"),
      "pair vs lone surrogates" to ("𝄞" to "\uD834\uD834"),
    ).forEach { (desc, case) ->
      test(desc) {
        val (valid, other) = case
        val validChecksum = Xxh3.buildChecksum { checksum(valid) }
        val otherChecksum = Xxh3.buildChecksum { checksum(other) }
        validChecksum shouldNotBe otherChecksum
      }
    }
  }
}
