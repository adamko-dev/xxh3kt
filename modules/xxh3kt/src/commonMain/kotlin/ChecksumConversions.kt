package dev.adamko.xxh3kt

/** Hashed as a Long, so `checksum(1.toByte())` equals `checksum(1L)`. */
fun Xxh3ChecksumBuilder.checksum(value: Byte) {
  checksum(value.toLong())
}

/** Hashed as a Long, so `checksum(1.toShort())` equals `checksum(1L)`. */
fun Xxh3ChecksumBuilder.checksum(value: Short) {
  checksum(value.toLong())
}

/** Hashed as a Long, so an Int `1` gives the same checksum as `1L`. */
fun Xxh3ChecksumBuilder.checksum(value: Int) {
  checksum(value.toLong())
}

/** Hashed as a Long with the same value, so `checksum(1.toUByte())` equals `checksum(1L)`. */
fun Xxh3ChecksumBuilder.checksum(value: UByte) {
  checksum(value.toLong())
}

/** Hashed as a Long with the same value, so `checksum(1.toUShort())` equals `checksum(1L)`. */
fun Xxh3ChecksumBuilder.checksum(value: UShort) {
  checksum(value.toLong())
}

/** Hashed as a Long with the same value, so `checksum(1u)` equals `checksum(1L)`. */
fun Xxh3ChecksumBuilder.checksum(value: UInt) {
  checksum(value.toLong())
}

/**
 * Hashed as a Long. Values from 2^63 up don't fit, so their bits are reinterpreted:
 * `checksum(ULong.MAX_VALUE)` equals `checksum(-1L)`.
 */
fun Xxh3ChecksumBuilder.checksum(value: ULong) {
  checksum(value.toLong())
}

/** Hashed as its bits, a Long ([Double.toBits]), so `0.0` and `-0.0` differ and all NaNs are equal. */
fun Xxh3ChecksumBuilder.checksum(value: Double) {
  checksum(value.toBits())
}

/**
 * Hashed as its Double. Only values exact in both types match: `checksum(1.5f)` equals `checksum(1.5)`, but
 * `checksum(0.1f)` differs from `checksum(0.1)`.
 */
fun Xxh3ChecksumBuilder.checksum(value: Float) {
  // Rounds to 32 bits first: on Kotlin/JS a Float is a 64-bit number, so `toDouble()` alone can keep extra precision.
  checksum(Float.fromBits(value.toBits()).toDouble())
}

/** Hashes `"true"` or `"false"`, so `checksum(true)` equals `checksum("true")`. */
fun Xxh3ChecksumBuilder.checksum(value: Boolean) {
  checksum(value.toString())
}
