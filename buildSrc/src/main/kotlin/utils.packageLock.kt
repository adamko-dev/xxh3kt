import PackageLock.PackageEntry
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import org.gradle.api.Project
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.targets.js.npm.LockStoreTask

/**
 * Removes what Kotlin JS/Wasm writes into `package-lock.json` about the build itself: the root project's name and
 * version, the root package's entry with the npm workspaces holding Kotlin's own packages, and the packages only Kotlin's
 * own npm tooling needs, e.g. mocha.
 *
 * Also removes `"requires": true`, which npm only reads in lock files older than version 2.
 *
 * `npm install` recreates them, and the remaining entries still pin the project's npm dependencies.
 */
fun Project.removeBuildDetailsFromPackageLock() {
  tasks.withType<LockStoreTask>().configureEach {
    // TODO Workaround: Kotlin JS/Wasm writes the project name, version and npm workspaces into package-lock.json, so
    //  the stored lock file would change on every version bump, when the root project is renamed, and whenever a
    //  JS/Wasm subproject is added, removed or renamed. https://youtrack.jetbrains.com/issue/KT-78722 https://youtrack.jetbrains.com/issue/KT-92402
    val lockFile = inputFile
    doFirst("remove build details from lock file") {
      val lockFile = lockFile.get().asFile.toPath()
      val lock = packageLockJson.decodeFromString(PackageLock.serializer(), lockFile.readText())
      val cleanedLock = lock.withoutBuildDetails()
      lockFile.writeText(packageLockJson.encodeToString(PackageLock.serializer(), cleanedLock) + "\n")
    }
  }
}

/** A `package-lock.json` file, version 3. */
@Serializable
private data class PackageLock(
  val lockfileVersion: Int,
  /**
   * Each package by its path, e.g. `node_modules/mocha`. The root package's path is `""`.
   *
   * Entries are kept as JSON, so they're written back exactly as npm wrote them: npm copies some fields in the order of
   * each package's own `package.json`, which a data class can't keep. [PackageEntry] reads the fields this file needs.
   */
  val packages: Map<String, JsonObject>,
) {

  /** The fields of a [PackageLock.packages] entry that decide which packages the project depends on. */
  @Serializable
  data class PackageEntry(
    val link: Boolean = false,
    val workspaces: List<String> = emptyList(),
    val dependencies: Map<String, String> = emptyMap(),
    val devDependencies: Map<String, String> = emptyMap(),
    val optionalDependencies: Map<String, String> = emptyMap(),
    val peerDependencies: Map<String, String> = emptyMap(),
  ) {
    /** Names of the packages this package depends on. Dev dependencies are only installed for workspaces and the root. */
    fun dependencyNames(includeDev: Boolean): Set<String> =
      buildSet {
        addAll(dependencies.keys)
        addAll(optionalDependencies.keys)
        addAll(peerDependencies.keys)
        if (includeDev) addAll(devDependencies.keys)
      }
  }
}

private fun JsonObject.toPackageEntry(): PackageEntry =
  packageLockJson.decodeFromJsonElement(PackageEntry.serializer(), this)

private fun PackageLock.withoutBuildDetails(): PackageLock {
  // Without a root package the build details are already removed. The upgrade and store tasks can clean the same file.
  val root = packages[""] ?: return this
  val projectPackages = projectPackages(packages, root.toPackageEntry().workspaces.toSet())
  val cleanedPackages = packages
    .filterKeys { path -> path in projectPackages }
  return copy(packages = cleanedPackages)
}

/**
 * The paths of the packages the project depends on, directly or transitively: everything the workspaces depend on,
 * except Kotlin's npm tooling.
 */
private fun projectPackages(packages: Map<String, JsonObject>, workspaces: Set<String>): Set<String> {
  val directDependencies = workspaces.flatMap { workspace ->
    val entry = packages[workspace]?.toPackageEntry() ?: return@flatMap emptyList()
    entry.dependencyNames(includeDev = true)
      .filter { name -> name !in kotlinNpmTooling }
      .mapNotNull { name -> resolve(packages, workspace, name) }
  }

  val reachable = mutableSetOf<String>()
  val pending = ArrayDeque(directDependencies)
  while (pending.isNotEmpty()) {
    val path = pending.removeFirst()
    if (!reachable.add(path)) continue
    packages.getValue(path).toPackageEntry()
      .dependencyNames(includeDev = false)
      .mapNotNull { name -> resolve(packages, path, name) }
      .forEach { dependency ->
        pending.add(dependency)
      }
  }
  return reachable.filterTo(mutableSetOf()) { path ->
    !packages.getValue(path).toPackageEntry().link
  }
}

/**
 * The path of the package [name] that the package at [fromPath] uses, found as Node.js finds it: in the nearest
 * `node_modules` directory, then in each parent's.
 */
private fun resolve(packages: Map<String, JsonObject>, fromPath: String, name: String): String? =
  generateSequence(fromPath) { path ->
    when {
      path.isEmpty()           -> null
      "/node_modules/" in path -> path.substringBeforeLast("/node_modules/")
      else                     -> ""
    }
  }
    .map { base -> if (base.isEmpty()) "node_modules/$name" else "$base/node_modules/$name" }
    .firstOrNull { it in packages }

/** The npm packages Kotlin JS/Wasm adds for its own tooling, from the lock file bundled with the Kotlin Gradle plugin. */
private val kotlinNpmTooling: Set<String> by lazy {
  val bundledLock = checkNotNull(LockStoreTask::class.java.getResource("package-lock.json")) {
    "Could not load Kotlin Gradle plugin's package-lock.json next to ${LockStoreTask::class.qualifiedName}"
  }
  packageLockJson.decodeFromString(PackageLock.serializer(), bundledLock.readText())
    .packages.getValue("")
    .toPackageEntry()
    .dependencyNames(includeDev = true)
}

/** Formatted as npm formats `package-lock.json`. */
@OptIn(ExperimentalSerializationApi::class)
private val packageLockJson = Json {
  prettyPrint = true
  prettyPrintIndent = "  "
  explicitNulls = false
  ignoreUnknownKeys = true
}
