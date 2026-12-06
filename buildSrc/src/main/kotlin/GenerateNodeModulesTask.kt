import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.deleteRecursively
import kotlin.io.path.notExists
import kotlin.io.path.writeBytes
import kotlin.math.*
import kotlin.random.Random
import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault

/**
 * Generates a directory shaped like a real `node_modules`, filled with random data from [seed].
 *
 * The defaults match a real `node_modules`: about 350 packages, 2,200 directories nested up to 9 levels, and 27,500
 * files, with a median size of 800 bytes and a long tail of large files, about 370 MiB in total. Each package has a
 * `package.json`, `README.md` and `LICENSE`, and some have `docs` and `test` directories.
 */
@DisableCachingByDefault(because = "Generating the files is faster than storing them in the build cache")
abstract class GenerateNodeModulesTask internal constructor() : DefaultTask() {
  @get:Input
  abstract val seed: Property<Int>

  @get:Input
  abstract val packageCount: Property<Int>

  @get:Input
  abstract val directoryCount: Property<Int>

  @get:Input
  abstract val fileCount: Property<Int>

  @get:OutputDirectory
  abstract val outputDir: DirectoryProperty

  init {
    seed.convention(0)
    packageCount.convention(350)
    directoryCount.convention(2_200)
    fileCount.convention(27_500)
  }

  @TaskAction
  protected fun generate() {
    val output = outputDir.get().asFile.toPath()
    output.deleteRecursively()
    output.createDirectories()

    val random = Random(seed.get())

    val packages = List(packageCount.get()) { index ->
      output.resolve("${random.nextName()}-$index").createDirectories()
    }
    packages.forEach { dir ->
      dir.resolve("package.json").writeRandomBytes(random)
      dir.resolve("README.md").writeRandomBytes(random)
      dir.resolve("LICENSE").writeRandomBytes(random)
    }

    // Each new directory goes in a random existing one, so the tree gets deeper the more directories it has.
    val directories = packages.toMutableList()
    val remainingDirectories = directoryCount.get() - packages.size
    repeat(remainingDirectories) { index ->
      val parent = directories[random.nextInt(directories.size)]
      val docsDir = parent.resolve(DOCS_DIR_NAMES.random(random))
      val dir =
        if (random.nextInt(20) == 0 && docsDir.notExists()) {
          docsDir
        } else {
          parent.resolve("${random.nextName()}-$index")
        }
      directories.add(dir.createDirectories())
    }

    val remainingFiles = fileCount.get() - packages.size * 3
    repeat(remainingFiles) { index ->
      val dir = directories[random.nextInt(directories.size)]
      val extension = FILE_EXTENSIONS.random(random)
      dir.resolve("${random.nextName()}-$index.$extension").writeRandomBytes(random)
    }
  }

  private fun Path.writeRandomBytes(random: Random) {
    writeBytes(random.nextBytes(random.nextFileSize()))
  }

  private fun Random.nextName(): String =
    CharArray(nextInt(3, 13)) { 'a' + nextInt(26) }.concatToString()

  /** Log-normal, like the file sizes in a real `node_modules`. */
  private fun Random.nextFileSize(): Int {
    val gaussian = sqrt(-2 * ln(1 - nextDouble())) * cos(2 * PI * nextDouble())
    val size = exp(ln(MEDIAN_FILE_SIZE) + FILE_SIZE_SIGMA * gaussian)
    return size.toInt().coerceIn(0, MAX_FILE_SIZE)
  }

  companion object {
    private const val MEDIAN_FILE_SIZE = 800.0
    private const val FILE_SIZE_SIGMA = 2.4
    private const val MAX_FILE_SIZE = 10 * 1024 * 1024

    private val DOCS_DIR_NAMES: List<String> = listOf("docs", "test", "tests", "examples")

    /** Weighted like a real `node_modules`, by repeating the most common extensions. */
    private val FILE_EXTENSIONS: List<String> = buildList {
      repeat(12) { add("js") }
      repeat(8) { add("svg") }
      repeat(2) { add("ts") }
      repeat(2) { add("map") }
      add("scss")
      add("json")
      add("md")
      add("css")
    }
  }
}
