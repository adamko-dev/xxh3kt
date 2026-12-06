package dev.adamko.xxh3kt

import dev.adamko.xxh3kt.internal.Xxh3Hasher

// One-shot raw XXH3-128 hashes, with no framing. For hashes that must match `xxhsum` or other XXH3 implementations.
// Each returns 32 lowercase hex digits, equal to `xxhsum -H2` of the same bytes when the seed is 0.

/** XXH3-128 hash of [bytes]. Equal to `xxhsum -H2` of the same bytes when the seed is 0. */
fun Xxh3.hash(bytes: ByteArray): String {
  val hasher = Xxh3Hasher(seed, secret)
  hasher.update(bytes)
  return hasher.digest()
}

/** The receiver of the `hash` sink's writer. There is no builder, so it only marks the scope. */
internal object HashScope : Xxh3DslScope
