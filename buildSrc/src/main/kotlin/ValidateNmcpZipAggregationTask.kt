import javax.inject.Inject
import org.gradle.api.DefaultTask
import org.gradle.api.file.ArchiveOperations
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.language.base.plugins.LifecycleBasePlugin
import org.gradle.work.DisableCachingByDefault

/**
 * Checks that every file in a Maven Central [bundle] zip has a `.asc` signature next to it.
 *
 * Maven Central rejects a release with any unsigned file.
 */
@DisableCachingByDefault(because = "Has no outputs to cache")
abstract class ValidateNmcpZipAggregationTask internal constructor() : DefaultTask() {

  @get:InputFile
  @get:PathSensitive(PathSensitivity.NONE)
  abstract val bundle: RegularFileProperty

  @get:Inject
  protected abstract val archives: ArchiveOperations

  init {
    group = LifecycleBasePlugin.VERIFICATION_GROUP
  }

  @TaskAction
  protected fun check() {
    val archiveFiles = archives.zipTree(bundle).asFileTree
    val artifacts = archiveFiles.filter { it.extension !in unsignedExtensions }.toSet()
    val signatures = archiveFiles.filter { it.extension == "asc" }.toSet()

    val unsignedArtifacts = artifacts.filter { it.resolveSibling(it.name + ".asc") !in signatures }
    check(unsignedArtifacts.isEmpty()) {
      buildString {
        appendLine("Artifacts are missing signatures")
        unsignedArtifacts.forEach { appendLine("  $it") }
      }
    }
  }

  companion object {
    /** Files that don't need a signature: signatures themselves, and checksums. */
    private val unsignedExtensions: Set<String> = setOf("asc", "md5", "sha1", "sha256", "sha512")
  }
}
