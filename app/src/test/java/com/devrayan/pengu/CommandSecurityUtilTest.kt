package com.devrayan.pengu.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CommandSecurityUtilTest {
    @Test
    fun `sanitizeMediaUrl rejects option injection and non-http schemes`() {
        assertNull(CommandSecurityUtil.sanitizeMediaUrl("--exec=id"))
        assertNull(CommandSecurityUtil.sanitizeMediaUrl("-x https://youtube.com/watch?v=1"))
        assertNull(CommandSecurityUtil.sanitizeMediaUrl("file:///etc/passwd"))
        assertNull(CommandSecurityUtil.sanitizeMediaUrl("javascript:alert(1)"))
        assertNull(CommandSecurityUtil.sanitizeMediaUrl("https://youtube.com/watch?v=1 --exec id"))
        assertNull(CommandSecurityUtil.sanitizeMediaUrl(""))
    }

    @Test
    fun `sanitizeMediaUrl accepts valid http and https urls`() {
        assertEquals(
            "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
            CommandSecurityUtil.sanitizeMediaUrl("  https://www.youtube.com/watch?v=dQw4w9WgXcQ  "),
        )
        assertEquals(
            "http://example.com/video.mp4",
            CommandSecurityUtil.sanitizeMediaUrl("http://example.com/video.mp4"),
        )
    }

    @Test
    fun `sanitizeMediaUrlList strips injected flags from multi-url input`() {
        val result =
            CommandSecurityUtil.sanitizeMediaUrlList(
                "https://youtu.be/abc --exec rm\nhttps://vimeo.com/123 -o /tmp/x"
            )
        assertEquals(listOf("https://youtu.be/abc", "https://vimeo.com/123"), result)
    }

    @Test
    fun `safeYoutubeDLRequest does not insert an end-of-options marker and rejects bad urls`() {
        val req = CommandSecurityUtil.safeYoutubeDLRequest("https://youtu.be/dQw4w9WgXcQ")
        assertFalse(req.buildCommand().contains("--"))
        assertTrue(req.buildCommand().contains("https://youtu.be/dQw4w9WgXcQ"))

        val threw =
            runCatching { CommandSecurityUtil.safeYoutubeDLRequest("--exec=sh") }.isFailure
        assertTrue(threw)
    }

    @Test
    fun `findDangerousTemplateFlags detects exec and config flags`() {
        val flags =
            CommandSecurityUtil.findDangerousTemplateFlags(
                "-f best --exec 'sh -c id' --config-locations=/tmp/x"
            )
        assertTrue(flags.contains("--exec"))
        assertTrue(flags.contains("--config-locations"))
        assertTrue(
            CommandSecurityUtil.findDangerousTemplateFlags("-f bestaudio --extract-audio").isEmpty()
        )
    }
}
