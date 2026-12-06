package dev.adamko.xxh3kt

import io.kotest.assertions.AssertionErrorBuilder
import okio.ByteString.Companion.toByteString

// Stored `xxhsum` outputs, so conformance tests don't need `xxhsum` installed.
//
// Outputs are generated from `xxhsum-outputs.txt` into STORED_XXHSUM_OUTPUTS, keyed by the SHA-256 of the input and the
// seed. On the JVM, with `xxhsum.regenerate=true`, missing outputs are computed with `xxhsum` and written to a scratch
// file: the build merges those into `xxhsum-outputs.txt`.

/** `"<sha256> <unsigned seed>"` to `xxhsum -H2` output, including outputs computed while regenerating. */
private val knownOutputs: MutableMap<String, String> by lazy { STORED_XXHSUM_OUTPUTS.toMutableMap() }

/** The `xxhsum -H2` output for each input, computing missing ones if regenerating. */
fun expectedXxhsumOutputs(seed: Long, inputs: List<ByteArray>): List<String> {
  val keys = inputs.map { outputKey(seed, it) }
  val missing = keys.indices.filter { keys[it] !in knownOutputs }
  if (missing.isNotEmpty()) {
    val missingKeys = missing.map { keys[it] }
    val computed = computeMissingXxhsumOutputs(seed, missing.map { inputs[it] }, missingKeys)
      ?: AssertionErrorBuilder.fail(
        "no xxhsum output stored for ${missing.size} input(s), seed=${seed.toULong()}: " +
            "run ./gradlew :modules:xxh3kt-test-conformance:jvmTest -Pxxhsum.regenerate"
      )
    knownOutputs.putAll(missingKeys.zip(computed))
  }
  return keys.map { knownOutputs.getValue(it) }
}

/**
 * Computes the `xxhsum -H2` output of each of [inputs], whose output keys are [keys], and records them so the build can
 * store them.
 *
 * @return `null` if outputs can't be computed on this platform, or regeneration isn't enabled.
 */
// TODO it's weird that this is `actual` but it's only got 1 jvm implementation.
internal expect fun computeMissingXxhsumOutputs(
  seed: Long,
  inputs: List<ByteArray>,
  keys: List<String>,
): List<String>?

private fun outputKey(seed: Long, input: ByteArray): String {
  val sha256 = input.toByteString().sha256().hex()
  return "$sha256 ${seed.toULong()}"
}
