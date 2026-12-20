pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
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

rootProject.name = "selenite-os"

include(":core:os-driver-api")
include(":core:safety-zones")
include(":core:local-memory")
include(":core:ai-brain")

include(":shell-android:driver-rootless")
include(":shell-android:overlay-capsule")
include(":shell-android:launcher-ui")
include(":shell-android:app")
