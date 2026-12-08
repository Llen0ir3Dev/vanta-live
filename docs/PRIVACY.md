# VANTA Live — Privacy Policy

**Effective date: 8 December 2026**
**App: VANTA Live (`com.vanta.live`)**
**Developer: VANTA Live**

VANTA Live is a local screen-recording studio for Android. This policy explains
what the app accesses, where your content is stored, and what never leaves your
device.

## Summary

- VANTA Live works offline.
- The app does not require an account.
- The app contains no analytics, telemetry, advertising or crash-reporting SDK.
- The V1 build declares **no `INTERNET` permission**. It cannot upload anything.
- Recordings, scenes, images and settings stay on your device.

## 1. What the app accesses

| Access | When | Purpose |
| --- | --- | --- |
| Screen capture (MediaProjection) | Only after Android displays its consent dialog and you approve it, and only while you record | Encodes your screen into the local MP4 |
| Microphone (`RECORD_AUDIO`) | Only when the microphone source is selected and you grant the permission | Adds a voice/mic track and drives the live input meter |
| Internal audio (playback capture) | Only when system audio is selected and you record | Adds audio from apps that allow playback capture |
| Notifications (`POST_NOTIFICATIONS`) | Android 13+ | Shows the required foreground-service notification and recording controls |
| Photos you pick | Only when you choose an image for a scene | The image is copied into VANTA's private app storage so the scene survives a restart |

Android always shows a system consent dialog before screen capture begins. You
can stop a recording at any time from VANTA, the notification, or Android's
screen-capture indicator.

## 2. Storage and retention

- **Recordings:** MP4 files are written to `Movies/VANTA Live` through Android
  MediaStore, so they also appear in your gallery. They remain on your device
  until you delete them.
- **Recording index:** filenames, URIs, sizes and durations are stored in
  VANTA's private app storage so the Library can list your clips.
- **Scenes, sources and settings:** stored as JSON in VANTA's private app
  storage. Imported scene images are copied into private app storage.
- **Deletion:** deleting a clip in Library removes the MediaStore item (and the
  gallery file) plus its index entry. Uninstalling VANTA removes its private
  scenes, settings and index. MP4 files already in your gallery are not deleted
  by uninstalling.

## 3. What is never collected

- No account, name, email or phone number.
- No analytics, usage tracking, advertising ID or crash reports.
- No uploads, cloud processing or remote backups.
- No selling or sharing of personal data.
- No access to contacts, location, calendars, SMS or call logs.

VANTA Live does not request the `INTERNET` permission in V1. The app has
`android:allowBackup="false"`, so Android does not back up its private scene and
recording data.

## 4. Permissions explained

- `RECORD_AUDIO` — record the microphone and show a live input level.
- `POST_NOTIFICATIONS` — display the mandatory foreground-service notification
  while recording.
- `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PROJECTION`,
  `FOREGROUND_SERVICE_MICROPHONE` — keep screen capture and audio encoding alive
  if you switch apps. Android shows an ongoing notification whenever these are
  active.

Screen capture itself is authorised through Android's MediaProjection consent
dialog and is not a normal install-time permission.

## 5. Children

VANTA Live is a general-audience content-creation tool and is not directed at
children under 13. The app does not knowingly collect personal information from
anyone.

## 6. Changes

If a future version adds optional features that transmit data (for example
RTMP/WebRTC streaming or remote camera), this policy will be updated before
those features ship, and the app will ask for explicit consent where required.

## 7. Contact

Questions or requests: open an issue at
<https://github.com/Llen0ir3Dev/vanta-live/issues>.

This policy is also available inside the app under **Settings → Privacy & legal
→ Privacy**.
