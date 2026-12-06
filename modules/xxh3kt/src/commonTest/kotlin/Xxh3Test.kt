package dev.adamko.xxh3kt

import de.infix.testBalloon.framework.core.testSuite
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe

val Xxh3Test by testSuite {
  test("default is seed 0") {
    Xxh3.Default.seed shouldBe 0L
  }

  test("unset options keep defaults") {
    val xxh3 = Xxh3 {}
    xxh3.seed shouldBe 0L
    val actual = xxh3.buildChecksum { checksum("hello") }
    val expected = Xxh3.buildChecksum { checksum("hello") }
    actual shouldBe expected
  }

  test("seed") {
    val xxh3 = Xxh3 { seed = 42 }
    xxh3.seed shouldBe 42L
    val seeded = xxh3.buildChecksum { checksum("hello") }
    val unseeded = Xxh3.buildChecksum { checksum("hello") }
    seeded shouldNotBe unseeded
  }

  test("builder changes after creation are ignored") {
    lateinit var builder: Xxh3Builder
    val xxh3 = Xxh3 {
      seed = 42
      builder = this
    }
    builder.seed = 1
    xxh3.seed shouldBe 42L
  }

  // The secret is derived from the seed, so equal seeds give equal checksums.
  test("equal seeds are equal") {
    val seed5 = Xxh3 { seed = 5 }
    val otherSeed5 = Xxh3 { seed = 5 }
    val seed6 = Xxh3 { seed = 6 }
    val unconfigured = Xxh3 {}

    seed5 shouldBe otherSeed5
    seed5.hashCode() shouldBe otherSeed5.hashCode()
    unconfigured shouldBe Xxh3.Default
    Xxh3.Default shouldBe unconfigured
    seed6 shouldNotBe seed5
  }
}
