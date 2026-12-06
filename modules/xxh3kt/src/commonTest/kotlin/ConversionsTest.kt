package dev.adamko.xxh3kt

import de.infix.testBalloon.framework.core.testSuite
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe

/**
 * Types are not hashed, so these equalities are part of the format, as documented in the KDoc of each function.
 *
 * Values are typed variables, not literals: an integer literal like `checksum(1)` always calls the Long member, so it
 * wouldn't test the Int conversion.
 */
val ConversionsTest by testSuite {

  // Every documented equality: each pair must give the same checksum.
  testSuite("types collide") {
    val one = 1L
    val minusOne = -1L
    listOf<Triple<String, Xxh3ChecksumBuilder.() -> Unit, Xxh3ChecksumBuilder.() -> Unit>>(
      equality(
        "Byte and Long",
        {
          checksum(1.toByte())
        },
        {
          checksum(one)
        },
      ),
      equality(
        "Short and Long",
        {
          checksum(1.toShort())
        },
        {
          checksum(one)
        },
      ),
      equality(
        "Int and Long",
        {
          checksum(typedInt(1))
        },
        {
          checksum(one)
        },
      ),
      equality(
        "negative Int and Long",
        {
          checksum(typedInt(-1))
        },
        {
          checksum(minusOne)
        },
      ),
      equality(
        "UByte and Long",
        {
          checksum(1.toUByte())
        },
        {
          checksum(one)
        },
      ),
      equality(
        "UShort and Long",
        {
          checksum(1.toUShort())
        },
        {
          checksum(one)
        },
      ),
      equality(
        "UInt and Long",
        {
          checksum(1u)
        },
        {
          checksum(one)
        },
      ),
      equality(
        "ULong and Long",
        {
          checksum(1uL)
        },
        {
          checksum(one)
        },
      ),
      equality(
        "ULong.MAX_VALUE and -1L",
        {
          checksum(ULong.MAX_VALUE)
        },
        {
          checksum(minusOne)
        },
      ),
      equality(
        "Float and its exact Double",
        {
          checksum(1.5f)
        },
        {
          checksum(1.5)
        },
      ),
      equality(
        "Double and its bits",
        {
          checksum(1.5)
        },
        {
          checksum(1.5.toBits())
        },
      ),
      equality(
        "true and \"true\"",
        {
          checksum(true)
        },
        {
          checksum("true")
        },
      ),
      equality(
        "false and \"false\"",
        {
          checksum(false)
        },
        {
          checksum("false")
        },
      ),
      equality(
        "Long and its 8 big-endian bytes",
        {
          checksum(0x0102030405060708L)
        },
        {
          checksum(byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8))
        },
      ),
      equality(
        "String and its UTF-8 bytes",
        {
          checksum("π")
        },
        {
          checksum("π".encodeToByteArray())
        },
      ),
    ).forEach { (desc, first, second) ->
      test(desc) {
        val actual = Xxh3.buildChecksum(second)
        val expected = Xxh3.buildChecksum(first)
        actual shouldBe expected
      }
    }
  }

  // Each limitation stated in the KDoc.
  testSuite("limitations") {
    val nanWithPayload = Double.fromBits(0x7ff8_0000_0000_0001L)

    test("0.0 and -0.0 differ") {
      val negativeZero = checksumOf { checksum(-0.0) }
      val positiveZero = checksumOf { checksum(0.0) }
      negativeZero shouldNotBe positiveZero
    }

    test("NaNs with different payloads are equal") {
      val actual = checksumOf { checksum(nanWithPayload) }
      val expected = checksumOf { checksum(Double.NaN) }
      actual shouldBe expected
    }

    test("a Float that isn't exact as a Double differs from the Double") {
      val double = checksumOf { checksum(0.1) }
      val float = checksumOf { checksum(0.1f) }
      double shouldNotBe float
    }

    test("a whole-number Double differs from the Long") {
      val long = checksumOf { checksum(1L) }
      val double = checksumOf { checksum(1.0) }
      long shouldNotBe double
    }
  }
}

private fun equality(
  desc: String,
  first: Xxh3ChecksumBuilder.() -> Unit,
  second: Xxh3ChecksumBuilder.() -> Unit,
): Triple<String, Xxh3ChecksumBuilder.() -> Unit, Xxh3ChecksumBuilder.() -> Unit> =
  Triple(desc, first, second)

private fun checksumOf(builderAction: Xxh3ChecksumBuilder.() -> Unit): String =
  Xxh3.buildChecksum(builderAction)

/** Returns [value] as an Int, so `checksum` calls the Int conversion rather than the Long member. */
private fun typedInt(value: Int): Int = value
