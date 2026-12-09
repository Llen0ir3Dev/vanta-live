# VANTA Live

**Your stream. Your vision.**

VANTA Live is a premium, smartphone-first screen-recording and streaming studio
for Android. This repository contains the first public milestone: a polished
studio UI, persistent scenes and sources, a real audio mixer, and a native
MP4 screen recorder.

The visual identity follows the approved VANTA Live V1 direction: deep space
backgrounds, electric purple and cyan accents, a geometric V mark, and a
compact broadcast-control layout built for one-handed phone use.

---

## What works in V1

- **Studio** — branded header, live program preview, scene switching, source
  list with visibility/lock/reorder, audio mixer with measured level meters,
  performance HUD, fullscreen preview, and a prominent Go Live control.
- **Recording** — Android MediaProjection + MediaCodec + MediaMuxer, H.264/AAC
  MP4 written to `Movies/VANTA Live` through MediaStore. Pause/resume, mic mute,
  real-time FPS/bitrate/size/duration, foreground service with notification
  controls. Encoder capabilities are probed, never hard-coded.
- **Audio** — microphone recording, experimental internal-audio capture where
  Android playback capture is allowed, gain, AAC bitrate selection, and a mixer
  meter driven by real PCM levels (idle monitor or recorder).
- **Scenes** — create, rename, duplicate, delete and reorder scenes. Default
  scenes are **Gaming**, **Just Chatting** and **BRB**.
- **Sources** — text, image, colour and shape sources are functional. The
  screen itself is the fixed program canvas. Camera, remote camera, video, GIF,
  browser and audio sources are visibly marked as planned and cannot be added.
- **Scene editor** — large stage, drag to move, pinch to scale/rotate, corner
  resize handles, transform sliders, crop, opacity, layer order, lock,
  visibility, reset, duplicate and delete, plus a detailed properties sheet.
- **Library** — recordings list with duration, resolution, frame rate, size and
  audio flag; play via the system player, share, delete, storage summary.
- **Settings** — video profiles filtered by the device encoder, audio routing,
  gain, AAC bitrate, MP4/storage facts, low-power mode, keep-screen-on,
  encoder report, appearance tokens, privacy policy, version and licences.
- **Remote Camera** — an honest planning screen. A QR code is only ever shown
  when a real pairing session exists, so V1 shows none.

## Planned, and clearly labelled

- RTMP / WebRTC **Go Live** streaming.
- Camera and remote-camera capture sources.
- Video, GIF, browser and extra-audio sources.
- Remote camera QR pairing, P2P transport and reconnection.
- Light theme and user-selectable accents.

VANTA does not pretend these controls work. The corresponding screens or
controls are disabled, marked **Planned**, or explain what will ship.

---

## Build

Requirements: JDK 17 and the Android SDK with platform 36 / build-tools 36.0.0.
The Gradle wrapper (8.11.1) is included. The project targets Android 16
(API 36) as required by Google Play since 31 August 2026.

```bash
./gradlew test assembleDebug bundleRelease
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk` and the
Play bundle to `app/build/outputs/bundle/release/app-release.aab`.

GitHub Actions is the designated build system for this project. The workflow in
`.github/workflows/android.yml` runs unit tests, the debug APK and the release
bundle on every push and pull request, uploads both artifacts, and attaches
them to a GitHub Release when a `v*` tag is pushed.

See [`BUILDING.md`](BUILDING.md) for toolchain and signing details, and
[`docs/PLAY_STORE.md`](docs/PLAY_STORE.md) for the Play Console checklist.

---

## Known platform limits

- **Whole-display capture.** MediaProjection records the entire display. Scene
  overlays are composited by VANTA’s preview, but Android cannot inject them
  into another app’s window. Keep VANTA on screen while recording if the
  overlays must appear in the video.
- **Internal audio is conditional.** Android playback capture only works for
  apps that permit it. DRM media and some games stay silent. Microphone
  capture always requires the runtime permission.
- **No runtime device verification yet.** CI builds the APK, but the project has
  no physical test device or emulator attached. Verify capture behaviour on
  your phone, especially on 4 GB low-end hardware.
- **Remote camera and streaming need a transport.** Until a real pairing and
  WebRTC/RTMP backend exists, those screens remain informational.

## Privacy

VANTA Live performs no analytics, telemetry or network requests in V1, and the
manifest declares no `INTERNET` permission. Scenes, settings and the recording
index are stored locally as JSON. Videos go to MediaStore in
`Movies/VANTA Live` and are never uploaded. The published policy is hosted at
<https://llen0ir3dev.github.io/vanta-live/privacy/>; its source is
[`docs/PRIVACY.md`](docs/PRIVACY.md) and it is also available inside the app under
**Settings → Privacy & legal → Privacy**.

## Project layout

```
app/                    Compose UI, navigation, persistence, recording service
core/model/             Pure Kotlin project/scene model, JSON codec, tests
core/recording/         MediaProjection / MediaCodec / MediaMuxer engine
docs/                   Architecture, testing and design-system notes
```

More detail: [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) and
[`docs/TESTING.md`](docs/TESTING.md).

## Licence

VANTA Live is released under the **Apache License 2.0**. See [`LICENSE`](LICENSE)
and [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md). The in-app
**Settings → About → Licenses** screen shows the same notices.
