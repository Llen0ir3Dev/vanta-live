# Third-party notices — VANTA Live

VANTA Live is licensed under the Apache License, Version 2.0 (see `LICENSE`).
It is built with the open-source projects below. No GPL-licensed application
code has been copied into VANTA Live.

## Runtime dependencies

### AndroidX / Jetpack Compose
- Packages: `androidx.core:core-ktx`, `androidx.core:core-splashscreen`,
  `androidx.activity:activity-compose`, `androidx.lifecycle:*`,
  `androidx.navigation:navigation-compose`, `androidx.compose.*`
- Copyright: The Android Open Source Project
- Licence: Apache License 2.0
- Source: https://github.com/androidx/androidx

### Kotlin standard library and kotlinx.coroutines
- Packages: Kotlin stdlib, `org.jetbrains.kotlinx:kotlinx-coroutines-core`,
  `org.jetbrains.kotlinx:kotlinx-coroutines-android`
- Copyright: JetBrains s.r.o. and contributors
- Licence: Apache License 2.0
- Source: https://github.com/Kotlin/kotlinx.coroutines

### kotlinx.serialization
- Package: `org.jetbrains.kotlinx:kotlinx-serialization-json`
- Copyright: JetBrains s.r.o. and contributors
- Licence: Apache License 2.0
- Source: https://github.com/Kotlin/kotlinx.serialization

### Material Components for Android (Material 3)
- Package: `androidx.compose.material3:material3`
- Copyright: The Android Open Source Project
- Licence: Apache License 2.0
- Source: https://github.com/material-components/material-components-android

### Gradle Wrapper
- File: `gradle/wrapper/gradle-wrapper.jar`
- Copyright: Gradle, Inc.
- Licence: Apache License 2.0
- Source: https://github.com/gradle/gradle

## Build and test dependencies

### JUnit 4
- Package: `junit:junit`
- Copyright: JUnit contributors
- Licence: Eclipse Public License 1.0
- Source: https://github.com/junit-team/junit4
- Used only in local/CI unit tests; not shipped inside the APK.

### Android Gradle Plugin
- Package: `com.android.application` / `com.android.library`
- Copyright: The Android Open Source Project
- Licence: Apache License 2.0

## Platform APIs

VANTA Live uses the Android platform APIs directly: `MediaProjection`,
`MediaCodec`, `MediaMuxer`, `AudioRecord`, `AudioPlaybackCapture`,
`MediaStore` and Jetpack Compose. These are part of Android and are not
redistributed with this project.

## Fonts and artwork

VANTA Live bundles two open-source font families from Google Fonts:

- **Roboto** — Copyright 2011 Google Inc. Licensed under the SIL Open Font
  License, Version 1.1. Full text: `docs/licenses/OFL-Roboto.txt` and
  `app/src/main/assets/licenses/OFL-Roboto.txt`.
- **Roboto Condensed** — Copyright 2011 Google Inc. Licensed under the SIL
  Open Font License, Version 1.1. Full text:
  `docs/licenses/OFL-RobotoCondensed.txt` and
  `app/src/main/assets/licenses/OFL-RobotoCondensed.txt`.

The bundled static weights are instanced from the official variable fonts
distributed by Google Fonts. The VANTA symbol is derived from the supplied
brand asset; the wordmark, LIVE badge and splash artwork are original.
YouTube Marquee, YouTube Sans and other proprietary typefaces are not bundled,
extracted or redistributed.

## Notices for distributed builds

If you redistribute VANTA Live or a modified version, keep this file and
`LICENSE` with the distribution, and preserve the Apache 2.0 attribution
notices above. Apache 2.0 also requires a copy of the licence to accompany
any distributed APK; the in-app About → Licenses screen satisfies this for
the APK, and the repository files satisfy it for source distributions.
