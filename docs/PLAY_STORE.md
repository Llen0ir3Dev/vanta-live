# Publishing VANTA Live on Google Play

This document tracks everything required to move from a green CI build to a
production Play Store listing. It is intentionally concrete so the release can
be repeated without guesswork.

## 1. Technical requirements (already implemented)

| Item | Value |
| --- | --- |
| Package / applicationId | `com.vanta.live` |
| compileSdk | 36 (Android 16) |
| targetSdk | 36 |
| minSdk | 29 (Android 10) |
| AGP | 8.9.3 |
| Gradle | 8.11.1 |
| Kotlin | 2.1.21 |
| Java / JVM target | 17 |
| Default recording profile | 720p30 H.264 + AAC |
| Output | AAB (`bundleRelease`) |

Google Play requires new apps and updates to target API 36 since
31 August 2026. The project is aligned with that requirement.

## 2. Build artifacts

```bash
./gradlew test assembleDebug bundleRelease
```

- Debug APK: `app/build/outputs/apk/debug/app-debug.apk`
- Release bundle: `app/build/outputs/bundle/release/app-release.aab`
- Test reports: `core/model/build/reports/tests/`

CI runs the same command on every push and uploads both artifacts. A tagged
`v*` push also creates a GitHub Release with the APK and AAB attached.

## 3. Release signing

Create an upload keystore once and keep it outside the repository:

```bash
keytool -genkeypair -v \
  -keystore vanta-upload.jks \
  -alias vanta \
  -keyalg RSA -keysize 4096 -validity 10000
```

Configure these GitHub repository secrets:

| Secret | Content |
| --- | --- |
| `VANTA_KEYSTORE_BASE64` | `base64 -w0 vanta-upload.jks` |
| `VANTA_STORE_PASSWORD` | keystore password |
| `VANTA_KEY_ALIAS` | key alias (`vanta`) |
| `VANTA_KEY_PASSWORD` | key password |

Optional repository variables:

| Variable | Example | Purpose |
| --- | --- | --- |
| `VANTA_VERSION_CODE` | `2` | Monotonic Play version code |
| `VANTA_VERSION_NAME` | `1.0.1` | User-visible version |

The build still succeeds without the secrets, but produces an unsigned bundle
that Play Console will reject. Always verify the downloaded AAB is signed
before uploading.

**Never commit the keystore or passwords.** Back the keystore up securely; if it
is lost you cannot update the app under the same listing unless Play App Signing
is enabled (recommended).

## 4. Play Console — app content

Complete every section in **Policy → App content**:

- **Privacy policy:** <https://github.com/Llen0ir3Dev/vanta-live/blob/main/docs/PRIVACY.md>
- **App access:** no login required, all functionality available without
  credentials.
- **Ads:** no ads.
- **Content rating:** complete the questionnaire as a utility / content-creation
  app. Expect everyone / PEGI 3, no user-generated content sharing, no ads.
- **Target audience:** 13+ (the app is not designed for children).
- **News app:** no.
- **COVID / contact tracing:** no.
- **Data safety:** see section 6.
- **Government app:** no.
- **Financial features:** no.
- **Health:** no.
- **Photo/video permissions:** the app uses the system photo picker and does
  not request broad media/storage permissions.
- **Foreground service:** media projection and microphone types are declared
  and used only during an active user-started recording. In Play Console →
  App content → Foreground service permissions, describe:
  - *Media projection* — user-initiated screen recording to a local MP4.
  - *Microphone* — optional narration captured only while the user records.
  Both stop when the recording stops or when the foreground notification is
  dismissed.
- **Screen capture disclosure:** Android's own MediaProjection consent dialog is
  shown for every recording; VANTA never records silently.

## 5. Store listing assets

Prepare before creating the production release:

- App name: **VANTA Live**
- Short description (80 chars): *Premium screen recording studio for Android.
  Your stream. Your vision.*
- Full description: describe local recording, scenes, sources, mixer, library,
  and clearly label RTMP/WebRTC streaming and camera capture as planned.
- App icon: 512×512 PNG (adaptive icon already in the app).
- Feature graphic: 1024×500 PNG.
- Phone screenshots: at least 4, portrait, 1080×1920 or similar. Suggested:
  Studio, Scene Editor, Sources, Library, Settings.
- Tablet screenshots: recommended (the layout supports landscape and wide
  screens).
- Category: **Video Players & Editors** (or Tools).
- Tags: screen recorder, streaming, creator tools.
- Contact email and website/GitHub URL.
- Privacy policy URL (see above).

## 6. Data safety form (V1 answers)

VANTA Live V1 processes data only on-device and has no `INTERNET` permission.

| Question | Answer |
| --- | --- |
| Does your app collect or share any required user data types? | **No** |
| Is all user data encrypted in transit? | Not applicable — no transmission |
| Do you provide a way for users to request data deletion? | Yes — delete clips in Library, or uninstall the app |
| Data collected: personal info | None |
| Data collected: photos/videos | None transmitted; user-selected images and recordings stay on-device |
| Data collected: audio | None transmitted; microphone audio is written to the local MP4 |
| Data collected: app activity / diagnostics | None |
| Data shared with third parties | None |
| Advertising ID | Not used |
| Crash logs | Not collected |

If streaming or remote camera ships later, the form must be updated before that
release.

## 7. Testing tracks

1. Upload the signed AAB to **Internal testing** first.
2. Install from the Play link on the target low-end device (Galaxy A17 4G,
   ARM64, 4 GB) and on at least one Android 14/15/16 device.
3. Verify:
   - fresh install, first-run scene creation;
   - microphone permission grant/deny;
   - notification permission grant/deny (Android 13+);
   - screen-capture consent, recording, pause/resume, mute, stop;
   - notification actions while the app is backgrounded;
   - MediaStore file appears in gallery with correct duration;
   - delete from Library removes the gallery file;
   - rotation to landscape editor and back;
   - process death during recording (file cleanup, no broken gallery entry);
   - 30+ minute recording stability, thermals and free storage;
   - accessibility: TalkBack labels, 48dp targets, large font scale.
4. Promote to **Closed testing**, then **Production** with a staged rollout.

## 8. Release checklist

- [ ] CI green on `main` (`test`, `assembleDebug`, `bundleRelease`)
- [ ] Version code increased
- [ ] Signed AAB downloaded and inspected (`bundletool`/Play Console)
- [ ] Manifest: targetSdk 36, no INTERNET, FGS types correct
- [ ] Privacy policy URL live
- [ ] Data safety form completed
- [ ] Content rating completed
- [ ] Store listing text and graphics uploaded
- [ ] Internal testing passed on a physical device
- [ ] Pre-launch report reviewed (no crashes, no ANRs)
- [ ] Staged production rollout started
