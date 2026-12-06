package dev.adamko.xxh3kt.internal

internal actual fun ByteArray.readLong(index: Int): Long =
  readLongBytewise(index)

internal actual fun ByteArray.readUInt32(index: Int): Long =
  readUInt32Bytewise(index)
