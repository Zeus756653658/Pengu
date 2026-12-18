package com.devrayan.pengu.util

import java.io.File
import java.net.URI

/**
 * Centralizes YouTube extractor client selection, EJS/JS-runtime detection, PO Token provider
 * handling, SABR/missing-URL filtering, safe format fallback, HTTP 403 recovery classification,
 * and sensitive-log redaction.
 */
object YoutubeExtractorHelper {

    /** Hard upper bound on YouTube extraction/download client attempts to prevent infinite loops. */
    const val MAX_YOUTUBE_ATTEMPTS = 5

    data class JsRuntimeInfo(
        val name: String,
        val executablePath: String,
    )

    /**
     * Optional PO Token provider configuration. Tokens are never hardcoded, fabricated, stored
     * here, or written to logs. Only an explicitly configured provider/plugin reference is passed.
     */
    data class PoTokenConfig(
        val providerEnabled: Boolean = false,
        val providerArgs: String? = null,
    ) {
        val statusLabel: String
            get() =
                when {
                    providerEnabled && !providerArgs.isNullOrBlank() -> "provider_configured"
                    providerEnabled -> "provider_enabled_default"
                    else -> "none"
                }
    }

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

    private val httpStatusRegex = Regex("""(?:http\s+error|status\s+code)\s*[:=]?\s*(\d{3})""", RegexOption.IGNORE_CASE)
    private val poTokenExtractorArgRegex = Regex("""(po_token|pot_token)=[^;\s&]+""", RegexOption.IGNORE_CASE)
    private val genericSecretParamRegex =
        Regex("""(cookies?|authorization|access_token|id_token|refresh_token|po_token|token|sig|signature|s)=[^\s&;]+""", RegexOption.IGNORE_CASE)
    private val headerSecretRegex =
        Regex("""(cookie|authorization|x-goog-visitor-id)\s*:\s*[^\r\n]+""", RegexOption.IGNORE_CASE)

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
     * Ordered YouTube `player_client` fallback profiles, bounded by [MAX_YOUTUBE_ATTEMPTS].
     *
     * `null` comes first so yt-dlp's own up-to-date default client selection is always tried
     * before any explicit override. Explicit fallbacks avoid relying exclusively on `android_vr`
     * or `mweb`, which commonly require GVS PO Tokens or hit SABR-only missing-URL responses.
     */
    fun youtubeClientFallbackOrder(hasJsRuntime: Boolean): List<String?> =
        (if (hasJsRuntime) {
            listOf(null, "web_safari", "web", "android", "tv")
        } else {
            listOf(null, "android", "ios", "web_safari")
        }).take(MAX_YOUTUBE_ATTEMPTS)

    /** Human-readable client label for structured diagnostic logs. */
    fun clientLabel(playerClients: String?): String =
        playerClients?.takeIf { it.isNotBlank() } ?: "yt-dlp-default"

    /**
     * Builds a single merged `--extractor-args` value for the `youtube` extractor so options
     * never overwrite each other. PO Token provider arguments are appended only when explicitly
     * configured and never mandated for clients that extract formats without one.
     */
    fun buildYoutubeExtractorArgs(
        playerClients: String?,
        skipTranslatedSubs: Boolean,
        poTokenConfig: PoTokenConfig = PoTokenConfig(),
    ): String? {
        val parts = mutableListOf<String>()
        if (!playerClients.isNullOrBlank()) {
            parts += "player_client=$playerClients"
        }
        if (skipTranslatedSubs) {
            parts += "skip=translated_subs"
        }
        if (poTokenConfig.providerEnabled && !poTokenConfig.providerArgs.isNullOrBlank()) {
            val cleaned = poTokenConfig.providerArgs.trim().removePrefix("youtube:").trim(';')
            if (cleaned.isNotEmpty() && !cleaned.startsWith("po_token=")) {
                parts += cleaned
            }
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
     * Builds a video format selector that excludes storyboard/image-only formats (`mhtml`) and
     * falls back cleanly when a previously selected [formatIdString] expires or returns HTTP 403
     * on a fallback client.
     */
    fun buildVideoFormatSelector(formatIdString: String): String {
        val baseFallback =
            "bestvideo[ext!=mhtml]+bestaudio[ext!=mhtml]/best[ext!=mhtml]"
        val trimmed = formatIdString.trim()
        return if (trimmed.isNotEmpty()) {
            "$trimmed/$baseFallback"
        } else {
            baseFallback
        }
    }

    /**
     * Returns only formats that carry a non-blank download URL and are not storyboard/image-only
     * entries (such as SABR-stripped `mhtml` items).
     */
    fun filterUsableFormats(formats: List<Format>?): List<Format> =
        formats.orEmpty().filter { format ->
            val ext = format.ext?.lowercase().orEmpty()
            val note = format.formatNote?.lowercase().orEmpty()
            val hasUrl = !format.url.isNullOrBlank()
            val isStoryboard = ext in imageOnlyExtensions || note.contains("storyboard")
            hasUrl && !isStoryboard
        }

    fun countUsableMediaFormats(videoInfo: VideoInfo): Int =
        filterUsableFormats(videoInfo.formats).size

    /**
     * Detects permanent video access/availability failures that should NOT be misclassified as
     * HTTP 403 extraction bugs or retried across clients.
     */
    fun isPermanentVideoError(throwable: Throwable): Boolean {
        val msg = collectThrowableMessages(throwable).lowercase()
        return msg.contains("private video") ||
            msg.contains("this video is private") ||
            msg.contains("video unavailable") ||
            msg.contains("this video is unavailable") ||
            msg.contains("this video has been removed") ||
            msg.contains("account associated with this video has been terminated") ||
            msg.contains("members-only content") ||
            msg.contains("join this channel to get access") ||
            msg.contains("confirm your age") ||
            msg.contains("sign in to confirm your age") ||
            msg.contains("copyright claim") ||
            msg.contains("blocked it on copyright grounds") ||
            msg.contains("not available in your country") ||
            msg.contains("premiere will begin") ||
            msg.contains("this live event will begin")
    }

    fun extractHttpStatus(throwable: Throwable): Int? {
        val msg = collectThrowableMessages(throwable)
        return httpStatusRegex.find(msg)?.groupValues?.getOrNull(1)?.toIntOrNull()
    }

    fun requiresPoToken(throwable: Throwable): Boolean {
        val msg = collectThrowableMessages(throwable).lowercase()
        return msg.contains("gvs po token") ||
            msg.contains("require a gvs po token") ||
            msg.contains("po token") ||
            msg.contains("potoken")
    }

    fun isSabrMissingUrl(throwable: Throwable): Boolean {
        val msg = collectThrowableMessages(throwable).lowercase()
        return msg.contains("sabr-only") ||
            msg.contains("sabr streaming") ||
            msg.contains("missing a url") ||
            msg.contains("missing urls")
    }

    fun isHttp403Failure(throwable: Throwable): Boolean {
        if (isPermanentVideoError(throwable)) return false
        val msg = collectThrowableMessages(throwable).lowercase()
        return extractHttpStatus(throwable) == 403 ||
            msg.contains("http error 403") ||
            msg.contains("403: forbidden") ||
            msg.contains("unable to download video data: http error 403")
    }

    /**
     * Classifies a recoverable YouTube extraction/download failure into a short diagnostic reason
     * label, or returns `null` if fallback should NOT be attempted.
     */
    fun classifyFallbackReason(throwable: Throwable): String? {
        if (isPermanentVideoError(throwable)) return null
        val msg = collectThrowableMessages(throwable).lowercase()
        return when {
            isHttp403Failure(throwable) -> "http_403"
            requiresPoToken(throwable) -> "po_token_required"
            isSabrMissingUrl(throwable) -> "sabr_missing_url"
            msg.contains("signature solving failed") || msg.contains("n challenge solving failed") ->
                "challenge_solving_failed"
            msg.contains("js runtime") -> "missing_js_runtime"
            msg.contains("web_embedded") -> "web_embedded_restricted"
            msg.contains("only images are available") || msg.contains("requested format is not available") ->
                "format_unavailable"
            msg.contains("unable to download video data") -> "download_video_data_failed"
            else -> null
        }
    }

    /**
     * Detects recoverable YouTube challenge, HTTP 403, PO Token, SABR/missing-URL, or format
     * unavailability errors that warrant retrying with the next compatible YouTube client.
     * Always returns `false` for permanent video errors (private/deleted/copyright/age-gated).
     */
    fun isChallengeOrFormatFailure(throwable: Throwable): Boolean =
        classifyFallbackReason(throwable) != null

    /**
     * Filters out image-only artifacts (thumbnails / storyboards) so an audio or video download
     * never falsely reports success when no actual media file was produced.
     */
    fun filterValidMediaPaths(paths: List<String>): List<String> =
        paths.filter { path ->
            val ext = path.substringAfterLast('.', "").lowercase()
            path.isNotBlank() && ext !in imageOnlyExtensions
        }

    /**
     * Redacts cookies, PO tokens, access tokens, signatures, and auth headers before logging.
     */
    fun redactForLog(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        return raw
            .replace(poTokenExtractorArgRegex, "$1=[REDACTED]")
            .replace(genericSecretParamRegex, "$1=[REDACTED]")
            .replace(headerSecretRegex, "$1: [REDACTED]")
            .trim()
            .take(300)
    }

    /**
     * Builds a redacted single-line summary of a yt-dlp command list so cookies, tokens, and
     * sensitive headers are never written to logcat.
     */
    fun summarizeCommandForLog(commandArgs: List<String>): String {
        val sensitiveValueFlags = setOf("--cookies", "--add-header", "--add-headers", "--proxy")
        val out = ArrayList<String>(commandArgs.size)
        var redactNext = false
        for (arg in commandArgs) {
            if (redactNext) {
                out += "[REDACTED]"
                redactNext = false
                continue
            }
            if (arg.lowercase() in sensitiveValueFlags) {
                out += arg
                redactNext = true
            } else {
                out += redactForLog(arg)
            }
        }
        return out.joinToString(" ")
    }

    /**
     * Formats a structured, secret-safe diagnostic line for YouTube extraction/download attempts.
     */
    fun formatAttemptLog(
        stage: String,
        attempt: Int,
        totalAttempts: Int,
        playerClient: String?,
        usableFormatCount: Int?,
        poTokenStatus: String,
        httpStatus: Int?,
        fallbackReason: String?,
        result: String,
    ): String =
        buildString {
            append("stage=").append(stage)
            append(" attempt=").append(attempt).append('/').append(totalAttempts)
            append(" client=").append(clientLabel(playerClient))
            append(" usableFormats=").append(usableFormatCount?.toString() ?: "n/a")
            append(" poToken=").append(poTokenStatus)
            append(" httpStatus=").append(httpStatus?.toString() ?: "n/a")
            append(" fallbackReason=").append(fallbackReason ?: "none")
            append(" result=").append(result)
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
