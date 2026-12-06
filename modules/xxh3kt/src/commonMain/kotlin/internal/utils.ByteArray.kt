package dev.adamko.xxh3kt.internal

/**
 * Checks that the [size] bytes from [fromIndex] are within [bytes].
 *
 * @throws IndexOutOfBoundsException if [fromIndex] or [size] is negative, or `fromIndex + size > bytes.size`.
 */
internal fun checkFromIndexSize(bytes: ByteArray, fromIndex: Int, size: Int) {
  if (fromIndex < 0 || size < 0 || fromIndex > bytes.size - size) {
    throw IndexOutOfBoundsException("Range [$fromIndex, $fromIndex + $size) out of bounds for length ${bytes.size}")
  }
}

/** Little-endian 64-bit read. */
internal expect fun ByteArray.readLong(index: Int): Long

/** Unsigned 32-bit little-endian read, zero-extended. */
internal expect fun ByteArray.readUInt32(index: Int): Long

/** [readLong], assembled byte by byte, for platforms without a faster read. */
internal fun ByteArray.readLongBytewise(index: Int): Long =
  (this[index].toLong() and 0xFF) or
      ((this[index + 1].toLong() and 0xFF) shl 8) or
      ((this[index + 2].toLong() and 0xFF) shl 16) or
      ((this[index + 3].toLong() and 0xFF) shl 24) or
      ((this[index + 4].toLong() and 0xFF) shl 32) or
      ((this[index + 5].toLong() and 0xFF) shl 40) or
      ((this[index + 6].toLong() and 0xFF) shl 48) or
      ((this[index + 7].toLong() and 0xFF) shl 56)

/** [readUInt32], assembled byte by byte, for platforms without a faster read. */
internal fun ByteArray.readUInt32Bytewise(index: Int): Long =
  (this[index].toLong() and 0xFF) or
      ((this[index + 1].toLong() and 0xFF) shl 8) or
      ((this[index + 2].toLong() and 0xFF) shl 16) or
      ((this[index + 3].toLong() and 0xFF) shl 24)

/** Little-endian 64-bit write. */
internal fun ByteArray.writeLong(index: Int, value: Long) {
  for (i in 0 until Long.SIZE_BYTES) {
    this[index + i] = (value ushr (Byte.SIZE_BITS * i)).toByte()
  }
}

internal fun ByteArray.writeLongBigEndian(index: Int, value: Long) {
  for (i in 0 until Long.SIZE_BYTES) {
    this[index + i] = (value ushr (Byte.SIZE_BITS * (Long.SIZE_BYTES - 1 - i))).toByte()
  }
}

internal fun ByteArray.writeIntBigEndian(index: Int, value: Int) {
  for (i in 0 until Int.SIZE_BYTES) {
    this[index + i] = (value ushr (Byte.SIZE_BITS * (Int.SIZE_BYTES - 1 - i))).toByte()
  }
}
