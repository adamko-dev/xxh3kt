package dev.adamko.xxh3kt

import de.infix.testBalloon.framework.core.testSuite

/**
 * A single byte-array value. The encoded input is 8 bytes longer than the value, so these lengths cover every
 * XXH3 length range from 8 bytes up, plus the long-input stripe and block boundaries.
 */
val BytesTest by testSuite {
  test("short values") {
    assertBytesMatchXxhsum((0..240).toList())
  }

  test("long values") {
    assertBytesMatchXxhsum(LONG_LENGTHS)
  }

  // Every length 0..2048 for the default and one other seed.
  test("exhaustive") {
    assertBytesMatchXxhsum((0..2048).toList(), seeds = listOf(0L, 42L))
  }
}

/** Around the 64-byte stripe, 256-byte internal buffer and 1024-byte block, plus large values. */
private val LONG_LENGTHS: List<Int> = buildSet {
  addAll(233..260)
  (1..4).forEach { k ->
    addAll(256 * k - 10..256 * k - 8)
  }
  (1..3).forEach { k ->
    addAll(1024 * k - 10..1024 * k - 8)
  }
  addAll(listOf(100_000, 1 shl 20, (1 shl 20) + 7))
}.sorted()
