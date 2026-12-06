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
  compilerOptions {
    optIn.add("kotlin.io.path.ExperimentalPathApi")
  }
}
