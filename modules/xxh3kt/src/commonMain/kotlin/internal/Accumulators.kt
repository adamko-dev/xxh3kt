package dev.adamko.xxh3kt.internal

/**
 * The 8 XXH3 lanes for inputs longer than 240 bytes: whole 1024-byte blocks (scrambled after each), a partial
 * block, then the last stripe.
 */
internal data class Accumulators(
  // Lanes are fields rather than a LongArray: no bounds checks or array indexing.
  private var a0: Long = PRIME32_3,
  private var a1: Long = PRIME64_1,
  private var a2: Long = PRIME64_2,
  private var a3: Long = PRIME64_3,
  private var a4: Long = PRIME64_4,
  private var a5: Long = PRIME32_2,
  private var a6: Long = PRIME64_5,
  private var a7: Long = PRIME32_1,
) {

  /** Accumulates [stripes] 64-byte stripes from `bytes[offset..]`, using `secret` from [secretOffset]. */
  fun accumulate(bytes: ByteArray, offset: Int, stripes: Int, secret: Secret, secretOffset: Int) {

    /**
     * One lane's increment: `neighbour + lo32(data ^ key) * hi32(data ^ key)`, where [data] is the lane's own word and
     * [neighbour] is its partner's.
     *
     * Lanes are paired 0-1, 2-3, 4-5 and 6-7 (spec: each word is also added to the accumulator at `lane ^ 1`).
     */
    fun lane(data: Long, neighbour: Long, key: Long): Long {
      val keyed = data xor key
      return neighbour + multiplyLow32(keyed, keyed ushr 32)
    }

    repeat(stripes) { n ->
      // Each lane: acc[lane ^ 1] += data; acc[lane] += lo32(data ^ key) * hi32(data ^ key)
      val stripeOffset = offset + n * STRIPE_LENGTH
      val stripeSecretOffset = secretOffset + n * SECRET_OFFSET_PER_STRIPE

      val d0 = bytes.readLong(stripeOffset + (Long.SIZE_BYTES * 0))
      val d1 = bytes.readLong(stripeOffset + (Long.SIZE_BYTES * 1))
      val d2 = bytes.readLong(stripeOffset + (Long.SIZE_BYTES * 2))
      val d3 = bytes.readLong(stripeOffset + (Long.SIZE_BYTES * 3))
      val d4 = bytes.readLong(stripeOffset + (Long.SIZE_BYTES * 4))
      val d5 = bytes.readLong(stripeOffset + (Long.SIZE_BYTES * 5))
      val d6 = bytes.readLong(stripeOffset + (Long.SIZE_BYTES * 6))
      val d7 = bytes.readLong(stripeOffset + (Long.SIZE_BYTES * 7))

      a0 += lane(d0, d1, secret.readLong(stripeSecretOffset + (Long.SIZE_BYTES * 0)))
      a1 += lane(d1, d0, secret.readLong(stripeSecretOffset + (Long.SIZE_BYTES * 1)))
      a2 += lane(d2, d3, secret.readLong(stripeSecretOffset + (Long.SIZE_BYTES * 2)))
      a3 += lane(d3, d2, secret.readLong(stripeSecretOffset + (Long.SIZE_BYTES * 3)))
      a4 += lane(d4, d5, secret.readLong(stripeSecretOffset + (Long.SIZE_BYTES * 4)))
      a5 += lane(d5, d4, secret.readLong(stripeSecretOffset + (Long.SIZE_BYTES * 5)))
      a6 += lane(d6, d7, secret.readLong(stripeSecretOffset + (Long.SIZE_BYTES * 6)))
      a7 += lane(d7, d6, secret.readLong(stripeSecretOffset + (Long.SIZE_BYTES * 7)))
    }
  }

  /** Scrambles all lanes. Called after each full 1024-byte block. */
  fun scramble(secret: Secret) {
    fun scrambleLane(acc: Long, lane: Int): Long {
      val key = secret.readLong(SCRAMBLE_SECRET_OFFSET + (Long.SIZE_BYTES * lane))
      return (xorShiftRight(acc, 47) xor key) * PRIME32_1
    }
    a0 = scrambleLane(a0, 0)
    a1 = scrambleLane(a1, 1)
    a2 = scrambleLane(a2, 2)
    a3 = scrambleLane(a3, 3)
    a4 = scrambleLane(a4, 4)
    a5 = scrambleLane(a5, 5)
    a6 = scrambleLane(a6, 6)
    a7 = scrambleLane(a7, 7)
  }

  /** Merges lanes into the final hash: two merges over different secret offsets (spec: "Step 4. Finalization" for large inputs, `finalMerge`). */
  fun finish128(totalLength: Long, secret: Secret): String {
    fun finalMerge(secretOffset: Int, start: Long): Long {
      fun key(idx: Int): Long = secret.readLong(secretOffset + (Long.SIZE_BYTES * idx))
      var result = start
      result += foldedMultiply(a0 xor key(0), a1 xor key(1))
      result += foldedMultiply(a2 xor key(2), a3 xor key(3))
      result += foldedMultiply(a4 xor key(4), a5 xor key(5))
      result += foldedMultiply(a6 xor key(6), a7 xor key(7))
      return avalanche(result)
    }
    return hex128(
      low = finalMerge(FINAL_MERGE_SECRET_OFFSET, totalLength * PRIME64_1),
      high = finalMerge(SCRAMBLE_SECRET_OFFSET - FINAL_MERGE_SECRET_OFFSET, (totalLength * PRIME64_2).inv()),
    )
  }

  companion object {
    /** Secret offset of the first [Accumulators.finish128] merge. */
    private const val FINAL_MERGE_SECRET_OFFSET = 11
  }
}
