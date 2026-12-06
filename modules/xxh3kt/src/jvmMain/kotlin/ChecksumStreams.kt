package dev.adamko.xxh3kt

import dev.adamko.xxh3kt.internal.HasherOutputStream
import dev.adamko.xxh3kt.internal.update
import java.io.InputStream
import java.io.OutputStream

/**
 * Hashes the remaining content of [input].
 *
 * Does not close [input]: wrap it in `use { }`, or use [checksumContent] for files.
 */
fun Xxh3ChecksumBuilder.checksum(input: InputStream) {
  when (this) {
    is Xxh3ChecksumBuilderImpl -> checksumValue { hasher -> hasher.update(input) }
  }
}

/**
 * The sink: hashes everything [writer] writes to `sink` as one value, the same as passing the written bytes to
 * `checksum(bytes)`. Use it to hash serialised data without building a [ByteArray].
 *
 * `sink` is only valid inside [writer], and closing it has no effect. Flush any wrapping streams or writers before
 * returning. The outer builder's `checksum` functions can't be called from [writer].
 */
fun Xxh3ChecksumBuilder.checksum(writer: Xxh3DslScope.(sink: OutputStream) -> Unit) {
  when (this) {
    is Xxh3ChecksumBuilderImpl -> checksumValue { hasher ->
      val stream = HasherOutputStream(hasher)
      try {
        writer(this, stream)
      } finally {
        stream.detach()
      }
      stream.byteCount
    }
  }
}
