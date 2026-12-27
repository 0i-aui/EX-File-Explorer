# EX File Explorer

EX File Explorer is an original, ad-free Android dual-pane tree file manager built in **Kotlin + Jetpack Compose + Material 3**.

Package / Application ID: `com.ahmed.exfileexplorer`

## What Changed in This Upgrade

### 1. Real SFTP / SSH (`com.github.mwiede:jsch:0.2.21`)
- Removed the previous fake TCP banner-hash check (`probeSshServer`).
- **Real host key verification**: completes SSH key exchange to extract the server's real wire public key bytes, displays the actual `SHA256:` OpenSSH fingerprint on first connect, persists trusted fingerprints in the database, and **hard-warns / blocks** if a known server's host key changes.
- **Authentication**: password or OpenSSH private key (RSA / Ed25519 / ECDSA with optional passphrase).
- **Full pane browsing & operations**: list, upload, download (with `ChannelSftp.RESUME`), mkdir, rename, recursive delete, pane-to-pane transfers (Local ↔ SFTP and SFTP ↔ SFTP via cache relay), remote text editing with upload-on-save, and live PTY SSH shell terminal (`ChannelShell`).
- **Saved connections manager**: add, edit, and delete connections with credentials and keys encrypted via **Android Keystore** (AES-256-GCM).
- **Not implemented yet**: interactive UI dialog for keyboard-interactive / 2FA prompts (`SftpClient` accepts an `onKeyboardInteractive` callback, but the Compose prompt dialog is not wired yet), live SFTP HTTP thumbnail/video streaming (files download to cache on tap first).

### 2. Real FTP/FTPS and SMB2/SMB3
- **FTP / FTPS** (`commons-net:3.11.1`): full upload, download, delete, rename, mkdir, explicit TLS (`FTPS`), passive mode, binary transfers, and transfer resume.
- **SMB2 / SMB3** (`com.hierynomus:smbj:0.13.0`): real share browsing, upload, download, mkdir, delete, rename, saved servers, and optional prompt-on-connect password dialog alongside the LAN SMB port scanner.

### 3. Cloud Storage (Google Drive, Dropbox, OneDrive)
- Added **Cloud OAuth Settings** (`Network & Cloud → Cloud OAuth Keys`) where you paste your own OAuth client IDs/secrets. Values are stored encrypted via **Android Keystore** (`cloud_oauth_encrypted.xml`). No placeholder API keys are hardcoded.
- **Not implemented yet**: live OAuth browser sign-in flow, token refresh, and cloud folder browsing/transfers. The screen is explicitly labeled as not yet implemented for sign-in.

### 4. Archives & Media Upgrades
- **7z & RAR browsing/extraction** (read-only) added alongside existing ZIP/APK/JAR support using `commons-compress:1.27.1` + `xz:1.10` and `junrar:7.5.5`, with Zip-Slip canonical path validation.
  - Note: `junrar` supports RAR4 archives; RAR5 archives are not supported.
- **Media3 ExoPlayer** (`1.5.1`) replaces `VideoView`: `.srt` subtitle loading, horizontal drag to seek, left-edge vertical drag for brightness, right-edge vertical drag for volume (with HUD), Picture-in-Picture (PiP), and network URL streaming.

### 5. Project Hygiene & Security
- Renamed package and `applicationId` from `com.example` / `com.aistudio.twintree.fmqrxz` to `com.ahmed.exfileexplorer`, and app name to **EX File Explorer** (kept `compileSdk = 37`, `targetSdk = 37`, `minSdk = 24` unchanged).
- Replaced global `usesCleartextTraffic="true"` with `res/xml/network_security_config.xml` (`cleartextTrafficPermitted="false"` globally; permitted only for `localhost`, `127.0.0.1`, `::1`, and `.local` mDNS LAN hosts). Raw TCP sockets for user-configured SFTP/FTP/FTPS/SMB connections are unaffected by HTTP cleartext rules. Android's network security config does not support CIDR wildcards like `192.168.0.0/16`.
- Updated `res/xml/backup_rules.xml` and `res/xml/data_extraction_rules.xml` (both cloud backup and device transfer) to exclude:
  - `database/twintree.db` (+ `-wal`, `-shm`) — saved servers, encrypted credentials, known host fingerprints
  - `sharedpref/cloud_oauth_encrypted.xml` — encrypted OAuth client keys
  - `file/datastore/twintree_prefs.preferences_pb` — app lock/vault PIN verifier
  - `file/vault_aes256` — encrypted vault files
  - `file/recycle_bin` — recycle bin items
- Added GitHub Actions workflow `.github/workflows/android-build.yml` to build and upload the debug APK on every push/PR.

## Cloud OAuth Setup (Where to Get Your Keys)

Redirect URI used by the app:
```
com.ahmed.exfileexplorer://oauth2
```

- **Google Drive**: Open [Google Cloud Console](https://console.cloud.google.com/) → create/select a project → enable **Google Drive API** → **APIs & Services → Credentials → Create Credentials → OAuth client ID** (Android / custom scheme) with package `com.ahmed.exfileexplorer` and your signing SHA-1. Paste the Client ID in **Cloud OAuth Keys**.
- **Dropbox**: Open [Dropbox App Console](https://www.dropbox.com/developers/apps) → **Create app** → Scoped access → Full Dropbox → add redirect URI `com.ahmed.exfileexplorer://oauth2` under OAuth 2 → copy the **App key** into **Cloud OAuth Keys**.
- **OneDrive**: Open [Microsoft Entra admin center](https://entra.microsoft.com/) → **App registrations → New registration** → add a Mobile/desktop redirect URI `com.ahmed.exfileexplorer://oauth2` → copy the **Application (client) ID** into **Cloud OAuth Keys**.

## Core Local Features (Preserved)
- Dual-pane tree view (side-by-side landscape/tablet, active pane + destination bar portrait) with swipe switching and Mirror/Same Folder.
- Configurable center button bar with context-aware states and long-press alternate actions.
- Always-on edge checkboxes, cascade selection, Mark by pattern / newer / larger.
- Pane-to-pane transfer with conflict rules and clipboard copy/cut/paste toolbar with background progress notification.
- Built-in viewers/editors: Image Viewer (pinch zoom, EXIF, slideshow, wallpaper), Gallery, line-numbered Text/Code Editor, HTML WebView, native PDF Viewer, Audio Player, Hex Viewer, read-only SQLite Viewer, APK Inspector.
- Tools: App Manager, WiFi HTTP File Sharing server, AES-256-GCM Encrypted Vault, Disk Map treemap, File Sync, local Git inspector, Recycle Bin, Favorites, Light/Dark/AMOLED themes, English (LTR) & Arabic (RTL).

## Build & Run
1. Open in Android Studio or run `./gradlew :app:assembleDebug` (JDK 17+).
2. Grant **All files access** in **Settings → Storage Permissions** to browse `/storage/emulated/0` directly.
3. On GitHub, every push runs `.github/workflows/android-build.yml` and attaches `ex-file-explorer-debug-apk`.
