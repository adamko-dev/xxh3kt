plugins {
  conventions.`kotlin-jvm-tests`
}

dependencies {
  testImplementation(project(":modules:xxh3kt"))
  testImplementation(libs.testBalloon.framework.core)
  testImplementation(libs.testBalloon.kotestAssertions)
  testRuntimeOnly(platform(libs.junit.bom))
  testRuntimeOnly(libs.junit.platform.launcher)
}

val generateDocExamples by tasks.registering(GenerateDocExamples::class) {
  description = "Generate code examples from snippets in docs/best-practices.md."
  markdown = layout.settingsDirectory.file("docs/best-practices.md")
  packageName = "dev.adamko.xxh3kt.examples"
  examplesName = "bestPractices"
  outputDir = layout.buildDirectory.dir("generated/docExamples/kotlin")
}

val generateReadMeExamples by tasks.registering(GenerateDocExamples::class) {
  description = "Generate code examples from snippets in README.md."
  markdown = layout.settingsDirectory.file("README.md")
  packageName = "dev.adamko.xxh3kt.examples"
  examplesName = "readMe"
  outputDir = layout.buildDirectory.dir("generated/readMeExamples/kotlin")
}

kotlin.sourceSets.test {
  kotlin.srcDir(generateDocExamples)
  kotlin.srcDir(generateReadMeExamples)
}
