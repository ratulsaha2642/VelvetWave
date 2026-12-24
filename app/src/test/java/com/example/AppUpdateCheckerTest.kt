package com.example

import com.example.settings.AppUpdateChecker
import com.example.settings.SemanticVersion
import com.example.settings.UpdateCheckResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateCheckerTest {

    @Test
    fun semanticVersion_comparesProperly() {
        val v10 = SemanticVersion.parse("1.0")!!
        val v100 = SemanticVersion.parse("v1.0.0")!!
        val v101 = SemanticVersion.parse("1.0.1")!!
        val v12 = SemanticVersion.parse("v1.2")!!
        val v110 = SemanticVersion.parse("1.10.0")!!
        val v200Beta = SemanticVersion.parse("2.0.0-beta.1")!!
        val v200 = SemanticVersion.parse("2.0.0")!!

        assertEquals(0, v10.compareTo(v100))
        assertTrue(v10 < v101)
        assertTrue(v12 < v110)
        assertTrue(v200Beta < v200)
        assertNull(SemanticVersion.parse("latest-main"))
        assertNull(SemanticVersion.parse("not-a-version"))
    }

    @Test
    fun normalizeGitHubRepo_acceptsValidFormsAndRejectsUnsafeInputs() {
        assertEquals("acme/VelvetWave", AppUpdateChecker.normalizeGitHubRepo("acme/VelvetWave"))
        assertEquals("acme/VelvetWave", AppUpdateChecker.normalizeGitHubRepo("https://github.com/acme/VelvetWave"))
        assertEquals("acme/VelvetWave", AppUpdateChecker.normalizeGitHubRepo("https://github.com/acme/VelvetWave.git"))
        assertNull(AppUpdateChecker.normalizeGitHubRepo(""))
        assertNull(AppUpdateChecker.normalizeGitHubRepo("../etc"))
        assertNull(AppUpdateChecker.normalizeGitHubRepo("http://github.com/acme/VelvetWave"))
        assertNull(AppUpdateChecker.normalizeGitHubRepo("https://evil.com/acme/VelvetWave"))
        assertNull(AppUpdateChecker.normalizeGitHubRepo("https://github.com/acme/VelvetWave?foo=bar"))
        assertNull(AppUpdateChecker.normalizeGitHubRepo("acme/VelvetWave/extra"))
    }

    @Test
    fun resolveRepository_usesDefaultWhenBlankOrInvalid() {
        assertEquals(AppUpdateChecker.defaultRepository, AppUpdateChecker.resolveRepository(""))
        assertEquals(AppUpdateChecker.defaultRepository, AppUpdateChecker.resolveRepository("invalid"))
        assertEquals("fork/VelvetWave", AppUpdateChecker.resolveRepository("https://github.com/fork/VelvetWave"))
    }

    @Test
    fun isTrustedGitHubUrl_blocksSpoofedAndNonHttpsUrls() {
        assertTrue(AppUpdateChecker.isTrustedGitHubUrl("https://github.com/acme/VelvetWave/releases/tag/v1.1.0"))
        assertFalse(AppUpdateChecker.isTrustedGitHubUrl("http://github.com/acme/VelvetWave/releases"))
        assertFalse(AppUpdateChecker.isTrustedGitHubUrl("https://github.com.evil.com/acme/VelvetWave"))
        assertFalse(AppUpdateChecker.isTrustedGitHubUrl("https://github.com@evil.com/acme/VelvetWave"))
        assertFalse(AppUpdateChecker.isTrustedGitHubUrl("javascript:alert(1)"))
    }

    @Test
    fun parseLatestReleaseJson_prefersSignedReleaseApkAndChecksum() {
        val sampleJson = """
            {
              "tag_name": "v1.2.0",
              "name": "VelvetWave v1.2.0",
              "body": "Improved startup speed and equalizer presets.",
              "html_url": "https://github.com/acme/VelvetWave/releases/tag/v1.2.0",
              "published_at": "2026-12-24T10:00:00Z",
              "prerelease": false,
              "assets": [
                {
                  "name": "VelvetWave-v1.2.0-b2-release-unsigned.apk",
                  "browser_download_url": "https://github.com/acme/VelvetWave/releases/download/v1.2.0/VelvetWave-v1.2.0-b2-release-unsigned.apk",
                  "size": 19000000
                },
                {
                  "name": "VelvetWave-v1.2.0-b2-debug.apk",
                  "browser_download_url": "https://github.com/acme/VelvetWave/releases/download/v1.2.0/VelvetWave-v1.2.0-b2-debug.apk",
                  "size": 30000000
                },
                {
                  "name": "VelvetWave-v1.2.0-b2-release.apk",
                  "browser_download_url": "https://github.com/acme/VelvetWave/releases/download/v1.2.0/VelvetWave-v1.2.0-b2-release.apk",
                  "size": 20000000
                },
                {
                  "name": "SHA256SUMS.txt",
                  "browser_download_url": "https://github.com/acme/VelvetWave/releases/download/v1.2.0/SHA256SUMS.txt",
                  "size": 128
                }
              ]
            }
        """.trimIndent()

        val result = AppUpdateChecker.parseLatestReleaseJson(sampleJson, currentVersion = "1.0", checkedAtMs = 1234L)
        assertTrue(result is UpdateCheckResult.UpdateAvailable)
        val available = result as UpdateCheckResult.UpdateAvailable
        assertEquals("1.2.0", available.release.versionName)
        assertEquals("VelvetWave-v1.2.0-b2-release.apk", available.release.apkAssetName)
        assertEquals("2026-12-24", available.release.publishedAt)
        assertNotNull(available.release.checksumUrl)
        assertEquals("19.1 MB", AppUpdateChecker.formatFileSize(available.release.apkSizeBytes))
    }

    @Test
    fun parseLatestReleaseJson_returnsUpToDateWhenSameOrOlder() {
        val sampleJson = """
            {
              "tag_name": "v1.0.0",
              "name": "VelvetWave v1.0.0",
              "body": "Initial release",
              "html_url": "https://github.com/acme/VelvetWave/releases/tag/v1.0.0",
              "prerelease": false,
              "assets": []
            }
        """.trimIndent()

        val result = AppUpdateChecker.parseLatestReleaseJson(sampleJson, currentVersion = "1.0", checkedAtMs = 5678L)
        assertTrue(result is UpdateCheckResult.UpToDate)
    }

    @Test
    fun parseLatestReleaseJson_rejectsUntrustedReleaseUrl() {
        val sampleJson = """
            {
              "tag_name": "v2.0.0",
              "html_url": "https://evil.example/releases/v2.0.0",
              "assets": []
            }
        """.trimIndent()

        val result = AppUpdateChecker.parseLatestReleaseJson(sampleJson, currentVersion = "1.0")
        assertTrue(result is UpdateCheckResult.Error)
    }
}
