# Pengu Security Policy & Audit Notes

**Applies to:** Pengu Android App (`com.devrayan.pengu`)  
**Maintainer:** Dev Rayan  
**Last Reviewed:** 2026-11-26  
**Authorship Note:** Maintainer-authored & verified documentation (**Not AI-generated boilerplate** — based directly on Pengu's source code and local test runs).


---

## Disclaimer

This document describes the security controls implemented and verified in the Pengu Android application. It is provided for transparency to both everyday users and contributors:

- **No Warranty:** Pengu is open-source software licensed under **GNU GPL v3.0** and is provided *"as is"* without any express or implied warranty.
- **User Responsibility:** Pengu is a client-side media tool. You are responsible for the links you download, any third-party sites you sign into via the in-app browser, and any custom `yt-dlp` command templates you choose to import or run.
- **Audit Scope & Limitations:** The checks below reflect static code review and local unit tests (`testGenericReleaseUnitTest`). They do **not** guarantee immunity against zero-day bugs in upstream third-party binaries (`yt-dlp`, `FFmpeg`, `aria2c`), OS-level vulnerabilities, or custom self-hosted forks.

---

## 1. For Users: How Pengu Protects Your Data

- **No Ads, No Trackers, No Required Backend:** Pengu runs directly on your phone. By default, no companion server is active (`DEFAULT_BETA_SERVER_URL = ""`), and your download history stays on your device.
- **Protected Against Malicious Shared Links:** Links shared from other apps or browsers are strictly validated before anything is passed to the download engine, preventing hidden command flags from running on your device.
- **Safer Custom Template Imports:** If you import a `yt-dlp` command template from your clipboard, Pengu asks for your confirmation first and warns you if the template contains powerful flags such as `--exec`.
- **Verified App Updates:** App updates only download over **HTTPS** and must pass both a **SHA-256 checksum** check and a **package name + signing certificate** match against your installed copy of Pengu before Android opens the installer.
- **Encrypted Transfers & Blocked Cleartext Downgrades:** Direct file downloads block plain `http://` URLs and reject redirects that attempt to downgrade `https://` to `http://`.
- **Local Privacy & Backups Disabled:** App backups (`allowBackup`) are turned off with strict Android backup exclusion rules so your saved links, history, and browser cookies are not automatically uploaded to cloud backups or pulled via ADB backups.
- **Hardened In-App Browser:** File URI access, content URI access, pop-up windows, and third-party cookies are disabled in Pengu's WebView, with Safe Browsing enabled on Android 8.0+.

---

## 2. For Developers: Technical Controls & Audit Status

### Security Controls Implemented & Verified

| Area | Control Implemented | Files | Status |
|------|---------------------|-------|--------|
| **CLI / Option Injection** | `CommandSecurityUtil.sanitizeMediaUrl()` & `sanitizeMediaUrlList()` reject leading `-`, whitespace/control chars, and non-`http(s)` schemes; all 5 `YoutubeDLRequest` paths add `--` end-of-options marker; `MainActivity` & `QuickDownloadActivity` sanitize `ACTION_VIEW` / `ACTION_SEND` intents | `CommandSecurityUtil.kt`, `MainActivity.kt`, `QuickDownloadActivity.kt`, `DownloadUtil.kt` | **Fixed** |
| **Template Import Guard** | Clipboard imports parse templates first, inspect for dangerous flags (`--exec`, `--config-locations`, `--batch-file`, `--cookies`, etc.), and require explicit user confirmation via dialog | `TemplateListPage.kt`, `CommandSecurityUtil.kt` | **Fixed** |
| **Update Integrity** | `UpdateUtil.verifyApkSigningCertificate()` / `isCertAndPackageMatch()` fails closed if `installedDigests` is empty and verifies `candidatePackageName == context.packageName`; OkHttp client sets `.followSslRedirects(false)` | `UpdateUtil.kt` | **Fixed** |
| **Download Path & TLS** | `DirectFileDownloader` strips traversal (`../`) and leading `-` via `safeDestinationFile()` with `canonicalFile` boundary check; rejects `http://` and resolves redirects with `followSslRedirects(false)` before `aria2c` (`--check-certificate=true`, `--`); `network_security_config.xml` sets `cleartextTrafficPermitted="false"` | `DirectFileDownloader.kt`, `network_security_config.xml`, `AndroidManifest.xml` | **Fixed** |
| **Backup & Storage Surface** | `android:allowBackup="false"` with explicit `backup_rules.xml` & `data_extraction_rules.xml`; `FileProvider` narrowed from root `.` to `Download/`, `Music/`, `Movies/`, `apk/`, `cache/`; unused `WRITE_SETTINGS` permission removed | `AndroidManifest.xml`, `backup_rules.xml`, `data_extraction_rules.xml`, `provider_paths.xml` | **Fixed** |
| **WebView Hardening** | `allowFileAccess = false`, `allowContentAccess = false`, `setAcceptThirdPartyCookies(..., false)`, `safeBrowsingEnabled = true` (API 26+), `javaScriptCanOpenWindowsAutomatically = false`, exact `http`/`https` scheme check | `BrowserPage.kt`, `WebViewPage.kt` | **Fixed** |
| **Release Signing Guard** | Removed debug keystore fallback from `buildTypes.release` so release packaging cannot silently sign with the public Android debug key when `keystore.properties` is absent | `app/build.gradle.kts` | **Fixed** |
| **Crash Log Redaction** | `CrashReportActivity` passes stack/error output through `DiagnosticRedactor.redact()` before display or export | `CrashReportActivity.kt` | **Verified** |

### Out of Scope / Open Advisory Items

- **`beta-backend/` (Out of Scope / Unused):** The standalone `beta-backend/` directory is not active in the Android app (`DEFAULT_BETA_SERVER_URL = ""`). If you ever self-host it, harden `getClientIp()` (`PENGU_TRUST_PROXY`), add rate limiting and per-tester tokens on `/api/beta/*`, enforce APK ZIP magic-byte checks, and replace `'unsafe-inline'` CSP before exposing it publicly.
- **Dependencies (`gradle/libs.versions.toml`):** `okhttp` is currently pinned to `5.0.0-alpha.10` (pre-release) and `accompanist` is `0.34.0` (deprecated). Bundled native binaries (`youtubedl-android 0.17.3`: `ffmpeg`, `aria2c`) were not checked against a live CVE feed in this offline review.
- **Minor Logging Note (Low):** `WebViewPage.kt:83` logs the profile URL via `Log.d`; gate debug logs with `BuildConfig.DEBUG` if needed.
- **Local Keystore Prerequisite:** `keystore.properties` is intentionally excluded from git; release APK signing requires supplying your own release keystore locally or in CI.

---

## 3. Verification Proof

All Android security changes above were compiled and verified locally with:

```powershell
.\gradlew.bat compileGenericReleaseKotlin testGenericReleaseUnitTest --no-daemon --max-workers=1
```

- **Result:** `BUILD SUCCESSFUL` (exit code `0`)
- **Automated Security Tests Added & Passing:**
  - `app/src/test/java/com/devrayan/pengu/CommandSecurityUtilTest.kt`
  - `app/src/test/java/com/devrayan/pengu/Phase3SecurityTest.kt`
