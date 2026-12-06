package dev.adamko.xxh3kt

import java.security.MessageDigest
import java.util.*

/** `xxh3`, or a [MessageDigest] algorithm to compare against. */
const val XXH3_ALGORITHM = "xxh3"

/** The MessageDigest equivalent of [Xxh3.buildChecksum]: a new digest per checksum, returned as hex. */
inline fun buildDigestChecksum(algorithm: String, builder: MessageDigest.() -> Unit): String {
  val digest = MessageDigest.getInstance(algorithm)
  digest.builder()
  return HexFormat.of().formatHex(digest.digest())
}
