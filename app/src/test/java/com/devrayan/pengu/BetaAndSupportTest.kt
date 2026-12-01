package com.devrayan.pengu

import com.devrayan.pengu.beta.BetaRepository
import com.devrayan.pengu.beta.ReleaseCategory
import com.devrayan.pengu.util.BETA_SERVER_URL
import com.devrayan.pengu.util.DEFAULT_BETA_SERVER_URL
import com.devrayan.pengu.util.PRE_RELEASE
import com.devrayan.pengu.util.STABLE
import com.devrayan.pengu.util.UpdateUtil
import com.devrayan.pengu.util.getStringDefault
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BetaAndSupportTest {

    @Test
    fun updateUtil_enforcesHttpsOnlyUrls() {
        assertTrue(UpdateUtil.isHttpsUrl("https://api.github.com/repos/Zeus756653658/Pengu"))
        assertTrue(UpdateUtil.isHttpsUrl("  HTTPS://beta.example.com/pengu.apk "))
        assertFalse(UpdateUtil.isHttpsUrl("http://insecure.example.com/pengu.apk"))
        assertFalse(UpdateUtil.isHttpsUrl("file:///sdcard/Download/pengu.apk"))
        assertFalse(UpdateUtil.isHttpsUrl(""))

        assertEquals(
            "https://beta.example.com/pengu.apk",
            UpdateUtil.requireHttpsUrl("  https://beta.example.com/pengu.apk  "),
        )

        var rejected = false
        try {
            UpdateUtil.requireHttpsUrl("http://insecure.example.com/pengu.apk")
        } catch (_: SecurityException) {
            rejected = true
        }
        assertTrue("Non-HTTPS download URL must throw SecurityException", rejected)
    }

    @Test
    fun updateUtil_extractsAndComputesSha256Correctly() {
        val sampleHash = "a".repeat(64)
        val otherHash = "b".repeat(64)
        val body =
            """
            ### Checksums
            - `Pengu-1.2.0-generic-universal.apk` SHA256: `$otherHash`
            - `Pengu-1.2.0-generic-arm64-v8a.apk` SHA256: `$sampleHash`
            """.trimIndent()

        assertEquals(
            sampleHash,
            UpdateUtil.extractSha256ForAsset(body, "Pengu-1.2.0-generic-arm64-v8a.apk"),
        )
        assertEquals(
            otherHash,
            UpdateUtil.extractSha256ForAsset(body, "Pengu-1.2.0-generic-universal.apk"),
        )
        assertNull(UpdateUtil.extractSha256ForAsset("No digest available", "Pengu.apk"))

        val tempFile = Files.createTempFile("pengu-sha-test-", ".bin").toFile()
        try {
            tempFile.writeText("pengu-beta-verification")
            val digest = UpdateUtil.computeSha256(tempFile)
            assertEquals(64, digest.length)
            assertTrue(digest.all { it in '0'..'9' || it in 'a'..'f' })
        } finally {
            tempFile.delete()
        }
    }

    @Test
    fun releaseChannels_keepStableAndBetaStrictlySeparated() {
        val stableOld = UpdateUtil.Release(tagName = "v1.1.0", name = "Pengu 1.1.0", preRelease = false)
        val stableNew = UpdateUtil.Release(tagName = "v1.2.0", name = "Pengu 1.2.0", preRelease = false)
        val beta1 = UpdateUtil.Release(tagName = "v1.3.0-beta.1", name = "Pengu 1.3.0-beta.1", preRelease = true)
        val beta2 = UpdateUtil.Release(tagName = "v1.3.0-beta.2", name = "Pengu 1.3.0-beta.2", preRelease = true)
        val draftBeta = UpdateUtil.Release(tagName = "v1.3.0-beta.3", name = "Draft", preRelease = true, draft = true)
        val all = listOf(stableOld, stableNew, beta1, beta2, draftBeta)

        val pickedStable = UpdateUtil.selectLatestReleaseForChannel(all, STABLE)
        val pickedBeta = UpdateUtil.selectLatestReleaseForChannel(all, PRE_RELEASE)

        assertNotNull(pickedStable)
        assertEquals("v1.2.0", pickedStable?.tagName)
        assertNotNull(pickedBeta)
        assertEquals("v1.3.0-beta.2", pickedBeta?.tagName)

        // Strict verification: Stable must exclude Beta; Beta channel picks pre-release builds
        assertFalse(UpdateUtil.matchesChannel(beta2, STABLE))
        assertFalse(UpdateUtil.matchesChannel(stableNew, PRE_RELEASE))
        assertFalse(UpdateUtil.matchesChannel(draftBeta, PRE_RELEASE))
    }

    @Test
    fun betaRepository_classifiesBetaStableArchivedAndNeverAutoSwitchesChannel() {
        val stableOld = UpdateUtil.Release(tagName = "v1.1.0", name = "Pengu 1.1.0", preRelease = false)
        val stableNew = UpdateUtil.Release(tagName = "v1.2.0", name = "Pengu 1.2.0", preRelease = false)
        val betaOld = UpdateUtil.Release(tagName = "v1.3.0-beta.1", name = "Pengu 1.3.0-beta.1", preRelease = true)
        val betaNew = UpdateUtil.Release(tagName = "v1.3.0-beta.2", name = "Pengu 1.3.0-beta.2", preRelease = true)
        val draftRel = UpdateUtil.Release(tagName = "v1.3.0-beta.3", draft = true, preRelease = true)

        assertEquals(
            ReleaseCategory.STABLE,
            BetaRepository.classifyReleaseCategory(stableNew, stableNew, betaNew),
        )
        assertEquals(
            ReleaseCategory.ARCHIVED,
            BetaRepository.classifyReleaseCategory(stableOld, stableNew, betaNew),
        )
        assertEquals(
            ReleaseCategory.BETA,
            BetaRepository.classifyReleaseCategory(betaNew, stableNew, betaNew),
        )
        assertEquals(
            ReleaseCategory.ARCHIVED,
            BetaRepository.classifyReleaseCategory(betaOld, stableNew, betaNew),
        )
        assertEquals(
            ReleaseCategory.ARCHIVED,
            BetaRepository.classifyReleaseCategory(draftRel, stableNew, betaNew),
        )

        // Background checks must NEVER change the user's selected channel
        assertEquals(
            STABLE,
            BetaRepository.validateChannelSwitch(
                requestedChannel = PRE_RELEASE,
                isAutoBackgroundCheck = true,
                currentChannel = STABLE,
            ),
        )
        // Explicit user opt-in switches channel cleanly
        assertEquals(
            PRE_RELEASE,
            BetaRepository.validateChannelSwitch(
                requestedChannel = PRE_RELEASE,
                isAutoBackgroundCheck = false,
                currentChannel = STABLE,
            ),
        )
    }

    @Test
    fun betaRepository_parsesKnownBugsExperimentalFeaturesAndShaFromNotes() {
        val expectedHash = "c1d2".repeat(16)
        val notes =
            """
            # Pengu 1.3.0-beta.1
            ## Experimental Features
            - Fast Beta Ringtone Presets
            - Hardware EQ Boost v2

            ## Known Bugs
            - Minor delay refreshing queue count on cold start
            - PiP auto-enter toggle needs restart

            SHA256: $expectedHash
            """.trimIndent()

        val parsed =
            BetaRepository.parseBetaReleaseMetadata(
                body = notes,
                explicitKnownBugs = listOf("Minor delay refreshing queue count on cold start"),
            )

        assertEquals(2, parsed.experimentalFeatures.size)
        assertEquals(2, parsed.knownBugs.size)
        assertEquals(expectedHash, parsed.sha256Hex)
    }

    @Test
    fun defaultBetaServerUrl_pointsToHttpsRailwayBackend() {
        assertTrue(UpdateUtil.isHttpsUrl(DEFAULT_BETA_SERVER_URL))
        assertEquals(DEFAULT_BETA_SERVER_URL, BETA_SERVER_URL.getStringDefault())
        assertTrue(DEFAULT_BETA_SERVER_URL.startsWith("https://"))
    }

    @Test
    fun updateUtil_mapsServerReleasesAndResolvesRelativeApks() {
        val base = DEFAULT_BETA_SERVER_URL
        assertEquals(
            "$base/apks/Pengu-1.3.2-beta.1.apk",
            UpdateUtil.resolveServerApkUrl(base, "/apks/Pengu-1.3.2-beta.1.apk"),
        )
        assertNull(UpdateUtil.resolveServerApkUrl(base, "http://insecure.example.com/app.apk"))

        val validSha = "d4e5".repeat(16)
        val pushedBeta =
            UpdateUtil.ServerReleaseDto(
                id = "rel_1",
                version = "1.3.2-beta.1",
                channel = "beta",
                releaseNotes = "- New live update alerts",
                apkUrl = "/apks/Pengu-1.3.2-beta.1.apk",
                sha256 = validSha,
                enabled = true,
            )
        val disabledBeta =
            pushedBeta.copy(id = "rel_2", version = "1.3.3-beta.1", enabled = false)
        val archivedRel =
            pushedBeta.copy(id = "rel_3", version = "1.3.4-beta.1", channel = "archived")
        val pushedStable =
            pushedBeta.copy(id = "rel_4", version = "1.4.0", channel = "stable")

        val mapped =
            listOfNotNull(
                UpdateUtil.mapServerReleaseToRelease(pushedBeta, base),
                UpdateUtil.mapServerReleaseToRelease(disabledBeta, base),
                UpdateUtil.mapServerReleaseToRelease(archivedRel, base),
                UpdateUtil.mapServerReleaseToRelease(pushedStable, base),
            )

        assertEquals(2, mapped.size)
        val betaPicked = UpdateUtil.selectLatestReleaseForChannel(mapped, PRE_RELEASE)
        val stablePicked = UpdateUtil.selectLatestReleaseForChannel(mapped, STABLE)
        assertEquals("v1.3.2-beta.1", betaPicked?.tagName)
        assertEquals(
            "$base/apks/Pengu-1.3.2-beta.1.apk",
            betaPicked?.assets?.firstOrNull()?.browserDownloadUrl,
        )
        assertEquals("sha256:$validSha", betaPicked?.assets?.firstOrNull()?.digest)
        assertEquals("v1.4.0", stablePicked?.tagName)
    }

    @Test
    fun betaRepository_extractPlainErrorMessage_stripsRawHttpAndJson() {
        // Server JSON error message (like in user screenshot)
        val jsonError = """{"error":"Closed Beta is not accepting requests"}"""
        assertEquals(
            "Closed Beta is not accepting requests",
            BetaRepository.extractPlainErrorMessage(403, jsonError),
        )

        // Server message alternative key
        val jsonMsg = """{"message":"Seats are full"}"""
        assertEquals(
            "Seats are full",
            BetaRepository.extractPlainErrorMessage(403, jsonMsg),
        )

        // Fallback for non-JSON or blank error
        assertEquals(
            "Access denied. Please check your invite code or try again later.",
            BetaRepository.extractPlainErrorMessage(403, "Not Authorized"),
        )
        assertEquals(
            "Server is temporarily unavailable. Please try again later.",
            BetaRepository.extractPlainErrorMessage(503, ""),
        )
    }

    @Test
    fun hotfixManager_computesPatchedVersionsAndValidatesManifests() {
        assertEquals("1.0.1", com.devrayan.pengu.util.HotfixManager.computePatchedVersion("1.0.0", 1))
        assertEquals(
            "1.3.4-beta.6",
            com.devrayan.pengu.util.HotfixManager.computePatchedVersion("1.3.3-beta.6", 1),
        )

        val valid =
            com.devrayan.pengu.util.HotfixManager.HotfixManifest(
                targetVersion = "1.3.3-beta.6",
                hotfixPatch = 1,
                zipUrl = "https://github.com/Zeus756653658/Pengu/releases/download/hotfix/patch.zip",
            )
        assertTrue(
            com.devrayan.pengu.util.HotfixManager.isManifestApplicable(
                manifest = valid,
                currentBaseVersion = "1.3.3-beta.6",
                appliedBaseVersion = "",
                appliedPatch = 0,
            )
        )
        assertFalse(
            com.devrayan.pengu.util.HotfixManager.isManifestApplicable(
                manifest = valid,
                currentBaseVersion = "1.3.3-beta.6",
                appliedBaseVersion = "1.3.3-beta.6",
                appliedPatch = 1,
            )
        )
        assertFalse(
            com.devrayan.pengu.util.HotfixManager.isManifestApplicable(
                manifest = valid.copy(zipUrl = "http://insecure.example.com/patch.zip"),
                currentBaseVersion = "1.3.3-beta.6",
                appliedBaseVersion = "",
                appliedPatch = 0,
            )
        )
    }
}
