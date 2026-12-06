package dev.adamko.xxh3kt

import de.infix.testBalloon.framework.core.testSuite
import io.kotest.matchers.shouldBe
import java.io.ByteArrayInputStream
import kotlin.io.path.writeBytes

/** The documented equalities of the JVM-only stream, sink and file functions: each gives the same checksum. */
val ConversionsJvmTest by testSuite {
  val bytes = byteArrayOf(1, 2, 3)

  test("ByteArray and InputStream") {
    val actual = Xxh3.buildChecksum { checksum(ByteArrayInputStream(bytes)) }
    val expected = Xxh3.buildChecksum { checksum(bytes) }
    actual shouldBe expected
  }

  test("ByteArray and sink") {
    val actual = Xxh3.buildChecksum {
      checksum { os ->
        os.write(bytes)
      }
    }
    val expected = Xxh3.buildChecksum { checksum(bytes) }
    actual shouldBe expected
  }

  withTempDir {
    test("ByteArray and file content") { tempDir ->
      val file = tempDir.resolve("bytes.bin")
      file.writeBytes(bytes)
      val actual = Xxh3.buildChecksum { checksumContent(file) }
      val expected = Xxh3.buildChecksum { checksum(bytes) }
      actual shouldBe expected
    }
  }
}
