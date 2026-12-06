package dev.adamko.xxh3kt

import de.infix.testBalloon.framework.core.Test
import de.infix.testBalloon.framework.core.TestFixture
import de.infix.testBalloon.framework.core.TestSuiteScope
import java.nio.file.Path
import kotlin.io.path.createTempDirectory
import kotlin.io.path.deleteRecursively

/**
 * A new temporary directory for each test, deleted after the test passes.
 *
 * A failed test's directory is kept for inspection.
 */
fun TestSuiteScope.withTempDir(
  content: TestFixture.Scope<suspend Test.ExecutionScope.(Path) -> Unit>.() -> Unit
) {
  tempDirectoryFixture() asParameterForEach {
    content()
  }
}

private fun TestSuiteScope.tempDirectoryFixture(): TestFixture<Path> =
  testFixture {
    createTempDirectory("xxh3kt")
  } closeWith { testsSucceeded ->
    if (testsSucceeded) {
      deleteRecursively()
    }
  }
