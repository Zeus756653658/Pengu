package com.devrayan.pengu

import com.devrayan.pengu.util.Format
import com.devrayan.pengu.util.NetworkDiagnostics
import com.devrayan.pengu.util.VideoInfo
import com.devrayan.pengu.util.YoutubeExtractorHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class YoutubeExtractorHelperTest {

    @Test
    fun `isYouTubeUrl detects youtube hosts without affecting other sites`() {
        assertTrue(YoutubeExtractorHelper.isYouTubeUrl("https://www.youtube.com/watch?v=abc123"))
        assertTrue(YoutubeExtractorHelper.isYouTubeUrl("https://music.youtube.com/watch?v=abc123"))
        assertTrue(YoutubeExtractorHelper.isYouTubeUrl("https://youtu.be/abc123"))
        assertFalse(YoutubeExtractorHelper.isYouTubeUrl("https://www.instagram.com/reel/xyz/"))
        assertFalse(YoutubeExtractorHelper.isYouTubeUrl("https://vimeo.com/123456"))
    }

    @Test
    fun `client fallback order starts with yt-dlp default and avoids exclusive android_vr or mweb`() {
        assertNull(YoutubeExtractorHelper.detectAvailableJsRuntime(nativeLibDir = "", pathEnv = ""))
        assertEquals(
            listOf(null, "android", "ios", "web_safari"),
            YoutubeExtractorHelper.youtubeClientFallbackOrder(hasJsRuntime = false),
        )
        assertEquals(
            listOf(null, "web_safari", "web", "android", "tv"),
            YoutubeExtractorHelper.youtubeClientFallbackOrder(hasJsRuntime = true),
        )
        assertTrue(
            YoutubeExtractorHelper.youtubeClientFallbackOrder(hasJsRuntime = true).size <=
                YoutubeExtractorHelper.MAX_YOUTUBE_ATTEMPTS
        )
    }

    @Test
    fun `buildYoutubeExtractorArgs merges player_client, skip, and optional provider config`() {
        assertEquals(
            "youtube:player_client=web_safari;skip=translated_subs",
            YoutubeExtractorHelper.buildYoutubeExtractorArgs("web_safari", skipTranslatedSubs = true),
        )
        assertEquals(
            "youtube:skip=translated_subs",
            YoutubeExtractorHelper.buildYoutubeExtractorArgs(null, skipTranslatedSubs = true),
        )
        assertNull(YoutubeExtractorHelper.buildYoutubeExtractorArgs(null, skipTranslatedSubs = false))
        assertEquals(
            "youtube:player_client=web;pot_provider=example",
            YoutubeExtractorHelper.buildYoutubeExtractorArgs(
                playerClients = "web",
                skipTranslatedSubs = false,
                poTokenConfig = YoutubeExtractorHelper.PoTokenConfig(
                    providerEnabled = true,
                    providerArgs = "pot_provider=example",
                ),
            ),
        )
        // Never allow raw manual po_token=... hardcoding through providerArgs
        assertEquals(
            "youtube:player_client=web",
            YoutubeExtractorHelper.buildYoutubeExtractorArgs(
                playerClients = "web",
                skipTranslatedSubs = false,
                poTokenConfig = YoutubeExtractorHelper.PoTokenConfig(
                    providerEnabled = true,
                    providerArgs = "po_token=web.gvs+secret_value",
                ),
            ),
        )
    }

    @Test
    fun `audio and video format selectors exclude mhtml images and preserve fallback`() {
        assertEquals(
            "bestaudio[ext!=mhtml][vcodec=none]/bestaudio[ext!=mhtml]/best[ext!=mhtml]",
            YoutubeExtractorHelper.buildAudioFormatSelector(""),
        )
        assertEquals(
            "251/bestaudio[ext!=mhtml][vcodec=none]/bestaudio[ext!=mhtml]/best[ext!=mhtml]",
            YoutubeExtractorHelper.buildAudioFormatSelector("251"),
        )
        assertEquals(
            "137+251/bestvideo[ext!=mhtml]+bestaudio[ext!=mhtml]/best[ext!=mhtml]",
            YoutubeExtractorHelper.buildVideoFormatSelector("137+251"),
        )
    }

    @Test
    fun `detects HTTP 403, PO Token, SABR, and challenge failures for fallback`() {
        val recoverable =
            mapOf(
                "ERROR: unable to download video data: HTTP Error 403: Forbidden" to "http_403",
                "WARNING: android_vr client https formats require a GVS PO Token" to "po_token_required",
                "Some mweb client https formats have been skipped as they are missing a URL. YouTube may have enabled the SABR-only streaming experiment" to
                    "sabr_missing_url",
                "Signature solving failed." to "challenge_solving_failed",
                "n challenge solving failed." to "challenge_solving_failed",
                "Some web_embedded client HTTPS formats are missing URLs." to "sabr_missing_url",
                "Only images are available for download." to "format_unavailable",
                "Requested format is not available." to "format_unavailable",
            )
        recoverable.forEach { (msg, expectedReason) ->
            val err = RuntimeException(msg)
            assertTrue("Expected failure detection for: $msg", YoutubeExtractorHelper.isChallengeOrFormatFailure(err))
            assertEquals("Wrong reason for: $msg", expectedReason, YoutubeExtractorHelper.classifyFallbackReason(err))
        }
    }

    @Test
    fun `permanent video errors are not misclassified as HTTP 403 or retried`() {
        val permanent =
            listOf(
                "ERROR: [youtube] abc: Private video. Sign in if you've been granted access.",
                "ERROR: [youtube] abc: Video unavailable. This video has been removed.",
                "ERROR: [youtube] abc: Sign in to confirm your age.",
                "ERROR: [youtube] abc: Join this channel to get access to members-only content.",
                "ERROR: [youtube] abc: HTTP Error 403: Video unavailable in your country. Not available in your country.",
            )
        permanent.forEach { msg ->
            val err = RuntimeException(msg)
            assertTrue("Expected permanent error for: $msg", YoutubeExtractorHelper.isPermanentVideoError(err))
            assertFalse("Must not classify as HTTP 403: $msg", YoutubeExtractorHelper.isHttp403Failure(err))
            assertFalse("Must not retry permanent error: $msg", YoutubeExtractorHelper.isChallengeOrFormatFailure(err))
            assertNull(YoutubeExtractorHelper.classifyFallbackReason(err))
        }
    }

    @Test
    fun `filterUsableFormats skips missing URLs and storyboards`() {
        val info =
            VideoInfo(
                id = "TBM17fwnp3U",
                formats =
                    listOf(
                        Format(formatId = "sb0", ext = "mhtml", url = "https://example.com/sb0.mhtml", formatNote = "storyboard"),
                        Format(formatId = "18", ext = "mp4", url = null),
                        Format(formatId = "251", ext = "webm", url = "https://example.com/audio.webm", acodec = "opus", vcodec = "none"),
                    ),
            )
        assertEquals(1, YoutubeExtractorHelper.countUsableMediaFormats(info))
        assertEquals("251", YoutubeExtractorHelper.filterUsableFormats(info.formats).single().formatId)
    }

    @Test
    fun `filterValidMediaPaths rejects image-only artifacts`() {
        val mixed =
            listOf(
                "/storage/emulated/0/Download/Pengu/thumb.jpg",
                "/storage/emulated/0/Download/Pengu/story.mhtml",
                "/storage/emulated/0/Download/Pengu/Audio/track.mp3",
            )
        assertEquals(
            listOf("/storage/emulated/0/Download/Pengu/Audio/track.mp3"),
            YoutubeExtractorHelper.filterValidMediaPaths(mixed),
        )
        assertTrue(
            YoutubeExtractorHelper.filterValidMediaPaths(
                listOf("/storage/emulated/0/Download/Pengu/thumb.webp")
            ).isEmpty()
        )
    }

    @Test
    fun `redaction hides cookies, tokens, and headers from logs and command summaries`() {
        val cmd =
            listOf(
                "--cookies",
                "/data/user/0/com.devrayan.pengu/cookies.txt",
                "--add-header",
                "Authorization: Bearer topsecret",
                "--extractor-args",
                "youtube:po_token=web.gvs+MY_SECRET_TOKEN",
            )
        val summary = YoutubeExtractorHelper.summarizeCommandForLog(cmd)
        assertFalse(summary.contains("cookies.txt"))
        assertFalse(summary.contains("topsecret"))
        assertFalse(summary.contains("MY_SECRET_TOKEN"))
        assertTrue(summary.contains("[REDACTED]"))
    }

    @Test
    fun `NetworkDiagnostics classifies challenge, format, HTTP 403, and permanent errors distinctly`() {
        val challengeErr =
            NetworkDiagnostics.classifyError(RuntimeException("n challenge solving failed"))
        assertEquals(NetworkDiagnostics.ErrorCategory.CHALLENGE_SOLVING_FAILED, challengeErr.category)

        val formatErr =
            NetworkDiagnostics.classifyError(RuntimeException("Only images are available for download"))
        assertEquals(NetworkDiagnostics.ErrorCategory.FORMAT_UNAVAILABLE, formatErr.category)

        val http403 =
            NetworkDiagnostics.classifyError(RuntimeException("ERROR: unable to download video data: HTTP Error 403: Forbidden"))
        assertEquals(NetworkDiagnostics.ErrorCategory.FORMAT_UNAVAILABLE, http403.category)
        assertTrue(http403.isRetryable)

        val privateErr =
            NetworkDiagnostics.classifyError(RuntimeException("ERROR: Private video"))
        assertEquals(NetworkDiagnostics.ErrorCategory.YOUTUBE_UNAVAILABLE, privateErr.category)
        assertFalse(privateErr.isRetryable)
    }
}
