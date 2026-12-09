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
include(":app:remote")
include(":app:streaming")
include(":core:model")
include(":core:recording")
include(":core:streaming")
include(":core:audio-fx")
include(":core:widgets")
include(":core:webrtc")