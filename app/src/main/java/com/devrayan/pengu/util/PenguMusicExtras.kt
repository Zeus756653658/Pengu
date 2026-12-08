package com.devrayan.pengu.util

import android.content.Context
import android.media.MediaMetadataRetriever
import com.devrayan.pengu.database.objects.DownloadedVideoInfo
import com.devrayan.pengu.util.PreferenceUtil.getString
import com.devrayan.pengu.util.PreferenceUtil.updateString
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

@Serializable
data class PenguPlaylist(
    val id: String = UUID.randomUUID().toString().take(8),
    val name: String,
    val trackPaths: List<String> = emptyList(),
    val createdAt: Long = System.currentTimeMillis(),
)

data class OnlineMusicTrack(
    val id: String,
    val title: String,
    val artist: String,
    val webpageUrl: String,
    val thumbnailUrl: String,
    val durationSec: Long,
)

object PenguPlaylistStore {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun loadPlaylists(): List<PenguPlaylist> {
        val raw = PENGU_MUSIC_PLAYLISTS.getString().trim()
        if (raw.isEmpty()) return emptyList()
        return runCatching { json.decodeFromString<List<PenguPlaylist>>(raw) }.getOrDefault(emptyList())
    }

    private fun savePlaylists(list: List<PenguPlaylist>) {
        PENGU_MUSIC_PLAYLISTS.updateString(json.encodeToString(list))
    }

    fun createPlaylist(name: String, initialTrackPath: String? = null): List<PenguPlaylist> {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return loadPlaylists()
        val current = loadPlaylists().toMutableList()
        val tracks = if (!initialTrackPath.isNullOrBlank()) listOf(initialTrackPath) else emptyList()
        current.add(0, PenguPlaylist(name = trimmed, trackPaths = tracks))
        savePlaylists(current)
        return current
    }

    fun addTrackToPlaylist(playlistId: String, trackPath: String): List<PenguPlaylist> {
        if (trackPath.isBlank()) return loadPlaylists()
        val updated =
            loadPlaylists().map { pl ->
                if (pl.id == playlistId && trackPath !in pl.trackPaths) {
                    pl.copy(trackPaths = pl.trackPaths + trackPath)
                } else pl
            }
        savePlaylists(updated)
        return updated
    }

    fun removeTrackFromPlaylist(playlistId: String, trackPath: String): List<PenguPlaylist> {
        val updated =
            loadPlaylists().map { pl ->
                if (pl.id == playlistId) {
                    pl.copy(trackPaths = pl.trackPaths.filterNot { it == trackPath })
                } else pl
            }
        savePlaylists(updated)
        return updated
    }

    fun deletePlaylist(playlistId: String): List<PenguPlaylist> {
        val updated = loadPlaylists().filterNot { it.id == playlistId }
        savePlaylists(updated)
        return updated
    }
}

object OnlineMusicBetaService {
    private val json = Json { ignoreUnknownKeys = true }
    private val streamCache = java.util.concurrent.ConcurrentHashMap<String, String>()

    suspend fun searchTracks(context: Context, query: String): Result<List<OnlineMusicTrack>> =
        withContext(Dispatchers.IO) {
            val cleanQuery = query.trim()
            if (cleanQuery.isEmpty()) return@withContext Result.success(emptyList())
            val searchExpr = "ytsearch10:$cleanQuery"
            NetworkDiagnostics.executeWithNetworkRetry(
                context = context,
                targetUrl = "https://www.youtube.com",
                initialForceIpv4 = false,
                maxAttempts = 2,
            ) { forceIpv4Fallback ->
                YoutubeDL.runCatching {
                    val request =
                        YoutubeDLRequest(searchExpr).apply {
                            addOption("--flat-playlist")
                            addOption("--dump-single-json")
                            addOption("--no-warnings")
                            addOption("--no-check-certificates")
                            addOption("-R", "2")
                            addOption("--socket-timeout", "15")
                            if (forceIpv4Fallback) addOption("-4")
                        }
                    val output = YoutubeDL.getInstance().execute(request, "online_search", null).out
                    parseSearchJson(output)
                }
            }
        }

    suspend fun resolveStreamUrl(context: Context, webpageUrl: String): Result<String> =
        withContext(Dispatchers.IO) {
            streamCache[webpageUrl]?.let { cached ->
                return@withContext Result.success(cached)
            }
            NetworkDiagnostics.executeWithNetworkRetry(
                context = context,
                targetUrl = webpageUrl,
                initialForceIpv4 = false,
                maxAttempts = 2,
            ) { forceIpv4Fallback ->
                YoutubeDL.runCatching {
                    val request =
                        YoutubeDLRequest(webpageUrl).apply {
                            addOption("--extractor-args", "youtube:player_client=android")
                            addOption("-f", "bestaudio[ext=m4a]/bestaudio/best")
                            addOption("-g")
                            addOption("--no-playlist")
                            addOption("--no-warnings")
                            addOption("--no-check-certificates")
                            addOption("-R", "2")
                            addOption("--socket-timeout", "15")
                            if (forceIpv4Fallback) addOption("-4")
                        }
                    val streamUrl =
                        YoutubeDL.getInstance()
                            .execute(request, "online_stream", null)
                            .out
                            .lineSequence()
                            .map { it.trim() }
                            .firstOrNull { it.startsWith("http://") || it.startsWith("https://") }
                            ?: throw IllegalStateException("No playable audio stream found")
                    streamCache[webpageUrl] = streamUrl
                    streamUrl
                }
            }
        }

    internal fun parseSearchJson(rawJson: String): List<OnlineMusicTrack> {
        val root = json.parseToJsonElement(rawJson).jsonObject
        val entries = root["entries"]?.jsonArray ?: return emptyList()
        return entries.mapNotNull { elem ->
            val obj = elem.jsonObject
            val id = obj["id"]?.jsonPrimitive?.content.orEmpty()
            val title = obj["title"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val uploader =
                obj["uploader"]?.jsonPrimitive?.content
                    ?: obj["channel"]?.jsonPrimitive?.content
                    ?: "Online Audio"
            val url =
                obj["url"]?.jsonPrimitive?.content?.takeIf { it.startsWith("http") }
                    ?: if (id.isNotBlank()) "https://www.youtube.com/watch?v=$id" else return@mapNotNull null
            val thumb =
                obj["thumbnail"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
                    ?: obj["thumbnails"]
                        ?.jsonArray
                        ?.lastOrNull()
                        ?.jsonObject
                        ?.get("url")
                        ?.jsonPrimitive
                        ?.content
                    ?: if (id.isNotBlank()) "https://i.ytimg.com/vi/$id/hqdefault.jpg" else ""
            val dur = obj["duration"]?.jsonPrimitive?.content?.toDoubleOrNull()?.toLong() ?: 0L
            OnlineMusicTrack(
                id = id.ifBlank { url.hashCode().toString() },
                title = title,
                artist = uploader,
                webpageUrl = url,
                thumbnailUrl = thumb,
                durationSec = dur,
            )
        }
    }
}

/**
 * Checks whether a local or downloaded track has cover art (either a thumbnail URL or embedded ID3 art).
 */
fun loadEmbeddedArtBytes(path: String): ByteArray? {
    if (path.isBlank() || path.startsWith("http")) return null
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(path)
        retriever.embeddedPicture
    } catch (_: Throwable) {
        null
    } finally {
        runCatching { retriever.release() }
    }
}

fun DownloadedVideoInfo.hasKnownCoverArt(embeddedPathsWithArt: Set<String>): Boolean =
    thumbnailUrl.isNotBlank() || videoPath in embeddedPathsWithArt

fun formatClock(totalSeconds: Long): String {
    val safe = totalSeconds.coerceAtLeast(0L)
    val hrs = safe / 3600L
    val mins = (safe % 3600L) / 60L
    val secs = safe % 60L
    return if (hrs > 0L) {
        String.format(java.util.Locale.US, "%d:%02d:%02d", hrs, mins, secs)
    } else {
        String.format(java.util.Locale.US, "%02d:%02d", mins, secs)
    }
}

fun formatClockMs(ms: Long): String = formatClock((ms / 1000L).coerceAtLeast(0L))
