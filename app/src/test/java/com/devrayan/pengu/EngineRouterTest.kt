package com.devrayan.pengu

import com.devrayan.pengu.download.EngineRouter
import org.junit.Assert.assertEquals
import org.junit.Test

class EngineRouterTest {

    @Test
    fun `direct binary files route to DIRECT_FILE pipeline`() {
        assertEquals(
            EngineRouter.DownloadPipeline.DIRECT_FILE,
            EngineRouter.classify("https://example.com/releases/app-release.apk"),
        )
        assertEquals(
            EngineRouter.DownloadPipeline.DIRECT_FILE,
            EngineRouter.classify("https://example.com/archive.zip?dl=1"),
        )
    }

    @Test
    fun `youtube urls route to MEDIA_YTDLP pipeline`() {
        assertEquals(
            EngineRouter.DownloadPipeline.MEDIA_YTDLP,
            EngineRouter.classify("https://www.youtube.com/watch?v=dQw4w9WgXcQ"),
        )
    }

    @Test
    fun `extractDisplayName extracts filename from direct url`() {
        assertEquals(
            "app-release.apk",
            EngineRouter.extractDisplayName("https://example.com/releases/app-release.apk?dl=1"),
        )
    }
}
