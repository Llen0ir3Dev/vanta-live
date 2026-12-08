// Top-level build file for VANTA Live.
// Keep plugin versions centralised here; modules only apply the plugins they need.
//
// Toolchain notes (Google Play requirement):
// - New apps and updates must target Android 16 (API 36) since 31 Aug 2026.
// - compileSdk 36 requires AGP 8.9.1 or newer.
plugins {
    id("com.android.application") version "8.9.3" apply false
    id("com.android.library") version "8.9.3" apply false
    id("org.jetbrains.kotlin.android") version "2.1.21" apply false
    id("org.jetbrains.kotlin.jvm") version "2.1.21" apply false
    id("org.jetbrains.kotlin.plugin.serialization") version "2.1.21" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.1.21" apply false
}
