plugins {
  conventions.`kotlin-lib`
  conventions.`maven-publishing`
}

kotlin {
  sourceSets {
    webMain {
      dependencies {
        // JS and Wasm require stdlib to be the same version as the compiler, regardless of coreLibrariesVersion.
        implementation(libs.kotlin.stdlib)
      }
    }
    wasmWasiMain {
      dependencies {
        implementation(libs.kotlin.stdlib)
      }
    }
    commonTest {
      dependencies {
        implementation(libs.testBalloon.framework.core)
        implementation(libs.testBalloon.kotestAssertions)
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
