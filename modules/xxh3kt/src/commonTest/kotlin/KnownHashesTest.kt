package dev.adamko.xxh3kt

import de.infix.testBalloon.framework.core.testSuite
import io.kotest.matchers.shouldBe

/**
 * `Xxh3.hash` against fixed `xxhsum -H2` outputs, on every platform. The lengths reach each XXH3 code path: 0, 1-3,
 * 4-8, 9-16, 17-128, 129-240, and long inputs across the stripe, buffer and block boundaries.
 */
val KnownHashesTest by testSuite {
  KNOWN_HASHES.forEach { known ->
    test("length=${known.length} seed=${known.seed.toULong()}") {
      val input = ByteArray(known.length) { i -> (i * 31 + 7).toByte() }
      val actual = Xxh3 { seed = known.seed }.hash(input)
      actual shouldBe known.hex
    }
  }
}

/** The `xxhsum -H2` [hex] of [length] bytes `(i * 31 + 7)` with [seed]. */
private class KnownHash(val length: Int, val seed: Long, val hex: String)

private val KNOWN_HASHES: List<KnownHash> = listOf(
  KnownHash(0, 0L, "99aa06d3014798d86001c324468d497f"),
  KnownHash(0, 42L, "16c20acd33f7af2f3c1d09e9fe249164"),
  KnownHash(0, Long.MIN_VALUE, "96b3c2c55b1c74bcd2d7c8011f91b96c"),
  KnownHash(1, 0L, "495b62073ef70ca44c5cca45d0f4811f"),
  KnownHash(1, 42L, "8f345f94f33c2b82c72384329881f542"),
  KnownHash(1, Long.MIN_VALUE, "b9e467cd28fc379ccddcf56d357b09a5"),
  KnownHash(3, 0L, "46f66cb93538156515f7093b173d005c"),
  KnownHash(3, 42L, "5c291892a99812410322c472f9dd3c8a"),
  KnownHash(3, Long.MIN_VALUE, "b5389dcfb1de05e187b8a1f42cb2dbc5"),
  KnownHash(4, 0L, "7fefeeffb4d0eab3b987ca5d9241572a"),
  KnownHash(4, 42L, "ef5093cc1eee3328dd48c85cddc56442"),
  KnownHash(4, Long.MIN_VALUE, "c7f9e6c3e1bfa43adc0c4124a7e63e2e"),
  KnownHash(8, 0L, "803c675a846cc6c256bb836ceb6d4baa"),
  KnownHash(8, 42L, "4eba1888652c0237925e9cbd6b9d6856"),
  KnownHash(8, Long.MIN_VALUE, "d0f9fd2e2480bc52cfd60540f425f74a"),
  KnownHash(9, 0L, "d46556872d230f224376673580310154"),
  KnownHash(9, 42L, "ed2eb2273204060ca5f12b78647cce39"),
  KnownHash(9, Long.MIN_VALUE, "ef5f23ca9fc98f7de6f311ac8c2d2bd2"),
  KnownHash(16, 0L, "650fe308c566747df853dd94614dfa07"),
  KnownHash(16, 42L, "3c216dd14f4ec5dc5aac6c3b573a84ab"),
  KnownHash(16, Long.MIN_VALUE, "0fb5735158a494fa0181730f81243f9b"),
  KnownHash(17, 0L, "18217300b5132d5a78c349fe81b2f26c"),
  KnownHash(17, 42L, "f2a4efb3033889eaa358f41c08eae56b"),
  KnownHash(17, Long.MIN_VALUE, "d0365777f78d0f3f0bb109871ea97bd4"),
  KnownHash(128, 0L, "b4f87b99d2db8a511e04fad9f0cacb4d"),
  KnownHash(128, 42L, "6bd4f7bfa3fd4f486e56f9b63e399031"),
  KnownHash(128, Long.MIN_VALUE, "9c31ef25c33dcb60f7fbbebcd5dfde20"),
  KnownHash(129, 0L, "6881633650cd8924c51bc887976aef63"),
  KnownHash(129, 42L, "78424f455e91958ce7587ad8e8bcb0b8"),
  KnownHash(129, Long.MIN_VALUE, "e71294dc0f327c8ff9ce16ca9c014301"),
  KnownHash(240, 0L, "de57aab31e77a2ff93e173833f75ab66"),
  KnownHash(240, 42L, "11852fc45d1b14052bf543ceda592328"),
  KnownHash(240, Long.MIN_VALUE, "bcff249475950a4f3a547cbd26c441e7"),
  KnownHash(241, 0L, "92b991a7192f3f080b3b630948ce4a00"),
  KnownHash(241, 42L, "74ef3123b647beac015f3bb61c188b1a"),
  KnownHash(241, Long.MIN_VALUE, "b91d81c1b40211c69a3812a3a8f0887e"),
  KnownHash(256, 0L, "24ee30633ca52c6aec85b75bafe6ca74"),
  KnownHash(256, 42L, "38ce4d6bc6746896a5515062b0a1d1d1"),
  KnownHash(256, Long.MIN_VALUE, "8bd1c1a59ff0841f4ed26ab290e4bd74"),
  KnownHash(1023, 0L, "8e8ed756aa1f01faf0d330ce2b3300fb"),
  KnownHash(1023, 42L, "f931cd7cee5c375ca6f44586df408c60"),
  KnownHash(1023, Long.MIN_VALUE, "1e780947df6c89788f59de922b5f3f02"),
  KnownHash(1024, 0L, "4c17271c906df79223bc880ebf0d29c6"),
  KnownHash(1024, 42L, "0a8026b886ae1cc87123704382c38bc0"),
  KnownHash(1024, Long.MIN_VALUE, "fa2d7687d3a180b572dcba1ae1dd10b7"),
  KnownHash(1025, 0L, "70a4eb1b9691d77fc09fdfbc398c7d82"),
  KnownHash(1025, 42L, "84be9bbab15a7484094359ff0bf72151"),
  KnownHash(1025, Long.MIN_VALUE, "b6502ef961319bdca7cdb521c7b51f07"),
  KnownHash(4103, 0L, "cfcfb4f1ff0083d9ad0017645a159db5"),
  KnownHash(4103, 42L, "fb142eee7010a23015e2e2cd48154c38"),
  KnownHash(4103, Long.MIN_VALUE, "15fe720744fe9fb8fa8fb74947bd6725"),
)
