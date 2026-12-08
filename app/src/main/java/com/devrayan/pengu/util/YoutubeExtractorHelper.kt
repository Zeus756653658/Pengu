package com.devrayan.pengu.util

import java.io.File
import java.net.URI

/**
 * Centralizes YouTube extractor client selection, EJS/JS-runtime detection, safe audio format
 * fallback, and output validation to prevent challenge/format failures across consecutive jobs.
 */
object YoutubeExtractorHelper {

    data class JsRuntimeInfo(
        val name: String,
        val executablePath: String,
    )

    private val youtubeHosts =
        setOf(
            "youtube.com",
            "www.youtube.com",
            "m.youtube.com",
            "music.youtube.com",
            "youtu.be",
            "youtube-nocookie.com",
            "www.youtube-nocookie.com",
        )

    private val imageOnlyExtensions = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "mhtml")

    fun isYouTubeUrl(url: String): Boolean {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return false
        return try {
            val host = URI(trimmed).host?.lowercase()?.removePrefix("www.") ?: return false
            host in youtubeHosts || host.endsWith(".youtube.com") || host == "youtu.be"
        } catch (_: Throwable) {
            val lower = trimmed.lowercase()
            lower.contains("youtube.com/") || lower.contains("youtu.be/")
        }
    }

    /**
     * Checks whether a supported JavaScript runtime (QuickJS, Deno, Node) is accessible on the
     * device PATH or in the app's native library directory. Returns null gracefully when absent.
     */
    fun detectAvailableJsRuntime(
        nativeLibDir: String? = null,
        pathEnv: String? = System.getenv("PATH"),
    ): JsRuntimeInfo? {
        val candidates = listOf("qjs" to "quickjs", "quickjs" to "quickjs", "deno" to "deno", "node" to "node")
        val searchDirs = buildList {
            if (!nativeLibDir.isNullOrBlank()) add(File(nativeLibDir))
            pathEnv.orEmpty().split(File.pathSeparatorChar).filter { it.isNotBlank() }.forEach { add(File(it)) }
        }
        for (dir in searchDirs) {
            if (!dir.isDirectory) continue
            for ((bin, runtimeName) in candidates) {
                val exact = File(dir, bin)
                if (exact.isFile && exact.canExecute()) {
                    return JsRuntimeInfo(name = runtimeName, executablePath = exact.absolutePath)
                }
                val soWrapped = File(dir, "lib$bin.so")
                if (soWrapped.isFile && soWrapped.canExecute()) {
                    return JsRuntimeInfo(name = runtimeName, executablePath = soWrapped.absolutePath)
                }
            }
        }
        return null
    }

    /**
     * Ordered YouTube player_client profiles. Native mobile clients (android, ios) bypass
     * browser-only EJS n-challenge/signature gates when no external JS runtime is bundled.
     */
    fun youtubeClientFallbackOrder(hasJsRuntime: Boolean): List<String> =
        if (hasJsRuntime) {
            listOf("android,ios", "tv,web_safari", "android_vr,mweb")
        } else {
            listOf("android,ios", "android_vr,mweb", "ios")
        }

    /**
     * Builds a single merged `--extractor-args` value for the `youtube` extractor so options
     * never overwrite each other.
     */
    fun buildYoutubeExtractorArgs(
        playerClients: String?,
        skipTranslatedSubs: Boolean,
    ): String? {
        val parts = mutableListOf<String>()
        if (!playerClients.isNullOrBlank()) {
            parts += "player_client=$playerClients"
        }
        if (skipTranslatedSubs) {
            parts += "skip=translated_subs"
        }
        return if (parts.isEmpty()) null else "youtube:${parts.joinToString(";")}"
    }

    /**
     * Builds an audio format selector that excludes storyboard/image-only formats (`mhtml`) and
     * falls back cleanly if a previously fetched [formatIdString] is no longer available.
     */
    fun buildAudioFormatSelector(formatIdString: String): String {
        val baseFallback = "bestaudio[ext!=mhtml][vcodec=none]/bestaudio[ext!=mhtml]/best[ext!=mhtml]"
        val trimmed = formatIdString.trim()
        return if (trimmed.isNotEmpty()) {
            "$trimmed/$baseFallback"
        } else {
            baseFallback
        }
    }

    /**
     * Detects YouTube EJS challenge-solving, missing-URL, or format unavailability errors that
     * warrant retrying with the next YouTube client profile and a clean cache.
     */
    fun isChallengeOrFormatFailure(throwable: Throwable): Boolean {
        val msg = collectThrowableMessages(throwable).lowercase()
        return msg.contains("signature solving failed") ||
            msg.contains("n challenge solving failed") ||
            msg.contains("web_embedded") ||
            msg.contains("missing urls") ||
            msg.contains("only images are available") ||
            msg.contains("requested format is not available") ||
            msg.contains("js runtime")
    }

    /**
     * Filters out image-only artifacts (thumbnails / storyboards) so an audio or video download
     * never falsely reports success when no actual media file was produced.
     */
    fun filterValidMediaPaths(paths: List<String>): List<String> =
        paths.filter { path ->
            val ext = path.substringAfterLast('.', "").lowercase()
            path.isNotBlank() && ext !in imageOnlyExtensions
        }

    internal fun collectThrowableMessages(throwable: Throwable): String =
        buildString {
            var cur: Throwable? = throwable
            var depth = 0
            while (cur != null && depth < 6) {
                cur.message?.let { append(it).append('\n') }
                cur = cur.cause
                depth++
            }
        }
}
