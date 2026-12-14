pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        maven { url = uri("https://jitpack.io") }
    }
}

rootProject.name = "Aether"
include(":shared")

val sharedOnly = providers.gradleProperty("aether.sharedOnly").orNull.toBoolean()
if (!sharedOnly) {
    include(":app")
}
