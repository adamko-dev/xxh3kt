import javax.inject.Inject
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.model.ObjectFactory
import org.gradle.api.provider.Property
import org.gradle.api.provider.Provider
import org.gradle.api.provider.ProviderFactory
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.LocalState
import org.gradle.api.tasks.Optional
import org.gradle.kotlin.dsl.newInstance
import org.gradle.process.CommandLineArgumentProvider

abstract class XxhsumArgProvider
@Inject
internal constructor(
  private val providers: ProviderFactory,
) : CommandLineArgumentProvider {

  @get:LocalState
  abstract val scratchDir: DirectoryProperty

  @get:Input
  abstract val regenerate: Property<Boolean>

  @get:Internal
  abstract val xxhsumPath: Property<String>

  /** Only affects results when regenerating. */
  @get:Input
  @get:Optional
  val xxhsumPathWhenRegenerating: Provider<String>
    get() = regenerate.zip(xxhsumPath) { regenerate, path ->
      if (regenerate) path else null
    }

  override fun asArguments(): Iterable<String> =
    mapOf(
      XXHSUM_REGENERATE_PROPERTY to regenerate.get(),
      XXHSUM_PATH_PROPERTY to xxhsumPath.get(),
      XXHSUM_SCRATCH_DIR_PROPERTY to scratchDir.get().asFile.absolutePath,
    ).entries.map { "-D${it.key}=${it.value}" }

  companion object {
    internal const val XXHSUM_REGENERATE_PROPERTY = "xxhsum.regenerate"
    internal const val XXHSUM_PATH_PROPERTY = "xxhsum.path"
    private const val XXHSUM_SCRATCH_DIR_PROPERTY = "xxhsum.scratchDir"

    fun ObjectFactory.XxhsumArgProvider(
      configure: XxhsumArgProvider.() -> Unit,
    ): XxhsumArgProvider {
      return newInstance<XxhsumArgProvider>().apply {
        regenerate.convention(
          providers.gradleProperty(XXHSUM_REGENERATE_PROPERTY)
            .map { it != "false" }
            .orElse(false)
        )
        xxhsumPath.convention(
          providers.gradleProperty(XXHSUM_PATH_PROPERTY)
            .orElse("xxhsum")
        )
        configure()
      }
    }
  }
}
