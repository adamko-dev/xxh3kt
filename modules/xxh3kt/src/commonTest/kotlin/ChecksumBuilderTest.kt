package dev.adamko.xxh3kt

import de.infix.testBalloon.framework.core.testSuite
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import kotlin.random.Random

/**
 * Builder behaviour that doesn't need `xxhsum`. Where a checksum is compared, the expected value comes from
 * `checksum(bytes, offset, length)`, which the conformance tests compare with `xxhsum`.
 */
val ChecksumBuilderTest by testSuite {

  testSuite("adjacent values do not collide") {
    test("['a', 'bc'] != ['ab', 'c']") {
      val aThenBc = Xxh3.buildChecksum {
        checksum("a")
        checksum("bc")
      }
      val abThenC = Xxh3.buildChecksum {
        checksum("ab")
        checksum("c")
      }
      aThenBc shouldNotBe abThenC
    }

    test("['abc', ''] != ['abc']") {
      val abcThenEmpty = Xxh3.buildChecksum {
        checksum("abc")
        checksum("")
      }
      val abc = Xxh3.buildChecksum {
        checksum("abc")
      }
      abcThenEmpty shouldNotBe abc
    }
  }

  test("slice length defaults to the rest") {
    val bytes = Random(0).nextBytes(2000)
    val actual = Xxh3.buildChecksum { checksum(bytes, 1000) }
    val expected = Xxh3.buildChecksum { checksum(bytes, 1000, bytes.size - 1000) }
    actual shouldBe expected
  }

  testSuite("slice out of range") {
    val bytes = ByteArray(10)
    listOf<Pair<String, Xxh3ChecksumBuilder.() -> Unit>>(
      "negative offset" to { checksum(bytes, -1, 5) },
      "negative length" to { checksum(bytes, 0, -1) },
      "offset past the end" to { checksum(bytes, 11, 0) },
      "slice past the end" to { checksum(bytes, 5, 6) },
      "offset past the end, default length" to { checksum(bytes, 11) },
    ).forEach { (name, slice) ->
      test(name) {
        val _ = shouldThrow<IndexOutOfBoundsException> {
          val _ = Xxh3.buildChecksum(slice)
        }
      }
    }
  }
}
