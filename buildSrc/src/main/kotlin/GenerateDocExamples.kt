import kotlin.io.path.*
import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.*

/**
 * Generates a Kotlin file for each ```` ```kotlin ```` block in [markdown], so the docs are the only copy of the
 * examples, plus a `<examplesName>Examples` registry for the tests.
 *
 * Each block must be a complete program with a `main` function. What it prints is read from the block: each `println`
 * either has a `// <output>` comment, or prints a plain string literal.
 *
 * An example's name is the `## ` heading above it, then the last line of text before the block if it ends with `:`, e.g.
 * `Name each kind of checksum, Mistake`. Examples with the same name are numbered: `Usage`, `Usage 2`.
 */
@CacheableTask
abstract class GenerateDocExamples internal constructor() : DefaultTask() {
  @get:InputFile
  @get:PathSensitive(PathSensitivity.RELATIVE)
  abstract val markdown: RegularFileProperty

  /** The package of the registry. Each example goes in its own sub-package, `<packageName>.<examplesName>.example<N>`. */
  @get:Input
  abstract val packageName: Property<String>

  /** Names the registry, `<examplesName>Examples`, so several docs' examples can be in one source set. */
  @get:Input
  abstract val examplesName: Property<String>

  @get:OutputDirectory
  abstract val outputDir: DirectoryProperty

  @TaskAction
  protected fun generate() {
    val markdownPath = markdown.get().asFile.toPath()
    val output = outputDir.get().asFile.toPath()
    output.deleteRecursively()
    output.createDirectories()

    val examples = parseExamples(markdownPath)
    val examplesPackage = "${packageName.get()}.${examplesName.get()}"
    val registryName = "${examplesName.get()}Examples"
    check(examples.isNotEmpty()) { "No ```kotlin blocks in $markdownPath" }

    examples.forEachIndexed { index, example ->
      val number = index + 1
      val file = output.resolve("${examplesName.get()}/example$number/Example$number.kt")
      file.parent.createDirectories()
      file.writeText(
        buildString {
          appendLine("// Generated from ${markdownPath.name}:${example.line} by $path. Do not edit.")
          appendLine("package $examplesPackage.example$number")
          appendLine()
          appendLine(example.code)
          appendLine()
          appendLine("val stdout = ArrayDeque<String>()")
          appendLine()
          appendLine("private fun println(value: String): Unit = stdout.addLast(value)")
        }
      )
    }

    output.resolve("${registryName.replaceFirstChar { it.uppercase() }}.kt").writeText(
      buildString {
        appendLine("// Generated from ${markdownPath.name} by $path. Do not edit.")
        appendLine("package ${packageName.get()}")
        appendLine()
        examples.forEach { example ->
          appendLine("import $examplesPackage.example${example.index}.main as main${example.index}")
        }
        examples.forEach { example ->
          appendLine("import $examplesPackage.example${example.index}.stdout as stdout${example.index}")
        }
        appendLine()
        appendLine("internal val $registryName: List<DocExample> = listOf(")
        examples.forEach { example ->
          appendLine("  DocExample(")
          appendLine("    name = ${kotlinString(example.name)},")
          appendLine("    location = ${kotlinString("${markdownPath.name}:${example.line}")},")
          appendLine("    actualOutput = ::stdout${example.index},")
          appendLine("    expectedOutput = listOf(${example.expectedOutput.joinToString { kotlinString(it) }}),")
          appendLine("    main = ::main${example.index},")
          appendLine("    code = ${kotlinString(example.code)},")
          appendLine("  ),")
        }
        appendLine(")")
      }
    )
  }

  private data class Example(
    val index: Int,
    val name: String,
    val line: Int,
    val code: String,
    val expectedOutput: List<String>,
  )

  private fun parseExamples(markdownPath: java.nio.file.Path): List<Example> {
    val lines = markdownPath.readLines()
    val examples = mutableListOf<Example>()
    var heading = ""
    var label = ""
    var lineIndex = 0
    var exampleIndex = 1
    while (lineIndex < lines.size) {
      val line = lines[lineIndex]
      when {
        line.startsWith("## ") -> {
          heading = line.removePrefix("## ").trim()
          label = ""
        }

        line == "```kotlin"    -> {
          val lineStart = lineIndex + 1
          val lineEnd = (lineStart until lines.size).firstOrNull { lines[it] == "```" }
            ?: error("${markdownPath.name}:$lineStart: ```kotlin block isn't closed")
          val code = lines.subList(lineStart, lineEnd)
          val location = "${markdownPath.name}:$lineStart"
          check(code.any { it.startsWith("fun main()") }) { "$location: example has no `fun main()`" }
          examples += Example(
            index = exampleIndex++,
            name = listOf(heading, label).filter { it.isNotEmpty() }.joinToString(", "),
            line = lineStart,
            code = code.joinToString("\n"),
            expectedOutput = expectedOutput(code, location),
          )
          lineIndex = lineEnd
        }

        line.isNotBlank()      -> {
          label = if (line.trimEnd().endsWith(":")) line.trim().removeSuffix(":") else ""
        }
      }
      lineIndex += 1
    }
    return examples
      .groupBy { it.name }
      .values
      .flatMap { sameName ->
        sameName.mapIndexed { index, example ->
          if (index == 0) example else example.copy(name = "${example.name} ${index + 1}")
        }
      }
      .sortedBy { it.index }
  }

  /** What each `println` in [code] prints: its `// <output>` comment, or the text of a plain string literal. */
  private fun expectedOutput(code: List<String>, location: String): List<String> =
    code.mapNotNull { line ->
      if ("println(" !in line) return@mapNotNull null
      val println = PRINTLN.matchEntire(line)
        ?: error("$location: can't read the output of: $line. Use `println(...) // <output>`")
      val (argument, output) = println.destructured
      when {
        output.isNotEmpty() -> output
        argument.startsWith('"') && argument.endsWith('"') -> argument.removeSurrounding("\"").replace("\\\"", "\"")
        else -> error("$location: println without an output comment: $line")
      }
    }

  /** [value] as a Kotlin string literal. */
  private fun kotlinString(value: String): String =
    buildString {
      append('"')
      value.forEach { char ->
        when (char) {
          '\\' -> append("\\\\")
          '"'  -> append("\\\"")
          '$'  -> append("\\$")
          '\n' -> append("\\n")
          else -> append(char)
        }
      }
      append('"')
    }

  companion object {
    /** `println(<argument>)`, with an optional `// <output>` comment. Any spacing before the `//` is allowed. */
    private val PRINTLN = Regex("""\s*println\((.*?)\)(?:\s*//\s?(.*))?\s*""")
  }
}
