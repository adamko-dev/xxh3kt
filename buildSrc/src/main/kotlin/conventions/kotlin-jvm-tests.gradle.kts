package conventions

plugins {
  kotlin("jvm")
  id("de.infix.testBalloon")
}

kotlin {
  jvmToolchain(17)

  compilerOptions {
    freeCompilerArgs.addAll(
      "-Xreturn-value-checker=full",
      "-Xstrict-equality-for-structural-classes",
    )
    optIn.add("kotlin.io.path.ExperimentalPathApi")
  }
}

tasks.test {
  useJUnitPlatform()
}
