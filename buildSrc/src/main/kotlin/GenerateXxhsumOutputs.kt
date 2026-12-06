import kotlin.io.path.*
import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.*

/**
 * Generates `STORED_XXHSUM_OUTPUTS` from [outputsFile], so the conformance tests can read the stored `xxhsum` outputs
 * on every platform, without resources.
 *
 * The lines are split into string constants, because a JVM class file limits each string constant to 65535 bytes.
 */
@CacheableTask
abstract class GenerateXxhsumOutputs internal constructor() : DefaultTask() {
  @get:InputFile
  @get:PathSensitive(PathSensitivity.RELATIVE)
  abstract val outputsFile: RegularFileProperty

  @get:Input
  abstract val packageName: Property<String>

  @get:OutputDirectory
  abstract val outputDir: DirectoryProperty

  @TaskAction
  protected fun generate() {
    val outputsPath = outputsFile.get().asFile.toPath()
    val output = outputDir.get().asFile.toPath()
    output.deleteRecursively()
    output.createDirectories()

    val chunks = outputsPath.readLines()
      .filter { it.isNotBlank() && !it.startsWith("#") }
      .chunked(LINES_PER_CONSTANT)

    output.resolve("StoredXxhsumOutputs.kt").writeText(
      buildString {
        appendLine("// Generated from ${outputsPath.name} by $path. Do not edit.")
        appendLine("package ${packageName.get()}")
        appendLine()
        appendLine("/** `\"<sha256> <unsigned seed>\"` to `xxhsum -H2` output. */")
        appendLine("internal val STORED_XXHSUM_OUTPUTS: Map<String, String> =")
        appendLine("  listOf(")
        chunks.indices.forEach { index ->
          appendLine("    OUTPUTS_$index,")
        }
        appendLine("  )")
        appendLine("    .flatMap { it.lines() }")
        appendLine("    .associate { it.substringBeforeLast(' ') to it.substringAfterLast(' ') }")
        chunks.forEachIndexed { index, lines ->
          appendLine()
          appendLine("private const val OUTPUTS_$index: String = \"\"\"")
          appendLine(lines.joinToString("\n"))
          appendLine("\"\"\"")
        }
      }
    )
  }

  private companion object {
    /** Each line is about 120 bytes, so each constant stays well under 65535 bytes. */
    const val LINES_PER_CONSTANT = 400
  }
}
