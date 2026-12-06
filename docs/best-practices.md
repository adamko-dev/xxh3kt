# Best practices

Each example is a complete program. The comment after each `println` is what it prints. The first program has the mistake, the second fixes it.

## Name each kind of checksum

A program often computes more than one kind of checksum, like a cache key for each build task. Two kinds that hash the same values get the same checksum, so if they're stored in the same place, like a shared build cache, one task gets the other's output. Start each kind with a constant string that names it and its version.

Mistake:

```kotlin
import dev.adamko.xxh3kt.*

// A build cache shared by every task: checksum -> output
val cache = mutableMapOf<String, String>()

// The jar and docs keys both hash only the project name
fun jarKey(project: String): String =
  Xxh3.buildChecksum {
    checksum(project)
  }

fun docsKey(project: String): String =
  Xxh3.buildChecksum {
    checksum(project)
  }

fun main() {
  val jar = cache.getOrPut(jarKey("app")) {
    "app.jar"
  }
  val docs = cache.getOrPut(docsKey("app")) {
    "app-docs.zip"
  }

  println(jar) // app.jar
  // Wrong: the docs task gets the jar from the cache
  println(docs) // app.jar
}
```

Fixed:

```kotlin
import dev.adamko.xxh3kt.*

// A build cache shared by every task: checksum -> output
val cache = mutableMapOf<String, String>()

// Each key starts with its own name and version
fun jarKey(project: String): String =
  Xxh3.buildChecksum {
    checksum("operation: jar v1")
    checksum(project)
  }

fun docsKey(project: String): String =
  Xxh3.buildChecksum {
    checksum("operation: docs v1")
    checksum(project)
  }

fun main() {
  val jar = cache.getOrPut(jarKey("app")) {
    "app.jar"
  }
  val docs = cache.getOrPut(docsKey("app")) {
    "app-docs.zip"
  }

  println(jar) // app.jar
  println(docs) // app-docs.zip
}
```

## Hash every field every time

When some of the fields being hashed can be null, it's tempting to skip the null ones. Then different inputs can hash the same values: below, Java 17 without Kotlin and Kotlin 17 without Java both hash only `"17"`. Hash every field, and for a nullable field, hash something in both cases.

Mistake:

```kotlin
import dev.adamko.xxh3kt.*

// A null version is skipped
fun versionsKey(javaVersion: String?, kotlinVersion: String?): String =
  Xxh3.buildChecksum {
    javaVersion?.let { version ->
      checksum(version)
    }
    kotlinVersion?.let { version ->
      checksum(version)
    }
  }

fun main() {
  // Java 17 without Kotlin, and Kotlin 17 without Java
  println(versionsKey(javaVersion = "17", kotlinVersion = null)) // fb08f6b8d34acbbd890a459fae828017
  // Wrong: the same checksum
  println(versionsKey(javaVersion = null, kotlinVersion = "17")) // fb08f6b8d34acbbd890a459fae828017
}
```

Fixed:

```kotlin
import dev.adamko.xxh3kt.*

// Both versions are always hashed, null included
fun versionsKey(javaVersion: String?, kotlinVersion: String?): String =
  Xxh3.buildChecksum {
    checksum("javaVersion=$javaVersion")
    checksum("kotlinVersion=$kotlinVersion")
  }

fun main() {
  // Java 17 without Kotlin, and Kotlin 17 without Java
  println(versionsKey(javaVersion = "17", kotlinVersion = null)) // 0c0240c05ec14f1e36c69d28c2b094e8
  println(versionsKey(javaVersion = null, kotlinVersion = "17")) // 034a3c7923b618b31dd6c3f841c301ce
}
```

## Tell `null` apart from the string "null"

The fix above hashes each nullable field as `"javaVersion=$javaVersion"`. That string is the same when the version is `null` and when it's the string `"null"`. Where the two must differ, hash whether the value is present, then the value.

Mistake:

```kotlin
import dev.adamko.xxh3kt.*

// A null version is hashed as the text "null"
fun javaKey(javaVersion: String?): String =
  Xxh3.buildChecksum {
    checksum("javaVersion=$javaVersion")
  }

fun main() {
  // No version, and the version "null"
  println(javaKey(null)) // 5a54fdf5f183566d092f4a4d379b06e7
  // Wrong: the same checksum
  println(javaKey("null")) // 5a54fdf5f183566d092f4a4d379b06e7
}
```

Fixed:

```kotlin
import dev.adamko.xxh3kt.*

// Whether the version is present, then the version
fun javaKey(javaVersion: String?): String =
  Xxh3.buildChecksum {
    checksum(javaVersion != null)
    if (javaVersion != null) {
      checksum(javaVersion)
    }
  }

fun main() {
  // No version, and the version "null"
  println(javaKey(null)) // d868af4a3c86b564c230ea6fcfd8f8a0
  println(javaKey("null")) // 9cae15c650a1ac7a63785c65d5ec50b0
}
```

## Hash a list's size before the list

When a checksum hashes the elements of several lists one after another, it can't tell where one list ends and the next starts. An element can move from the end of one list to the start of the next without changing the checksum. Hash each list's size before its elements.

Mistake:

```kotlin
import dev.adamko.xxh3kt.*

// No list sizes
fun inputsKey(sources: List<String>, resources: List<String>): String =
  Xxh3.buildChecksum {
    sources.forEach { source ->
      checksum(source)
    }
    resources.forEach { resource ->
      checksum(resource)
    }
  }

fun main() {
  // b is a source in the first, and a resource in the second
  println(inputsKey(sources = listOf("a", "b"), resources = listOf("c"))) // 65351d6b7c98313e76f65228e2cbe0ed
  // Wrong: the same checksum
  println(inputsKey(sources = listOf("a"), resources = listOf("b", "c"))) // 65351d6b7c98313e76f65228e2cbe0ed
}
```

Fixed:

```kotlin
import dev.adamko.xxh3kt.*

// Each list's size goes first
fun inputsKey(sources: List<String>, resources: List<String>): String =
  Xxh3.buildChecksum {
    checksum(sources.size)
    sources.forEach { source ->
      checksum(source)
    }
    checksum(resources.size)
    resources.forEach { resource ->
      checksum(resource)
    }
  }

fun main() {
  // b is a source in the first, and a resource in the second
  println(inputsKey(sources = listOf("a", "b"), resources = listOf("c"))) // 7c882a917c9962ca3e1f2ff0f0f1feec
  println(inputsKey(sources = listOf("a"), resources = listOf("b", "c"))) // 5cf6a318e99cea9e530923f485602118
}
```

## Hash the size of lists inside list elements

When each element of a list has a list of its own, like a module with its dependencies, the inner lists need their sizes too. Otherwise a dependency can move from one module to the next without changing the checksum.

Mistake:

```kotlin
import dev.adamko.xxh3kt.*

data class Module(
  val name: String,
  val dependencies: List<String>,
)

// The number of modules is hashed, but not each module's number of dependencies
fun modulesKey(modules: List<Module>): String =
  Xxh3.buildChecksum {
    checksum(modules.size)
    modules.forEach { module ->
      checksum(module.name)
      module.dependencies.forEach { dependency ->
        checksum(dependency)
      }
    }
  }

fun main() {
  // a depends on b, and c has no dependencies
  println(modulesKey(listOf(Module("a", listOf("b")), Module("c", emptyList())))) // 398be9fbfb2f4fd9a2d2a54fc42cc7a6
  // a has no dependencies, and b depends on c. Wrong: the same checksum
  println(modulesKey(listOf(Module("a", emptyList()), Module("b", listOf("c"))))) // 398be9fbfb2f4fd9a2d2a54fc42cc7a6
}
```

Fixed:

```kotlin
import dev.adamko.xxh3kt.*

data class Module(
  val name: String,
  val dependencies: List<String>,
)

// Each module's dependencies are a list too, so their size goes first
fun modulesKey(modules: List<Module>): String =
  Xxh3.buildChecksum {
    checksum(modules.size)
    modules.forEach { module ->
      checksum(module.name)
      checksum(module.dependencies.size)
      module.dependencies.forEach { dependency ->
        checksum(dependency)
      }
    }
  }

fun main() {
  // a depends on b, and c has no dependencies
  println(modulesKey(listOf(Module("a", listOf("b")), Module("c", emptyList())))) // d6e8bdeac2de92307866ed2e574ee74c
  // a has no dependencies, and b depends on c
  println(modulesKey(listOf(Module("a", emptyList()), Module("b", listOf("c"))))) // e4a417a30c99481158aca02ddc249d30
}
```

## Hash files with their relative paths, sorted (JVM only)

When a checksum covers several files, hashing only their content, in the order given, causes two problems. A file collection's order isn't guaranteed, so the same files can give different checksums. And a file's path isn't hashed, so renaming it doesn't change the checksum. `checksumFiles` and `checksumDirectoryContents` hash each file's path relative to a base directory along with its content, sorted by path, so they also give the same checksum on every machine and in every checkout location.

Mistake:

```kotlin
import dev.adamko.xxh3kt.*
import java.nio.file.Path
import kotlin.io.path.createTempDirectory
import kotlin.io.path.writeText

// Only the content is hashed, in the order given
fun filesKey(files: List<Path>): String =
  Xxh3.buildChecksum {
    files.forEach { file ->
      checksumContent(file)
    }
  }

fun main() {
  val dir = createTempDirectory()

  val fileA = dir.resolve("a.txt")
  val fileB = dir.resolve("b.txt")
  val fileA2 = dir.resolve("a2.txt")

  fileA.writeText("a")
  fileB.writeText("b")
  fileA2.writeText("a")

  // The same files in a different order
  println(filesKey(listOf(fileA, fileB))) // 7ab3eb2413c92d0c44046c2bd305bc02
  // Wrong: a different checksum
  println(filesKey(listOf(fileB, fileA))) // 4a13ba5f844d105999f884b639a05ec9

  // a.txt renamed to a2.txt
  println(filesKey(listOf(fileA))) // 2bbdc40f218425dc0ec6170441f3a845
  // Wrong: the same checksum
  println(filesKey(listOf(fileA2))) // 2bbdc40f218425dc0ec6170441f3a845
}
```

Fixed:

```kotlin
import dev.adamko.xxh3kt.*
import java.nio.file.Path
import kotlin.io.path.createTempDirectory
import kotlin.io.path.writeText

// Each file's path relative to baseDir, and its content, sorted by path
fun filesKey(baseDir: Path, files: List<Path>): String =
  Xxh3.buildChecksum {
    checksumFiles(baseDir, files)
  }

fun main() {
  val dir = createTempDirectory()

  val fileA = dir.resolve("a.txt")
  val fileB = dir.resolve("b.txt")
  val fileA2 = dir.resolve("a2.txt")

  fileA.writeText("a")
  fileB.writeText("b")
  fileA2.writeText("a")

  // The same files in a different order
  println(filesKey(dir, listOf(fileA, fileB))) // 0f4c2667d017e0d3a1c99fdce0a7dda2
  println(filesKey(dir, listOf(fileB, fileA))) // 0f4c2667d017e0d3a1c99fdce0a7dda2

  // a.txt renamed to a2.txt
  println(filesKey(dir, listOf(fileA)))  // 8c8479d2444190783d1a3ebb25b95382
  println(filesKey(dir, listOf(fileA2))) // 523680a69ea4c729244c07f5f8c083b9
}
```

## Close writers that wrap the sink (JVM only)

To hash data as it's written, without first building a `String` or `ByteArray`, use `checksum { sink: OutputStream -> }`. Everything written to the `sink: OutputStream` is hashed as one value.

Text is usually written through a writer around `sink`, like `sink.bufferedWriter()`. A buffered writer holds text until it's flushed, so anything still in its buffer when the lambda returns isn't hashed. Close the writer with `use { }` to flush it. That also closes `sink`, which is harmless.

Mistake:

```kotlin
import dev.adamko.xxh3kt.*

// The writer is never flushed, so its buffer never reaches the sink
fun settingsKey(settings: Map<String, String>): String =
  Xxh3.buildChecksum {
    checksum("operation: settings v1")
    checksum { sink ->
      val writer = sink.bufferedWriter()
      settings.forEach { (key, value) ->
        writer.write("$key=$value\n")
      }
    }
  }

fun main() {
  // Different settings
  println(settingsKey(mapOf("mode" to "fast"))) // 3481691654492defe1e1b27ae0f3d428
  // Wrong: the same checksum
  println(settingsKey(mapOf("mode" to "safe"))) // 3481691654492defe1e1b27ae0f3d428
}
```

Fixed:

```kotlin
import dev.adamko.xxh3kt.*

// use { } closes the writer, which flushes it into the sink
fun settingsKey(settings: Map<String, String>): String =
  Xxh3.buildChecksum {
    checksum("operation: settings v1")
    checksum { sink ->
      sink.bufferedWriter().use { writer ->
        settings.forEach { (key, value) ->
          writer.write("$key=$value\n")
        }
      }
    }
  }

fun main() {
  // Different settings
  println(settingsKey(mapOf("mode" to "fast"))) // e611d3b1e5a13ab05bc30f8f4b9867f2
  println(settingsKey(mapOf("mode" to "safe"))) // 62912c5d30f19af78e2c8da3a62ac06a
}
```

## Hash enums by name

An enum value can be hashed by its `ordinal` or by its `name`. The `ordinal` is its position, which changes when constants are added or reordered, so the checksum changes even though the value didn't. Hash the `name` instead.

Mistake:

```kotlin
import dev.adamko.xxh3kt.*

// Version 1 of a plugin
enum class ModeV1 { Fast, Safe }

// Version 2 adds a constant at the start, which moves the others
enum class ModeV2 { Debug, Fast, Safe }

// Hashes the position of the constant
fun modeKey(ordinal: Int): String =
  Xxh3.buildChecksum {
    checksum(ordinal)
  }

fun main() {
  // Fast in version 1 and version 2
  println(modeKey(ModeV1.Fast.ordinal)) // 33d057c7d06f6de0778ed851c4630be0
  // Wrong: a different checksum
  println(modeKey(ModeV2.Fast.ordinal)) // 227d84c00507a9e697883af650c11277
}
```

Fixed:

```kotlin
import dev.adamko.xxh3kt.*

// Version 1 of a plugin
enum class ModeV1 { Fast, Safe }

// Version 2 adds a constant at the start, which moves the others
enum class ModeV2 { Debug, Fast, Safe }

// Hashes the name of the constant
fun modeKey(name: String): String =
  Xxh3.buildChecksum {
    checksum(name)
  }

fun main() {
  // Fast in version 1 and version 2
  println(modeKey(ModeV1.Fast.name)) // bbaf5e0d9269ce9aa7265e33be59dff9
  println(modeKey(ModeV2.Fast.name)) // bbaf5e0d9269ce9aa7265e33be59dff9
}
```

## Invalidate one kind of checksum with its version

When the way one kind of checksum is computed changes, its old checksums must stop matching, or stale cache entries are reused. Changing the seed does that, but it changes every checksum, so every other kind is invalidated too. To invalidate only one kind, bump the version in its name.

Mistake:

```kotlin
import dev.adamko.xxh3kt.*

fun jarKey(xxh3: Xxh3, project: String): String =
  xxh3.buildChecksum {
    checksum("operation: jar")
    checksum(project)
  }

fun docsKey(xxh3: Xxh3, project: String): String =
  xxh3.buildChecksum {
    checksum("operation: docs")
    checksum(project)
  }

fun main() {
  val before = Xxh3 { seed = 1 }
  // Bump the seed to invalidate the jar key
  val after = Xxh3 { seed = 2 }

  println(jarKey(before, "app")) // 7bed4d926145d5705d83a162a58de092
  println(jarKey(after, "app")) // c4c912cdc1354fd4357b5a1470d05c2d

  println(docsKey(before, "app")) // 1639bb1aa11ec6255778c5dc1ec32106
  // Wrong: the docs key changes too
  println(docsKey(after, "app")) // 1185a5fe0d83080b2702f6f4395ca009
}
```

Fixed:

```kotlin
import dev.adamko.xxh3kt.*

fun jarKey(version: Int, project: String): String =
  Xxh3.buildChecksum {
    checksum("operation: jar v$version")
    checksum(project)
  }

fun docsKey(project: String): String =
  Xxh3.buildChecksum {
    checksum("operation: docs v1")
    checksum(project)
  }

fun main() {
  // Bump the jar key's version to invalidate it
  println(jarKey(version = 1, "app")) // 4ec9eb3d783eca6bfcc1b97531bf60a3
  println(jarKey(version = 2, "app")) // 7bf51422621263183c822bebb203571d

  // The docs key doesn't use the jar key's version, so it doesn't change
  println(docsKey("app")) // 4861624c0061e4d7261c6b23ecff9853
}
```
