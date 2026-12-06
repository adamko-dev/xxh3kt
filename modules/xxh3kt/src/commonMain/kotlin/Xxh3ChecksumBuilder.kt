package dev.adamko.xxh3kt

import dev.adamko.xxh3kt.internal.Xxh3Hasher
import dev.adamko.xxh3kt.internal.encodeUtf8

/**
 * Receives the values to include in a checksum, inside [Xxh3.buildChecksum].
 *
 * Each value is hashed as its bytes, followed by its byte length (8 bytes, big-endian). So
 * `checksum("ab"); checksum("c")` and `checksum("a"); checksum("bc")` give different checksums.
 *
 * Types are not hashed: values with the same bytes give the same checksum, whatever their type. A file gives the same
 * checksum as its content, and `checksum(1L)` the same as its 8 bytes. Other types are converted by the extensions in
 * this package, whose KDoc states the equalities each conversion causes.
 *
 * Structure is up to the caller: hash every field every time, in the same order, and hash a list's length before
 * the list.
 *
 * This encoding is part of the checksum format: changing it changes every checksum.
 */
sealed interface Xxh3ChecksumBuilder : Xxh3DslScope {

  /**
   * Hashes [length] bytes of [bytes], starting at [offset].
   *
   * @throws IndexOutOfBoundsException if [offset] or [length] is negative, or `offset + length > bytes.size`.
   */
  fun checksum(bytes: ByteArray, offset: Int = 0, length: Int = bytes.size - offset)

  /** Hashes the 8 bytes of [value], big-endian. */
  fun checksum(value: Long)

  /**
   * Hashes the UTF-8 bytes of [value].
   *
   * Unpaired surrogates are replaced with `?`, so `"a\uD800"` and `"a?"` give the same checksum.
   */
  fun checksum(value: String)
}

internal class Xxh3ChecksumBuilderImpl(
  private val hasher: Xxh3Hasher,
) : Xxh3ChecksumBuilder {

  override fun checksum(bytes: ByteArray, offset: Int, length: Int) {
    hasher.update(bytes, offset, length)
    endValue(length.toLong())
  }

  override fun checksum(value: Long) {
    hasher.updateLong(value)
    endValue(Long.SIZE_BYTES.toLong())
  }

  override fun checksum(value: String) {
    val bytes = value.encodeUtf8()
    hasher.update(bytes)
    endValue(bytes.size.toLong())
  }

  /**
   * Hashes one value whose bytes [hashBytes] feeds to the hasher, returning how many it fed.
   * For values that are read rather than held in memory, e.g. streams and files.
   */
  internal fun checksumValue(hashBytes: (hasher: Xxh3Hasher) -> Long) {
    endValue(hashBytes(hasher))
  }

  /** Hex checksum of every value hashed so far. */
  fun digest(): String = hasher.digest()

  /** Terminates a value by hashing its byte length. */
  private fun endValue(byteLength: Long) {
    // The length goes after the value, not before, so files and streams are hashed in a single read,
    // using the number of bytes actually read.
    hasher.updateLong(byteLength)
  }
}
