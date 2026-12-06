package dev.adamko.xxh3kt.internal

import java.util.HexFormat

internal actual fun unsignedMultiplyHigh(a: Long, b: Long): Long =
  // Math.unsignedMultiplyHigh is JDK 18+, so use the JDK 9 signed intrinsic plus a sign correction.
  Math.multiplyHigh(a, b) + ((a shr 63) and b) + ((b shr 63) and a)

internal actual fun hex128(low: Long, high: Long): String =
  // Faster on HotSpot than Kotlin's Long.toHexString(): 16-byte checksums take about 40 ns instead of 57 ns.
  HexFormat.of().toHexDigits(high) + HexFormat.of().toHexDigits(low)
