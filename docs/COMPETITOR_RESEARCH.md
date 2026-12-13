# VANTA Live — Competitor Research

**Date:** 2025-01-13  
**Status:** Initial research — to be updated continuously

---

## 1. PRISM Live Studio

**Official Site:** https://prismlive.com  
**Guide:** https://guide.prismlive.com/mobile/overview  
**FAQ:** https://m.prismlive.com/en_us/faq/faq.html?app=mapp

### Key Features

| Feature | Description | VANTA Live Gap |
|---------|-------------|----------------|
| **Multi-mode** | Connect / Live / Video / Photo modes before starting | VANTA is live-only (correct) |
| **Camera-Live** | Device camera streaming with filters, beauty | Partial — camera source exists but not fully wired |
| **Screen-Live** | Device screen capture with MediaProjection | Implemented in recording but not streaming |
| **VTubing-Live** | 2D/3D avatar with mocopi motion capture | Not implemented |
| **ScreenCast Scene Editor** | Dedicated scene editor for screen capture mode | **Exists** — SceneEditorBody.kt is functional |
| **Mobile Connect Source** | Use phone as webcam/screen source for PC app | **Partial** — RemoteCameraSource exists in core/webrtc |
| **Remote Camera** | Pair second phone as wireless camera (PRISM Lens) | **Partial** — UI exists, WebRTC core exists, not wired |
| **Remote Control** | Second phone controls main streaming device | **Partial** — UI in settings, not implemented |
| **Scene transitions** | Cut, fade, slide between scenes | Not implemented |
| **Overlays.uno integration** | Scoreboards, widgets via overlays.uno | Not implemented |
| **Multi-stream** | Simultaneous YouTube, Twitch, Facebook | Not implemented |
| **Collab Cam equivalent** | Guest camera via link | Not implemented |

### UI/UX Patterns

- **Bottom tab bar** with 4 modes (Connect, Live, Video, Photo) — VANTA uses 4 tabs (Settings, Profile, Scenes, Studio)
- **Scene editor** opens as full-screen with stage preview + layer list + transform panel
- **QR-based pairing** for remote camera and remote control
- **Portrait/landscape** aspect ratio selector on scenes screen
- **Live indicator** prominent red "LIVE" pill in top bar

### Technical Notes

- WebRTC for device-to-device communication
- QR code pairing with session tokens
- Local network discovery preferred, relay for remote
- Camera selection (front/rear) on guest device

---

## 2. Streamlabs Mobile

**Official Site:** https://streamlabs.com/mobile-app  
**Guide:** https://streamlabs.com/content-hub/streaming/mobile

### Key Features

| Feature | Description | VANTA Live Gap |
|---------|-------------|----------------|
| **Multi-platform** | YouTube, Twitch, Facebook, Kick, TikTok | YouTube only |
| **Scenes with widgets** | Alerts, chat, labels, images, browser sources | Basic sources only (text, image, color, shape) |
| **Collab Cam** | Secondary camera via phone (guest link) | **Partial** — Remote Camera planned |
| **Scene editor** | Drag-drop layers, resize, crop, lock | **Exists** — SceneEditorBody.kt |
| **Audio mixer** | Per-source volume, mute, monitoring | **Partial** — AudioMixerCard exists |
| **Chat overlay** | Integrated live chat in scene | Not implemented |
| **Alerts** | Follower, sub, donation, bits alerts | Not implemented |
| **Themes** | Pre-built overlay themes | Not implemented |
| **Multistream** | Restream.io integration | Not implemented |
| **Profile system** | Up to 10 stream profiles | Not implemented |

### UI/UX Patterns

- **Scene selector** horizontal carousel at bottom
- **Widget library** modal with categories (Alerts, Chat, Media, etc.)
- **Per-source property panel** slides up from bottom
- **Go Live** prominent gradient button with platform icons
- **Settings** organized by: Stream, Output, Video, Audio, Camera, Advanced

### Technical Notes

- WebSocket for chat/alerts
- RTMP output to multiple platforms via Restream
- Browser source for widgets (WebView)
- Collab Cam uses WebRTC data channels

---

## 3. OBS Studio (Desktop) + Mobile Remotes

**Official Site:** https://obsproject.com  
**Mobile Remotes:** Tally, Control OBS, OBS Blade, CTD Live

### Key Features Relevant to Mobile

| Feature | Description | VANTA Live Gap |
|---------|-------------|----------------|
| **Scene system** | Unlimited scenes, nested scenes, scene transitions | Flat scene list, no transitions |
| **Sources** | Window capture, game capture, browser, media, VLC, text, image, color, audio | Limited subset |
| **Audio mixer** | Per-track volume, mute, sync offset, filters (gate, compressor, noise suppression) | Basic mixer, no filters |
| **Studio Mode** | Preview + Program with transition | Not implemented |
| **Replay Buffer** | Instant replay of last N seconds | Not implemented |
| **Remote control** | WebSocket API (obs-websocket) for mobile apps | Not implemented |

### Mobile Remote Apps (Tally, Control OBS, OBS Blade)

- **Scene switching** with live preview thumbnails
- **Audio mixer** with faders and mute buttons
- **Source visibility/lock** toggles
- **Hotkeys/macros** for complex actions
- **Connection** via WebSocket (obs-websocket) over LAN
- **Authentication** via password or token

---

## 4. CameraFi Live

**Official Site:** https://live.camerafi.com  
**Play Store:** com.vaultmicro.camerafi.live

### Key Features

| Feature | Description | VANTA Live Gap |
|---------|-------------|----------------|
| **External cameras** | USB/HDMI cameras via UVC, RTSP, NDI | Not implemented |
| **Multi-platform** | YouTube, Twitch, Facebook, RTMP custom | YouTube only |
| **Video settings** | Resolution up to 4K, bitrate up to 30 Mbps, HEVC | 1080p max, H.264 only |
| **Audio** | AAC, Opus, external mic, Bluetooth mic | AAC only, basic gain |
| **Camera controls** | Zoom, focus, exposure, ISO, white balance | Not implemented |
| **Chroma key** | Green screen background removal | Not implemented |
| **Image overlay** | Logo, watermark, custom images | Basic image source |
| **Text overlay** | Scrolling text, countdown, timer | Basic text source |
| **RTMP custom** | Server URL + stream key | Not implemented |
| **SRT protocol** | Secure Reliable Transport | Not implemented |

### UI/UX Patterns

- **Main screen** shows camera preview with overlay controls
- **Settings modal** with tabs: Video, Audio, Stream, Camera, Overlay
- **Go Live** button prominent at bottom
- **Connection status** indicator with bitrate/FPS

---

## 5. Larix Broadcaster

**Official Site:** https://softvelum.com/larix/  
**Play Store:** com.wmspanel.larix_broadcaster

### Key Features

| Feature | Description | VANTA Live Gap |
|---------|-------------|----------------|
| **Protocols** | SRT, RTMP/RTMPS, WebRTC/WHIP, NDI HX2, RTSP, RIST, Zixi | RTMP only |
| **Codecs** | H.264, H.265/HEVC, VP8, VP9 | H.264 only |
| **Audio** | AAC, Opus, FLAC, PCM | AAC only |
| **Multi-output** | Simultaneous streaming to multiple endpoints | Single output |
| **Hardware encoding** | MediaCodec with fallback | Implemented |
| **Network** | Adaptive bitrate, reconnection, bonding | Basic reconnection |
| **Overlay** | Timestamp, GPS, custom text/logo | Not implemented |
| **Recording** | Local MP4 + streaming | Implemented (separate) |

### Technical Notes

- Professional-grade, minimal UI
- Focus on protocol support and reliability
- No scene system — single camera source
- Used as backend by other apps

---

## 6. StreamChamp

**Official Site:** https://streamchamp.com (if exists — researching)

*Limited public documentation. Need to investigate further.*

---

## Summary Comparison Matrix

| Feature | VANTA Live | PRISM | Streamlabs | CameraFi | Larix | OBS (Desktop) |
|---------|------------|-------|------------|----------|-------|---------------|
| **Scene System** | ✅ Full | ✅ Full | ✅ Full | ❌ None | ❌ None | ✅ Advanced |
| **Scene Editor** | ✅ Drag/resize/layers | ✅ Full | ✅ Full | ❌ | ❌ | ✅ |
| **Camera Source** | ✅ Planned | ✅ Native | ✅ Native | ✅ Native + USB | ✅ Native | ✅ |
| **Screen Capture** | ✅ Recording only | ✅ Live | ✅ Live | ✅ Live | ✅ Live | ✅ |
| **Remote Camera** | 🔄 Partial (WebRTC core) | ✅ PRISM Lens | ✅ Collab Cam | ❌ | ❌ | 🔄 WebSocket |
| **Remote Control** | 🔄 Partial (UI only) | ✅ Full | ❌ | ❌ | ❌ | ✅ obs-websocket |
| **Multi-platform** | YouTube only | YouTube/Twitch/FB | All + Restream | YT/Twitch/FB/RTMP | All protocols | All |
| **Custom RTMP** | ❌ | ❌ | Via Restream | ✅ | ✅ | ✅ |
| **Audio Mixer** | ✅ Basic | ✅ Per-source | ✅ Per-source + filters | Basic | Basic | ✅ Advanced |
| **Widgets/Alerts** | ❌ | ❌ (overlays.uno) | ✅ Native | ❌ | ❌ | ✅ Browser source |
| **Chat Overlay** | ❌ | ❌ | ✅ Native | ❌ | ❌ | ✅ Browser source |
| **VTuber/Avatar** | ❌ | ✅ 2D/3D | ✅ VTuber mode | ❌ | ❌ | ✅ Plugins |
| **Scene Transitions** | ❌ | ✅ Cut/Fade/Slide | ✅ Cut/Fade | ❌ | ❌ | ✅ Stinger/etc |
| **Studio Mode** | ❌ | ❌ | ❌ | ❌ | ❌ | ✅ |
| **QR Pairing** | 🔄 Planned | ✅ Native | ✅ Collab Cam | ❌ | ❌ | ❌ |
| **HEVC/H.265** | ❌ | ❌ | ❌ | ✅ | ✅ | ✅ |
| **SRT Protocol** | ❌ | ❌ | ❌ | ❌ | ✅ | ✅ |

---

## Priority Gaps for VANTA Live

### P0 — Critical (Blocking Core Functionality)
1. **Google Credential Manager migration** — Current auth uses deprecated GoogleSignIn API
2. **Streaming engine enablement** — core:streaming, core:webrtc, core:audio-fx disabled
3. **RTMP output working** — StreamingSession → StreamingEngine → RtmpClient pipeline
4. **YouTube broadcast lifecycle** — create/bind/start/end working end-to-end

### P1 — Important (Core Features Incomplete)
5. **Remote Camera pairing UI** — QR generation, scanning, connection flow
6. **Remote Control pairing UI** — QR generation, command deck
7. **Custom RTMP destinations** — Twitch, Kick, Restream support
8. **Scene transitions** — Cut/fade between scenes
9. **Settings persistence** — Many toggles don't save to SettingsStore
9. **Widget system** — Chat overlay, alerts, counters (core:widgets exists but disabled)
10. **Camera controls** — Zoom, focus, exposure, torch

### P2 — Quality (Polish & Advanced)
11. **Multi-stream (Restream)** — Simultaneous YouTube + Twitch
12. **HEVC/H.265 encoding** — For supported devices
13. **SRT protocol** — For reliable contribution
14. **Scene collections/profiles** — Save/load scene sets
15. **VTuber avatar support** — 2D PNGTuber, 3D VRM
16. **Browser source** — WebView-based overlays
17. **Chroma key** — Green screen removal
18. **Advanced audio filters** — Noise gate, compressor, limiter (core:audio-fx exists)

### P3 — Experimental
19. **NDI support** — Local network video
20. **AI background removal** — Without green screen
21. **Auto-scene switching** — Based on audio/game detection

---

## Sources

1. PRISM Live Studio Guide: https://guide.prismlive.com/mobile/overview
2. PRISM Screencast Scene Editor: https://guide.prismlive.com/mobile/guides/features/screencast/using-screencast
3. PRISM Mobile Connect: https://guide.prismlive.com/desktop/guides/sources/mobile-connect-source
4. PRISM Remote Control: https://guide.prismlive.com/mobile/guides/features/remote-control/using-remote-control-for-another-prism-app
5. Streamlabs Mobile: https://streamlabs.com/mobile-app
6. Streamlabs Scenes: https://streamlabs.com/content-hub/post/how-to-use-scenes-streamlabs-mobile-app
7. Streamlabs Collab Cam: https://support.streamlabs.com/hc/en-us/articles/27582932182939-Collab-Cam-for-Streamlabs-Mobile-Guide
8. CameraFi Live: https://live.camerafi.com
9. Larix Broadcaster: https://softvelum.com/larix/android/
10. OBS Studio: https://obsproject.com
11. obs-websocket: https://github.com/obsproject/obs-websocket