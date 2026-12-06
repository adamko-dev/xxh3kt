plugins {
  kotlin("jvm")
  alias(libs.plugins.jmh)
}

kotlin {
  // Run on the minimum supported Java version.
  jvmToolchain(17)
}

dependencies {
  jmh(project(":modules:xxh3kt"))
}

val generateNodeModules by tasks.registering(GenerateNodeModulesTask::class) {
  outputDir = layout.buildDirectory.dir("node_modules")
}

tasks.named("jmh") {
  dependsOn(generateNodeModules)
}

jmh {
  jmhVersion = libs.versions.jmh
  jvmArgsAppend.add(generateNodeModules.flatMap { it.outputDir }.map { "-Dbenchmark.nodeModules=${it.asFile}" })
  includes = providers.gradleProperty("jmh.includes").map { listOf(it) }.orElse(emptyList())
  fork = 1
  warmupIterations = 3
  warmup = "1s"
  iterations = 5
  timeOnIteration = "1s"
  resultFormat = "JSON"
}

tasks.check {
  // Compile (but don't run) benchmarks in `build`, so API changes that break them are caught sooner.
  dependsOn("jmhClasses")
}
