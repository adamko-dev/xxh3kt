package dev.adamko.xxh3kt

import io.kotest.assertions.AssertionErrorBuilder
import java.io.IOException
import java.nio.file.Path
import java.util.concurrent.TimeUnit
import kotlin.io.path.*

// The reference `xxhsum` CLI, used to regenerate stored outputs (see XxhsumOutputs.kt).
//
// Each call hashes a batch of inputs with a single process: the inputs are written to temp files and passed via
// `--files-from`, and the output lines are parsed back in order.

private val xxhsumExecutable: String = System.getProperty("xxhsum.path") ?: "xxhsum"

/** XXH3-128 (`xxhsum -H2`) canonical lowercase hex digests, one per input. */
fun xxhsum128(seed: Long, inputs: List<ByteArray>): List<String> {
  require(seed.toULong() <= XXHSUM_MAX_SEED) { "xxhsum cannot parse seed ${seed.toULong()}" }
  if (inputs.isEmpty()) return emptyList()

  val dir = createTempDirectory("xxh3-xxhsum")
  try {
    val files = inputs.mapIndexed { i, bytes ->
      val file = dir.resolve("$i.bin")
      file.writeBytes(bytes)
      file
    }

    val inputPaths = dir.resolve("input-paths.txt")
    inputPaths.writeText(files.joinToString("\n", postfix = "\n"))

    val output = runXxhsum(
      dir,
      "-H2",
      "-s${seed.toULong()}",
      "--files-from",
      inputPaths.invariantSeparatorsPathString,
    )
    val lines = output.lines().filter { it.isNotBlank() }
    check(lines.size == files.size) {
      "expected ${files.size} lines from xxhsum, got ${lines.size}:\n$output"
    }

    return lines.zip(files) { line, file ->
      val (hex, path) = line.split("  ", limit = 2)
      check(path == file.invariantSeparatorsPathString) {
        "xxhsum output out of order: '$line' vs $file"
      }
      hex
    }
  } finally {
    dir.deleteRecursively()
  }
}

fun xxhsum128(seed: Long, input: ByteArray): String =
  xxhsum128(seed, listOf(input)).single()

/**
 * Runs `xxhsum` and returns its stdout and stderr.
 *
 * The output goes to a file in [dir] rather than a pipe, so nothing blocks on reading it and the timeout applies.
 */
private fun runXxhsum(dir: Path, vararg command: String): String {
  val outputFile = dir.resolve("xxhsum-output.txt")
  val process = try {
    ProcessBuilder(
      xxhsumExecutable,
      *command,
    )
      .redirectErrorStream(true)
      .redirectOutput(outputFile.toFile())
      .start()
  } catch (e: IOException) {
    throw AssertionErrorBuilder.create()
      .withMessage("xxhsum not found ('$xxhsumExecutable'). Install xxHash or pass -Pxxhsum.path=/path/to/xxhsum.")
      .withCause(e)
      .build()
  }
  if (!process.waitFor(60, TimeUnit.SECONDS)) {
    process.destroyForcibly()
    AssertionErrorBuilder.fail("xxhsum timed out after 60 s")
  }
  val output = outputFile.readText()
  check(process.exitValue() == 0) {
    "xxhsum failed (exit ${process.exitValue()}): $output"
  }
  return output
}
