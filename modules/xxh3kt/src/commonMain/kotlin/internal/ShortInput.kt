package dev.adamko.xxh3kt.internal

// Inputs of 0..240 bytes: fixed-cost paths, no accumulators.

internal const val SHORT_INPUT_MAX_LENGTH: Int = 240

private const val LATER_CHUNKS_SECRET_OFFSET = 3
private const val LAST_CHUNK_SECRET_OFFSET = 103

/** XXH3-128 hash of an input of at most [SHORT_INPUT_MAX_LENGTH] bytes. */
internal fun hashShortInput128(bytes: ByteArray, offset: Int, length: Int, seed: Long): String =
  // Short inputs mix the seed into the default secret on the fly; no derived secret needed.
  when {
    length > 128 -> len129to240(bytes, offset, length, seed)
    length > 16  -> len17to128(bytes, offset, length, seed)
    length > 8   -> len9to16(bytes, offset, length, seed)
    length >= 4  -> len4to8(bytes, offset, length, seed)
    length > 0   -> len1to3(bytes, offset, length, seed)
    else         -> len0(seed)
  }

private fun len0(seed: Long): String {
  val secret = Secret.DEFAULT
  return hex128(
    low = avalancheXxh64(seed xor (secret.readLong(64) xor secret.readLong(72))),
    high = avalancheXxh64(seed xor (secret.readLong(80) xor secret.readLong(88))),
  )
}

private fun len1to3(bytes: ByteArray, offset: Int, length: Int, seed: Long): String {
  val secret = Secret.DEFAULT
  val firstByte = bytes[offset].toInt() and 0xff
  val middleByte = bytes[offset + (length shr 1)].toInt() and 0xff
  val lastByte = bytes[offset + length - 1].toInt() and 0xff
  val combinedLow = (firstByte shl 16) or (middleByte shl 24) or lastByte or (length shl 8)
  val combinedHigh = combinedLow.reverseBytes().rotateLeft(13)
  val keyLow = (secret.readUInt32(0) xor secret.readUInt32(4)) + seed
  val keyHigh = (secret.readUInt32(8) xor secret.readUInt32(12)) - seed
  return hex128(
    low = avalancheXxh64((combinedLow.toLong() and LOW_32_BITS) xor keyLow),
    high = avalancheXxh64((combinedHigh.toLong() and LOW_32_BITS) xor keyHigh),
  )
}

private fun len4to8(bytes: ByteArray, offset: Int, length: Int, seed: Long): String {
  val secret = Secret.DEFAULT
  val modifiedSeed = seed xor (seed.toInt().reverseBytes().toLong() shl 32)
  // the first and last words of the input
  val inputFirst = bytes.readUInt32(offset)
  val inputLast = bytes.readUInt32(offset + length - 4)
  val combined = inputFirst + (inputLast shl 32)
  val key = (secret.readLong(16) xor secret.readLong(24)) + modifiedSeed
  val keyed = combined xor key

  val multiplier = PRIME64_1 + (length.toLong() shl 2)
  val productLow = keyed * multiplier
  val mixedHigh = unsignedMultiplyHigh(keyed, multiplier) + (productLow shl 1)
  val mixedLow = productLow xor (mixedHigh ushr 3)

  return hex128(
    low = xorShiftRight(xorShiftRight(mixedLow, 35) * PRIME_MX2, 28),
    high = avalanche(mixedHigh),
  )
}

private fun len9to16(bytes: ByteArray, offset: Int, length: Int, seed: Long): String {
  val secret = Secret.DEFAULT
  val keyLow = (secret.readLong(32) xor secret.readLong(40)) - seed
  val keyHigh = (secret.readLong(48) xor secret.readLong(56)) + seed
  val inputFirst = bytes.readLong(offset)
  val inputLast = bytes.readLong(offset + length - 8)

  val keyedLow = inputFirst xor inputLast xor keyLow
  val keyedHigh = inputLast xor keyHigh
  val productLow = keyedLow * PRIME64_1 + ((length - 1).toLong() shl 54)
  val productHigh = unsignedMultiplyHigh(keyedLow, PRIME64_1) + keyedHigh + multiplyLow32(keyedHigh, PRIME32_2 - 1)
  val mixedLow = productLow xor productHigh.reverseBytes()

  // 128x64 multiply: {mixedLow, productHigh} * PRIME64_2
  return hex128(
    low = avalanche(mixedLow * PRIME64_2),
    high = avalanche(unsignedMultiplyHigh(mixedLow, PRIME64_2) + productHigh * PRIME64_2),
  )
}

private fun len17to128(bytes: ByteArray, offset: Int, length: Int, seed: Long): String {
  var low = length * PRIME64_1
  var high = 0L
  val last = offset + length
  if (length > 32) {
    if (length > 64) {
      if (length > 96) {
        low = mixTwoChunksLow(low, bytes, offset + 48, last - 64, 96, seed)
        high = mixTwoChunksHigh(high, bytes, offset + 48, last - 64, 96, seed)
      }
      low = mixTwoChunksLow(low, bytes, offset + 32, last - 48, 64, seed)
      high = mixTwoChunksHigh(high, bytes, offset + 32, last - 48, 64, seed)
    }
    low = mixTwoChunksLow(low, bytes, offset + 16, last - 32, 32, seed)
    high = mixTwoChunksHigh(high, bytes, offset + 16, last - 32, 32, seed)
  }
  low = mixTwoChunksLow(low, bytes, offset, last - 16, 0, seed)
  high = mixTwoChunksHigh(high, bytes, offset, last - 16, 0, seed)
  return finishMidSize(low, high, length, seed)
}

private fun len129to240(bytes: ByteArray, offset: Int, length: Int, seed: Long): String {
  var low = length * PRIME64_1
  var high = 0L
  for (i in 32..128 step 32) {
    low = mixTwoChunksLow(low, bytes, offset + i - 32, offset + i - 16, i - 32, seed)
    high = mixTwoChunksHigh(high, bytes, offset + i - 32, offset + i - 16, i - 32, seed)
  }
  low = avalanche(low)
  high = avalanche(high)
  for (i in 160..length step 32) {
    val secretOffset = LATER_CHUNKS_SECRET_OFFSET + i - 160
    low = mixTwoChunksLow(low, bytes, offset + i - 32, offset + i - 16, secretOffset, seed)
    high = mixTwoChunksHigh(high, bytes, offset + i - 32, offset + i - 16, secretOffset, seed)
  }
  // last bytes
  val last = offset + length
  low = mixTwoChunksLow(low, bytes, last - 16, last - 32, LAST_CHUNK_SECRET_OFFSET, -seed)
  high = mixTwoChunksHigh(high, bytes, last - 16, last - 32, LAST_CHUNK_SECRET_OFFSET, -seed)
  return finishMidSize(low, high, length, seed)
}

private fun finishMidSize(low: Long, high: Long, length: Int, seed: Long): String {
  val hLow = low + high
  val hHigh = low * PRIME64_1 + high * PRIME64_4 + (length - seed) * PRIME64_2
  return hex128(avalanche(hLow), -avalanche(hHigh))
}

/** Mixes 16 bytes of input with 16 bytes of secret (spec: `mixStep`). */
private fun mixStep(bytes: ByteArray, offset: Int, secretOffset: Int, seed: Long): Long =
  foldedMultiply(
    bytes.readLong(offset) xor (Secret.DEFAULT.readLong(secretOffset) + seed),
    bytes.readLong(offset + 8) xor (Secret.DEFAULT.readLong(secretOffset + 8) - seed),
  )

// `mixTwoChunks` updates a two-lane accumulator. Its low and high lanes don't depend on each other, so it is
// split into two functions that each return one lane, avoiding an allocation per round.

private fun mixTwoChunksLow(
  low: Long,
  bytes: ByteArray,
  firstChunk: Int,
  secondChunk: Int,
  secretOffset: Int,
  seed: Long
): Long =
  (low + mixStep(bytes, firstChunk, secretOffset, seed)) xor (bytes.readLong(secondChunk) + bytes.readLong(secondChunk + 8))

private fun mixTwoChunksHigh(
  high: Long,
  bytes: ByteArray,
  firstChunk: Int,
  secondChunk: Int,
  secretOffset: Int,
  seed: Long
): Long =
  (high + mixStep(bytes, secondChunk, secretOffset + 16, seed)) xor (bytes.readLong(firstChunk) + bytes.readLong(firstChunk + 8))
