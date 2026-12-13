# VANTA Live

**Your stream. Your vision.**

VANTA Live is an open-source Android livestreaming studio built by a small
streamer and YouTuber, for mobile creators. V2 is focused exclusively on
livestreaming: connect your YouTube channel, prepare a scene, create a real
broadcast, and control it from your phone. The former standalone recording
workflow is retired.

The long-term goal is to compete with Streamlabs Mobile and PRISM Live Studio,
with a streamer-first product philosophy, a clean interface, reliable
performance and real functionality instead of fake features.

---

## What V2 ships

- **Google Sign-In + YouTube authorisation** using the official Google Play
  services identity SDK and the YouTube Data API. Tokens are short-lived and
  kept in memory.
- **Creator dashboard** with the real channel avatar, name and subscriber count,
  plus honest livestream statistics and a real broadcast history.
- **Real livestream creation**: a form that creates a YouTube `liveBroadcast`
  and `liveStream`, binds them, and presents the RTMP URL and stream key for an
  external encoder.
- **Broadcast control**: copy RTMP details, open the watch page, and end the
  broadcast through the API.
- **Scenes**: persistent scenes with a real editor (sources, visibility, lock,
  order, transforms), a 16:9 / 9:16 preview switch, and scene selection wired to
  the stream workflow.
- **Settings**: persisted appearance (System/Light/Dark), streaming defaults,
  video/audio targets, performance, permissions, storage and about/legal.
- **Roboto + Roboto Condensed typography** with bundled SIL Open Font License
  notices. Roboto Condensed is used only for display headings, scene names,
  stream titles and compact statistics.
- **Light and dark themes** with a single design-token palette derived from the
  approved moodboards.

## Clearly incomplete (not presented as finished)

- **On-device camera encoding + RTMP publishing.** The YouTube side is real and
  the RTMP engine lives in `core/streaming` with unit tests, but the camera →
  encoder → RTMP foreground service is not connected to the UI yet. The control
  screen says so and gives you the RTMP details for OBS or another encoder.
- **Per-app livestream attribution.** YouTube does not expose a reliable
  "views from this app" metric. The dashboard shows an honest unavailable state
  rather than inventing numbers.
- **Google Cloud configuration.** You must enable the YouTube Data API v3 and
  YouTube Analytics API, create an Android OAuth client for the app's package
  and signing certificate, and add test users while the consent screen is in
  testing. No client secret is embedded in the app.

---

## Build

Requirements: JDK 17 and the Android SDK with platform 36 / build-tools 36.0.0.
The Gradle wrapper (8.11.1) is included. The project targets Android 16 (API 36)
as required by Google Play since 31 August 2026.

```bash
./gradlew test assembleDebug bundleRelease
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk` and the
Play bundle to `app/build/outputs/bundle/release/app-release.aab`.

GitHub Actions is the designated build system. The workflow runs unit tests, the
debug APK and the release bundle on every push and pull request, uploads both
artifacts, and attaches them to a GitHub Release when a `v*` tag is pushed.

Optional environment variables:

| Variable | Purpose |
| --- | --- |
| `VANTA_GOOGLE_WEB_CLIENT_ID` | Optional web OAuth client id for ID-token requests. |
| `VANTA_VERSION_CODE`, `VANTA_VERSION_NAME` | Override the build version. |
| `VANTA_KEYSTORE_PATH`, `VANTA_STORE_PASSWORD`, `VANTA_KEY_ALIAS`, `VANTA_KEY_PASSWORD` | Sign the release bundle. |

See [`BUILDING.md`](BUILDING.md) for toolchain and signing details, and
[`docs/PLAY_STORE.md`](docs/PLAY_STORE.md) for the Play Console checklist.

---

## Fonts and licences

VANTA Live bundles **Roboto** and **Roboto Condensed** from Google Fonts under
the SIL Open Font License 1.1. The full licence texts are committed at
[`docs/licenses/OFL-Roboto.txt`](docs/licenses/OFL-Roboto.txt) and
[`docs/licenses/OFL-RobotoCondensed.txt`](docs/licenses/OFL-RobotoCondensed.txt),
and are also shipped in `app/src/main/assets/licenses/`. YouTube Marquee,
YouTube Sans and other proprietary faces are **not** bundled or extracted.

VANTA Live itself is released under the **Apache License 2.0**. See
[`LICENSE`](LICENSE) and [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md).

---

## Privacy

V2 uses the network to sign in with Google and to call the YouTube APIs. OAuth
access tokens are short-lived and held in memory only; the account email and a
small local broadcast index are stored in private app storage. There is no
analytics, telemetry, advertising or crash-reporting SDK. The published policy
is hosted at <https://llen0ir3dev.github.io/vanta-live/privacy/>; its source is
[`docs/PRIVACY.md`](docs/PRIVACY.md) and it is also available in the app under
**Settings → About → Privacy policy**.

---

## Project layout

```
app/                 Compose UI, auth, navigation, persistence, live workflow
core/model/          Pure Kotlin project/scene model, JSON codec, tests
core/streaming/      RTMP/FLV engine and unit tests (not yet wired to capture)
docs/                Architecture, privacy, research, licences, Play checklist
```

More detail: [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md),
[`docs/V2_PLAN.md`](docs/V2_PLAN.md) and [`docs/TESTING.md`](docs/TESTING.md).
