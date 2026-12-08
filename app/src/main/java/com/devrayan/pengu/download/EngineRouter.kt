package com.devrayan.pengu.download

import java.net.URI

/**
 * Classifies incoming download inputs and decides primary/fallback execution order.
 */
object EngineRouter {

    enum class DownloadPipeline {
        DIRECT_FILE,
        MEDIA_YTDLP,
    }

    private val directFileExtensions =
        setOf(
            "zip",
            "rar",
            "7z",
            "tar",
            "gz",
            "xz",
            "apk",
            "apks",
            "xapk",
            "iso",
            "img",
            "pdf",
            "epub",
            "exe",
            "msi",
            "dmg",
            "deb",
            "rpm",
            "bin",
        )

    fun isDirectFileUrl(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return false
        return try {
            val uri = URI(trimmed)
            val scheme = uri.scheme?.lowercase()
            if (scheme != "http" && scheme != "https") return false
            val path = uri.path.orEmpty().lowercase()
            val ext = path.substringAfterLast('/', "").substringAfterLast('.', "")
            ext in directFileExtensions
        } catch (_: Throwable) {
            false
        }
    }

    fun classify(rawInput: String): DownloadPipeline =
        when {
            isDirectFileUrl(rawInput) -> DownloadPipeline.DIRECT_FILE
            else -> DownloadPipeline.MEDIA_YTDLP
        }

    fun extractDisplayName(rawInput: String): String {
        val trimmed = rawInput.trim()
        return trimmed
            .substringBefore('?')
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .ifBlank { "File Download" }
    }
}
