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

// V2 modules (disabled for V1 release)
// include(":app:remote")
// include(":app:streaming")
// include(":core:audio-fx")
// include(":core:widgets")
// include(":core:webrtc")