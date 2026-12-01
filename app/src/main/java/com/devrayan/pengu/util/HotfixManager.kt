package com.devrayan.pengu.util

import android.content.Context
import android.content.Intent
import android.os.Process
import com.devrayan.pengu.BuildConfig
import com.devrayan.pengu.util.PreferenceUtil.getBoolean
import com.devrayan.pengu.util.PreferenceUtil.getInt
import com.devrayan.pengu.util.PreferenceUtil.getString
import com.devrayan.pengu.util.PreferenceUtil.updateInt
import com.devrayan.pengu.util.PreferenceUtil.updateString
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import java.util.zip.ZipInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Background GitHub Hotfix manager.
 *
 * Checks `hotfix.json` on app launch, downloads & SHA-256-verifies any matching `.zip` hotfix
 * bundle into `filesDir/hotfix/active`, increments the displayed patch version
 * (e.g. `1.0.0` -> `1.0.1` or `1.3.3-beta.6` -> `1.3.4-beta.6`), and restarts the app if
 * `autoRestart` is enabled.
 */
object HotfixManager {

    @Serializable
    data class HotfixManifest(
        val targetVersion: String = "",
        val hotfixPatch: Int = 0,
        val displayVersion: String = "",
        val zipUrl: String = "",
        val sha256: String = "",
        val notes: String = "",
        val autoRestart: Boolean = true,
    )

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val client =
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .build()

    @Volatile private var checkedThisProcess = false

    fun getEffectiveVersionName(baseVersion: String = BuildConfig.VERSION_NAME): String {
        val storedBase = HOTFIX_BASE_VERSION.getString("")
        val appliedPatch = HOTFIX_APPLIED_PATCH.getInt(0)
        if (storedBase != baseVersion || appliedPatch <= 0) return baseVersion
        val storedDisplay = HOTFIX_DISPLAY_VERSION.getString("").trim()
        return storedDisplay.ifBlank { computePatchedVersion(baseVersion, appliedPatch) }
    }

    internal fun computePatchedVersion(baseVersion: String, patchOffset: Int): String {
        if (patchOffset <= 0) return baseVersion
        val clean = baseVersion.trim().removePrefix("v")
        val dashIdx = clean.indexOf('-')
        val core = if (dashIdx >= 0) clean.substring(0, dashIdx) else clean
        val suffix = if (dashIdx >= 0) clean.substring(dashIdx) else ""
        val parts = core.split(".")
        if (parts.size < 3) return "$clean+hotfix.$patchOffset"
        val major = parts[0].toIntOrNull() ?: return "$clean+hotfix.$patchOffset"
        val minor = parts[1].toIntOrNull() ?: return "$clean+hotfix.$patchOffset"
        val patch = parts[2].toIntOrNull() ?: return "$clean+hotfix.$patchOffset"
        return "$major.$minor.${patch + patchOffset}$suffix"
    }

    internal fun isManifestApplicable(
        manifest: HotfixManifest,
        currentBaseVersion: String,
        appliedBaseVersion: String,
        appliedPatch: Int,
    ): Boolean {
        if (manifest.hotfixPatch <= 0 || manifest.zipUrl.isBlank()) return false
        if (!UpdateUtil.isHttpsUrl(manifest.zipUrl)) return false
        val target = manifest.targetVersion.trim().removePrefix("v")
        val current = currentBaseVersion.trim().removePrefix("v")
        if (target.isNotEmpty() && target != "*" && !target.equals(current, ignoreCase = true)) {
            return false
        }
        val effectiveApplied = if (appliedBaseVersion == currentBaseVersion) appliedPatch else 0
        return manifest.hotfixPatch > effectiveApplied
    }

    suspend fun checkAndApplyHotfixInBackground(context: Context): Boolean =
        withContext(Dispatchers.IO) {
            if (checkedThisProcess) return@withContext false
            checkedThisProcess = true
            if (!HOTFIX_AUTO_CHECK.getBoolean(true) || !PreferenceUtil.isNetworkAvailableForDownload()) {
                return@withContext false
            }

            runCatching {
                val manifestUrl =
                    HOTFIX_MANIFEST_URL.getString(DEFAULT_HOTFIX_MANIFEST_URL).trim()
                if (!UpdateUtil.isHttpsUrl(manifestUrl)) return@runCatching false

                val req =
                    Request.Builder()
                        .url(manifestUrl)
                        .header("User-Agent", "Pengu-Android/${BuildConfig.VERSION_NAME}")
                        .build()

                val manifest =
                    client.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) return@runCatching false
                        json.decodeFromString<HotfixManifest>(resp.body.string())
                    }

                val baseVersion = BuildConfig.VERSION_NAME
                val applicable =
                    isManifestApplicable(
                        manifest = manifest,
                        currentBaseVersion = baseVersion,
                        appliedBaseVersion = HOTFIX_BASE_VERSION.getString(""),
                        appliedPatch = HOTFIX_APPLIED_PATCH.getInt(0),
                    )
                if (!applicable) return@runCatching false

                val hotfixRoot = File(context.filesDir, "hotfix").apply { mkdirs() }
                val zipFile = File(hotfixRoot, "pending_hotfix.zip")
                val activeDir = File(hotfixRoot, "active")

                downloadZipAndVerify(
                    zipUrl = manifest.zipUrl,
                    destFile = zipFile,
                    expectedSha256 = manifest.sha256.trim().takeIf { it.isNotBlank() },
                )

                extractZipSafely(zipFile, activeDir)
                zipFile.delete()

                val nextDisplay =
                    manifest.displayVersion.trim().ifBlank {
                        computePatchedVersion(baseVersion, manifest.hotfixPatch)
                    }
                HOTFIX_BASE_VERSION.updateString(baseVersion)
                HOTFIX_APPLIED_PATCH.updateInt(manifest.hotfixPatch)
                HOTFIX_DISPLAY_VERSION.updateString(nextDisplay)

                if (manifest.autoRestart) {
                    withContext(Dispatchers.Main) {
                        ToastUtil.makeToast("Hotfix v$nextDisplay installed. Restarting...")
                    }
                    delay(650)
                    restartApp(context)
                }
                true
            }.getOrDefault(false)
        }

    private fun downloadZipAndVerify(
        zipUrl: String,
        destFile: File,
        expectedSha256: String?,
    ) {
        val req =
            Request.Builder()
                .url(UpdateUtil.requireHttpsUrl(zipUrl))
                .header("User-Agent", "Pengu-Android/${BuildConfig.VERSION_NAME}")
                .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IOException("Hotfix download failed")
            }
            val digest = MessageDigest.getInstance("SHA-256")
            resp.body.byteStream().use { input ->
                destFile.outputStream().use { output ->
                    val buffer = ByteArray(8192)
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        digest.update(buffer, 0, read)
                        output.write(buffer, 0, read)
                    }
                }
            }
            if (expectedSha256 != null) {
                val actual = digest.digest().joinToString("") { "%02x".format(it) }
                if (!actual.equals(expectedSha256, ignoreCase = true)) {
                    destFile.delete()
                    throw SecurityException("Hotfix SHA-256 verification failed")
                }
            }
        }
    }

    internal fun extractZipSafely(zipFile: File, targetDir: File) {
        if (targetDir.exists()) targetDir.deleteRecursively()
        targetDir.mkdirs()
        val canonicalTarget = targetDir.canonicalPath

        ZipInputStream(zipFile.inputStream().buffered()).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val outFile = File(targetDir, entry.name)
                val canonicalOut = outFile.canonicalPath
                if (
                    canonicalOut != canonicalTarget &&
                        !canonicalOut.startsWith(canonicalTarget + File.separator)
                ) {
                    throw SecurityException("Blocked unsafe zip entry: ${entry.name}")
                }
                if (entry.isDirectory) {
                    outFile.mkdirs()
                } else {
                    outFile.parentFile?.mkdirs()
                    outFile.outputStream().use { out -> zis.copyTo(out) }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
    }

    private fun restartApp(context: Context) {
        val launchIntent =
            context.packageManager.getLaunchIntentForPackage(context.packageName)?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            }
        if (launchIntent != null) {
            context.startActivity(launchIntent)
        }
        Process.killProcess(Process.myPid())
    }
}
