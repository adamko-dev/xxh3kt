package dev.adamko.xxh3kt.internal

import de.infix.testBalloon.framework.core.testSuite
import io.kotest.matchers.shouldBe
import kotlin.random.Random

/**
 * Tests the raw hasher, which has no value framing.
 * Its `xxhsum` comparison is `Xxh3HasherXxhsumTest`.
 */
val Xxh3HasherTest by testSuite {

  // The digest must not depend on how input is split across updates.
  testSuite("chunking does not matter") {
    listOf(0L, 42L).forEach { seed ->
      lengths.forEach { length ->
        chunkSizes.forEach { (chunkDescription, chunkSize) ->
          test("seed=$seed length=$length chunk=$chunkDescription ($chunkSize)") {
            val bytes = Random(length).nextBytes(length)
            val hasher = Xxh3Hasher(seed)
            for (start in 0 until length step chunkSize) {
              hasher.update(bytes, start, minOf(chunkSize, length - start))
            }
            val actual = hasher.digest()
            val expected = hash128(bytes, seed)
            actual shouldBe expected
          }
        }
      }
    }
  }

  // updateByte, updateInt and updateLong write into the buffer directly when the value fits, and go through update
  // when it doesn't. Which path runs depends only on how many bytes are buffered, so each value is hashed after every
  // prefix length from "fills the buffer exactly" to "no room left".
  testSuite("values match big-endian bytes") {
    val values = listOf(
      ValueUpdate("updateByte", byteArrayOf(0x12)) {
        updateByte(0x12)
      },
      ValueUpdate("updateInt", byteArrayOf(0x12, 0x34, 0x56, 0x78)) {
        updateInt(0x12345678)
      },
      ValueUpdate("updateLong", byteArrayOf(0x12, 0x34, 0x56, 0x78, -0x66, -0x44, -0x22, -0x10)) {
        updateLong(0x123456789ABCDEF0)
      },
    )
    values.forEach { value ->
      (BUFFER_SIZE - value.bytes.size..BUFFER_SIZE).forEach { prefixLength ->
        test("${value.name} after $prefixLength bytes buffered") {
          val prefix = ByteArray(prefixLength) { i -> i.toByte() }

          val viaValue = Xxh3Hasher()
          viaValue.update(prefix)
          value.update(viaValue)

          val viaBytes = Xxh3Hasher()
          viaBytes.update(prefix)
          viaBytes.update(value.bytes)

          val actual = viaValue.digest()
          val expected = viaBytes.digest()
          actual shouldBe expected
        }
      }
    }
  }

  // One input length per branch of digest().
  testSuite("digest does not modify state") {
    listOf(
      "short input" to SHORT_INPUT_MAX_LENGTH,
      "long input, 64 or more bytes buffered" to SHORT_INPUT_MAX_LENGTH + 1,
      "long input, last stripe stitched from the previous one" to BLOCK + STRIPE_LENGTH / 2,
    ).forEach { (desc, length) ->
      test("$desc ($length bytes)") {
        val bytes = Random(0).nextBytes(length)
        val hasher = Xxh3Hasher(42)
        hasher.update(bytes)
        val first = hasher.digest()
        val second = hasher.digest()
        second shouldBe first

        hasher.update(byteArrayOf(1))
        val reference = Xxh3Hasher(42)
        reference.update(bytes)
        reference.update(byteArrayOf(1))
        val actual = hasher.digest()
        val expected = reference.digest()
        actual shouldBe expected
      }
    }
  }
}

/** A value written with one of the hasher's `update<Type>` functions, and the big-endian [bytes] it should hash. */
private class ValueUpdate(
  val name: String,
  val bytes: ByteArray,
  val update: Xxh3Hasher.() -> Unit,
)

private const val BLOCK: Int = STRIPE_LENGTH * STRIPES_PER_BLOCK

/** Either side of each size the hasher works in, plus inputs spanning several blocks and read buffers. */
private val lengths: List<Int> =
  buildList {
    addAll(
      listOf(STRIPE_LENGTH, SHORT_INPUT_MAX_LENGTH, BUFFER_SIZE, BLOCK)
        .flatMap { size -> listOf(size - 1, size, size + 1) }
    )
    addAll(listOf(0, 1, 8))// the smallest short-input paths
    add(3 * BLOCK + 1)// several blocks
    add(70 * BLOCK)// more than one 64 KiB read buffer
  }

private val chunkSizes: Map<String, Int> = mapOf(
  "one byte at a time" to 1,
  "not a divisor of a stripe" to 7,
  "a stripe" to STRIPE_LENGTH,
  "the buffer" to BUFFER_SIZE,
  "just over the buffer, hashed straight from the input" to BUFFER_SIZE + 1,
  "not a divisor of a block" to BLOCK - 24,
)

private fun hash128(bytes: ByteArray, seed: Long): String {
  val hasher = Xxh3Hasher(seed)
  hasher.update(bytes)
  return hasher.digest()
}
