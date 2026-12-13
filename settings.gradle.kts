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

rootProject.name = "VantaLive"

include(":app")
include(":core:model")
include(":core:recording")
include(":core:streaming")
include(":core:webrtc")
include(":core:audio-fx")
include(":core:widgets")

// V2 modules (enabled for V2 release)
include(":app:remote")
include(":app:streaming")