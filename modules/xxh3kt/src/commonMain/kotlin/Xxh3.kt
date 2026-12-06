package dev.adamko.xxh3kt

import dev.adamko.xxh3kt.internal.Secret
import dev.adamko.xxh3kt.internal.Xxh3Hasher
import kotlin.contracts.ExperimentalContracts
import kotlin.contracts.InvocationKind
import kotlin.contracts.contract

/**
 * XXH3-128 configuration, for framed checksums with [buildChecksum] and raw hashes with the `hash` functions.
 *
 * Use [Xxh3.Default] for the default configuration, or create one with `Xxh3 {}`:
 *
 * ```
 * private val xxh3 = Xxh3 { seed = CACHE_VERSION }
 *
 * val checksum = xxh3.buildChecksum {
 *   checksum("operation: compile v1")
 *   checksum(relativePath)
 *   checksumContent(file)
 *   checksum(version)
 * }
 * ```
 *
 * Immutable, so one instance can be shared between threads. The [Xxh3ChecksumBuilder] passed to [buildChecksum] is not
 * thread-safe: use it only inside the lambda, on that thread.
 */
sealed class Xxh3(
  /** XXH3 seed. See [Xxh3Builder.seed]. */
  val seed: Long,
) {
  internal val secret: Secret = Secret.forSeed(seed)

  /**
   * Computes a checksum of the values pushed into [Xxh3ChecksumBuilder] by [builderAction].
   *
   * A convenience wrapper that uses XXH3-128 internally. Each value is hashed with its length, so the result is not the
   * XXH3 hash of the values' bytes. For a hash that matches `xxhsum -H2`, use `hash`.
   *
   * Returns 32 lowercase hex digits in canonical (big-endian) order.
   */
  @OptIn(ExperimentalContracts::class)
  inline fun buildChecksum(builderAction: Xxh3ChecksumBuilder.() -> Unit): String {
    contract {
      callsInPlace(builderAction, InvocationKind.EXACTLY_ONCE)
    }
    val builder = newChecksumBuilder()
    builder.builderAction()
    return digestChecksum(builder)
  }

  /**
   * Called from the inline [buildChecksum], so these signatures are part of the ABI.
   */
  @PublishedApi
  internal fun newChecksumBuilder(): Xxh3ChecksumBuilder =
    Xxh3ChecksumBuilderImpl(Xxh3Hasher(seed, secret))

  @PublishedApi
  internal fun digestChecksum(builder: Xxh3ChecksumBuilder): String =
    when (builder) {
      is Xxh3ChecksumBuilderImpl -> builder.digest()
    }

  override fun toString(): String = "Xxh3(seed=$seed)"

  override fun equals(other: Any?): Boolean {
    if (this === other) return true
    if (other !is Xxh3) return false
    if (seed != other.seed) return false
    return true
  }

  override fun hashCode(): Int {
    return seed.hashCode()
  }

  /** The default configuration: seed 0, the default XXH3 hash. */
  companion object Default : Xxh3(seed = 0)
}

private class Xxh3Configured(seed: Long) : Xxh3(seed)

/** Creates a checksum configuration. Options not set in [builderAction] keep their defaults. */
@OptIn(ExperimentalContracts::class)
fun Xxh3(builderAction: Xxh3Builder.() -> Unit): Xxh3 {
  contract {
    callsInPlace(builderAction, InvocationKind.EXACTLY_ONCE)
  }
  val builder = Xxh3Builder().apply(builderAction)
  return Xxh3Configured(seed = builder.seed)
}

/** Options for `Xxh3 {}`. */
class Xxh3Builder internal constructor() : Xxh3DslScope {
  /**
   * XXH3 seed. Different seeds give unrelated checksums for the same content, so bumping it invalidates every
   * checksum. To invalidate one kind of checksum, change its operation label instead.
   *
   * `0`, the default, is the default XXH3 hash.
   */
  var seed: Long = 0
}
