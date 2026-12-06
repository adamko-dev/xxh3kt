package dev.adamko.xxh3kt.internal

/** Marks the checksum DSL, so nested lambdas can't implicitly call an outer receiver's members. */
@DslMarker
@MustBeDocumented
internal annotation class Xxh3Dsl
