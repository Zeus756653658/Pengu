package com.devrayan.pengu.download

import android.content.Context
import android.util.Log
import com.devrayan.pengu.util.NetworkDiagnostics
import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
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

        if (!saveDir.exists()) saveDir.mkdirs()

        onProgress(0f, "Starting download...")
        val primary = runAria2cHttp(context, taskId, url, saveDir, fileName, onProgress)
        activeCancellers.remove(taskId)
        if (primary.isSuccess) return primary

        val err = primary.exceptionOrNull()
        if (err is CancellationException) return Result.failure(err)

        Log.w(TAG, "Primary segmented download failed (${err?.message}), switching to backup HTTP client")
        onProgress(0f, "Reconnecting via backup...")
        val fallback = runOkHttpFallback(taskId, url, File(saveDir, fileName), onProgress)
        activeCancellers.remove(taskId)
        return fallback
    }

    private fun runAria2cHttp(
        context: Context,
        taskId: String,
        url: String,
        saveDir: File,
        fileName: String,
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
                    "--dir=${saveDir.absolutePath}",
                    "-o",
                    fileName,
                    "--summary-interval=1",
                    "--console-log-level=notice",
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
            val outFile = File(saveDir, fileName)
            if (code == 0 && outFile.exists()) {
                Result.success(listOf(outFile.absolutePath))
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
        val client = NetworkDiagnostics.createOkHttpClientBuilder(20, 120).build()
        val call = client.newCall(Request.Builder().url(url).build())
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
