package dev.adamko.xxh3kt.internal

// Low-level building blocks. Everything here should inline into the hot loops.

internal const val PRIME32_1: Long = 0x9E3779B1L
internal const val PRIME32_2: Long = 0x85EBCA77L
internal const val PRIME32_3: Long = 0xC2B2AE3DL

internal const val PRIME64_1: Long = -0x61c8864e7a143579L // 0x9E3779B185EBCA87
internal const val PRIME64_2: Long = -0x3d4d51c2d82b14b1L // 0xC2B2AE3D27D4EB4F
internal const val PRIME64_3: Long = 0x165667B19E3779F9L
internal const val PRIME64_4: Long = -0x7a1435883d4d519dL // 0x85EBCA77C2B2AE63
internal const val PRIME64_5: Long = 0x27D4EB2F165667C5L

internal const val PRIME_MX1: Long = 0x165667919E3779F9L
internal const val PRIME_MX2: Long = -0x604de39ae16720dbL // 0x9FB21C651E98DF25

//region XXH3 layout (spec: "XXH3 Algorithm Description (for large inputs)").

/** Size of an XXH3 secret, in bytes. */
internal const val SECRET_SIZE: Int = 192

/** Bytes per stripe, the unit [Accumulators.accumulate] consumes. */
internal const val STRIPE_LENGTH: Int = 64

/** How far the secret moves on per stripe. */
internal const val SECRET_OFFSET_PER_STRIPE: Int = 8

/** Stripes per block: a block is scrambled after this many. */
internal const val STRIPES_PER_BLOCK: Int = (SECRET_SIZE - STRIPE_LENGTH) / SECRET_OFFSET_PER_STRIPE

/** Secret offset of the scramble key: the last stripe-length of the secret. */
internal const val SCRAMBLE_SECRET_OFFSET: Int = SECRET_SIZE - STRIPE_LENGTH

/**
 * Secret offset for the final stripe.
 * Not aligned on 8, so it differs from the stripe and scramble secrets.
 */
internal const val LAST_STRIPE_SECRET_OFFSET: Int = SCRAMBLE_SECRET_OFFSET - 7
//endregion

/** Multiplies the low 32 bits of [a] and [b]. */
internal fun multiplyLow32(a: Long, b: Long): Long =
  (a and LOW_32_BITS) * (b and LOW_32_BITS)

internal const val LOW_32_BITS: Long = 0xFFFFFFFFL

/** High 64 bits of the unsigned 128-bit product of [a] and [b]. */
internal expect fun unsignedMultiplyHigh(a: Long, b: Long): Long

/**
 * [unsignedMultiplyHigh] by schoolbook multiplication of the 32-bit halves, for platforms without a faster multiply.
 * The middle sum can't overflow an unsigned 64-bit value.
 */
internal fun unsignedMultiplyHighPortable(a: Long, b: Long): Long {
  val aLow = a and LOW_32_BITS
  val aHigh = a ushr 32
  val bLow = b and LOW_32_BITS
  val bHigh = b ushr 32

  val lowLow = aLow * bLow
  val highLow = aHigh * bLow
  val lowHigh = aLow * bHigh
  val highHigh = aHigh * bHigh

  val middle = (lowLow ushr 32) + (highLow and LOW_32_BITS) + lowHigh
  return highHigh + (highLow ushr 32) + (middle ushr 32)
}

/** The unsigned 128-bit product of [a] and [b], folded to 64 bits: low half xor high half. */
internal fun foldedMultiply(a: Long, b: Long): Long =
  (a * b) xor unsignedMultiplyHigh(a, b)

/** [v] xor itself shifted right (unsigned) by [shift]. */
internal fun xorShiftRight(v: Long, shift: Int): Long =
  v xor (v ushr shift)

/** [this] with its byte order reversed (spec: `bswap32`). */
internal fun Int.reverseBytes(): Int =
  (this shl 24) or
      ((this and 0xFF00) shl 8) or
      ((this ushr 8) and 0xFF00) or
      (this ushr 24)

/** [this] with its byte order reversed (spec: `bswap64`). */
internal fun Long.reverseBytes(): Long {
  val low = toInt().reverseBytes().toLong()
  val high = (this ushr 32).toInt().reverseBytes().toLong()
  return (low shl 32) or (high and LOW_32_BITS)
}

/** XXH64's final mix, used by XXH3 for empty and 1-3 byte inputs. */
internal fun avalancheXxh64(input: Long): Long {
  var hash = xorShiftRight(input, 33) * PRIME64_2
  hash = xorShiftRight(hash, 29) * PRIME64_3
  return xorShiftRight(hash, 32)
}

/** XXH3's final mix (spec: "Final Mixing Step (avalanche)"). */
internal fun avalanche(h: Long): Long =
  xorShiftRight(xorShiftRight(h, 37) * PRIME_MX1, 32)

/** Canonical XXH128 hex: [high] then [low], each as 16 lowercase hex digits. */
internal expect fun hex128(low: Long, high: Long): String

/** [hex128] with the Kotlin standard library, for platforms without a faster formatter. */
internal fun hex128Portable(low: Long, high: Long): String =
  high.toHexString() + low.toHexString()
