package com.devrayan.pengu.download

import android.content.Context
import android.util.Log
import com.devrayan.pengu.util.NetworkDiagnostics
import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.net.URI
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Request

/**
 * High-speed segmented direct file downloader with automatic HTTP client fallback.
 */
object DirectFileDownloader {
    private const val TAG = "DirectFileDownloader"
    private val activeCancellers = ConcurrentHashMap<String, () -> Unit>()

    fun cancel(taskId: String) {
        activeCancellers.remove(taskId)?.invoke()
    }

    internal fun requireHttpsDownloadUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty() || trimmed.startsWith("-")) {
            throw SecurityException("Invalid download URL")
        }
        if (trimmed.any { it.isWhitespace() || it.code < 0x20 || it.code == 0x7F }) {
            throw SecurityException("Invalid characters in download URL")
        }
        val uri = runCatching { URI(trimmed) }.getOrNull()
        val scheme = uri?.scheme?.lowercase(Locale.ROOT)
        if (scheme != "https" || uri.host.isNullOrBlank()) {
            throw SecurityException("Only HTTPS URLs are allowed for direct downloads")
        }
        return trimmed
    }

    internal fun safeDestinationFile(saveDir: File, rawFileName: String): File {
        val baseDir = saveDir.canonicalFile
        val leaf = File(rawFileName).name
            .replace(Regex("""[\\/:*?"<>|\u0000]"""), "_")
            .trimStart('-', '.')
            .trim()
        val cleanName = if (leaf.isBlank() || leaf == "." || leaf == "..") "download.bin" else leaf
        val target = File(baseDir, cleanName).canonicalFile
        val prefix = if (baseDir.path.endsWith(File.separator)) baseDir.path else baseDir.path + File.separator
        if (!target.path.startsWith(prefix)) {
            throw SecurityException("Path traversal blocked for filename: $rawFileName")
        }
        return target
    }

    /**
     * Resolves redirects before invoking `aria2c` so an `https://` URL cannot silently downgrade
     * to cleartext `http://` during segmented downloading.
     */
    private fun resolveVerifiedHttpsRedirectChain(startUrl: String): String {
        var current = requireHttpsDownloadUrl(startUrl)
        val probeClient =
            NetworkDiagnostics.createOkHttpClientBuilder(10, 15)
                .followRedirects(false)
                .followSslRedirects(false)
                .build()
        repeat(5) {
            val req = Request.Builder().url(current).head().build()
            val location =
                runCatching {
                        probeClient.newCall(req).execute().use { resp ->
                            if (resp.code in 300..399) resp.header("Location") else null
                        }
                    }
                    .getOrNull() ?: return current
            val nextUrl =
                current.toHttpUrlOrNull()?.resolve(location)?.toString()
                    ?: throw SecurityException("Invalid redirect target from $current")
            current = requireHttpsDownloadUrl(nextUrl)
        }
        return current
    }

    fun downloadFile(
        context: Context,
        taskId: String,
        url: String,
        saveDir: File,
        fileName: String,
        onProgress: (Float, String) -> Unit,
    ): Result<List<String>> {
        val snapshot = NetworkDiagnostics.captureNetworkSnapshot(context)
        if (!snapshot.hasInternet) {
            return Result.failure(
                NetworkDiagnostics.PenguNetworkException(
                    category = NetworkDiagnostics.ErrorCategory.NO_INTERNET,
                    message = "No internet connection: Reconnect and try again.",
                )
            )
        }

        val safeDest =
            runCatching { safeDestinationFile(saveDir, fileName) }
                .getOrElse { return Result.failure(it) }
        val safeUrl =
            runCatching { resolveVerifiedHttpsRedirectChain(url) }
                .getOrElse { return Result.failure(it) }

        if (!saveDir.exists()) saveDir.mkdirs()

        onProgress(0f, "Starting download...")
        val primary = runAria2cHttp(context, taskId, safeUrl, safeDest, onProgress)
        activeCancellers.remove(taskId)
        if (primary.isSuccess) return primary

        val err = primary.exceptionOrNull()
        if (err is CancellationException || err is SecurityException) return Result.failure(err)

        Log.w(TAG, "Primary segmented download failed (${err?.message}), switching to backup HTTP client")
        onProgress(0f, "Reconnecting via backup...")
        val fallback = runOkHttpFallback(taskId, safeUrl, safeDest, onProgress)
        activeCancellers.remove(taskId)
        return fallback
    }

    private fun runAria2cHttp(
        context: Context,
        taskId: String,
        url: String,
        destFile: File,
        onProgress: (Float, String) -> Unit,
    ): Result<List<String>> {
        val aria2Bin = File(context.applicationInfo.nativeLibraryDir, "libaria2c.so")
        if (!aria2Bin.exists()) {
            return Result.failure(IllegalStateException("Segmented binary unavailable"))
        }

        val canceled = AtomicBoolean(false)
        var process: Process? = null
        activeCancellers[taskId] = {
            canceled.set(true)
            runCatching { process?.destroyForcibly() }
        }

        return try {
            val cmd =
                listOf(
                    aria2Bin.absolutePath,
                    "-x",
                    "16",
                    "-s",
                    "16",
                    "-c",
                    "--check-certificate=true",
                    "--dir=${destFile.parentFile?.absolutePath ?: "."}",
                    "-o",
                    destFile.name,
                    "--summary-interval=1",
                    "--console-log-level=notice",
                    "--",
                    url,
                )
            process = ProcessBuilder(cmd).redirectErrorStream(true).start()
            val pctRegex = Regex("""\((\d{1,3})%\)""")
            val speedRegex = Regex("""DL:([^\s\]]+)""")

            BufferedReader(InputStreamReader(process.inputStream)).use { reader ->
                var line: String?
                while (reader.readLine().also { line = it } != null) {
                    if (canceled.get()) {
                        process.destroyForcibly()
                        return Result.failure(CancellationException("Download canceled"))
                    }
                    val text = line.orEmpty()
                    val pct = pctRegex.find(text)?.groupValues?.getOrNull(1)?.toFloatOrNull()
                    val speed = speedRegex.find(text)?.groupValues?.getOrNull(1)
                    if (pct != null || speed != null) {
                        val status = if (speed != null) "Downloading • $speed/s" else "Downloading..."
                        onProgress(pct ?: -1f, status)
                    }
                }
            }
            val code = process.waitFor()
            if (code == 0 && destFile.exists()) {
                Result.success(listOf(destFile.absolutePath))
            } else {
                Result.failure(IllegalStateException("Segmented download failed (code $code)"))
            }
        } catch (ce: CancellationException) {
            Result.failure(ce)
        } catch (t: Throwable) {
            Result.failure(t)
        } finally {
            runCatching { process?.destroyForcibly() }
        }
    }

    private fun runOkHttpFallback(
        taskId: String,
        url: String,
        destFile: File,
        onProgress: (Float, String) -> Unit,
    ): Result<List<String>> {
        val canceled = AtomicBoolean(false)
        val safeUrl = requireHttpsDownloadUrl(url)
        val client =
            NetworkDiagnostics.createOkHttpClientBuilder(20, 120)
                .followSslRedirects(false)
                .addNetworkInterceptor { chain ->
                    val req = chain.request()
                    if (!req.url.isHttps) {
                        throw SecurityException("Cleartext HTTP redirect blocked")
                    }
                    chain.proceed(req)
                }
                .build()
        val call = client.newCall(Request.Builder().url(safeUrl).build())
        activeCancellers[taskId] = {
            canceled.set(true)
            runCatching { call.cancel() }
        }

        return try {
            call.execute().use { response ->
                if (!response.isSuccessful) {
                    throw IllegalStateException("HTTP ${response.code}")
                }
                val body = response.body
                val totalBytes = body.contentLength()
                var downloaded = 0L
                val buf = ByteArray(16 * 1024)
                body.byteStream().use { input ->
                    FileOutputStream(destFile).use { output ->
                        var read: Int
                        while (input.read(buf).also { read = it } != -1) {
                            if (canceled.get()) {
                                return Result.failure(CancellationException("Download canceled"))
                            }
                            output.write(buf, 0, read)
                            downloaded += read
                            val pct =
                                if (totalBytes > 0) ((downloaded * 100f) / totalBytes).coerceIn(0f, 100f)
                                else -1f
                            onProgress(pct, "Downloading...")
                        }
                    }
                }
                Result.success(listOf(destFile.absolutePath))
            }
        } catch (ce: CancellationException) {
            Result.failure(ce)
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }
}
