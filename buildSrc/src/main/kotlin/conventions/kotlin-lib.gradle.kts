package conventions

import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinVersion
import org.jetbrains.kotlin.gradle.dsl.abi.ExperimentalAbiValidation
import org.jetbrains.kotlin.gradle.targets.js.nodejs.NodeJsEnvSpec
import org.jetbrains.kotlin.gradle.targets.wasm.nodejs.WasmNodeJsEnvSpec

plugins {
  kotlin("multiplatform")
  id("de.infix.testBalloon")
}

val mainJvmTarget = 17

/**
 * Gradle 9 compiles Kotlin DSL build scripts and precompiled script plugins with Kotlin language version 2.2, so the
 * library targets 2.2 to be usable from them.
 *
 * See https://docs.gradle.org/current/userguide/compatibility.html#kotlin
 */
val mainKotlinTarget = KotlinVersion.KOTLIN_2_2

kotlin {
  jvmToolchain(mainJvmTarget)

  jvm {
    compilerOptions {
      jvmTarget = JvmTarget.fromTarget(mainJvmTarget.toString())
      freeCompilerArgs.add("-Xjdk-release=$mainJvmTarget")
      optIn.add("kotlin.io.path.ExperimentalPathApi")
    }
  }

  iosArm64()
  iosSimulatorArm64()
  iosX64()
  linuxArm64()
  linuxX64()
  macosArm64()
  mingwX64()

  js {
    nodejs()
  }
  wasmJs {
    nodejs()
  }
  @OptIn(ExperimentalWasmDsl::class)
  wasmWasi {
    // TODO https://github.com/infix-de/testBalloon/issues/118 Use wasmtime() once TestBalloon supports it.
    @Suppress("DEPRECATION")
    nodejs()
  }

  compilerOptions {
    freeCompilerArgs.addAll(
      "-Xreturn-value-checker=full",
      "-Xstrict-equality-for-structural-classes",
      "-Xconsistent-data-class-copy-visibility",
      // Kotlin 2.5 deprecates language version 2.2, but mainKotlinTarget must stay 2.2 for Gradle 9.
      "-Xwarning-level=DEPRECATED_LANGUAGE_VERSION:disabled",
    )
    apiVersion = mainKotlinTarget
    languageVersion = apiVersion
  }
  coreKotlinLibrariesVersion = mainKotlinTarget.version + ".0"
}

tasks.withType<Test>().configureEach {
  useJUnitPlatform()
}

// TODO Workaround KT-92513, remove when updated to 2.5.20-Beta2
extensions.configure<NodeJsEnvSpec> { download = true }
extensions.configure<WasmNodeJsEnvSpec> { download = true }

plugins.withType<MavenPublishPlugin>().configureEach {
  kotlin {
    @OptIn(ExperimentalAbiValidation::class)
    abiValidation()
  }
}
