# VANTA Live — Google Cloud Setup Guide

**Audience:** Developers building/releasing VANTA Live  
**Last Updated:** 2025-01-13  
**Status:** Template — fill in project-specific values

---

## Overview

VANTA Live requires a Google Cloud project with:
1. **Android OAuth 2.0 client** — for Google Sign-In on device
2. **YouTube Data API v3** — for channel info, broadcasts, live streaming
3. **Optional: Web OAuth client** — for ID token backend verification (not used currently)

---

## 1. Create Google Cloud Project

1. Open [Google Cloud Console](https://console.cloud.google.com/)
2. Create new project or select existing:
   - Project name: `VANTA Live` (or your choice)
   - Project ID: `vanta-live-prod` (globally unique)
   - Organization: (your org or "No organization")
4. Note the **Project Number** and **Project ID** — used in some API calls

---

## 2. Configure OAuth Consent Screen

1. Navigate to **APIs & Services → OAuth consent screen**
2. Choose **External** user type (unless you have Google Workspace)
3. Fill required fields:
   - **App name:** `VANTA Live`
   - **User support email:** Your developer email
   - **App logo:** (optional) 120x120 PNG
   - **App domain:** (optional) your website
   - **Authorized domains:** `vanta-live.dev` (if you own it)
   - **Developer contact email:** Your email
4. **Scopes** — Add these sensitive scopes:
   - `https://www.googleapis.com/auth/youtube`
   - `https://www.googleapis.com/auth/youtube.readonly`
   - `https://www.googleapis.com/auth/yt-analytics.readonly`
5. **Test users** — Add emails of developers/testers (required while in "Testing" mode)
6. Save and **publish to production** when ready for release (requires Google verification for sensitive scopes)

---

## 3. Create Android OAuth 2.0 Client

### Required Information

| Field | Value | Source |
|-------|-------|--------|
| **Package name** | `com.vanta.live` | `app/build.gradle.kts` → `applicationId` |
| **SHA-1 certificate fingerprint** | `XX:XX:XX:...` | See below |

### Get SHA-1 Fingerprint

**Debug keystore (auto-generated):**
```bash
keytool -list -v -keystore ~/.android/debug.keystore -alias androiddebugkey -storepass android -keypass android
```

**Release keystore (your signing key):**
```bash
keytool -list -v -keystore /path/to/release.keystore -alias your-key-alias
```

### Create Client

1. Go to **APIs & Services → Credentials**
2. Click **+ CREATE CREDENTIALS → OAuth client ID**
3. Application type: **Android**
4. Name: `VANTA Live Android`
5. Package name: `com.vanta.live`
6. SHA-1 certificate fingerprint: (paste from above)
7. Click **CREATE**
8. **Copy the Client ID** — format: `123456789-abcdef.apps.googleusercontent.com`

### Configure in VANTA Live

The Android client ID is **not** embedded in the app. The classic Google Sign-In uses package name + SHA-1 automatically.

**Optional:** If you want ID tokens for backend verification, also create a **Web application** OAuth client:
1. **+ CREATE CREDENTIALS → OAuth client ID → Web application**
2. Name: `VANTA Live Web`
3. Authorized redirect URIs: (leave empty for ID token only)
4. Copy the **Client ID** → set as `VANTA_GOOGLE_WEB_CLIENT_ID` environment variable in CI

---

## 4. Enable YouTube Data API v3

1. Go to **APIs & Services → Library**
2. Search **YouTube Data API v3**
3. Click **ENABLE**
4. Verify it appears in **Enabled APIs**

---

## 5. YouTube Channel Requirements

The Google account signing in must:
- Have a **YouTube channel** (create at youtube.com/channel_switcher)
- Have **live streaming enabled** (verify at youtube.com/features)
- Not have live streaming restrictions (copyright strikes, etc.)

---

## 6. CI/CD Environment Variables

Add these to GitHub Repository **Settings → Secrets and variables → Actions**:

### Required for Signed Release Build

| Secret Name | Description |
|-------------|-------------|
| `VANTA_KEYSTORE_BASE64` | Base64-encoded release keystore (`.jks` or `.keystore`) |
| `VANTA_STORE_PASSWORD` | Keystore password |
| `VANTA_KEY_ALIAS` | Key alias within keystore |
| `VANTA_KEY_PASSWORD` | Key password (can equal store password) |

### Optional

| Variable/Secret | Description |
|-----------------|-------------|
| `VANTA_GOOGLE_WEB_CLIENT_ID` | Web OAuth client ID for ID tokens |
| `VANTA_VERSION_CODE` | Override versionCode (integer) |
| `VANTA_VERSION_NAME` | Override versionName (string) |

---

## 7. Testing Checklist

Before releasing:

- [ ] Debug build installs and runs
- [ ] Google Sign-In shows account picker
- [ ] OAuth consent screen shows correct app name/scopes
- [ ] After sign-in: channel name, avatar, subscriber count load
- [ ] Dashboard shows "Not available" for VANTA-attributed stats (honest)
- [ ] "+ New Livestream" creates broadcast on YouTube
- [ ] Broadcast appears in YouTube Studio → Live
- [ ] RTMP URL + stream key displayed correctly
- [ ] Ending broadcast transitions to "Complete" on YouTube
- [ ] History refresh shows past broadcasts
- [ ] Sign out clears local data, returns to login screen

---

## 7. Production Authorization

For public Play Store release:

1. **OAuth consent screen** must be **Published** (not "Testing")
2. **Sensitive scopes** (YouTube) require **Google verification**:
   - Submit verification request in OAuth consent screen
   - Provide: privacy policy URL, app demo video, explanation of scope usage
   - Review takes 1-6 weeks
3. **Play Console** Data Safety form must declare:
   - Personal info: Email (authentication)
   - App functionality: YouTube channel/broadcast management
   - Data shared: Google/YouTube (for app functionality)

---

## 8. Troubleshooting

| Error | Cause | Fix |
|-------|-------|-----|
| `DEVELOPER_ERROR` (sign-in) | SHA-1 mismatch or package name wrong | Verify OAuth client matches signing cert |
| `SIGN_IN_FAILED` | YouTube API not enabled | Enable YouTube Data API v3 |
| `403 Forbidden` on channelProfile | Account has no channel | Create YouTube channel |
| `403 Forbidden` on createBroadcast | Live streaming not enabled | Enable at youtube.com/features |
| `401 Unauthorized` on API calls | Token expired/revoked | App auto-refreshes; sign out/in if stuck |
| `No channel linked` | Google account ≠ YouTube channel owner | Sign in with channel owner account |

---

## 9. Security Notes

- **Never commit** OAuth client secrets, keystore, or passwords
- **Android OAuth client** has no secret — security via package + SHA-1 binding
- **Access tokens** cached in memory only (45 min TTL), never persisted
- **Account metadata** (email, display name, channel ID) stored in app private storage
- **Sign out** clears local data + calls GoogleSignInClient.signOut()
- **Revoke access:** Users can disconnect at myaccount.google.com/permissions

---

## 10. Reference Links

- [Google Sign-In for Android](https://developers.google.com/identity/sign-in/android)
- [Credential Manager (modern replacement)](https://developer.android.com/identity/sign-in/credential-manager-siwg)
- [YouTube Data API v3](https://developers.google.com/youtube/v3)
- [YouTube Live Streaming API](https://developers.google.com/youtube/v3/live)
- [OAuth 2.0 for Mobile Apps](https://developers.google.com/identity/protocols/oauth2/native-app)
- [Google Cloud Console](https://console.cloud.google.com/)