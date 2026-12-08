# Testing VANTA Live

## Automated

The JVM model tests cover project normalization, scene CRUD, source CRUD,
z-order movement, settings/JSON round-trips, corrupt JSON, transform clamping
and canvas protection.

```bash
./gradlew test
```

GitHub Actions runs the same tests before building the APK. Lint runs locally;
it is intentionally not build-blocking in this milestone.

## Manual QA checklist

Run on a physical phone (ideally a 4 GB ARM64 device such as a Galaxy A17 4G).

### Navigation and layout

- [ ] Portrait: bottom navigation reaches Studio, Scenes, Sources, Remote,
      Library and Settings. No labels clip at 360 dp width.
- [ ] Landscape: navigation switches to the side rail; Studio shows the
      two-column control layout.
- [ ] Editor, Licences and Privacy are full-screen with no bottom bar; system
      back and the on-screen back arrow return to the correct screen.
- [ ] Status bar and gesture navigation do not overlap controls.
- [ ] Rotate during recording: the service keeps running and the header/banner
      still shows REC.

### Recording

- [ ] First Record tap asks for microphone (when audio is on) and
      screen-capture consent; denial shows a clear message.
- [ ] With consent, a foreground notification appears and the header shows REC
      plus a running timer.
- [ ] Pause/resume changes the phase and the timer does not advance while paused.
- [ ] Mute changes the mic state; the audio meter reacts to real speech.
- [ ] Stop finalises an MP4 and the snackbar/library refreshes.
- [ ] The MP4 appears in the gallery under `Movies/VANTA Live` and plays back.
- [ ] Kill the app from Recents mid-recording: no broken gallery row remains.
- [ ] Low storage or a missing encoder produces a readable error, not a crash.

### Audio

- [ ] Mixer meter is idle-zero before permission, moves with speech after.
- [ ] Gain changes the recorded volume.
- [ ] Internal audio records media from a capture-friendly app and is silent for
      DRM-protected apps; the UI explains this before recording.

### Scenes, sources and editor

- [ ] Default scenes are Gaming, Just Chatting and BRB.
- [ ] Create/rename/duplicate/delete scenes; at least one remains.
- [ ] Add text, image, colour and shape sources; each appears on the stage.
- [ ] Text content, colour, alignment, weight and size update live.
- [ ] Image picker import survives an app restart.
- [ ] Drag, pinch, rotate and corner-resize respect lock state.
- [ ] Hide/show, reorder, duplicate and delete layers update the stage.
- [ ] Planned source categories are disabled and never add a source.

### Library

- [ ] Entries show name, resolution, frame rate, duration, size and audio flag.
- [ ] Play opens a video player; share opens a chooser.
- [ ] Delete removes both the index row and the gallery file.
- [ ] Empty state opens the Studio.

### Settings

- [ ] Only encoder-supported profiles are tappable; unsupported ones say so.
- [ ] 720p30 is the default; changing a profile persists after restart.
- [ ] Encoder report matches the device.
- [ ] Low-power and keep-screen-on survive restart; keep-screen-on holds the
      display awake while VANTA is foregrounded.
- [ ] Licences loads the bundled notices; GitHub opens the repository.
- [ ] Privacy policy opens in-app, renders offline, and the published link opens.

### Honesty checks

- [ ] Go Live opens an explanation, not a fake stream.
- [ ] Camera and remote camera are disabled/planned.
- [ ] Remote Camera shows no QR code until a real session exists.
- [ ] No control claims to do something it does not.

## Known gaps in this milestone

- No instrumentation or screenshot tests yet.
- No emulator/device is attached to CI; runtime behaviour is verified manually.
- Remote camera, streaming and camera capture have no tests because they have
  no implementation yet.
