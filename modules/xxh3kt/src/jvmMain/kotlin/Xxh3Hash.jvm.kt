package dev.adamko.xxh3kt

import dev.adamko.xxh3kt.internal.HasherOutputStream
import dev.adamko.xxh3kt.internal.Xxh3Hasher
import dev.adamko.xxh3kt.internal.update
import java.io.InputStream
import java.io.OutputStream
import java.nio.file.Path
import kotlin.io.path.isRegularFile

/**
 * XXH3-128 hash of the remaining content of [input]. Equal to `xxhsum -H2` of the same bytes when the seed is 0.
 *
 * Does not close [input]: wrap it in `use { }`, or use `hash(path)` for files.
 */
fun Xxh3.hash(input: InputStream): String {
  val hasher = Xxh3Hasher(seed, secret)
  val _ = hasher.update(input)
  return hasher.digest()
}

/**
 * XXH3-128 hash of the content of the file at [path]. Equal to `xxhsum -H2 path` when the seed is 0.
 *
 * [path] must be an existing regular file.
 */
fun Xxh3.hash(path: Path): String {
  require(path.isRegularFile()) { "$path must be an existing regular file" }
  val hasher = Xxh3Hasher(seed, secret)
  val _ = hasher.update(path)
  return hasher.digest()
}

/**
 * XXH3-128 hash of everything [writer] writes to `sink`, for hashing several sources as one input. Equal to
 * `xxhsum -H2` of the same bytes when the seed is 0.
 *
 * ```
 * val hash = xxh3.hash { os ->
 *   os.write(header)
 *   Files.copy(file, os)
 * }
 * ```
 *
 * `sink` is only valid inside [writer], and closing it has no effect. Flush any wrapping streams or writers before
 * returning.
 */
fun Xxh3.hash(writer: Xxh3DslScope.(sink: OutputStream) -> Unit): String {
  val hasher = Xxh3Hasher(seed, secret)
  val stream = HasherOutputStream(hasher)
  try {
    HashScope.writer(stream)
  } finally {
    stream.detach()
  }
  return hasher.digest()
}
