import java.util.Properties
import java.io.FileInputStream

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Release signing is entirely environment-driven so no keystore or password is
// ever committed. Local debug builds and CI pull requests keep working without
// it; a signed Play bundle is produced when the four variables are present.
val releaseKeystorePath = System.getenv("VANTA_KEYSTORE_PATH")
val releaseStorePassword = System.getenv("VANTA_STORE_PASSWORD")
val releaseKeyAlias = System.getenv("VANTA_KEY_ALIAS")
val releaseKeyPassword = System.getenv("VANTA_KEY_PASSWORD")
val hasReleaseSigning =
    !releaseKeystorePath.isNullOrBlank() &&
        !releaseStorePassword.isNullOrBlank() &&
        !releaseKeyAlias.isNullOrBlank() &&
        !releaseKeyPassword.isNullOrBlank()

android {
    namespace = "com.vanta.live"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.vanta.live"
        minSdk = 29
        targetSdk = 36
        versionCode = System.getenv("VANTA_VERSION_CODE")?.toIntOrNull() ?: 2
        versionName = System.getenv("VANTA_VERSION_NAME") ?: "2.0.0"

        // Optional web client id for Google Sign-In id-token requests. The
        // classic Android OAuth client (package + signing certificate) is
        // enough for GoogleAuthUtil, so the app builds and runs without it.
        // Never commit a real client id; CI injects it when configured.
        val googleWebClientId = System.getenv("VANTA_GOOGLE_WEB_CLIENT_ID").orEmpty()
        buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"$googleWebClientId\"")

        vectorDrawables {
            useSupportLibrary = true
        }
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = file(releaseKeystorePath!!)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ""
            isMinifyEnabled = false
        }
        release {
            // Minification stays off for the first Play submission so the
            // shipped code is exactly the code the CI tests. R8 can be enabled
            // later once it is covered by release smoke tests.
            isMinifyEnabled = false
            isShrinkResources = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            signingConfig = signingConfigs.findByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += setOf(
                "/META-INF/{AL2.0,LGPL2.1}",
                "/META-INF/LICENSE*",
                "/META-INF/NOTICE*",
            )
        }
    }

    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }
}

kotlin {
    jvmToolchain(17)
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:recording"))
    // V2 modules (streaming, webrtc, widgets, audio-fx, app:streaming, app:remote) disabled for V1
    // implementation(project(":core:streaming"))
    // implementation(project(":core:webrtc"))
    // implementation(project(":core:widgets"))
    // implementation(project(":core:audio-fx"))
    // implementation(project(":app:streaming"))
    // implementation(project(":app:remote"))

    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.core:core-splashscreen:1.0.1")
    implementation("androidx.activity:activity-compose:1.9.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.4")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.4")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.4")
    implementation("androidx.navigation:navigation-compose:2.7.7")

    implementation(platform("androidx.compose:compose-bom:2025.04.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.compose.material3:material3")

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.8.1")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")

    // V2 live streaming: Google identity + YouTube Data API over REST.
    implementation("com.google.android.gms:play-services-auth:21.2.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("io.coil-kt:coil-compose:2.7.0")

    debugImplementation("androidx.compose.ui:ui-tooling")

    testImplementation("junit:junit:4.13.2")
}
