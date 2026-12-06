package dev.adamko.xxh3kt.internal

/**
 * Streaming XXH3-128: the collector behind [dev.adamko.xxh3kt.Xxh3.buildChecksum] and the `Xxh3.hash` functions,
 * comparable to `java.security.MessageDigest`. Internal: callers use the one-shot `hash` functions instead.
 *
 * Hashes raw bytes only, with no framing, so its output equals `xxhsum -H2` and can be tested against it
 * directly. Value framing is added by [dev.adamko.xxh3kt.Xxh3ChecksumBuilderImpl].
 *
 * Feeding bytes in any chunking gives the same result. Not thread-safe.
 *
 * Implements the [xxHash specification](https://github.com/Cyan4973/xxHash/blob/dev/doc/xxhash_spec.md). Comments
 * that say "spec" name its sections and functions.
 */
internal class Xxh3Hasher(
  private val seed: Long = 0,
  /**
   * Secret for long inputs.
   * Short inputs use [seed] directly with the default secret.
   */
  private val secret: Secret = Secret.forSeed(seed),
) {
  private val acc = Accumulators()

  /**
   * Input not consumed yet: up to [BUFFER_SIZE] bytes (4 stripes), from index 0.
   *
   * The last stripe, `buffer[192..256]`, also keeps the last consumed stripe, which [digest] needs to form the final
   * 64-byte stripe when fewer than 64 bytes are buffered.
   * Buffered bytes only overwrite it when more than 192 are buffered, so the two never overlap.
   */
  private val buffer = ByteArray(BUFFER_SIZE)
  private var bufferedSize = 0
  private var stripesInBlock = 0
  private var totalLength = 0L

  /** For values that don't fit in [buffer] directly. */
  private val scratch = ByteArray(Long.SIZE_BYTES)

  fun update(bytes: ByteArray, offset: Int = 0, length: Int = bytes.size - offset) {
    checkFromIndexSize(bytes, offset, length)
    totalLength += length

    if (length <= BUFFER_SIZE - bufferedSize) {
      bytes.copyInto(buffer, bufferedSize, offset, offset + length)
      bufferedSize += length
      return
    }

    var position = offset
    val end = offset + length

    if (bufferedSize > 0) {
      val loadSize = BUFFER_SIZE - bufferedSize
      bytes.copyInto(buffer, bufferedSize, position, position + loadSize)
      position += loadSize
      stripesInBlock = consumeStripes(acc, stripesInBlock, buffer, 0, BUFFER_SIZE / STRIPE_LENGTH)
      bufferedSize = 0
    }

    if (end - position > BUFFER_SIZE) {
      // Consume straight from `bytes`, without copying.
      val stripes = (end - 1 - position) / STRIPE_LENGTH
      stripesInBlock = consumeStripes(acc, stripesInBlock, bytes, position, stripes)
      position += stripes * STRIPE_LENGTH
      // Keep the last consumed stripe: digest() may need it to form the final 64-byte stripe.
      bytes.copyInto(buffer, BUFFER_SIZE - STRIPE_LENGTH, position - STRIPE_LENGTH, position)
    }

    // Always leaves 1..BUFFER_SIZE bytes buffered, so digest() has a non-empty last stripe.
    bytes.copyInto(buffer, 0, position, end)
    bufferedSize = end - position
  }

  fun updateByte(value: Byte) {
    // Written straight into buffer when it fits, without allocating.
    if (bufferedSize < BUFFER_SIZE) {
      buffer[bufferedSize] = value
      bufferedSize += 1
      totalLength += 1
    } else {
      scratch[0] = value
      update(scratch, 0, 1)
    }
  }

  /** Hashes the 4 bytes of [value], big-endian. */
  fun updateInt(value: Int) {
    // Written straight into buffer when it fits, without allocating.
    if (Int.SIZE_BYTES <= BUFFER_SIZE - bufferedSize) {
      buffer.writeIntBigEndian(bufferedSize, value)
      bufferedSize += Int.SIZE_BYTES
      totalLength += Int.SIZE_BYTES
    } else {
      scratch.writeIntBigEndian(0, value)
      update(scratch, 0, Int.SIZE_BYTES)
    }
  }

  /** Hashes the 8 bytes of [value], big-endian. */
  fun updateLong(value: Long) {
    // Written straight into buffer when it fits, without allocating.
    if (Long.SIZE_BYTES <= BUFFER_SIZE - bufferedSize) {
      buffer.writeLongBigEndian(bufferedSize, value)
      bufferedSize += Long.SIZE_BYTES
      totalLength += Long.SIZE_BYTES
    } else {
      scratch.writeLongBigEndian(0, value)
      update(scratch, 0, Long.SIZE_BYTES)
    }
  }

  /** Hex hash of everything fed so far. Does not modify state. */
  fun digest(): String {
    if (totalLength <= SHORT_INPUT_MAX_LENGTH) {
      // Nothing consumed yet: the whole input is in the buffer.
      return hashShortInput128(buffer, 0, totalLength.toInt(), seed)
    }

    val finalAcc = acc.copy()

    if (bufferedSize >= STRIPE_LENGTH) {
      val stripes = (bufferedSize - 1) / STRIPE_LENGTH
      // The stripe count only matters for later updates, and digest() doesn't modify state.
      val _ = consumeStripes(finalAcc, stripesInBlock, buffer, 0, stripes)
      finalAcc.accumulate(buffer, bufferedSize - STRIPE_LENGTH, 1, secret, LAST_STRIPE_SECRET_OFFSET)
    } else {
      // Stitch the tail of the previous stripe (kept at the end of the buffer) to the buffered bytes.
      val lastStripe = ByteArray(STRIPE_LENGTH)
      val catchUp = STRIPE_LENGTH - bufferedSize
      buffer.copyInto(lastStripe, 0, BUFFER_SIZE - catchUp, BUFFER_SIZE)
      buffer.copyInto(lastStripe, catchUp, 0, bufferedSize)
      finalAcc.accumulate(lastStripe, 0, 1, secret, LAST_STRIPE_SECRET_OFFSET)
    }
    return finalAcc.finish128(totalLength, secret)
  }

  /**
   * Accumulates [stripes] stripes from `bytes[offset..]` into [acc], scrambling at each block boundary.
   *
   * @return the number of stripes consumed in the current block.
   */
  private fun consumeStripes(acc: Accumulators, stripesSoFar: Int, bytes: ByteArray, offset: Int, stripes: Int): Int {
    var position = offset
    var remaining = stripes
    var secretOffset = stripesSoFar * SECRET_OFFSET_PER_STRIPE
    var stripesInBlock = stripesSoFar

    if (remaining >= STRIPES_PER_BLOCK - stripesInBlock) {
      var stripesThisBlock = STRIPES_PER_BLOCK - stripesInBlock
      do {
        acc.accumulate(bytes, position, stripesThisBlock, secret, secretOffset)
        acc.scramble(secret)
        position += stripesThisBlock * STRIPE_LENGTH
        remaining -= stripesThisBlock
        stripesThisBlock = STRIPES_PER_BLOCK
        secretOffset = 0
      } while (remaining >= STRIPES_PER_BLOCK)
      stripesInBlock = 0
    }
    if (remaining > 0) {
      acc.accumulate(bytes, position, remaining, secret, secretOffset)
      stripesInBlock += remaining
    }
    return stripesInBlock
  }
}

internal const val BUFFER_SIZE: Int = 256
