# TwinTree — Dual-Pane Tree File Manager

TwinTree is an original, ad-free Android power-user file manager built in **Kotlin + Jetpack Compose + Material 3**, inspired by the dual-pane tree interaction model with a configurable center action ribbon.

## Key Features
- **Dual-Pane Tree Workspace**: Side-by-side in landscape/tablet, single active pane with a blue-arrow destination bar in portrait. Expand/collapse folders in place with indentation guides, swipe horizontally to switch panes, and mirror target folders with one tap.
- **Configurable Center Button Bar**: Default `Info, Rename, Copy, Move, Delete, Zip, Share, More` vertical ribbon with context-aware enable/disable, long-press alternate actions, and an in-app reorder/add/remove configurator.
- **Always-On Multi-Selection**: Edge checkboxes on every row (parent checks cascade to visible children), Mark All / Invert / Mark by Pattern / Mark Newer / Mark Larger.
- **Two Copy Modes**: Pane-to-pane transfer with conflict rules (Auto-rename / Overwrite / Skip) and Clipboard Copy/Cut/Paste toolbar. Live progress dialog minimizes to a background notification.
- **Archives as Folders**: Browse ZIP/APK/JAR archives as nested trees, extract, compress, rename, and delete entries with Zip-Slip protection.
- **Built-in Viewers & Editors**: Solid-style fullscreen Image Viewer (pinch/double-tap zoom, swipe, slideshow, filmstrip, EXIF, rotate/save, wallpaper), Gallery Grid, line-numbered Text/Code Editor (UTF-8, ISO-8859-1, UTF-16, Windows-1256), HTML WebView, native `PdfRenderer` PDF viewer, Audio Player (folder queue), Video Player (`.srt` detection), Hex Viewer, read-only SQLite DB viewer, and APK Inspector.
- **Power Tools & Network**: App Manager, real embedded HTTP WiFi File Share server, AES-256-GCM Encrypted Vault, Disk Map treemap, File Sync profiles, local Git inspector, Recycle Bin with restore, Favorites, LAN SMB scanner, DLNA SSDP discovery, FTP LIST client, SSH/SFTP connection manager with Android Keystore encryption, host fingerprint verification, and SSH terminal extra-key bar.
- **Themes & Localization**: Light, Dark, and AMOLED Black themes, 6 accent colors, density/font/icon sliders, full **English (LTR) & Arabic (RTL)** in-app switching, and zero ads/analytics/tracking.

## Build & Run
1. Open the project in Android Studio (or build via Gradle CLI).
2. Run `./gradlew :app:assembleDebug` to build the APK.
3. Grant **All files access** inside **Settings → Storage Permissions & SAF Setup** to browse `/storage/emulated/0` directly (TwinTree also provides an immediate app-private workspace out of the box).
