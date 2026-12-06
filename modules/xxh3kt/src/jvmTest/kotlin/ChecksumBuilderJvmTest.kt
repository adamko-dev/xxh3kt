package dev.adamko.xxh3kt

import de.infix.testBalloon.framework.core.testSuite
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.shouldBe
import java.io.ByteArrayInputStream
import java.io.FilterInputStream
import kotlin.io.path.createFile
import kotlin.random.Random

/** The builder's JVM-only stream and file functions. */
val ChecksumBuilderJvmTest by testSuite {

  // The stream's remaining 90 bytes are hashed, and 90 is recorded as the length.
  test("input stream hashes only the remaining content") {
    val bytes = Random(0).nextBytes(100)
    val stream = ByteArrayInputStream(bytes)
    stream.skipNBytes(10)
    val actual = Xxh3.buildChecksum { checksum(stream) }
    val expected = Xxh3.buildChecksum { checksum(bytes, 10, 90) }
    actual shouldBe expected
  }

  test("input stream is not closed") {
    val stream = CloseTrackingInputStream(Random(0).nextBytes(100))
    val _ = Xxh3.buildChecksum {
      checksum(stream)
    }
    stream.closed.shouldBeFalse()
  }

  withTempDir {
    test("rejects directory") { tempDir ->
      val e = shouldThrow<IllegalArgumentException> {
        val _ = Xxh3.buildChecksum {
          checksumContent(tempDir)
        }
      }
      e.message shouldBe "$tempDir must be an existing regular file"
    }

    test("rejects missing file") { tempDir ->
      val missing = tempDir.resolve("missing")
      val e = shouldThrow<IllegalArgumentException> {
        val _ = Xxh3.buildChecksum {
          checksumContent(missing)
        }
      }
      e.message shouldBe "$missing must be an existing regular file"
    }

    // The read buffer is sized to the file, so an empty file is the smallest case.
    testSuite("empty file") {
      test("checksumContent matches an empty ByteArray") { tempDir ->
        val file = tempDir.resolve("empty").createFile()
        val actual = Xxh3.buildChecksum { checksumContent(file) }
        val expected = Xxh3.buildChecksum { checksum(ByteArray(0)) }
        actual shouldBe expected
      }

      test("hash matches an empty ByteArray") { tempDir ->
        val file = tempDir.resolve("empty").createFile()
        val actual = Xxh3.hash(file)
        val expected = Xxh3.hash(ByteArray(0))
        actual shouldBe expected
      }
    }
  }
}

private class CloseTrackingInputStream(bytes: ByteArray) : FilterInputStream(ByteArrayInputStream(bytes)) {
  var closed = false
    private set

  override fun close() {
    closed = true
    super.close()
  }
}
