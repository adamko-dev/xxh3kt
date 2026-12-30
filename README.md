<img src="docs/assets/xxh3kt-banner.svg" alt="xxh3kt" width="600">

[XXH3-128](https://github.com/cyan4973/xxhash) checksums for Kotlin, implemented from the
[xxHash specification](https://github.com/Cyan4973/xxHash/blob/dev/doc/xxhash_spec.md).

- Fast!
- Zero dependencies.
- Kotlin Multiplatform.

Requirements:

- JVM requires Java 17+.
- Kotlin 2.2+.

## Usage

```kotlin
import dev.adamko.xxh3kt.*
import kotlin.io.path.createTempFile
import kotlin.io.path.writeText

fun main() {
  val relativePath = "src/Main.kt"
  val file = createTempFile()
  file.writeText("fun main() {}")
  val version = "1.0.0"

  val checksum: String = Xxh3.buildChecksum {
    checksum("operation: compile v1")
    checksum(relativePath)
    checksumContent(file)
    checksum(version)
  }
  println(checksum) // 211eb26e341916b3e9e531e39c534c03
}
```

The result is 32 lowercase hex digits.

`buildChecksum` is a convenience wrapper that uses XXH3 internally. Each value is hashed with its length, so the
checksum of `"ab"` & `"c"` differs from the checksum of `"a"` & `"bc"`. Because of the lengths, the result is not the
XXH3 hash of the values' bytes. For that, see [Matching xxhsum](#matching-xxhsum).

```kotlin
import dev.adamko.xxh3kt.*

fun main() {
  val checksum1: String = Xxh3.buildChecksum {
    checksum("ab")
    checksum("c")
  }
  val checksum2: String = Xxh3.buildChecksum {
    checksum("a")
    checksum("bc")
  }
  println("$checksum1 != $checksum2") // e4aaacbaa92759328ae65e2a6d29a34f != 359c1100c4fa3cb961d79a91e961ab48
}
```

The hash can be seeded. Changing the seed changes every checksum.

```kotlin
import dev.adamko.xxh3kt.*

private const val CACHE_VERSION = 42L

private val xxh3: Xxh3 = Xxh3 { seed = CACHE_VERSION }

fun main() {
  val checksum: String = xxh3.buildChecksum {
    checksum(byteArrayOf(1, 2, 3))
  }
  println(checksum) // e9826b8f7a504eca82620f63599211bd
}
```

Types are not hashed, so values with the same bytes give the same checksum whatever their type. Every integer is hashed as a Long, so `checksum(1)` with an Int equals `checksum(1L)`. A Boolean is hashed as its string, so `checksum(true)` equals `checksum("true")`. The KDoc of each function states the equalities it causes.

## Files and directories (JVM only)

`checksumContent` hashes a file's content, not its path.

`checksumDirectoryContents` hashes the regular files under a directory, with each file's path relative to the directory. Files are sorted by that path with `/` separators, so the checksum is the same on every OS and in every checkout location. Symbolic links are not followed, and the directory itself must not be one: resolve it first with `toRealPath()`. Content is hashed byte for byte, so line endings count.

```kotlin
import dev.adamko.xxh3kt.*
import kotlin.io.path.createDirectories
import kotlin.io.path.createTempDirectory
import kotlin.io.path.writeText

fun main() {
  val srcDir = createTempDirectory()
  srcDir.resolve("Main.kt").writeText("fun main() {}")
  srcDir.resolve("build").createDirectories().resolve("Main.class").writeText("compiled")

  val checksum: String = Xxh3.buildChecksum {
    checksum("operation: sources v1")
    checksumDirectoryContents(srcDir) { relativePath ->
      !relativePath.startsWith("build")
    }
  }
  println(checksum) // 346a7765e48bc4bbb62f3c42066bcf2b
}
```

For directories with many small files, like `node_modules`, pass `parallelism` to walk the directory and read files on several threads, e.g. `checksumDirectoryContents(dir, parallelism = 8)`. Files are still hashed in order, so the checksum is the same. The filter is then called from several threads, so it must be thread-safe.

`checksumFiles(baseDir, files)` hashes files that are already selected, like a Gradle `FileCollection`, in the same way.

## Matching xxhsum

The `hash` functions return the raw XXH3-128 hash, with no lengths added. With the default seed it equals `xxhsum -H2` of the same bytes.

```kotlin
import dev.adamko.xxh3kt.*

fun main() {
  val hash: String = Xxh3.hash("data".encodeToByteArray())
  println(hash) // c044be4073bb71f1340036b3f23aa86d
}
```

```console
$ printf 'data' | xxhsum -H2
c044be4073bb71f1340036b3f23aa86d  stdin
```

## Best practices

See [docs/best-practices.md](docs/best-practices.md): how to avoid checksums that collide or change unexpectedly.
