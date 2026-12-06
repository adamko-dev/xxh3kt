package conventions

import settings.MavenPublishingSettings

plugins {
  `maven-publish`
  signing
  id("com.gradleup.nmcp")
}

val mavenPublishing =
  extensions.create<MavenPublishingSettings>(MavenPublishingSettings.EXTENSION_NAME, project)


//region POM convention
publishing {
  publications.withType<MavenPublication>().configureEach {
    pom {
      name.convention("xxh3kt")
      description.convention("XXH3-128 checksums for Kotlin.")
      url.convention("https://github.com/adamko-dev/xxh3-kt")

      scm {
        connection.convention("scm:git:https://github.com/adamko-dev/xxh3-kt")
        developerConnection.convention("scm:git:https://github.com/adamko-dev/xxh3-kt")
        url.convention("https://github.com/adamko-dev/xxh3-kt")
      }

      licenses {
        license {
          name.convention("Apache-2.0")
          url.convention("https://www.apache.org/licenses/LICENSE-2.0.txt")
        }
      }

      developers {
        developer {
          email.set("adam@adamko.dev")
        }
      }
    }
  }
}
//endregion


//region Javadoc jars
// Maven Central requires a Javadoc jar in every publication. There's no Javadoc for Kotlin, so each one is empty.
// Each publication gets its own jar, so the signing tasks don't write the same .asc file.
publishing {
  publications.withType<MavenPublication>().configureEach {
    val publicationName = name
    val javadocJar = tasks.register<Jar>("${publicationName}JavadocJar") {
      description = "Creates an empty Javadoc jar for the $publicationName publication."
      archiveClassifier = "javadoc"
      archiveAppendix = publicationName
    }
    artifact(javadocJar)
  }
}
//endregion


publishing {
  repositories {
    maven(isolated.rootProject.projectDirectory.dir("build/project-repo")) {
      name = "ProjectRootBuild"
    }
  }
}


//region Maven Central signing
// useInMemoryPgpKeys only accepts Strings, so the keys are read at configuration time.
val signingKeyId: String? = mavenPublishing.signingKeyId.orNull
val signingKey: String? = mavenPublishing.signingKey.orNull
val signingPassword: String? = mavenPublishing.signingPassword.orNull

val signingCredentialsPresent: Boolean =
  !signingKeyId.isNullOrBlank() && !signingKey.isNullOrBlank() && !signingPassword.isNullOrBlank()

signing {
  if (signingCredentialsPresent) {
    logger.info("maven-publishing.gradle.kts enabled signing for ${project.displayName}")
    useInMemoryPgpKeys(signingKeyId, signingKey, signingPassword)
  }

  // Without credentials the signing tasks are skipped, so local publications are unsigned. The root project checks
  // that the Maven Central bundle is signed before uploading it.
  isRequired = signingCredentialsPresent

  sign(publishing.publications)
}
//endregion
