package com.devrayan.pengu

import com.devrayan.pengu.util.NetworkDiagnostics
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
    fun `missing JS runtime prioritizes android and ios native clients gracefully`() {
        assertNull(YoutubeExtractorHelper.detectAvailableJsRuntime(nativeLibDir = "", pathEnv = ""))
        assertEquals(
            listOf("android,ios", "android_vr,mweb", "ios"),
            YoutubeExtractorHelper.youtubeClientFallbackOrder(hasJsRuntime = false),
        )
        assertEquals(
            listOf("android,ios", "tv,web_safari", "android_vr,mweb"),
            YoutubeExtractorHelper.youtubeClientFallbackOrder(hasJsRuntime = true),
        )
    }

    @Test
    fun `buildYoutubeExtractorArgs merges player_client and skip without overwriting`() {
        assertEquals(
            "youtube:player_client=android,ios;skip=translated_subs",
            YoutubeExtractorHelper.buildYoutubeExtractorArgs("android,ios", skipTranslatedSubs = true),
        )
        assertEquals(
            "youtube:player_client=android,ios",
            YoutubeExtractorHelper.buildYoutubeExtractorArgs("android,ios", skipTranslatedSubs = false),
        )
    }

    @Test
    fun `audio format selector excludes mhtml images and preserves fallback`() {
        assertEquals(
            "bestaudio[ext!=mhtml][vcodec=none]/bestaudio[ext!=mhtml]/best[ext!=mhtml]",
            YoutubeExtractorHelper.buildAudioFormatSelector(""),
        )
        assertEquals(
            "251/bestaudio[ext!=mhtml][vcodec=none]/bestaudio[ext!=mhtml]/best[ext!=mhtml]",
            YoutubeExtractorHelper.buildAudioFormatSelector("251"),
        )
    }

    @Test
    fun `detects all reported YouTube challenge and format failures`() {
        val reportedErrors =
            listOf(
                "Signature solving failed.",
                "n challenge solving failed.",
                "Some web_embedded client HTTPS formats are missing URLs.",
                "Only images are available for download.",
                "Requested format is not available.",
            )
        reportedErrors.forEach { msg ->
            assertTrue(
                "Expected failure detection for: $msg",
                YoutubeExtractorHelper.isChallengeOrFormatFailure(RuntimeException(msg)),
            )
        }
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
    fun `NetworkDiagnostics classifies challenge and format errors distinctly`() {
        val challengeErr =
            NetworkDiagnostics.classifyError(RuntimeException("n challenge solving failed"))
        assertEquals(NetworkDiagnostics.ErrorCategory.CHALLENGE_SOLVING_FAILED, challengeErr.category)

        val formatErr =
            NetworkDiagnostics.classifyError(RuntimeException("Only images are available for download"))
        assertEquals(NetworkDiagnostics.ErrorCategory.FORMAT_UNAVAILABLE, formatErr.category)
    }
}
