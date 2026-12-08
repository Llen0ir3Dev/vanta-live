# Building VANTA Live

## Requirements

| Tool | Version |
| --- | --- |
| JDK | 17 |
| Android SDK | compileSdk 36, build-tools 36.0.0 |
| Gradle | provided by the wrapper (8.11.1) |
| Kotlin | 2.1.21 (configured by the build) |
| Android Gradle Plugin | 8.9.3 |

Install the Android SDK, accept the licences, and make sure `ANDROID_HOME`
(or `sdk.dir` in `local.properties`) points at it:

```bash
sdkmanager --licenses
sdkmanager "platforms;android-36" "build-tools;36.0.0" "platform-tools"
```

## Commands

```bash
./gradlew test             # unit tests in core:model
./gradlew assembleDebug    # debug APK
./gradlew bundleRelease    # Play-ready AAB (signed when secrets are configured)
./gradlew lint             # lint report; not build-blocking in this milestone
```

Outputs:

- Debug APK: `app/build/outputs/apk/debug/app-debug.apk`
- Release bundle: `app/build/outputs/bundle/release/app-release.aab`
- Unit-test report: `core/model/build/reports/tests/`

The project uses Java 17 and a Kotlin JVM target of 17. Build on JDK 17 only;
newer JDKs may work but are not the supported toolchain.

## Target SDK

Google Play requires new apps and updates to target Android 16 (API 36) since
31 August 2026. `compileSdk` and `targetSdk` are both 36, and
`platforms;android-36` must be installed.

## GitHub Actions

`.github/workflows/android.yml` is the canonical build:

1. Checks out the repository.
2. Installs Temurin JDK 17 and Android SDK platform/build-tools 36.
3. Restores the Gradle cache.
4. Runs `./gradlew --no-daemon test assembleDebug bundleRelease`.
5. Uploads `app-debug.apk` and `app-release.aab` as artifacts.
6. On a `v*` tag, publishes a GitHub Release with both files attached.

Trigger a manual run from **Actions → Android CI → Run workflow**.

## Signing

The release build reads signing values from the environment; nothing secret is
committed. Set these variables locally or as GitHub Secrets:

```bash
export VANTA_KEYSTORE_PATH=/secure/path/vanta-upload.jks
export VANTA_STORE_PASSWORD='…'
export VANTA_KEY_ALIAS=vanta
export VANTA_KEY_PASSWORD='…'
./gradlew bundleRelease
```

In GitHub, the CI expects `VANTA_KEYSTORE_BASE64`, `VANTA_STORE_PASSWORD`,
`VANTA_KEY_ALIAS` and `VANTA_KEY_PASSWORD`. The workflow decodes the keystore
into a temporary file. Without them the bundle is unsigned and Play Console will
reject it.

Versioning can be overridden without editing files:

```bash
VANTA_VERSION_CODE=2 VANTA_VERSION_NAME=1.0.1 ./gradlew bundleRelease
```

See [`docs/PLAY_STORE.md`](docs/PLAY_STORE.md) for the full publishing and
Data safety checklist.

## Troubleshooting

- **`SDK location not found`** — set `ANDROID_HOME` or create `local.properties`
  with `sdk.dir=/path/to/android-sdk`.
- **`Unsupported class file major version`** — the Gradle daemon is running on
  the wrong JDK. Stop daemons and re-run with `JAVA_HOME` pointing at JDK 17.
- **Missing platform 36** — install it with
  `sdkmanager "platforms;android-36" "build-tools;36.0.0"`.
- **First build is slow** — Gradle downloads dependencies. Later builds use the
  action/tool caches.
- **`Failed to mark memory page as executable`** — the sandbox blocks JVM code
  generation; use GitHub Actions or a normal desktop environment.

## Design constraints

- `minSdk 29`, `targetSdk 36`, package `com.vanta.live`.
- Default recording profile is 720p30. Higher profiles are enabled only when
  the hardware H.264 encoder reports support.
- Keep new dependencies small; the target device is a 4 GB RAM ARM64 phone.
- Do not add GPL application code. Record new dependencies in
  `THIRD_PARTY_NOTICES.md` and copy the same file to `app/src/main/assets/`.
