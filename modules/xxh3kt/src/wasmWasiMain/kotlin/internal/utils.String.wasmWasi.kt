package dev.adamko.xxh3kt.internal

internal actual fun String.encodeUtf8(): ByteArray =
  encodeUtf8ReplacingSurrogates()
