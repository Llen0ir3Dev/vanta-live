# Building VANTA Live

## Requirements

| Tool | Version |
| --- | --- |
| JDK | 17 |
| Android SDK | compileSdk 34, build-tools 34.x |
| Gradle | provided by the wrapper (8.7) |
| Kotlin | 1.9.24 (configured by the build) |

Install the Android SDK, accept the licences, and make sure `ANDROID_HOME`
(or `sdk.dir` in `local.properties`) points at it.

## Commands

```bash
./gradlew test             # unit tests in core:model
./gradlew assembleDebug    # debug APK
./gradlew assembleRelease  # unsigned release APK (no signing config yet)
./gradlew lint             # lint report; not build-blocking in this milestone
```

Outputs:

- Debug APK: `app/build/outputs/apk/debug/app-debug.apk`
- Release APK: `app/build/outputs/apk/release/app-release-unsigned.apk`
- Unit-test report: `core/model/build/reports/tests/testDebugUnitTest/index.html`

The project uses Java 17 and a Kotlin JVM target of 17. Build on JDK 17 only;
newer JDKs may work but are not the supported toolchain.

## GitHub Actions

`.github/workflows/android.yml` is the canonical build:

1. Checks out the repository.
2. Installs Temurin JDK 17 and the Android SDK components.
3. Runs `./gradlew --no-daemon test assembleDebug`.
4. Uploads `app-debug.apk` as the `vanta-live-debug-apk` artifact.
5. On a `v*` tag, publishes a GitHub Release with the APK attached.

Trigger a manual run from **Actions → Android CI → Run workflow**.

## Signing

The debug APK is signed with the standard Android debug keystore and is the
deliverable for this milestone. To produce a distributable release build:

1. Create a keystore (`keytool -genkeypair ...`).
2. Add a `signingConfigs` block and `signingConfig = signingConfigs.getByName("release")`
   to `app/build.gradle.kts`.
3. Provide the keystore and passwords through CI secrets — never commit them.

## Troubleshooting

- **`SDK location not found`** — set `ANDROID_HOME` or create `local.properties`
  with `sdk.dir=/path/to/android-sdk`.
- **`Unsupported class file major version`** — the Gradle daemon is running on
  the wrong JDK. Stop daemons and re-run with `JAVA_HOME` pointing at JDK 17.
- **Missing platform 34** — install it with
  `sdkmanager "platforms;android-34" "build-tools;34.0.0"`.
- **First build is slow** — Gradle downloads dependencies. Later builds use the
  action/tool caches.

## Design constraints

- `minSdk 29`, `targetSdk 34`, package `com.vanta.live`.
- Default recording profile is 720p30. Higher profiles are enabled only when
  the hardware H.264 encoder reports support.
- Keep new dependencies small; the target device is a 4 GB RAM ARM64 phone.
- Do not add GPL application code. Record new dependencies in
  `THIRD_PARTY_NOTICES.md` and copy the same file to `app/src/main/assets/`.
