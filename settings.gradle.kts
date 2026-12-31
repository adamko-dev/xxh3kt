rootProject.name = "xxh3kt"

pluginManagement {
  repositories {
    mavenCentral()
    gradlePluginPortal()
  }
}

dependencyResolutionManagement {
    @Suppress("UnstableApiUsage")
    repositories {
      mavenCentral()
    }
}

plugins {
  id("org.jetbrains.kotlin.ecosystem") version "2.5.20-Beta1"
  id("dev.adamko.gradle-kotlin-accessors") version "0.0.1"
}

include(
  ":modules:xxh3kt",
  ":modules:xxh3kt-benchmarks",
  ":modules:xxh3kt-test-conformance",
  ":modules:xxh3kt-test-examples",
)
