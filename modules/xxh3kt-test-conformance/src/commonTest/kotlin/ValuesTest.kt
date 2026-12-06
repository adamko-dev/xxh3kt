package dev.adamko.xxh3kt

import de.infix.testBalloon.framework.core.testSuite

/**
 * Each kind of value, checked against `xxhsum` of its expected encoding.
 *
 * Integers are all hashed as a Long, so their interesting values are where sign extension and the type's range meet:
 * zero, one, minus one, and the type's minimum and maximum.
 */
val ValuesTest by testSuite {

  testSuite("noValues") {
    xxhsumTests(
      listOf(
        XxhsumCase("empty", ByteArray(0)) {}
      )
    )
  }

  testSuite("bytes") {
    xxhsumTests(
      listOf(0, 1, -1, Byte.MIN_VALUE, Byte.MAX_VALUE).map { value ->
        XxhsumCase("$value", value.toFramedBytes()) {
          checksum(value)
        }
      }
    )
  }

  testSuite("shorts") {
    xxhsumTests(
      listOf(0, 1, -1, Short.MIN_VALUE, Short.MAX_VALUE).map { value ->
        XxhsumCase("$value", value.toFramedBytes()) {
          checksum(value)
        }
      }
    )
  }

  testSuite("ints") {
    xxhsumTests(
      listOf(0, 1, -1, Int.MIN_VALUE, Int.MAX_VALUE).map { value ->
        XxhsumCase("$value", value.toFramedBytes()) {
          checksum(value)
        }
      }
    )
  }

  testSuite("longs") {
    xxhsumTests(
      listOf(0L, 1L, -1L, Long.MIN_VALUE, Long.MAX_VALUE).map { value ->
        XxhsumCase("$value", value.toFramedBytes()) {
          checksum(value)
        }
      }
    )
  }

  // Each type's maximum, where the unsigned and signed ranges differ.
  testSuite("unsignedIntegers") {
    xxhsumTests(
      listOf(
        XxhsumCase("UByte.MAX_VALUE", UByte.MAX_VALUE.toFramedBytes()) {
          checksum(UByte.MAX_VALUE)
        },
        XxhsumCase("UShort.MAX_VALUE", UShort.MAX_VALUE.toFramedBytes()) {
          checksum(UShort.MAX_VALUE)
        },
        XxhsumCase("UInt.MAX_VALUE", UInt.MAX_VALUE.toFramedBytes()) {
          checksum(UInt.MAX_VALUE)
        },
        XxhsumCase("ULong.MAX_VALUE", ULong.MAX_VALUE.toFramedBytes()) {
          checksum(ULong.MAX_VALUE)
        },
      )
    )
  }

  testSuite("doubles") {
    xxhsumTests(
      listOf(
        0.0,
        -0.0,
        1.0,
        -1.0,
        Double.MIN_VALUE,
        Double.MAX_VALUE,
        Double.POSITIVE_INFINITY,
        Double.NEGATIVE_INFINITY,
        Double.NaN,
      ).map { value ->
        XxhsumCase("$value", value.toFramedBytes()) {
          checksum(value)
        }
      }
    )
  }

  testSuite("floats") {
    xxhsumTests(
      listOf(
        0f,
        -0f,
        1f,
        -1f,
        Float.MIN_VALUE,
        Float.MAX_VALUE,
        Float.POSITIVE_INFINITY,
        Float.NEGATIVE_INFINITY,
        Float.NaN,
      ).map { value ->
        XxhsumCase("$value", value.toFramedBytes()) {
          checksum(value)
        }
      }
    )
  }

  testSuite("booleans") {
    xxhsumTests(
      listOf(false, true).map { value ->
        XxhsumCase("$value", value.toFramedBytes()) {
          checksum(value)
        }
      }
    )
  }

  testSuite("strings") {
    xxhsumTests(
      mapOf(
        "empty" to "",
        "ASCII" to "a",
        "2, 3 and 4 byte UTF-8" to "π ✓ 𝄞",
        "long input" to "x".repeat(XXH3_SHORT_INPUT_MAX_LENGTH),
      ).map { (description, value) ->
        XxhsumCase(description, value.toFramedBytes()) {
          checksum(value)
        }
      }
    )
  }

  testSuite("byteArraySlices") {
    val data = randomBytes(4 * XXH3_SHORT_INPUT_MAX_LENGTH)
    val half = data.size / 2
    xxhsumTests(
      listOf(
        Slice("empty", 0, 0),
        Slice("first half", 0, half),
        Slice("offset not a multiple of 8", 1, half),
        Slice("second half", half, half),
      ).map { slice ->
        XxhsumCase(
          "${slice.description} (${slice.offset}+${slice.length})",
          data.copyOfRange(slice.offset, slice.offset + slice.length).toFramedBytes(),
        ) {
          checksum(data, slice.offset, slice.length)
        }
      }
    )
  }

  testSuite("multipleValues") {
    val bytes = randomBytes(2 * XXH3_SHORT_INPUT_MAX_LENGTH)
    val mixed = "path/to/file.txt".toFramedBytes() +
        42.toFramedBytes() +
        3.toByte().toFramedBytes() +
        7L.toFramedBytes() +
        bytes.toFramedBytes() +
        "".toFramedBytes()
    // Each Int is 16 encoded bytes, so 100 of them span more than one 1024-byte XXH3 block.
    val manySmall = 0 until 100
    xxhsumTests(
      listOf(
        XxhsumCase("mixed", mixed) {
          checksum("path/to/file.txt")
          checksum(42)
          checksum(3.toByte())
          checksum(7L)
          checksum(bytes)
          checksum("")
        },
        XxhsumCase(
          "many small",
          manySmall.map { it.toFramedBytes() }.reduce { acc, b -> acc + b },
        ) {
          manySmall.forEach { value ->
            checksum(value)
          }
        },
      )
    )
  }
}

private class Slice(val description: String, val offset: Int, val length: Int)

/** XXH3 hashes inputs up to this length in one step, and longer ones in 64-byte stripes. */
private const val XXH3_SHORT_INPUT_MAX_LENGTH = 240
