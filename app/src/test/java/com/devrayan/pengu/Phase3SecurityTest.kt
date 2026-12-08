package com.devrayan.pengu.util

import com.devrayan.pengu.download.DirectFileDownloader
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase3SecurityTest {
    @Test
    fun `verifyCertAndPackageMatch fails closed on empty digests or wrong package`() {
        val emptyInstalled =
            UpdateUtil.isCertAndPackageMatch(
                installedPackageName = "com.devrayan.pengu",
                candidatePackageName = "com.devrayan.pengu",
                installedDigests = emptySet(),
                candidateDigests = setOf("abc"),
            )
        assertFalse(emptyInstalled.first)

        val wrongPkg =
            UpdateUtil.isCertAndPackageMatch(
                installedPackageName = "com.devrayan.pengu",
                candidatePackageName = "com.evil.spoof",
                installedDigests = setOf("abc"),
                candidateDigests = setOf("abc"),
            )
        assertFalse(wrongPkg.first)

        val valid =
            UpdateUtil.isCertAndPackageMatch(
                installedPackageName = "com.devrayan.pengu",
                candidatePackageName = "com.devrayan.pengu",
                installedDigests = setOf("abc"),
                candidateDigests = setOf("abc"),
            )
        assertTrue(valid.first)
    }

    @Test
    fun `DirectFileDownloader safeDestinationFile strips traversal and leading dashes`() {
        val baseDir = File(System.getProperty("java.io.tmpdir"), "pengu_dl_test").apply { mkdirs() }
        val traversed = DirectFileDownloader.safeDestinationFile(baseDir, "../../evil.apk")
        assertTrue(traversed.canonicalPath.startsWith(baseDir.canonicalFile.path + File.separator))
        assertEquals("evil.apk", traversed.name)

        val flagLike = DirectFileDownloader.safeDestinationFile(baseDir, "--exec.mp4")
        assertFalse(flagLike.name.startsWith("-"))
        assertEquals("exec.mp4", flagLike.name)
    }

    @Test
    fun `DirectFileDownloader requireHttpsDownloadUrl blocks cleartext http`() {
        assertTrue(
            runCatching { DirectFileDownloader.requireHttpsDownloadUrl("http://example.com/a.mp4") }
                .isFailure
        )
        assertTrue(
            runCatching { DirectFileDownloader.requireHttpsDownloadUrl("--out=/tmp/x") }.isFailure
        )
        assertEquals(
            "https://example.com/a.mp4",
            DirectFileDownloader.requireHttpsDownloadUrl("https://example.com/a.mp4"),
        )
    }
}
