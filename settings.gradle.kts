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
    }
}

rootProject.name = "passive-liveness-kit"

include(":liveness-core")
// Uncomment in Phase 4 once :liveness-android module build configuration is added:
// include(":liveness-android")
