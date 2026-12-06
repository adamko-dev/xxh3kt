package dev.adamko.xxh3kt

import de.infix.testBalloon.framework.core.testSuite
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import java.io.OutputStream
import kotlin.random.Random

val OutputStreamTest by testSuite {
  val bytes: ByteArray =
    Random(1).nextBytes(5000)

  // Hashes `bytes` as one value, so every write pattern below must give this checksum.
  val expected: String =
    Xxh3.buildChecksum { checksum(bytes) }

  test("single write") {
    val actual = Xxh3.buildChecksum {
      checksum { out ->
        out.write(bytes)
      }
    }
    actual shouldBe expected
  }

  test("byte writes") {
    val actual = Xxh3.buildChecksum {
      checksum { out ->
        bytes.forEach { b ->
          out.write(b.toInt())
        }
      }
    }
    actual shouldBe expected
  }

  test("chunked writes") {
    val actual = Xxh3.buildChecksum {
      checksum { out ->
        bytes.asList().chunked(77).forEach { chunk ->
          out.write(chunk.toByteArray())
        }
      }
    }
    actual shouldBe expected
  }

  test("closing inside writer is allowed") {
    val actual = Xxh3.buildChecksum {
      checksum { out ->
        out.buffered().use { buffered ->
          buffered.write(bytes)
        }
      }
    }
    actual shouldBe expected
  }

  test("empty matches empty ByteArray") {
    val actual = Xxh3.buildChecksum {
      checksum { _ -> }
    }
    val expected = Xxh3.buildChecksum { checksum(ByteArray(0)) }
    actual shouldBe expected
  }

  test("writes after writer returns fail") {
    lateinit var escaped: OutputStream
    val _ = Xxh3.buildChecksum {
      checksum { out ->
        escaped = out
      }
    }
    val _ = shouldThrow<IllegalStateException> {
      escaped.write(1)
    }
  }

  // The stream is detached in a `finally`, so a writer that throws can't leave it attached.
  test("writes after writer throws fail") {
    lateinit var escaped: OutputStream
    val _ = shouldThrow<IllegalArgumentException> {
      val _ = Xxh3.buildChecksum {
        checksum { out ->
          escaped = out
          throw IllegalArgumentException("writer failed")
        }
      }
    }
    val _ = shouldThrow<IllegalStateException> {
      escaped.write(1)
    }
  }
}
