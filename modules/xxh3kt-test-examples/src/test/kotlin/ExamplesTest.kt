package dev.adamko.xxh3kt.examples

import de.infix.testBalloon.framework.core.testSuite
import io.kotest.assertions.withClue
import io.kotest.matchers.shouldBe

/** Runs each example in `docs/best-practices.md` and checks it prints what its `// <output>` comments say. */
val ExamplesTest by testSuite {
  testSuite("output") {
    bestPracticesExamples.forEach { example ->
      test(example.name) {
        val actual = printedLines(example)
        withClue("output of ${example.location}") {
          actual shouldBe example.expectedOutput
        }
      }
    }
  }

  testSuite("imports") {
    bestPracticesExamples.forEach { example ->
      test(example.name) {
        val imports =
          example.code.lineSequence()
            .dropWhile { !it.startsWith("import ") }
            .takeWhile { it.startsWith("import ") }
            .toList()
        val xxh3ktImports = imports.filter { it.startsWith("import dev.adamko.xxh3kt") }
        xxh3ktImports shouldBe listOf("import dev.adamko.xxh3kt.*")
      }
    }
  }
}
