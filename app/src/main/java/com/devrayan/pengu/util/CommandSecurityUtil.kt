package com.devrayan.pengu.util

import com.yausername.youtubedl_android.YoutubeDLRequest
import java.net.URI
import java.util.Locale

/**
 * Security guards against CLI option/command injection via untrusted URLs, intents, and imported
 * yt-dlp command templates.
 */
object CommandSecurityUtil {
    private val DANGEROUS_TEMPLATE_FLAGS =
        listOf(
            "--exec-before-download",
            "--exec",
            "--config-locations",
            "--config-location",
            "--batch-file",
            "--cookies-from-browser",
            "--cookies",
            "--plugin-dirs",
            "--use-postprocessor",
            "--netrc-location",
            "--netrc",
            "--alias",
        )

    /**
     * Validates an external/shared media URL before it is routed into `yt-dlp`, `aria2c`, or UI
     * download sheets. Rejects leading dashes (option injection), control/whitespace characters,
     * and non-HTTP(S) schemes.
     */
    fun sanitizeMediaUrl(rawUrl: String?): String? {
        val trimmed = rawUrl?.trim().orEmpty()
        if (trimmed.isEmpty() || trimmed.startsWith("-")) return null
        if (trimmed.any { it.isWhitespace() || it.code < 0x20 || it.code == 0x7F }) return null
        val lower = trimmed.lowercase(Locale.ROOT)
        if (!lower.startsWith("https://") && !lower.startsWith("http://")) return null

        val uri = runCatching { URI(trimmed) }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase(Locale.ROOT) ?: return null
        if (scheme != "https" && scheme != "http") return null
        if (uri.host.isNullOrBlank()) return null
        return trimmed
    }

    /**
     * Parses a whitespace-delimited URL list and keeps only safe HTTP(S) URLs.
     */
    fun sanitizeMediaUrlList(rawInput: String?): List<String> =
        rawInput
            .orEmpty()
            .split(Regex("\\s+"))
            .mapNotNull { sanitizeMediaUrl(it) }

    /**
     * Builds a [YoutubeDLRequest] with a validated HTTP(S) URL. Rejecting leading dashes prevents
     * URL-based option injection without changing the wrapper's option/URL argument ordering.
     */
    fun safeYoutubeDLRequest(url: String): YoutubeDLRequest {
        val safeUrl =
            sanitizeMediaUrl(url)
                ?: throw SecurityException("Blocked unsafe or non-HTTP(S) download URL")
        return YoutubeDLRequest(safeUrl)
    }

    /**
     * Builds a multi-URL [YoutubeDLRequest] with validated HTTP(S) URLs.
     */
    fun safeYoutubeDLRequest(urls: List<String>): YoutubeDLRequest {
        val safeUrls = urls.mapNotNull { sanitizeMediaUrl(it) }
        if (safeUrls.isEmpty() || safeUrls.size != urls.size) {
            throw SecurityException("Blocked unsafe or non-HTTP(S) download URL in batch")
        }
        return YoutubeDLRequest(safeUrls)
    }

    /**
     * Inspects a yt-dlp command template and returns any dangerous flags (e.g. `--exec`) found.
     */
    fun findDangerousTemplateFlags(templateText: String): List<String> {
        if (templateText.isBlank()) return emptyList()
        val tokens =
            templateText
                .split(Regex("\\s+"))
                .map { it.trim().lowercase(Locale.ROOT) }
                .filter { it.isNotEmpty() }

        val found = linkedSetOf<String>()
        for (token in tokens) {
            for (flag in DANGEROUS_TEMPLATE_FLAGS) {
                if (token == flag || token.startsWith("$flag=")) {
                    found += flag
                }
            }
            if (token == "-a") {
                found += "-a"
            }
        }
        return found.toList()
    }
}
