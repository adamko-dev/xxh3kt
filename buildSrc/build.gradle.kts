@file:OptIn(ExperimentalBuildToolsApi::class, ExperimentalKotlinGradlePluginApi::class)

import org.jetbrains.kotlin.buildtools.api.ExperimentalBuildToolsApi
import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi

plugins {
  `kotlin-dsl`
  kotlin("plugin.serialization") version embeddedKotlinVersion
}

dependencies {
  implementation(libs.gradlePlugin.nmcp)
  implementation(libs.gradlePlugin.kotlin)
  implementation(libs.gradlePlugin.kotlinSerialization)
  implementation(libs.gradlePlugin.testBalloon)
  implementation(libs.kotlinx.serialization.json)
}

kotlin {
  // TODO Workaround KT-93845
  compilerVersion = embeddedKotlinVersion

  compilerOptions {
    optIn.add("kotlin.io.path.ExperimentalPathApi")
  }
}
