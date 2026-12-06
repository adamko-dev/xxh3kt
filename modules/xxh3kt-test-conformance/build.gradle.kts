import XxhsumArgProvider.Companion.XxhsumArgProvider

plugins {
  conventions.`kotlin-lib`
}

val generateXxhsumOutputs by tasks.registering(GenerateXxhsumOutputs::class) {
  description = "Generates the stored xxhsum outputs as Kotlin source."
  outputsFile = layout.projectDirectory.file("xxhsum-outputs.txt")
  packageName = "dev.adamko.xxh3kt"
  outputDir = layout.buildDirectory.dir("generated/xxhsumOutputs/kotlin")
}

kotlin {
  sourceSets {
    commonMain {
      kotlin.srcDir(generateXxhsumOutputs)
      dependencies {
        implementation(project(":modules:xxh3kt"))
        implementation(libs.testBalloon.framework.core)
        implementation(libs.testBalloon.kotestAssertions)
        implementation(libs.okio)
      }
    }
    // Kotlin/JS and Kotlin/Wasm require the standard library from the same Kotlin release as the compiler, not
    // coreLibrariesVersion.
    webMain {
      dependencies {
        implementation(libs.kotlin.stdlib)
      }
    }
    wasmWasiMain {
      dependencies {
        implementation(libs.kotlin.stdlib)
      }
    }
    jvmTest {
      dependencies {
        runtimeOnly(project.dependencies.platform(libs.junit.bom))
        runtimeOnly(libs.junit.platform.launcher)
      }
    }
  }
}

val xxhsumScratchDir = layout.buildDirectory.dir("tmp/xxhsum-scratch")

val mergeXxhsumOutputs by tasks.registering(MergeXxhsumOutputs::class) {
  scratchDir = xxhsumScratchDir
  storedFile = layout.projectDirectory.file("xxhsum-outputs.txt")
  regenerateTaskPath = tasks.jvmTest.map { it.path }
}

tasks.jvmTest {
  finalizedBy(mergeXxhsumOutputs)
  jvmArgumentProviders.add(
    objects.XxhsumArgProvider {
      scratchDir = xxhsumScratchDir
    }
  )
}
