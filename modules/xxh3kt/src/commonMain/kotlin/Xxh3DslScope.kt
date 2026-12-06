package dev.adamko.xxh3kt

import dev.adamko.xxh3kt.internal.Xxh3Dsl

/**
 * Marks the scope of the sink's lambda in `checksum { os -> ... }`, so it can't call the outer builder's `checksum`
 * functions by mistake. Has no members.
 *
 * Sealed rather than internal, because it's the receiver of public lambdas and the supertype of
 * [Xxh3ChecksumBuilder].
 */
@Xxh3Dsl
sealed interface Xxh3DslScope
