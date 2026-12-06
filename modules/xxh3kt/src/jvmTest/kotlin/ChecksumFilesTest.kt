package dev.adamko.xxh3kt

import de.infix.testBalloon.framework.core.TestConfig
import de.infix.testBalloon.framework.core.disable
import de.infix.testBalloon.framework.core.testSuite
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import kotlin.io.path.*

val ChecksumFilesTest by testSuite {
  // Symbolic links can't be created everywhere, e.g. on Windows without Developer Mode.
  val symbolicLinkTestConfig = if (symbolicLinksSupported()) TestConfig else TestConfig.disable()

  withTempDir {
    test("directory matches hand-written calls") { tempDir ->
      val dir = tempDir.resolve("dir")
      dir.resolve("sub").createDirectories()
      dir.resolve("a.txt").writeText("a")
      dir.resolve("sub/b.txt").writeText("b")

      val actual = Xxh3.buildChecksum { checksumDirectoryContents(dir) }
      val expected = Xxh3.buildChecksum {
        checksum(2L)
        checksum("a.txt")
        checksum("a")
        checksum("sub/b.txt")
        checksum("b")
      }
      actual shouldBe expected
    }

    // Sorted by the relative path string, which is case-sensitive, so `B.txt` comes before `a.txt` on every OS.
    test("sorted by relative path string") { tempDir ->
      val dir = tempDir.resolve("dir").createDirectories()
      dir.resolve("a.txt").writeText("a")
      dir.resolve("B.txt").writeText("B")

      val actual = Xxh3.buildChecksum { checksumDirectoryContents(dir) }
      val expected = Xxh3.buildChecksum {
        checksum(2L)
        checksum("B.txt")
        checksum("B")
        checksum("a.txt")
        checksum("a")
      }
      actual shouldBe expected
    }

    // The format lets callers read files on other threads, then hash them in order on the builder's thread, and still
    // get checksumDirectoryContents' checksum.
    test("files read in parallel then hashed in order match directory") { tempDir ->
      val dir = tempDir.resolve("dir")
      val relativePaths = List(100) { i -> "sub${i % 7}/file$i.txt" }.sorted()
      relativePaths.forEach { relativePath ->
        val file = dir.resolve(relativePath)
        file.createParentDirectories()
        file.writeText("content of $relativePath")
      }

      val contents = relativePaths.parallelStream()
        .map { relativePath -> dir.resolve(relativePath).readBytes() }
        .toList()

      val actual = Xxh3.buildChecksum {
        checksum(relativePaths.size)
        relativePaths.zip(contents).forEach { (relativePath, bytes) ->
          checksum(relativePath)
          checksum(bytes)
        }
      }
      val expected = Xxh3.buildChecksum { checksumDirectoryContents(dir) }
      actual shouldBe expected
    }

    test("moving the directory keeps the checksum") { tempDir ->
      val first = tempDir.resolve("first").createDirectories()
      val second = tempDir.resolve("elsewhere/second").createDirectories()
      listOf(first, second).forEach { dir ->
        dir.resolve("a.txt").writeText("a")
      }

      val actual = Xxh3.buildChecksum { checksumDirectoryContents(second) }
      val expected = Xxh3.buildChecksum { checksumDirectoryContents(first) }
      actual shouldBe expected
    }

    test("filter rejecting a directory skips its files") { tempDir ->
      val dir = tempDir.resolve("dir")
      dir.resolve("build").createDirectories()
      dir.resolve("a.txt").writeText("a")
      dir.resolve("build/out.txt").writeText("out")
      val withoutBuild = tempDir.resolve("withoutBuild").createDirectories()
      withoutBuild.resolve("a.txt").writeText("a")

      val actual = Xxh3.buildChecksum {
        checksumDirectoryContents(dir) { path ->
          !path.startsWith("build")
        }
      }
      val expected = Xxh3.buildChecksum { checksumDirectoryContents(withoutBuild) }
      actual shouldBe expected
    }

    test("symlinks are not hashed", testConfig = symbolicLinkTestConfig) { tempDir ->
      val target = tempDir.resolve("target")
      target.resolve("inner").createDirectories()
      target.resolve("inner/x.txt").writeText("x")
      val dir = tempDir.resolve("dir").createDirectories()
      dir.resolve("a.txt").writeText("a")
      dir.resolve("file-link").createSymbolicLinkPointingTo(target.resolve("inner/x.txt"))
      dir.resolve("dir-link").createSymbolicLinkPointingTo(target.resolve("inner"))
      val withoutLinks = tempDir.resolve("withoutLinks").createDirectories()
      withoutLinks.resolve("a.txt").writeText("a")

      val actual = Xxh3.buildChecksum { checksumDirectoryContents(dir) }
      val expected = Xxh3.buildChecksum { checksumDirectoryContents(withoutLinks) }
      actual shouldBe expected
    }

    // A symbolic link passed as `dir` would otherwise silently hash no files.
    test("symlinked directory throws", testConfig = symbolicLinkTestConfig) { tempDir ->
      val target = tempDir.resolve("target").createDirectories()
      target.resolve("a.txt").writeText("a")
      val link = tempDir.resolve("link")
      link.createSymbolicLinkPointingTo(target)

      val e = shouldThrow<IllegalArgumentException> {
        val _ = Xxh3.buildChecksum {
          checksumDirectoryContents(link)
        }
      }
      e.message shouldBe "$link must not be a symbolic link"
    }

    test("missing directory throws") { tempDir ->
      val missing = tempDir.resolve("missing")
      val e = shouldThrow<IllegalArgumentException> {
        val _ = Xxh3.buildChecksum {
          checksumDirectoryContents(missing)
        }
      }
      e.message shouldBe "$missing must be an existing directory"
    }

    test("file instead of directory throws") { tempDir ->
      val file = tempDir.resolve("file.txt")
      file.writeText("x")
      val _ = shouldThrow<IllegalArgumentException> {
        val _ = Xxh3.buildChecksum {
          checksumDirectoryContents(file)
        }
      }
    }

    test("files match directory") { tempDir ->
      val dir = tempDir.resolve("dir")
      dir.resolve("sub").createDirectories()
      val a = dir.resolve("a.txt")
      val b = dir.resolve("sub/b.txt")
      a.writeText("a")
      b.writeText("b")

      val actual = Xxh3.buildChecksum { checksumFiles(dir, listOf(a, b)) }
      val expected = Xxh3.buildChecksum { checksumDirectoryContents(dir) }
      actual shouldBe expected
    }

    test("order of files does not matter") { tempDir ->
      val a = tempDir.resolve("a.txt")
      val b = tempDir.resolve("b.txt")
      a.writeText("a")
      b.writeText("b")

      val actual = Xxh3.buildChecksum { checksumFiles(tempDir, listOf(b, a)) }
      val expected = Xxh3.buildChecksum { checksumFiles(tempDir, listOf(a, b)) }
      actual shouldBe expected
    }

    test("file outside base dir throws") { tempDir ->
      val baseDir = tempDir.resolve("base").createDirectories()
      val outside = tempDir.resolve("outside.txt")
      outside.writeText("x")
      val e = shouldThrow<IllegalArgumentException> {
        val _ = Xxh3.buildChecksum {
          checksumFiles(baseDir, listOf(outside))
        }
      }
      e.message shouldBe "$outside is not under $baseDir"
    }
  }
}

/** Whether this OS and user can create symbolic links, checked by creating one. */
private fun symbolicLinksSupported(): Boolean {
  val dir = createTempDirectory("xxh3kt-symlink-check")
  try {
    return runCatching {
      dir.resolve("link").createSymbolicLinkPointingTo(dir.resolve("target"))
    }.isSuccess
  } finally {
    dir.deleteRecursively()
  }
}
