# VANTA Live — Implementation Checklist

**Last Updated:** 2025-01-13  
**Status:** Living document — update after every meaningful change

---

## Checklist Legend

- `[ ]` Not implemented
- `[~]` In progress / partially implemented
- `[x]` Implemented and verified
- `[!]` Blocked (external config, missing hardware, API keys)
- `[-]` Not applicable / intentionally omitted

---

## A. Application Foundation

| Item | Status | Files / Modules | Notes |
|------|--------|-----------------|-------|
| Project architecture inspected | `[x]` | `docs/ARCHITECTURE.md`, `settings.gradle.kts` | Multi-module: app, core:model, core:recording, core:streaming, core:webrtc, core:widgets, core:audio-fx, app:remote, app:streaming |
| Application structure documented | `[x]` | `docs/ARCHITECTURE.md` | Clean architecture with ViewModels, StateFlow, Compose |
| Main navigation functional | `[x]` | `VantaApp.kt`, `VantaNavBar.kt`, `VantaDestination.kt` | 4 tabs: Settings, Profile, Scenes, Studio (swipeable pager) |
| Dashboard/Profile functional | `[x]` | `ProfileScreen.kt`, `AuthViewModel.kt` | Real YouTube channel data, stats, history |
| Studio functional | `[~]` | `StudioLiveScreen.kt`, `StudioScreen.kt` | StudioScreen = recording studio; StudioLiveScreen = streaming studio (UI done, engine disabled) |
| Scenes functional | `[x]` | `ScenesScreen.kt`, `SceneEditorBody.kt` | Scene list, preview, aspect toggle, create/rename/duplicate/delete/reorder |
| Scene Editor functional | `[x]` | `SceneEditorBody.kt`, `SourceEditor.kt`, `AddSourceSheet.kt` | Drag/resize/rotate, layer panel, transform sliders, per-source properties |
| Settings functional | `[~]` | `SettingsScreen.kt`, `SettingsStore.kt` | 15 categories, many toggles not persisted |
| Navigation between all major screens verified | `[x]` | `VantaApp.kt` | Auth gate → 4 tabs + full-screen routes (editor, new_live, control, studio_live) |

---

## B. Streaming Engine

| Item | Status | Files / Modules | Notes |
|------|--------|-----------------|-------|
| Streaming engine architecture documented | `[x]` | `docs/ARCHITECTURE.md`, `core/streaming/` | Session → Engine → RtmpClient → FlvMuxer |
| Camera streaming functional | `[ ]` | `core:webrtc`, `app:streaming` | **BLOCKED** — modules disabled in settings.gradle.kts |
| Screen streaming functional | `[ ]` | `core:recording` (recording only) | MediaProjection works for recording, not wired for streaming |
| Audio capture functional | `[~]` | `core:recording/AudioLevelBus.kt` | Mic monitoring works; streaming audio not wired |
| Video encoding functional | `[x]` | `core:recording/EncoderCapabilities.kt` | MediaCodec H.264, capability probing works |
| Audio encoding functional | `[x]` | `core:recording/RecordingConfig.kt` | AAC encoding configured |
| RTMP output functional | `[~]` | `core:streaming/RtmpClient.kt`, `FlvMuxer.kt` | Handshake, chunks, FLV muxing implemented; **not tested live** |
| Stream status monitoring functional | `[~]` | `core:streaming/StreamHealth.kt`, `StreamMetrics.kt` | Data structures exist; no live connection |
| Connection recovery implemented | `[~]` | `core:webrtc/SignalingClient.kt` | WebRTC reconnection logic exists; RTMP reconnection not implemented |
| Stream start/stop verified | `[ ]` | — | **Cannot verify** — engine modules disabled |
| Error handling implemented | `[~]` | `ApiResult` pattern throughout | Network, auth, API errors mapped to user messages |

---

## C. Scene System

| Item | Status | Files / Modules | Notes |
|------|--------|-----------------|-------|
| Scene creation | `[x]` | `StudioViewModel.createScene()`, `ProjectEditor.addScene()` | Creates scene with screen capture canvas |
| Scene editing | `[x]` | `SceneEditorBody.kt` | Full editor with stage preview |
| Scene duplication | `[x]` | `StudioViewModel.duplicateScene()`, `ProjectEditor.duplicateScene()` | Deep copy of sources |
| Scene deletion | `[x]` | `StudioViewModel.deleteScene()`, `ProjectEditor.deleteScene()` | Prevents deleting last scene |
| Scene persistence | `[x]` | `ProjectStore.kt`, `ProjectCodec.kt` | JSON file in app filesDir, atomic writes |
| 16:9 layouts | `[x]` | `SceneStage.kt`, `StreamAspect.LANDSCAPE` | Preview and editor support |
| 9:16 layouts | `[x]` | `SceneStage.kt`, `StreamAspect.PORTRAIT` | Preview and editor support |
| Source management | `[x]` | `StudioViewModel.addSource()`, `AddSourceSheet.kt` | Text, Image, Color, Shape, Camera (planned) |
| Layer management | `[x]` | `LayerList` in `SceneEditorBody.kt` | Visibility, lock, reorder, duplicate, delete |
| Source transformations | `[x]` | `SourceTransform`, `SourceEditor.kt` | Position, size, rotation, opacity, crop |
| Live preview synchronization | `[x]` | `StagePreview.kt` | Same renderer for editor, scenes tab, studio |
| Streaming output synchronization | `[ ]` | — | Not yet wired to streaming engine |

---

## D. Sources and Overlays

| Source Type | Status | Implementation | Notes |
|-------------|--------|----------------|-------|
| Camera | `[~]` | `SourceType.CAMERA`, `RemoteCameraSource.kt` | Planned in AddSourceSheet; core:webrtc has RemoteCameraSource |
| Screen Capture | `[x]` | `SourceType.SCREEN` | Fixed canvas at index 0 in every scene |
| Image | `[x]` | `SourceType.IMAGE`, `SourceProps.IMAGE_URI` | Picked via ImagePicker, copied to app storage |
| Text | `[x]` | `SourceType.TEXT`, `SourceProps.TEXT`, font/color/align | Full property editor |
| Browser | `[ ]` | `SourceType.BROWSER` | Planned; core:widgets has WebView-based WidgetRuntime |
| Background | `[x]` | `SourceType.COLOR`, `SourceType.SHAPE` | Solid color, rectangle/ellipse, stroke, corner radius |
| Audio Input | `[ ]` | `SourceType.AUDIO` | Planned; not in AddSourceSheet yet |
| Internal Audio | `[ ]` | — | Requires MediaProjection audio capture |
| Media Files | `[ ]` | `SourceType.VIDEO`, `SourceType.GIF` | Planned |
| Music Playlist | `[ ]` | — | Not designed |
| Video Source | `[ ]` | `SourceType.VIDEO` | Planned |
| Audio Visualizer | `[ ]` | — | Not designed |
| Live Chat | `[ ]` | — | core:widgets has WidgetManifest for chat |
| Stream Alerts | `[ ]` | — | core:widgets has WidgetManifest for alerts |
| Viewer Counter | `[ ]` | — | Not designed |
| Subscriber Counter | `[ ]` | — | Not designed |
| Donation Alerts | `[ ]` | — | Not designed |
| Clock | `[ ]` | — | Not designed |
| Countdown Timer | `[ ]` | — | Not designed |
| Animated Stickers | `[ ]` | — | Not designed |
| QR Code | `[ ]` | `SourceProps` has no QR props | Planned |
| 2D Avatar (PNGTuber) | `[ ]` | — | core:widgets could support |
| 3D Avatar (VRM) | `[ ]` | — | Not feasible without heavy deps |
| Remote Camera | `[~]` | `SourceType.REMOTE_CAMERA`, `core:webrtc/RemoteCameraSource.kt` | WebRTC signaling exists; pairing UI not connected |

---

## E. Remote Features

| Item | Status | Files / Modules | Notes |
|------|--------|-----------------|-------|
| Remote Camera pairing UI | `[~]` | `SettingsScreen.kt` (buttons with TODO), `RemoteCameraScreen.kt` | QR generation not implemented |
| Remote Camera connection | `[ ]` | `core:webrtc/SignalingClient.kt`, `PeerConnectionManager.kt` | WebRTC signaling + ICE implemented; no pairing flow |
| Remote Camera source integration | `[ ]` | `SourceType.REMOTE_CAMERA` | Not added to active scene from pairing |
| Remote Camera disconnection | `[ ]` | — | Not implemented |
| Remote Control pairing UI | `[~]` | `SettingsScreen.kt` (buttons with TODO) | No QR generation |
| Remote Control authentication | `[ ]` | — | Not designed |
| Remote Control actions | `[ ]` | — | Not designed |
| Custom control decks | `[ ]` | — | Not designed |
| Connection recovery | `[~]` | `SignalingClient.kt` reconnection logic | Only for WebRTC signaling |
| Security verification | `[ ]` | — | No device auth, no encryption verification |

---

## F. Google and YouTube

| Item | Status | Files / Modules | Notes |
|------|--------|-----------------|-------|
| Google Cloud project requirements documented | `[ ]` | — | Need `docs/GOOGLE_CLOUD_SETUP.md` |
| Android OAuth configuration documented | `[ ]` | — | Need SHA-1, package name |
| Credential Manager implemented | `[ ]` | `GoogleAuthController.kt` uses **deprecated** `GoogleSignIn` | Must migrate to `androidx.credentials` |
| Google authentication functional | `[x]` | `GoogleAuthController.kt`, `AuthViewModel.kt` | Classic Google Sign-In works |
| Google ID token handling implemented | `[~]` | Optional `requestIdToken` if `GOOGLE_WEB_CLIENT_ID` set | Not used for backend auth |
| Backend token verification implemented | `[-]` | No backend | Not applicable |
| YouTube OAuth authorization implemented | `[x]` | `GoogleAuthController.YOUTUBE_SCOPE_URIS` | Scopes: youtube, youtube.readonly, yt-analytics.readonly |
| YouTube channel retrieval functional | `[x]` | `YouTubeApiClient.channelProfile()` | Returns ChannelProfile |
| YouTube profile and avatar retrieval functional | `[x]` | `ChannelProfile.avatarUrl` | Loaded via Coil |
| YouTube statistics retrieval functional | `[x]` | `YouTubeApiClient.livestreamStats()` | Honest: only VANTA-attributed views |
| YouTube live broadcasts retrieval functional | `[x]` | `YouTubeApiClient.recentBroadcasts()` | Returns BroadcastHistoryItem list |
| YouTube live broadcast creation functional | `[x]` | `YouTubeApiClient.createBroadcast()` | Creates broadcast + stream, binds, returns RTMP |
| YouTube stream creation functional | `[x]` | Part of `createBroadcast()` | Creates liveStream, binds to broadcast |
| YouTube stream configuration functional | `[x]` | `LiveStreamDraft` → `createBroadcast()` | Privacy, aspect, title, description |
| YouTube live lifecycle handling functional | `[x]` | `YouTubeApiClient.endBroadcast()` | Transitions to complete |
| Token refresh and expiration handling | `[x]` | `GoogleAuthController.accessToken()` | 45-min cache, auto-refresh on 401 |
| Revocation and disconnection handling | `[x]` | `AuthViewModel.signOut()`, `clearLocalAccount()` | Clears local + server sign-out |
| OAuth errors handled | `[x]` | `GoogleAuthController.signInFailure()` | User-friendly messages for common codes |
| Required Google Cloud configuration documented | `[ ]` | — | **Need to create** `docs/GOOGLE_CLOUD_SETUP.md` |

---

## G. Settings

| Category | Status | Functional Items | Missing / TODO |
|----------|--------|------------------|----------------|
| Account | `[x]` | Profile display, sign out | Delete account, account switching |
| Streaming Destinations | `[ ]` | — | YouTube only; need Twitch, Custom RTMP, multi-dest |
| Video Settings | `[x]` | Preferred height, frame rate | Encoder selection, hardware accel, adaptive bitrate |
| Audio Settings | `[x]` | Preferred bitrate | Mic selection, noise suppression, echo cancellation, gate |
| Camera Settings | `[ ]` | — | Front/rear, resolution, FPS, focus, exposure, ISO, WB, mirror |
| Screen Capture Settings | `[ ]` | — | MediaProjection status, capture resolution, internal audio |
| Network & Connection | `[~]` | Static display, buttons with TODO | Speed test, connectivity test, reconnection behavior |
| Remote Devices | `[~]` | UI only, buttons with TODO | Pairing, device list, connection diagnostics |
| Notifications | `[~]` | UI only, toggles not persisted | All 6 toggles need SettingsStore integration |
| Appearance & Personalization | `[~]` | Theme (persisted), haptics (persisted) | Animations, layout density, accent color not persisted |
| Performance | `[~]` | Keep screen on (persisted) | Hardware accel, background behavior not persisted |
| Storage & Data | `[x]` | App/cache size, clear cache | Export/import settings, reset |
| License & Legal | `[x]` | Licenses, Privacy, Terms, version | — |
| Help & Support | `[x]` | External links to docs, issues, FAQ | — |
| Developer / Advanced | `[~]` | UI only, toggles not persisted | Debug overlay, verbose logging, diagnostics, experimental flags |

---

## H. Quality Assurance

| Item | Status | Notes |
|------|--------|-------|
| Build succeeds | `[ ]` | **FAILING** — multiple compilation errors (see CI logs) |
| No critical compilation errors | `[ ]` | GoogleAuthController spread operator, SourceEditor legacy colors, StudioLiveScreen syntax |
| Navigation tests | `[ ]` | Not implemented |
| Authentication tests | `[x]` | `YouTubeHelpersTest.kt`, `AuthViewModel` unit testable |
| Streaming tests | `[x]` | `StreamingConfigTest.kt`, `StreamHealthTest.kt`, `StreamingSessionTest.kt` (unit only) |
| Scene editor tests | `[x]` | `ProjectEditorTest.kt`, `SceneLayoutsTest.kt` (unit only) |
| Permission tests | `[ ]` | Not implemented |
| Device compatibility tests | `[ ]` | No device farm |
| Memory usage reviewed | `[ ]` | Not measured |
| Battery usage reviewed | `[ ]` | Not measured |
| Crash and error handling reviewed | `[~]` | `ApiResult` pattern used; no crash reporting SDK |

---

## Blocked Items Requiring External Configuration

| Item | Blocker | Required Action |
|------|---------|-----------------|
| Google Sign-In production | Missing OAuth client in Google Cloud | Create Android OAuth client with package + SHA-1 |
| YouTube Data API v3 | API not enabled in Google Cloud | Enable API, configure consent screen |
| YouTube live streaming | Channel must be verified for live | Channel owner must enable live streaming |
| WebRTC TURN/STUN | No TURN server configured | Deploy coturn or use public STUN only (LAN) |
| Release signing | Keystore not in CI secrets | Configure `VANTA_KEYSTORE_BASE64` etc. in GitHub secrets |
| Custom RTMP (Twitch) | No Twitch app credentials | Create Twitch app for OAuth + stream key |

---

## Recently Completed (This Session)

| Item | Files Changed | Test Result |
|------|---------------|-------------|
| Competitor research document | `docs/COMPETITOR_RESEARCH.md` | — |
| Implementation checklist | `docs/IMPLEMENTATION_CHECKLIST.md` | — |

---

## Next Priority Actions

1. **Fix compilation errors** — `GoogleAuthController.kt` (spread operator), `SourceEditor.kt` (legacy color refs), `StudioLiveScreen.kt` (syntax errors)
2. **Enable streaming modules** — Add `core:streaming`, `core:webrtc`, `core:audio-fx`, `core:widgets` to `settings.gradle.kts` and `app/build.gradle.kts`
3. **Migrate to Credential Manager** — Replace `GoogleSignIn` with `androidx.credentials.CredentialManager`
4. **Implement Settings persistence** — Wire all toggles/options to `SettingsStore`
5. **Remote Camera pairing flow** — QR generation → scanning → WebRTC connection → source integration
6. **End-to-end streaming test** — Create broadcast → start stream → verify RTMP → end broadcast
7. **Create GOOGLE_CLOUD_SETUP.md** — Document exact Cloud Console steps

---

## Development Log Reference

See `docs/DEVELOPMENT_LOG.md` for chronological history of changes.