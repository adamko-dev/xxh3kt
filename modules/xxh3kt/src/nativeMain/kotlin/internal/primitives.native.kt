package dev.adamko.xxh3kt.internal

internal actual fun unsignedMultiplyHigh(a: Long, b: Long): Long =
  unsignedMultiplyHighPortable(a, b)

internal actual fun hex128(low: Long, high: Long): String =
  hex128Portable(low, high)
