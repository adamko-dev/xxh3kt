package dev.adamko.xxh3kt.internal

/**
 * The UTF-8 bytes of [this], with each unpaired surrogate replaced with `?`.
 *
 * `encodeToByteArray()` replaces unpaired surrogates with `?` on the JVM, but with U+FFFD on other platforms, so it
 * would give different checksums on different platforms.
 */
internal expect fun String.encodeUtf8(): ByteArray

/** [encodeUtf8] for platforms whose `encodeToByteArray()` doesn't replace unpaired surrogates with `?`. */
internal fun String.encodeUtf8ReplacingSurrogates(): ByteArray =
  try {
    encodeToByteArray(throwOnInvalidSequence = true)
  } catch (_: CharacterCodingException) {
    replaceUnpairedSurrogates().encodeToByteArray()
  }

/** [this] with each surrogate that isn't part of a high-low pair replaced with `?`. */
private fun String.replaceUnpairedSurrogates(): String {
  val source = this
  return buildString(source.length) {
    var index = 0
    while (index < source.length) {
      val char = source[index]
      val next = source.getOrNull(index + 1)
      if (char.isHighSurrogate() && next != null && next.isLowSurrogate()) {
        append(char)
        append(next)
        index += 2
      } else {
        append(if (char.isSurrogate()) '?' else char)
        index += 1
      }
    }
  }
}
