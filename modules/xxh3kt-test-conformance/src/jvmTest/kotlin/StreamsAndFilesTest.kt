package dev.adamko.xxh3kt

import de.infix.testBalloon.framework.core.testSuite
import java.io.ByteArrayInputStream
import java.io.FilterInputStream
import kotlin.io.path.writeBytes
import kotlin.random.Random

val StreamsAndFilesTest by testSuite {
  /**
   * Empty, small, and large enough to need many reads (with a partial last read).
   *
   * This tests reading streams and files.
   * The checksum of each length is covered by [BytesTest].
   */
  val lengths: List<Int> = listOf(
    0,              // empty
    100,            // a single read
    (1 shl 20) + 7, // several reads ending in a partial read
  )

  test("input streams") {
    assertMatchesXxhsum(
      lengths.map { length ->
        val bytes = randomBytes(length)
        XxhsumCase(
          "stream len=$length",
          bytes.toFramedBytes(),
        ) {
          checksum(ByteArrayInputStream(bytes))
        }
      }
    )
  }

  // Streams may return fewer bytes than requested, so the checksum must not depend on read sizes.
  test("input streams with short reads") {
    assertMatchesXxhsum(
      lengths.map { length ->
        val bytes = randomBytes(length)
        XxhsumCase(
          "short reads len=$length",
          bytes.toFramedBytes(),
        ) {
          checksum(ShortReadInputStream(bytes))
        }
      }
    )
  }

  withTempDir {
    test("files") { tempDir ->
      assertMatchesXxhsum(
        lengths.map { length ->
          val bytes = randomBytes(length)
          val file = tempDir.resolve("$length.bin")
          file.writeBytes(bytes)
          XxhsumCase(
            "file len=$length", bytes.toFramedBytes()
          ) {
            checksumContent(file)
          }
        }
      )
    }
  }
}

/** Returns at most a random `1..300` bytes per read. */
private class ShortReadInputStream(bytes: ByteArray) : FilterInputStream(ByteArrayInputStream(bytes)) {
  private val random = Random(bytes.size)

  override fun read(b: ByteArray, off: Int, len: Int): Int =
    super.read(b, off, minOf(len, random.nextInt(1, 301)))
}
