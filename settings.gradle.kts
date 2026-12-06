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
  id("dev.adamko.gradle-kotlin-accessors") version "0.0.1"
}

include(
  ":modules:xxh3kt",
  ":modules:xxh3kt-benchmarks",
  ":modules:xxh3kt-test-conformance",
  ":modules:xxh3kt-test-examples",
)
