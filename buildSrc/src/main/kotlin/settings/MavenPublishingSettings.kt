package settings

import javax.inject.Inject
import org.gradle.api.Project
import org.gradle.api.provider.Provider
import org.gradle.api.provider.ProviderFactory

/**
 * Settings for the [conventions.Maven_publishing_gradle] convention plugin, and the Central Portal aggregation in the
 * root project.
 *
 * Each value is read from a Gradle property prefixed with `dev.adamko.xxh3kt.`, or else from an environment variable.
 */
abstract class MavenPublishingSettings @Inject constructor(
  private val project: Project,
  private val providers: ProviderFactory,
) {

  val isReleaseVersion: Provider<Boolean> =
    providers.provider { !project.version.toString().endsWith("-SNAPSHOT") }

  val mavenCentralUsername: Provider<String> =
    xxh3Prop("mavenCentralUsername")
      .orElse(providers.environmentVariable("MAVEN_SONATYPE_USERNAME"))
  val mavenCentralPassword: Provider<String> =
    xxh3Prop("mavenCentralPassword")
      .orElse(providers.environmentVariable("MAVEN_SONATYPE_PASSWORD"))

  val signingKeyId: Provider<String> =
    xxh3Prop("signing.keyId")
      .orElse(providers.environmentVariable("MAVEN_SONATYPE_SIGNING_KEY_ID"))
  val signingKey: Provider<String> =
    xxh3Prop("signing.key")
      .orElse(providers.environmentVariable("MAVEN_SONATYPE_SIGNING_KEY"))
  val signingPassword: Provider<String> =
    xxh3Prop("signing.password")
      .orElse(providers.environmentVariable("MAVEN_SONATYPE_SIGNING_PASSWORD"))

  private fun xxh3Prop(name: String): Provider<String> =
    providers.gradleProperty("dev.adamko.xxh3kt.$name")

  companion object {
    const val EXTENSION_NAME = "mavenPublishing"
  }
}
