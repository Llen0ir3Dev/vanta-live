# VANTA Live V2 — Streamlabs/Prism Parity Plan

**Goal:** Ship a competitive mobile streaming studio with RTMP/SRT streaming, WebRTC remote camera, advanced audio, widgets, and multi-platform support.

---

## 0. Reality Check (December 2026)

> **V1 ships first, on its own.** The V2 module skeletons exist on disk but are
> **excluded from the Gradle build** (`settings.gradle.kts`) because they do not
> yet compile cleanly or have not been validated on a device. The shipping app
> currently depends only on `:core:model` and `:core:recording`.
>
> Current module status:
>
> | Module | Code | Compiles | Runtime verified |
> |--------|------|----------|------------------|
> | `:core:model` | ✅ | ✅ | ✅ (V1) |
> | `:core:recording` | ✅ | ✅ | ⚠️ device test pending |
> | `:core:streaming` | 🚧 RTMP/FLV/AMF0 partial | ⚠️ uncommitted, not built | ❌ |
> | `:core:webrtc` | 🚧 skeletons | ❌ known errors | ❌ |
> | `:core:widgets` | 🚧 skeletons | ⚠️ not built | ❌ |
> | `:core:audio-fx` | 🚧 skeletons | ❌ known errors | ❌ |
> | `:app:streaming` | 🚧 skeletons | ⚠️ not built | ❌ |
> | `:app:remote` | 🚧 skeletons | ⚠️ not built | ❌ |
>
> **Rule:** a module is re-enabled in `settings.gradle.kts` only after it builds
> and its unit tests pass *in isolation*, then again after `:app` depends on it.
> No V2 screen is exposed in the UI until its backing module is enabled.
>
> Execution order and exit gates live in
> [`docs/research/VANTA_IMPROVEMENT_ROADMAP.md`](research/VANTA_IMPROVEMENT_ROADMAP.md).
> The earlier feature matrix below is the *target*, not current behaviour.

---

## 1. Current V1 Foundation (Reusable)

| Module | Status | Reuse Level |
|--------|--------|-------------|
| `:core:model` | Scene/Source/Project JSON, ProjectEditor | 100% |
| `:core:recording` | MediaCodec/MediaMuxer engine, AudioLevelBus | 80% (extend for streaming) |
| `:app:capture` | RecordingService, MediaProjection lifecycle | 70% (add streaming FGS type) |
| `:app:ui` | Studio, Scenes, Sources, Settings, Library | 60% (new screens needed) |
| `:app:data` | ProjectStore, RecordingsRepository, ImageStore | 90% |

**V1 gaps for V2:** No networking, no WebRTC, no RTMP, no widget system, no stream health, no chat, no cloud sync.

---

## 2. V2 Feature Matrix vs Competitors

| Feature | Streamlabs Mobile | Prism Live | VANTA V2 Target |
|---------|-------------------|------------|-----------------|
| RTMP streaming | ✅ | ✅ | ✅ **P0** |
| SRT streaming | ❌ | ✅ | ✅ **P1** |
| Multi-platform (Restream) | ✅ | ❌ | ✅ **P1** |
| WebRTC remote camera | ✅ (Mobile+Desktop) | ✅ | ✅ **P0** |
| Scene transitions (stinger, crossfade) | ✅ | ✅ | ✅ **P1** |
| Audio mixer: per-source vol/mute/monitor | ✅ | ✅ | ✅ **P0** |
| Audio filters (noise gate, compressor, VST) | ✅ (basic) | ✅ | ✅ **P1** |
| Browser source / media source | ✅ | ✅ | ✅ **P1** |
| Stream widgets (alerts, chat, goals) | ✅ | ❌ | ✅ **P1** |
| In-app chat viewer | ✅ | ❌ | ✅ **P1** |
| Stream health (bitrate, dropped frames, RTT) | ✅ | ✅ | ✅ **P0** |
| Simultaneous record + stream | ✅ | ✅ | ✅ **P0** |
| Portrait/landscape canvas | ✅ | ✅ | ✅ **P0** |
| Guest invite (QR/PIN) | ✅ | ✅ | ✅ **P0** |
| Virtual camera output | ❌ | ✅ | ✅ **P2** |
| Cloud scene sync | ✅ | ❌ | ✅ **P2** |
| Stream markers / clips | ✅ | ❌ | ✅ **P2** |

---

## 3. Architecture — New Modules

```
:core:streaming          # RTMP/SRT client, stream health, connection mgmt
:core:webrtc             # WebRTC signaling, peer connection, data channels
:core:widgets            # Widget runtime (alerts, chat, events), overlay composable
:core:audio-fx           # Noise gate, compressor, limiter, EQ (pure Kotlin/JNI)
:app:streaming           # StreamService (FGS type: mediaProjection|microphone|dataSync)
:app:remote              # Remote camera pairing, guest management
:app:widgets             # Widget library UI, editor, preview
:app:chat                # Chat integration (IRC/WebSocket for Twitch/YouTube/TikTok)
:app:cloud               # Optional: scene/settings backup (encrypted, user-hosted)
```

**Dependency graph:**
```
:app → :core:streaming, :core:webrtc, :core:widgets, :core:audio-fx
     → :app:streaming, :app:remote, :app:widgets, :app:chat
:core:recording → extended with "streaming mode" (dual output)
```

---

## 4. Milestones

### M1 — RTMP Streaming Core (4-6 weeks)
- [ ] `:core:streaming` — RTMP client (librtmp or pure Kotlin), FLV muxer, adaptive bitrate
- [ ] `:app:streaming` — StreamService with `FOREGROUND_SERVICE_DATA_SYNC` + mediaProjection|microphone
- [ ] Stream key/profile management in Settings
- [ ] Stream health HUD (bitrate, fps, dropped frames, RTT, connection state)
- [ ] Simultaneous local recording + streaming (tee muxer or dual pipeline)
- [ ] Stream start/stop from Studio transport, notification actions

### M2 — WebRTC Remote Camera (3-4 weeks)
- [ ] `:core:webrtc` — Signaling (WebSocket), PeerConnection, data channel for control
- [ ] `:app:remote` — Pairing flow: host generates QR/PIN, guest scans/enters
- [ ] Guest app (separate minimal APK or same app in "guest mode")
- [ ] Camera selection (front/back), resolution/bitrate negotiation
- [ ] Remote camera as a scene source (SurfaceView/TextureView in Compose)
- [ ] Audio from guest mixed into program

### M3 — Advanced Audio & Transitions (3-4 weeks)
- [ ] `:core:audio-fx` — Noise gate, compressor, limiter, 3-band EQ (RNNoise or WebRTC AECM optional)
- [ ] Per-source audio routing (monitor, stream-only, record-only, mute)
- [ ] Scene transitions: crossfade, stinger (video + audio), cut
- [ ] Transition preview in Scene Editor

### M4 — Widgets & Chat (4-5 weeks)
- [ ] `:core:widgets` — Widget manifest, sandboxed JS/WASM runtime (QuickJS) or native Compose widgets
- [ ] Alert box (follower, sub, donation), Event list, Chat overlay, Goal bar
- [ ] Widget editor in Sources screen (position, size, styling)
- [ ] `:app:chat` — Twitch IRC, YouTube Live Chat, TikTok WebSocket
- [ ] Chat moderation (timeout, ban, delete) from app

### M5 — Multi-Platform & Polish (3-4 weeks)
- [ ] Restream.io / custom multi-RTMP support
- [ ] SRT listener/caller mode
- [ ] Stream markers, clip creation (last 30s)
- [ ] Virtual camera (V4L2 loopback via MediaProjection + Surface)
- [ ] Cloud sync (encrypted, user-provided WebDAV/S3)
- [ ] Accessibility, large fonts, TalkBack, 48dp targets everywhere

---

## 5. Technical Decisions

| Area | Decision | Rationale |
|------|----------|-----------|
| RTMP client | Pure Kotlin (no NDK) or `librtmp` via JNI | Pure Kotlin = easier CI, no native crashes; librtmp = battle-tested. Start pure, fallback to JNI if needed. |
| FLV muxer | Extend `MuxerController` | Reuse existing MP4 muxer patterns |
| WebRTC | `org.webrtc:google-webrtc:1.0.+`, custom signaling | Standard, maintained by Google |
| Signaling server | User-hosted (WebSocket) or hosted VANTA relay | No vendor lock-in; V1 is offline-first |
| Widget runtime | Native Compose widgets first; QuickJS later | Performance, no JS engine bloat |
| Audio FX | WebRTC APM (noise suppression, AEC) + custom KV | APM is battle-tested, Apache-2.0 |
| Streaming FGS | `FOREGROUND_SERVICE_DATA_SYNC` + existing types | Android 14+ requires correct type |
| Simultaneous rec+stream | Dual muxer (MP4 + FLV) or tee | Dual muxer = simpler, independent bitrates |
| Min SDK | Keep 29 (Android 10) | 4 GB devices still on API 29/30 |

---

## 6. CI / Build Changes

- New modules need `build.gradle.kts` with same toolchain
- Add `org.webrtc:google-webrtc` (≈8 MB) — monitor APK size
- CI: add WebRTC license to `THIRD_PARTY_NOTICES.md`
- Consider `minifyEnabled=true` + R8 for release to offset WebRTC size
- Version bump: `VANTA_VERSION_CODE=2`, `VANTA_VERSION_NAME=2.0.0-beta1`

---

## 7. Privacy & Compliance (V2 Additions)

| Feature | Data | Consent |
|---------|------|---------|
| RTMP streaming | Stream key, server URL | Explicit per-platform login |
| WebRTC | IP, SDP, ICE candidates | Pairing QR/PIN = explicit |
| Chat | OAuth tokens, messages | OAuth flow per platform |
| Widgets (3rd party) | Optional network | Opt-in per widget |
| Cloud sync | Encrypted scenes/settings | Explicit enable + user-hosted |

**V2 still:** No analytics, no forced account, no VANTA-hosted tracking. All network traffic is user-initiated and transparent.

---

## 8. Immediate Next Steps (This Week)

1. **Create module skeletons**: `:core:streaming`, `:core:webrtc`, `:core:widgets`, `:core:audio-fx`
2. **Add WebRTC dependency** and verify CI builds
3. **RTMP client spike**: Minimal FLV muxer + TCP socket → test against local nginx-rtmp
4. **StreamService skeleton**: FGS with `DATA_SYNC` type, notification with stream health
5. **Update VantaApp**: Add "Stream" tab, stream preview in Studio
6. **Settings**: Stream profiles (Twitch, YouTube, TikTok, Custom RTMP/SRT)

---

## 9. Staffing (Multi-Agent)

| Agent | Scope |
|-------|-------|
| `streaming-core` | `:core:streaming` (RTMP, FLV, adaptive bitrate, health) |
| `streaming-app` | `:app:streaming` (StreamService, Studio integration, notification) |
| `webrtc-core` | `:core:webrtc` (signaling, PeerConnection, data channel) |
| `webrtc-app` | `:app:remote` (pairing UI, guest mode, remote source) |
| `audio-fx` | `:core:audio-fx` (noise gate, compressor, EQ, APM integration) |
| `widgets` | `:core:widgets` + `:app:widgets` (runtime, editor, built-in widgets) |
| `chat` | `:app:chat` (Twitch/YouTube/TikTok, moderation) |
| `transitions` | Scene transitions in `:core:model` + Scene Editor |

---

## 10. Definition of Done for V2.0 (Public Beta)

- [ ] Stable RTMP stream to Twitch/YouTube/TikTok for 60+ min
- [ ] WebRTC remote camera pairing works cross-network (STUN/TURN)
- [ ] Audio mixer with per-source controls + noise gate
- [ ] Scene transitions (cut, crossfade, stinger)
- [ ] Stream health visible in Studio + notification
- [ ] Simultaneous local MP4 recording while streaming
- [ ] No memory leaks / crashes in 2h stress test
- [ ] APK < 80 MB (with WebRTC)
- [ ] Green CI on every PR
- [ ] Play Console Internal Testing track live