package dev.adamko.xxh3kt

import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.file.LinkOption
import java.nio.file.Path
import java.util.concurrent.TimeUnit
import kotlin.io.path.Path
import kotlin.io.path.fileSize
import kotlin.io.path.invariantSeparatorsPathString
import kotlin.io.path.isDirectory
import kotlin.io.path.isRegularFile
import kotlin.io.path.relativeTo
import kotlin.io.path.walk
import org.openjdk.jmh.annotations.*

/**
 * Checksum of a directory shaped like a real `node_modules`, about 27,500 files and 370 MiB of random data, generated
 * by the `generateNodeModules` task. The files are in the OS page cache after the first iteration, so this measures walking, reading and hashing,
 * not disk speed.
 *
 * The MessageDigest baselines hash the same paths and contents in the same order, without the length framing.
 */
@State(Scope.Benchmark)
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MILLISECONDS)
open class NodeModulesBenchmark {
  @Param(XXH3_ALGORITHM, "MD5", "SHA-256")
  @JvmField
  var algorithm: String = ""

  private lateinit var dir: Path

  @Setup
  fun setUp() {
    val nodeModules = checkNotNull(System.getProperty("benchmark.nodeModules")) {
      "benchmark.nodeModules not set: run with ./gradlew :modules:xxh3kt-benchmarks:jmh"
    }
    dir = Path(nodeModules)
    check(dir.isDirectory()) {
      "$dir doesn't exist: run ./gradlew :modules:xxh3kt-benchmarks:generateNodeModules"
    }
    val files = regularFiles(dir)
    println("node_modules: ${files.size} files, ${files.sumOf { it.fileSize() } / (1024 * 1024)} MiB")
  }

  @Benchmark
  fun checksum(): String =
    if (algorithm == XXH3_ALGORITHM) {
      Xxh3.buildChecksum {
        checksumDirectoryContents(dir)
      }
    } else {
      // Same reads as xxh3: one 64 KiB heap buffer, filled from a FileChannel.
      buildDigestChecksum(algorithm) {
        val buffer = ByteBuffer.allocate(64 * 1024)
        regularFiles(dir)
          .sortedBy { it.relativeTo(dir).invariantSeparatorsPathString }
          .forEach { file ->
            update(file.relativeTo(dir).invariantSeparatorsPathString.encodeToByteArray())
            FileChannel.open(file).use { channel ->
              while (channel.read(buffer.clear()) >= 0) {
                update(buffer.array(), 0, buffer.position())
              }
            }
          }
      }
    }

  /** Like [checksumDirectoryContents]: regular files only, without following links. */
  private fun regularFiles(dir: Path): List<Path> =
    dir.walk().filter { it.isRegularFile(LinkOption.NOFOLLOW_LINKS) }.toList()
}
