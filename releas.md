# 🐧 Pengu Release Notes — All Versions

📱 **App:** Pengu (Android)  
📦 **Package ID:** `com.devrayan.pengu`  
👨‍💻 **Developer:** Dev Rayan — 📧 xoxolegends1999@gmail.com · 🔗 https://github.com/Zeus756653658/Pengu

---

## 🚀 v1.3.3-beta.6 (Latest Beta)
📅 **Release Date:** 1 December 2026

### 🎯 Purpose
This beta update brings Pengu to **`v1.3.3-beta.6`**, adding a background GitHub `.zip` hotfix system, fixing fresh-install Notification & Storage permission prompts, hiding the floating bottom navigation bar when opening a video/MP3 3-dot details sheet, and resolving APK signing certificate & layout issues in the Beta Program.

### ✨ What's New & Improvements
- ⚡ **Background GitHub Hotfix System:**
  - Automatically checks `hotfix.json` over HTTPS in the background on app launch.
  - Downloads & verifies `.zip` hotfix bundles with SHA-256 and Zip-Slip path safety, updates the displayed patch version (e.g., `1.3.3-beta.6` → `1.3.4-beta.6`), and restarts the app cleanly when `autoRestart` is enabled.
- 🔐 **Fresh-Install Permissions Flow:**
  - Prompts for **Notifications** (`POST_NOTIFICATIONS` on Android 13+) and **Storage Access** (`MANAGE_EXTERNAL_STORAGE` on Android 11+, `WRITE_EXTERNAL_STORAGE` on Android 10 and below) right after the splash screen on first launch.

### 🛠️ Bug Fixes
- 🎛️ **3-Dot Sheet Bottom Bar Overlap Fixed:** Opening the 3-dot details sheet on any Video or MP3 in **Downloads** now automatically hides the floating bottom navigation bar so **Remove** and **Share** buttons are never blocked.
- 🛡️ **Beta APK Certificate Verification Fixed:** Fixed `"Downloaded APK has no readable signing certificate"` by using a `.apk` staging filename and checking both `GET_SIGNING_CERTIFICATES` and legacy `GET_SIGNATURES`.
- 🏷️ **Beta Release Details Polish:** Badges (`HTTPS ONLY`, `CERT GUARD`, `SHA-256 READY`) now wrap cleanly without clipping, and **Known Bugs** / **Experimental Highlights** render inline formatting cleanly instead of raw markdown characters.

### 📦 Checksums (`SHA-256`) — `v1.3.3-beta.6`
- 🤖 **Pengu-1.3.3-beta.6-generic-arm64-v8a.apk** (`41.14 MB`) — *Recommended for modern Android phones*  
  `594c2e9079c5a277f07f3262292137f011c67136cc20ed6c9006a45859a73e61`
- 🌍 **Pengu-1.3.3-beta.6-generic-universal.apk** (`138.29 MB`) — *Works on all Android phones*  
  `a5b803a3f74009f8efd29785d359ffbd82eec02ee557745a81bc009777b7748a`
- 📱 **Pengu-1.3.3-beta.6-generic-armeabi-v7a.apk** (`38.81 MB`) — *Older 32-bit Android phones*  
  `2227ef1ad90a51537b3db67acb5fbee5737738934b7ff0fae726733713a8cc90`
- 💻 **Pengu-1.3.3-beta.6-generic-x86_64.apk** (`43.18 MB`)  
  `792831c16f8f35d989e8f8bf6082ed56c4c530f3f117b03a237a4954a4d8a704`
- 🖥️ **Pengu-1.3.3-beta.6-generic-x86.apk** (`42.37 MB`)  
  `a5e3580360baf51aba33afd7287953ac53e40813df302d3fa058c1472a74c485`

---

## 🔔 v1.3.2-beta.5
📅 **Release Date:** 30 November 2026
- 🔔 **Push Update Notifications & In-App Popup:** High-priority **App Updates** notification channel, instant in-app update dialog on tap, background `UpdateCheckJobService` (15-min interval), and 60s foreground polling.
- 📝 **Simplified Bug Report Form:** Streamlined to **Bug Title** and **Detailed Description** without extra technical boxes.
- 💬 **Plain Human-Readable Errors:** Replaced raw `HTTP` codes and JSON error strings with clean messages.
- 📦 **SHA-256 (`arm64-v8a`, `41.13 MB`):** `f373e0b8fd9859f4b5628154208e8f9bd131eb45b54cf5a91805cb6531cae7d2`

---

## 🛠️ v1.3.1-beta.4
📅 **Release Date:** 29 November 2026
- 🧹 **Lighter & Cleaner App:** Removed unused Dynamic Island overlay service, `SYSTEM_ALERT_WINDOW` permission, and unused home/progress badges.
- 🎛️ **Bug Report & Layout Fixes:** Tighter category chip spacing, progress summary card shown only during active downloads, single-line beta badges, and automatic token redaction in diagnostics.
- 📦 **SHA-256 (`arm64-v8a`, `41.13 MB`):** `804b2381d76b3365481d7177cfa1c2666bda7d36001d272a6ee8b62e90b3ed2f`

---

## 🧪 v1.3.0-beta.1 – v1.3.0-beta.3
📅 **Release Date:** 28–29 November 2026
- 🧪 **Beta Program & Railway Backend:** Introduced Open Beta & Closed Beta enrollment, Release Details with SHA-256 & certificate verification, Release History, and My Testing Program console.
- 🐛 **In-App Bug Reporter:** Built-in bug reporting with screenshot attachments, offline local retry queue, and live developer status tracking.

---

## ⭐ v1.2.0
📅 **Release Date:** 28 November 2026
- 🎵 **Built-in Music & Video Player Upgrade:** Redesigned **Now Playing** screen with animated waveform visualizer, equalizer & bass boost presets, Picture-in-Picture (PiP) support, and floating mini-player bar.
- 🌐 **In-App Browser & Cookies Sync:** Integrated WebView downloader with quick platform bookmarks and automatic cookie sync for login-gated content.
- ✂️ **Offline FFmpeg Media Tools:** Dedicated Video-to-MP3 converter and Audio/Video Trimmer.

---

## 🎉 v1.1.0
- 🚀 **First Stable Release:** Promoted Pengu to stable `v1.1.0` with VidSnap-style Home Hub, Quick Quality Picker sheet, Live Progress Tracker, Segmented Downloads Library (`All | Videos | MP3`), and GitHub Releases auto-updater.

---

## 🌱 v1.0.0-beta.1
📅 **Release Date:** 26 November 2026
- 🐧 **Initial Public Beta:** Introduced Pengu branding, custom penguin icons across all densities, 4-tab bottom navigation, and `yt-dlp` + `FFmpeg` + `aria2c` download engine.

---

## 📬 Contact Information
Found a bug or need help? Reach out anytime — we aim to respond within **24 hours**:  
**Dev Rayan** — 📧 xoxolegends1999@gmail.com · 🔗 https://github.com/Zeus756653658/Pengu
