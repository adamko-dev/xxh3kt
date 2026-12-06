package dev.adamko.xxh3kt

import de.infix.testBalloon.framework.core.testSuite
import io.kotest.matchers.shouldBe
import java.io.ByteArrayInputStream
import java.nio.file.Path
import kotlin.io.path.writeBytes

/** The JVM-only `Xxh3.hash` functions, for streams, files and the sink, must equal `xxhsum -H2` of the raw bytes. */
val HashJvmTest by testSuite {
  withTempDir {
    listOf<Pair<String, Xxh3.(bytes: ByteArray, tempDir: Path) -> String>>(
      "input stream" to { bytes, _ ->
        hash(ByteArrayInputStream(bytes))
      },
      "path" to { bytes, tempDir ->
        val file = tempDir.resolve("input.bin")
        file.writeBytes(bytes)
        hash(file)
      },
      "sink, one write" to { bytes, _ ->
        hash { os ->
          os.write(bytes)
        }
      },
      "sink, two writes" to { bytes, _ ->
        hash { os ->
          os.write(bytes, 0, bytes.size / 2)
          os.write(bytes, bytes.size / 2, bytes.size - bytes.size / 2)
        }
      },
    ).forEach { (desc, hashFn) ->
      testSuite(desc) {
        CONFORMANCE_SEEDS.forEach { seed ->
          test("seed=${seed.toULong()}") { tempDir ->
            val xxh3 = Xxh3 { this.seed = seed }
            val actual = HASH_TEST_INPUTS.map { input -> xxh3.hashFn(input, tempDir) }
            val expected = expectedXxhsumOutputs(seed, HASH_TEST_INPUTS)
            actual shouldBe expected
          }
        }
      }
    }
  }
}
