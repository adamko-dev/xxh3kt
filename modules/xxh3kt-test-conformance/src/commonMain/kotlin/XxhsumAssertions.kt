package dev.adamko.xxh3kt

import kotlin.random.Random
import de.infix.testBalloon.framework.core.TestSuiteScope
import io.kotest.assertions.withClue
import io.kotest.matchers.shouldBe

/** `xxhsum` rejects seeds >= 2^64 - 6 (quirk in its numeric parser). */
val XXHSUM_MAX_SEED: ULong = ULong.MAX_VALUE - 6u

/** Seeds used across xxhsum tests, including the largest one `xxhsum` accepts. */
val CONFORMANCE_SEEDS: List<Long> = listOf(
  0L,
  1L,
  42L,
  Long.MAX_VALUE,
  Long.MIN_VALUE,
  XXHSUM_MAX_SEED.toLong(),
  0x9E3779B97F4A7C15uL.toLong(),
)

/** Deterministic pseudo-random input of [length] bytes. */
fun randomBytes(length: Int, seed: Int = length): ByteArray =
  Random(seed).nextBytes(length)

/**
 * The bytes [Xxh3.buildChecksum] hashes for one value: its bytes, then its byte length (8 bytes, big-endian). Also the
 * framing of an input stream, a file, or the sink, with this content.
 *
 * Types aren't encoded: every integer is a [Long], floating-point numbers are a [Double]'s bits, and a [Boolean] is its
 * string. The other overloads convert the value that way, then frame it with this function.
 */
fun ByteArray.toFramedBytes(): ByteArray =
  this + size.toLong().toBigEndianBytes()

fun Long.toFramedBytes(): ByteArray =
  toBigEndianBytes().toFramedBytes()

fun Byte.toFramedBytes(): ByteArray = toLong().toFramedBytes()

fun Short.toFramedBytes(): ByteArray = toLong().toFramedBytes()

fun Int.toFramedBytes(): ByteArray = toLong().toFramedBytes()

fun UByte.toFramedBytes(): ByteArray = toLong().toFramedBytes()

fun UShort.toFramedBytes(): ByteArray = toLong().toFramedBytes()

fun UInt.toFramedBytes(): ByteArray = toLong().toFramedBytes()

fun ULong.toFramedBytes(): ByteArray = toLong().toFramedBytes()

fun Double.toFramedBytes(): ByteArray = toBits().toFramedBytes()

/** Rounds to 32 bits first: on Kotlin/JS a Float is a 64-bit number, so `toDouble()` alone can keep extra precision. */
fun Float.toFramedBytes(): ByteArray = Float.fromBits(toBits()).toDouble().toFramedBytes()

fun Boolean.toFramedBytes(): ByteArray = toString().toFramedBytes()

fun String.toFramedBytes(): ByteArray = encodeToByteArray().toFramedBytes()

/** A checksum to compute with [build], expected to equal `xxhsum` of [framed]. */
class XxhsumCase(
  val name: String,
  val framed: ByteArray,
  val build: Xxh3ChecksumBuilder.() -> Unit,
)

/** Checks every case against stored xxhsum outputs. */
fun assertMatchesXxhsum(cases: List<XxhsumCase>, seeds: List<Long> = CONFORMANCE_SEEDS) {
  seeds.forEach { seed ->
    val expected = expectedXxhsumOutputs(seed, cases.map { it.framed })
    val xxh3 = Xxh3 { this.seed = seed }
    val actual = cases.map { xxh3.buildChecksum(it.build) }
    val actualByName = cases.zip(actual) { case, hex -> "${case.name}: $hex" }
    val expectedByName = cases.zip(expected) { case, hex -> "${case.name}: $hex" }
    withClue("seed=${seed.toULong()}") {
      actualByName shouldBe expectedByName
    }
  }
}

/** One suite per case, with one test per seed, each checking the case against stored xxhsum outputs. */
fun TestSuiteScope.xxhsumTests(cases: List<XxhsumCase>, seeds: List<Long> = CONFORMANCE_SEEDS) {
  cases.forEach { case ->
    testSuite(case.name) {
      seeds.forEach { seed ->
        test("seed=${seed.toULong()}") {
          val expected = expectedXxhsumOutputs(seed, listOf(case.framed)).single()
          val actual = Xxh3 { this.seed = seed }.buildChecksum(case.build)
          actual shouldBe expected
        }
      }
    }
  }
}

/** Checks a single [ByteArray] value of each length. */
fun assertBytesMatchXxhsum(lengths: List<Int>, seeds: List<Long> = CONFORMANCE_SEEDS) {
  val cases = lengths.map { length ->
    val bytes = randomBytes(length)
    XxhsumCase("len=$length", bytes.toFramedBytes()) { checksum(bytes) }
  }
  assertMatchesXxhsum(cases, seeds)
}

private fun Long.toBigEndianBytes(): ByteArray =
  ByteArray(Long.SIZE_BYTES) { i ->
    (this ushr (Byte.SIZE_BITS * (Long.SIZE_BYTES - 1 - i))).toByte()
  }
