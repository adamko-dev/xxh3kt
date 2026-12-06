package dev.adamko.xxh3kt

import dev.adamko.xxh3kt.internal.newReadBuffer
import dev.adamko.xxh3kt.internal.update
import java.nio.file.FileVisitResult
import java.nio.file.Path
import kotlin.io.path.*

/**
 * Hashes the content of the file at [path], not the path itself.
 *
 * [path] must be an existing regular file.
 */
fun Xxh3ChecksumBuilder.checksumContent(path: Path) {
  require(path.isRegularFile()) { "$path must be an existing regular file" }
  when (this) {
    is Xxh3ChecksumBuilderImpl -> checksumValue { hasher ->
      hasher.update(path)
    }
  }
}

/**
 * Hashes the regular files under [dir]: the number of files, then each file's path relative to [dir] and its
 * content. Files are sorted by that relative path with `/` separators, so the order and case handling don't
 * depend on the OS.
 *
 * Directories aren't hashed, only the files in them, so adding or removing an empty directory doesn't change the
 * checksum.
 *
 * [filter] receives each file's and directory's path relative to [dir]. Returning false for a directory skips
 * everything under it. Symbolic links are never followed or hashed, so [dir] itself mustn't be one: resolve it first,
 * e.g. with [Path.toRealPath].
 *
 * @throws IllegalArgumentException if [dir] isn't an existing directory, or is a symbolic link.
 */
fun Xxh3ChecksumBuilder.checksumDirectoryContents(
  dir: Path,
  filter: (relativePath: Path) -> Boolean = { true },
) {
  checksumDirectoryContentsImpl(this, dir, filter)
}

private fun checksumDirectoryContentsImpl(
  builder: Xxh3ChecksumBuilder,
  dir: Path,
  filter: (relativePath: Path) -> Boolean = { true },
) {
  require(dir.isDirectory()) { "$dir must be an existing directory" }
  // The walk would visit the link itself, not its target, and hash no files.
  require(!dir.isSymbolicLink()) { "$dir must not be a symbolic link" }

  // Links aren't followed: a link is visited with its own attributes, so it's never a regular file.
  val files = buildList {
    dir.visitFileTree {
      onPreVisitDirectory { directory, _ ->
        if (directory == dir || filter(dir.relativize(directory))) {
          FileVisitResult.CONTINUE
        } else {
          FileVisitResult.SKIP_SUBTREE
        }
      }
      onVisitFile { file, attrs ->
        if (attrs.isRegularFile && filter(dir.relativize(file))) {
          add(file)
        }
        FileVisitResult.CONTINUE
      }
    }
  }

  // The walk only collects regular files, so skip checksumFiles' check, which would stat each file again.
  checksumRegularFiles(builder, dir, files)
}

/**
 * Hashes [files] the same way as [checksumDirectoryContents]: the number of files, then each file's path relative to
 * [baseDir] and its content, sorted by that relative path with `/` separators. For files that are already
 * selected, e.g. a Gradle `FileCollection`. The order of [files] doesn't matter.
 *
 * Each file is hashed with [checksumContent], so it must be an existing regular file. A symbolic
 * link passed here is followed, because the caller chose it.
 *
 * @throws IllegalArgumentException if a file isn't under [baseDir], or isn't an existing regular file.
 */
fun Xxh3ChecksumBuilder.checksumFiles(baseDir: Path, files: Iterable<Path>) {
  val regularFiles = files.map { file ->
    require(file.isRegularFile()) { "$file must be an existing regular file" }
    file
  }
  checksumRegularFiles(this, baseDir, regularFiles)
}

/** [checksumFiles], for [files] already known to be regular files. */
private fun checksumRegularFiles(builder: Xxh3ChecksumBuilder, baseDir: Path, files: List<Path>) {
  val base = baseDir.toAbsolutePath().normalize()
  val sortedFiles = files
    .map { file ->
      val relativePath = base.relativize(file.toAbsolutePath().normalize())
      require(!relativePath.startsWith("..")) { "$file is not under $baseDir" }
      relativePath.invariantSeparatorsPathString to file
    }
    .sortedBy { (relativePath, _) -> relativePath }

  // One read buffer for all the files, rather than one per file.
  when (builder) {
    is Xxh3ChecksumBuilderImpl -> {
      val chunk = newReadBuffer()
      builder.checksum(sortedFiles.size)
      sortedFiles.forEach { (relativePath, file) ->
        builder.checksum(relativePath)
        builder.checksumValue { hasher -> hasher.update(file, chunk) }
      }
    }
  }
}
