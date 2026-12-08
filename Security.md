# Pengu Security Review & Remediation Report

**Target:** Pengu Android App (`app/`) *(Note: `beta-backend/` is present in the repo as an optional standalone folder but is **unused / out of scope** — `DEFAULT_BETA_SERVER_URL = ""`)*  
**Date:** 2026-12-08  
**Standards Referenced:** OWASP Top 10 (2021), OWASP ASVS, OWASP MASVS

---

## Executive Verdict: **PASS (Android App Code Fixes)** / **CONDITIONAL (Build Keystore & Native Binary CVE Scan)**

- **Android App (`app/`):** Phases **1**, **3**, and **4** security fixes are **Fixed** and verified locally via `./gradlew compileGenericReleaseKotlin testGenericReleaseUnitTest` (**BUILD SUCCESSFUL**, exit code `0`).
- **Remaining Operational / Advisory Notes:**
  1. **`keystore.properties` is not present** in the local workspace (`Test-Path keystore.properties == False`), so signed release APK packaging fails closed as designed until your release keystore is provided.
  2. **Live NVD/OSV CVE lookup** for bundled native binaries (`libffmpeg.so`, `libaria2c.so` via `youtubedl-android 0.17.3`) was not executed in this offline review (`okhttp` is also on `5.0.0-alpha.10`).
  3. **Low (`Still open`):** `WebViewPage.kt:83` logs a URL via `Log.d` (non-blocking; guard with `BuildConfig.DEBUG`).

---

## Issue-by-Issue Status

### Phase 1: Command Injection & Untrusted Inputs (Android)

| # | Issue | Status | Files Changed / Checked | Test Proof |
|---|-------|--------|--------------------------|------------|
| 1.1 | Exported `MainActivity` & `QuickDownloadActivity` (`ACTION_VIEW` / `ACTION_SEND`) passed unvalidated URLs / `-` flags | **Fixed** | `app/src/main/java/com/devrayan/pengu/util/CommandSecurityUtil.kt`, `MainActivity.kt`, `QuickDownloadActivity.kt` | `CommandSecurityUtilTest` (`sanitizeMediaUrl`, `sanitizeMediaUrlList`) passed in `testGenericReleaseUnitTest` |
| 1.2 | `DownloadUtil` passed URLs to `YoutubeDLRequest` without `--` end-of-options separator or URL validation | **Fixed** | `app/src/main/java/com/devrayan/pengu/util/DownloadUtil.kt` (all 5 `YoutubeDLRequest` call sites), `CommandSecurityUtil.kt` | `CommandSecurityUtilTest.safeYoutubeDLRequest` verifies `--` marker and rejection of `--exec=sh` |
| 1.3 | Clipboard template import wrote directly to Room without user confirmation or dangerous-flag warning | **Fixed** | `app/src/main/java/com/devrayan/pengu/ui/page/settings/command/TemplateListPage.kt`, `CommandSecurityUtil.kt` | `CommandSecurityUtilTest.findDangerousTemplateFlags` passed; UI confirmation dialog added before `DatabaseUtil.importTemplatesFromJson` |

---

### Phase 2: Companion Backend (`beta-backend/`) — *Out of Scope (Unused in App)*

| # | Issue | Status | Location | Notes |
|---|-------|--------|----------|-------|
| 2.1–2.4 | `beta-backend` proxy IP trust, rate limits, tester token IDOR, default invite code | **Out of scope** | `beta-backend/` | Backend folder is unused (`DEFAULT_BETA_SERVER_URL = ""`); no backend server is active in the app |

---

### Phase 3: Updates & Direct Downloads (Android)

| # | Issue | Status | Files Changed | Test Proof |
|---|-------|--------|---------------|------------|
| 3.1 | `UpdateUtil.verifyApkSigningCertificate` failed open on empty `installedDigests` and did not verify package name | **Fixed** | `app/src/main/java/com/devrayan/pengu/util/UpdateUtil.kt` (`isCertAndPackageMatch`, `verifyApkSigningCertificate`) | `Phase3SecurityTest` (`verifyCertAndPackageMatch fails closed on empty digests or wrong package`) passed |
| 3.2 | `DirectFileDownloader` did not sanitize filenames (`../`, leading `-`) for `File()` / `aria2c` | **Fixed** | `app/src/main/java/com/devrayan/pengu/download/DirectFileDownloader.kt` (`safeDestinationFile`) | `Phase3SecurityTest` (`DirectFileDownloader safeDestinationFile strips traversal and leading dashes`) passed |
| 3.3 | `DirectFileDownloader` & `UpdateUtil` needed strict `https://` enforcement, `https -> http` redirect blocking (including `aria2c`), and `network_security_config.xml` | **Fixed** | `DirectFileDownloader.kt` (`requireHttpsDownloadUrl`, `resolveVerifiedHttpsRedirectChain`, `--check-certificate=true`, `--`, OkHttp network interceptor), `UpdateUtil.kt` (`.followSslRedirects(false)`), `app/src/main/res/xml/network_security_config.xml`, `AndroidManifest.xml` | `Phase3SecurityTest` (`DirectFileDownloader requireHttpsDownloadUrl blocks cleartext http`) passed; manifest merged in `compileGenericReleaseKotlin` |

---

### Phase 4: Hardening (Android & `beta-backend/`)

| # | Issue | Status | Files Changed / Checked | Test Proof |
|---|-------|--------|--------------------------|------------|
| 4.1 | `android:allowBackup="true"` without backup exclusion XML rules | **Fixed** | `app/src/main/AndroidManifest.xml`, `app/src/main/res/xml/backup_rules.xml`, `app/src/main/res/xml/data_extraction_rules.xml` | Manifest & XML resources validated during `testGenericReleaseUnitTest` |
| 4.2 | Overly broad `FileProvider` `<external-path path="." />` & unused `WRITE_SETTINGS` permission | **Fixed** | `app/src/main/res/xml/provider_paths.xml` (narrowed to `Download/`, `Music/`, `Movies/`, `apk/`, `cache/`), `AndroidManifest.xml` (removed `WRITE_SETTINGS`) | `MANAGE_EXTERNAL_STORAGE` retained for user-chosen download folders; manifest compiled cleanly |
| 4.3 | WebView third-party cookies enabled and missing `allowFileAccess=false`, `allowContentAccess=false`, `safeBrowsingEnabled=true` | **Fixed** | `app/src/main/java/com/devrayan/pengu/ui/page/browser/BrowserPage.kt`, `app/src/main/java/com/devrayan/pengu/ui/page/settings/network/WebViewPage.kt` | Compiled cleanly in `compileGenericReleaseKotlin` |
| 4.4 | Release build fell back to `debug` keystore when `keystore.properties` was missing | **Fixed** | `app/build.gradle.kts` | Removed `debug` fallback from `buildTypes.release` |
| 4.5 | `beta-backend` APK magic-byte check, CSRF/Origin checks, HSTS/headers, removing `'unsafe-inline'` CSP | **Out of scope** | `beta-backend/` | Backend unused in app (`DEFAULT_BETA_SERVER_URL = ""`) |

---

### Phase 5: Secrets, Dependencies & Logging Review

#### 1. Secrets Scan
- **Source & Git History:** Scanned `app/src/`, `beta-backend/`, and git history (`git log --all -S`) for API keys, tokens, and private keys (`AIza...`, `ghp_...`, `AKIA...`, `-----BEGIN ... PRIVATE KEY-----`). **No hardcoded cloud secrets or private keys found.**
- **Finding:** Default closed-beta invite code in `beta-backend/services/betaStoreService.js` (`Still open` per Phase 2 skip).

#### 2. Libraries & Native Binaries (`gradle/libs.versions.toml` & `beta-backend/package.json`)
- **`beta-backend/package.json`:** Zero third-party npm dependencies (Node.js built-ins only).
- **Android Dependencies (`gradle/libs.versions.toml`):**
  - `okhttp = "5.0.0-alpha.10"` — **Medium (Advisory):** Pre-release alpha HTTP client; upgrade to a stable OkHttp release.
  - `accompanist = "0.34.0"` — **Low (Advisory):** Deprecated/archived Accompanist modules (`accompanist-webview`, `accompanist-pager-indicators`, `accompanist-permissions`).
  - `youtubedlAndroid = "0.17.3"` (`library`, `ffmpeg`, `aria2c`) — **Informational / Unverified:** Bundles native `libffmpeg.so` and `libaria2c.so`; live NVD/OSV CVE lookup was not performed in this offline audit.

#### 3. Logging & Error Handling
- `CrashReportActivity.kt` uses `DiagnosticRedactor.redact(...)` before displaying/submitting crash logs (**Good**).
- `beta-backend/services/bugReportService.js` runs `redactSensitiveText(...)` and `server.js` returns generic `"Internal server error"` on 500s (**Good**).
- **Low (`Still open`):** `WebViewPage.kt:83` logs `Log.d(TAG, state.editingCookieProfile.url)` unconditionally; gate with `BuildConfig.DEBUG` or omit the URL.

---

## Local Verification Commands & Results

- Command run after final Android edits (Phases 1, 3, and 4):
  ```powershell
  .\gradlew.bat compileGenericReleaseKotlin testGenericReleaseUnitTest --no-daemon --max-workers=1
  ```
- **Outcome:** **BUILD SUCCESSFUL** (`exit code 0`, `2m 47s`) — all unit tests including `CommandSecurityUtilTest` and `Phase3SecurityTest` passed.
