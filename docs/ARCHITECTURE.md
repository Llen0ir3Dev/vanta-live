# Architecture — VANTA Live

## Modules

```
:app                 Android application
  ui/                Compose screens, view model, theme, components
  capture/           Foreground recording service
  data/              ProjectStore, RecordingsRepository, ImageStore
:core:model          Pure Kotlin model + JSON codec + unit tests
:core:recording      MediaProjection/MediaCodec/MediaMuxer engine, level bus
```

`:core:model` has no Android dependency, so scene/project behaviour is unit
tested on the JVM. `:core:recording` never imports Compose or app UI; the app
observes its state through process-wide buses.

## Data flow

```
            ┌──────────────┐
 touches →  │ StudioViewModel │ → ProjectStore.update { ProjectEditor... }
            └──────┬───────┘
                   │ StateFlow<StudioProject>
                   ▼
              Compose screens

 Record tap → MediaProjection consent → RecordingService
     → ScreenRecorderEngine (MediaCodec + MediaMuxer)
     → MediaStore Movies/VANTA Live
     → RecordingStatusBus (StateFlow) → Studio header / banner
     → RecordingsRepository index → Library
```

### Persistence

- `ProjectStore` writes `vanta_project.json` atomically (temp file + fsync +
  rename) in app files. Corrupt JSON falls back to the default project.
- `RecordingsRepository` keeps `vanta_recordings.json` metadata only; the MP4
  lives in MediaStore. No storage permission is needed on Android 10+.
- Imported images are copied into `files/source_images/` so photo-picker grants
  are not required after a restart.
- No Room, DataStore, network, analytics or background sync.

### Scenes and sources

- `StudioProject` owns scenes, the active scene id and `RecordingSettings`.
- `Scene.normalized()` repairs data: pins exactly one locked `SCREEN` canvas at
  index 0, removes duplicate ids, clamps transforms.
- Overlay z-order is the source list order; the UI displays it reversed so the
  topmost layer appears first.
- `ProjectEditor` contains pure, testable mutations (add/rename/duplicate/delete
  scene, add/update/move/remove source, settings).

### Recording engine

- `EncoderCapabilities` probes the platform H.264 encoder and audio encoder.
  Profiles are enabled only when the encoder advertises the size and frame rate.
- `EncoderCapabilities.resolve()` picks the largest aspect-correct size that
  fits the screen and encoder limits; it never distorts the aspect ratio.
- `ScreenRecorderEngine` owns the MediaProjection, codecs, muxer and worker
  threads. It publishes measured stats and PCM audio levels through
  `RecordingStatusBus` and `AudioLevelBus`.
- `RecordingService` is a foreground `mediaProjection|microphone` service. It
  creates the MediaStore entry, starts the engine, updates the notification, and
  finalises or deletes the pending row if the recording fails.
- Mic gain is applied to captured PCM before encoding. The mixer meter is fed by
  the recorder while recording and by a lightweight `AudioRecord` monitor while
  idle. Nothing is simulated.

### UI

- Single activity (`MainActivity`), Compose only, `VantaTheme`.
- `VantaApp` provides adaptive navigation: bottom bar in portrait, navigation
  rail in landscape; editor, licences and privacy are full-screen sub-routes.
- Screens are stateless with respect to storage: they collect `StateFlow`s from
  `StudioViewModel` and send intent-like actions back.
- `StagePreview` renders the 16:9 program stage and hosts drag/pinch/resize
  gestures. `SceneEditorScreen` reuses it with handles and property panels.
- Icons are custom stroke vectors (`VantaIcon`), not `material-icons-extended`.
  The V mark, wordmark and LIVE badge are drawn in Compose and mirrored in the
  adaptive launcher icon and splash vector.

## Honesty boundaries

Android cannot display live display content inside another app’s window and
cannot composite VANTA overlays into a foreign app’s surface. The preview
therefore renders overlays over a neutral program canvas, while MediaProjection
records the real display. This is documented in the Studio and README.

Streaming, camera sources and remote-camera pairing have no transport yet.
They are represented as disabled/planned UI with explanatory dialogs, never as
fake QR codes or dead buttons that pretend to work.

## Threading

- Compose/UI work on the main thread.
- JSON reads happen at construction; writes use a small IO scope with atomic
  rename.
- Encoder threads are dedicated (`vanta-video`, `vanta-audio`, `vanta-stats`).
- Audio level publications are throttled to keep recomposition cheap.
