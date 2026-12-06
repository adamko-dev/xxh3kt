package dev.adamko.xxh3kt.internal

import de.infix.testBalloon.framework.core.testSuite
import io.kotest.matchers.types.shouldBeSameInstanceAs

val SecretTest by testSuite {
  test("seed 0 is the default secret") {
    val secret = Secret.forSeed(0)
    secret shouldBeSameInstanceAs Secret.DEFAULT
  }
}
