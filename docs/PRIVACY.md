# VANTA Live — Privacy Policy

**Effective date: 13 December 2026**
**App: VANTA Live (`com.vanta.live`)**
**Developer: VANTA Live**

VANTA Live is an Android livestreaming studio. V2 connects to your YouTube
channel so you can create and manage broadcasts. This policy explains what the
app accesses, where your content is stored, and what never leaves your device.

## Summary

- Signing in with Google is required to connect a YouTube channel.
- VANTA uses only the YouTube scopes needed to read your channel and manage
  your own broadcasts.
- OAuth access tokens are short-lived and held in memory only — never written
  to disk.
- The app contains no analytics, telemetry, advertising or crash-reporting SDK.
- Scenes, app settings and your broadcast list stay on your device.

## 1. What the app accesses

| Access | When | Purpose |
| --- | --- | --- |
| Google account & basic profile | Only when you tap Login and complete Google Sign-In | Identifies your account so VANTA can request YouTube access |
| YouTube channel data | After you authorise the YouTube scopes | Shows your channel name, avatar, subscriber count and your broadcasts |
| YouTube broadcast management | Only when you create or end a livestream in VANTA | Creates a YouTube liveBroadcast/liveStream pair and transitions it to complete |
| YouTube Analytics | Only when the dashboard requests livestream statistics | Reads views/subscribers for attributable broadcasts where the API allows it |
| Camera & microphone | Only when you grant permission and enable them for a stream | Captures the audio/video you choose to broadcast |
| Photos you pick | Only when you choose an image for a scene | The image is copied into VANTA's private app storage so the scene survives a restart |
| Notifications | Android 13+ | Shows foreground-service and live-status notifications |

Google Sign-In is provided by Google Play services. The permissions you grant
are shown on Google's consent screen, and you can revoke them at any time at
<https://myaccount.google.com/permissions>.

## 2. Storage and retention

- **Google account metadata:** the account email and channel id are stored in
  VANTA's private app storage so the app can restore your session. No password
  is ever seen or stored.
- **OAuth access tokens:** requested per session and held in memory only. They
  are never written to disk, logs or backups, and expire automatically.
- **Broadcast list:** a small local index of broadcasts created through VANTA
  (id, title, date, scene) is stored in private app storage to power your
  history and honest attribution.
- **Scenes, sources and settings:** stored as JSON in VANTA's private app
  storage. Imported scene images are copied into private app storage.
- **Deletion:** signing out removes the stored account metadata and local
  broadcast index. Uninstalling VANTA removes its private scenes, settings and
  index. YouTube content is managed on YouTube and is not deleted by
  uninstalling.

## 3. What is never collected

- No analytics, usage tracking, advertising ID or crash reports.
- No passwords or OAuth client secrets.
- No remote backups of your scenes or settings.
- No selling or sharing of personal data.
- No access to contacts, location, calendars, SMS or call logs.
- No reading of other channels' private data — YouTube access is limited to
  your own channel.

VANTA Live sets `android:allowBackup="false"`, so Android does not back up its
private scene, account and broadcast data.

## 4. Permissions explained

- `INTERNET` / `ACCESS_NETWORK_STATE` — talk to Google Sign-In and the YouTube
  APIs.
- `RECORD_AUDIO` — capture the microphone when you enable it for a stream.
- `CAMERA` — capture video when you enable the camera for a stream.
- `POST_NOTIFICATIONS` — display foreground-service and live-status
  notifications.
- `FOREGROUND_SERVICE` — keep an active broadcast alive if you switch apps.

Camera and microphone access are runtime permissions. YouTube access is granted
through Google's OAuth consent screen and can be revoked independently.

## 5. Children

VANTA Live is a general-audience content-creation tool and is not directed at
children under 13. YouTube itself requires users to be at least 13 (or the
minimum age in their country). The app does not knowingly collect personal
information from children.

## 6. Changes

This policy is updated whenever a release changes what data the app handles. V2
adds Google Sign-In and the YouTube APIs described above. Significant changes
will be reflected here before the release ships.

## 7. Contact

Questions or requests: open an issue at
<https://github.com/Llen0ir3Dev/vanta-live/issues>.
