package dev.adamko.xxh3kt

import java.nio.file.Path
import kotlin.io.path.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.writeLines
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

val regenerateXxhsumOutputs: Boolean by lazy {
  System.getProperty("xxhsum.regenerate").toBoolean()
}

private val xxhsumScratchDir: Path by lazy {
  val scratchDir = checkNotNull(System.getProperty("xxhsum.scratchDir")) {
    "xxhsum.scratchDir not set"
  }
  Path(scratchDir)
}

internal actual fun computeMissingXxhsumOutputs(
  seed: Long,
  inputs: List<ByteArray>,
  keys: List<String>,
): List<String>? {
  if (!regenerateXxhsumOutputs) return null
  val hexes = xxhsum128(seed, inputs)
  writeScratchFile(keys.zip(hexes) { key, hex -> "$key $hex" })
  return hexes
}

private fun writeScratchFile(lines: List<String>) {
  val dir = xxhsumScratchDir.createDirectories()
  @OptIn(ExperimentalUuidApi::class)
  dir.resolve("${Uuid.random()}.txt").writeLines(lines)
}
