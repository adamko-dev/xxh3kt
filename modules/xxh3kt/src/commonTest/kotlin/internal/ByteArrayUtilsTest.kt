package dev.adamko.xxh3kt.internal

import de.infix.testBalloon.framework.core.testSuite
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe

val ByteArrayUtilsTest by testSuite {

  testSuite("checkFromIndexSize") {
    val bytes = ByteArray(10)

    testSuite("in range") {
      listOf(
        "empty range at the start" to (0 to 0),
        "empty range at the end" to (10 to 0),
        "whole array" to (0 to 10),
        "range in the middle" to (3 to 4),
        "range ending at the end" to (5 to 5),
      ).forEach { (name, range) ->
        val (fromIndex, size) = range
        test("$name: fromIndex=$fromIndex, size=$size") {
          checkFromIndexSize(bytes, fromIndex, size)
        }
      }

      test("empty range in an empty array") {
        checkFromIndexSize(ByteArray(0), 0, 0)
      }
    }

    testSuite("out of range") {
      listOf(
        "negative fromIndex" to (-1 to 0),
        "negative size" to (0 to -1),
        "fromIndex past the end" to (11 to 0),
        "range past the end" to (5 to 6),
        "size past the end" to (0 to 11),
        "fromIndex + size overflows" to (Int.MAX_VALUE to 1),
        "size + fromIndex overflows" to (1 to Int.MAX_VALUE),
      ).forEach { (name, range) ->
        val (fromIndex, size) = range
        test("$name: fromIndex=$fromIndex, size=$size") {
          val _ = shouldThrow<IndexOutOfBoundsException> {
            checkFromIndexSize(bytes, fromIndex, size)
          }
        }
      }
    }

    test("message names the range and the array length") {
      val exception = shouldThrow<IndexOutOfBoundsException> {
        checkFromIndexSize(bytes, 5, 6)
      }
      val actual = exception.message
      val expected = "Range [5, 5 + 6) out of bounds for length 10"
      actual shouldBe expected
    }
  }
}
