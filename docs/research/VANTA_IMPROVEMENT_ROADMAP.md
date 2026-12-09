# VANTA Live — Improvement Roadmap

**Companion to:** [`COMPETITOR_INTELLIGENCE.md`](./COMPETITOR_INTELLIGENCE.md)
**Last Updated:** December 2026
**Status:** Living document — reprioritise after every research cycle and release.

This roadmap turns competitor findings into an ordered, shippable plan. It is
deliberately conservative: **V1 ships as a local screen recorder first**. Anything
that requires network infrastructure or unverified runtime behaviour is gated
behind a done-definition, not a date.

Priority legend:

- **P0 — Stability & Play readiness.** Must be true before any Play submission.
- **P1 — Competitive parity.** What reviewers expect from a "streaming studio".
- **P2 — Differentiation.** What makes VANTA the obvious pick over PRISM/Streamlabs.
- **P3 — Polish.** Quality-of-life once the core is trusted.

Confidence tags: `[confirmed]` = multiple independent sources or official docs;
`[anecdotal]` = community reports, not reproduced by us.

---

## P0 — Stability & Play readiness

| # | Item | Why | Done when |
|---|------|-----|-----------|
| P0-1 | Green CI on every push (test + debug APK + release AAB) | The release path must never be red | Workflow passes on `main`; artifacts downloadable |
| P0-2 | Recorder start/stop guards, pause/resume, discard | MediaProjection is easy to wedge; a stuck session looks like data loss | Stress test: 20 start/stop cycles, 5 pause/resume, projection revoked mid-recording → file still finalises |
| P0-3 | Audio A/V sync contract | Both competitors' #1 complaint `[confirmed]` | Audio and video PTS single clock; lip-sync drift < 1 frame over 10 min |
| P0-4 | Internal-audio honesty | PRISM's internal capture broke on Android 14+ `[confirmed]` | If `AudioPlaybackCapture` yields silence, show the documented "app blocks capture" state instead of a fake meter |
| P0-5 | Storage failure handling | Full disk / revoked URI must not crash | Recording aborts cleanly, partial file removed, user told why |
| P0-6 | Hosted privacy policy URL | Play requires a public, non-blob URL | `docs/PRIVACY.md` rendered at a stable HTTPS page and linked in Play Console |
| P0-7 | Release signing secrets | Unsigned bundles cannot be uploaded | `VANTA_KEYSTORE_BASE64` + passwords in CI; versioned AAB produced |
| P0-8 | Data safety + content rating forms | Blocks publishing otherwise | Declared "no data collected, on-device only"; rating questionnaire complete |
| P0-9 | Store listing graphics | Blocks publishing otherwise | Icon, feature graphic, ≥4 phone screenshots, short/full description |

**P0 exit gate:** install the release AAB on a 4 GB Android phone, record 3
clips (mic, internal audio, muted), verify MediaStore entries and delete flow.
No Play submission until this passes.

---

## P1 — Competitive parity (table stakes)

| # | Item | Competitor baseline | Build note |
|---|------|---------------------|------------|
| P1-1 | Real RTMP ingest (single destination) | PRISM Basic 1 channel, Streamlabs Starter 1 | Finish `:core:streaming` FLV + AMF0 + RTMP handshake; health events surfaced in Studio |
| P1-2 | Stream health HUD (bitrate, dropped frames, RTT, buffer) | Both show basic health | Reuse `StreamingHealth`; never show simulated numbers |
| P1-3 | Camera source (front/rear, PIP, mirror) | Both | CameraX → encoder surface; honest "not on this device" fallback |
| P1-4 | Multistream to N RTMP targets | Paywalled by both | One encoded stream fanned out to N sockets; **free** |
| P1-5 | Persistent scene/source state | Streamlabs loses sources on restart `[anecdotal]` | Atomic JSON already present — verify migration + crash recovery |
| P1-6 | Chat overlay (read) | Both aggregate Twitch/YT | Read-only first; requires network permission + privacy policy update |
| P1-7 | Alerts / event widget | Both | Local-triggered alert box first; cloud events later |
| P1-8 | Internal audio capture with graceful fallback | Broken on PRISM 14+ `[confirmed]` | `AudioPlaybackCapture` + per-app "capture blocked" detection |

**P1 exit gate:** one continuous 30-minute 720p30 stream to a private RTMP
endpoint with mic + internal audio, no desync, no drop, reconnect after Wi-Fi
blip within 10 s.

---

## P2 — Differentiation

| # | Item | Competitor gap | Build note |
|---|------|----------------|------------|
| P2-1 | Floating control bubble (private HUD) | Streamlabs has none `[confirmed]`; PRISM's is captured unless `FLAG_SECURE` | `FLAG_SECURE` overlay window with mute/scene/stop; verify it is excluded from MediaProjection on API 29–36 |
| P2-2 | WebRTC remote camera (guest phone) | Both paywall/limit guests | Real signalling + QR that encodes an actual session token — **never a decorative QR** |
| P2-3 | Stream delay buffer | Streamlabs missing `[anecdotal]` | Ring buffer before egress; user-configurable 0–30 s |
| P2-4 | Reconnect without ending the scene | Both drop the stream `[confirmed]` | Exponential backoff, resume same encoder, surface "reconnecting" not "failed" |
| P2-5 | Thermal-aware adaptive bitrate | Both drain battery `[anecdotal]` | Step bitrate down on `PowerManager` thermal status; step back up when cool |
| P2-6 | No watermark, no account, no ads | Both monetise these | Keep as an explicit product promise in listing |
| P2-7 | Local-only mode is a feature, not a limitation | Competitors are cloud-tied | "Private by default" messaging + verifiable no-INTERNET V1 build |

---

## P3 — Polish

| # | Item | Note |
|---|------|------|
| P3-1 | Landscape Studio / editor two-pane layout | Already stubbed in scene editor; finish and test on small phones |
| P3-2 | Haptics on record start/stop and scene switch | Subtle, respect system haptics setting |
| P3-3 | Recording thumbnails in Library | Decode first frame off main thread, cache |
| P3-4 | Export/share presets (720p/1080p, trim) | Trim is the most requested local feature |
| P3-5 | Accessibility pass | TalkBack labels, contrast, ≥48 dp targets, reduced motion |
| P3-6 | Localisation scaffold | Extract strings; start with EN + FR |
| P3-7 | On-device diagnostics report (copyable) | Encoder capabilities, session log; no telemetry upload |

---

## Sequencing rule

Do **not** start a P1 item while a P0 item is red. Do **not** start a P2 item
while the P1 exit gate has not passed on a real device. This keeps the Play
listing honest and prevents "skeleton features" from shipping as if they work.

## Known constraints

- No physical device or emulator in the build environment: runtime bugs are
  found by testers, so every risky change needs a clear rollback path.
- No image-generation credits: all brand assets remain code/vector-generated.
- WebRTC must use `com.infobip:google-webrtc` (Google's artefact is not on
  `google()`/`mavenCentral()`).
- V2 modules (`:core:streaming`, `:core:webrtc`, `:core:widgets`,
  `:core:audio-fx`, `:app:streaming`, `:app:remote`) are **excluded from the
  build** until they compile and pass tests in isolation. See `docs/V2_PLAN.md`.
