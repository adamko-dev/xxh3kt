import settings.MavenPublishingSettings

plugins {
  base
  id("com.gradleup.nmcp.aggregation")
}

group = "root"

//region publishing
val mavenPublishing =
  extensions.create<MavenPublishingSettings>(MavenPublishingSettings.EXTENSION_NAME, project)

dependencies {
  nmcpAggregation(project(":modules:xxh3kt"))
}

nmcpAggregation {
  allowDuplicateProjectNames = true
  centralPortal {
    username = mavenPublishing.mavenCentralUsername
    password = mavenPublishing.mavenCentralPassword
    publishingType = "USER_MANAGED"
  }
}

val validateNmcpZipAggregation by tasks.registering(ValidateNmcpZipAggregationTask::class) {
  description = "Checks that every artifact in the Maven Central bundle is signed."
  bundle = tasks.nmcpZipAggregation.flatMap { it.archiveFile }
  val isReleaseVersion = mavenPublishing.isReleaseVersion
  onlyIf("is release version, snapshots don't require signatures") { _ -> isReleaseVersion.get() }
}

tasks.nmcpPublishAggregationToCentralPortal {
  val isReleaseVersion = mavenPublishing.isReleaseVersion
  onlyIf("is release version") { _ -> isReleaseVersion.get() }
  dependsOn(validateNmcpZipAggregation)
}

tasks.nmcpPublishAggregationToCentralPortalSnapshots {
  val isReleaseVersion = mavenPublishing.isReleaseVersion
  onlyIf("is snapshot version") { _ -> !isReleaseVersion.get() }
}

val nmcpPublish by tasks.registering {
  group = PublishingPlugin.PUBLISH_TASK_GROUP
  description =
    "Lifecycle task. Runs either 'publish release' or 'publish snapshots' tasks, depending on whether project has a release or snapshot version."
  dependsOn(tasks.nmcpPublishAggregationToCentralPortal)
  dependsOn(tasks.nmcpPublishAggregationToCentralPortalSnapshots)
}
//endregion

// TODO Workaround: Kotlin JS/Wasm writes the project version and its npm workspaces into package-lock.json, so the
//  stored lock file would change on every version bump, and whenever a JS/Wasm subproject is added, removed or
//  renamed. https://youtrack.jetbrains.com/issue/KT-78722 https://youtrack.jetbrains.com/issue/KT-92402
removeBuildDetailsFromPackageLock()
