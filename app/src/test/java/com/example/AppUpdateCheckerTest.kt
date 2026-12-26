package com.example

import com.example.settings.AppUpdateChecker
import com.example.settings.CachedManifestEntry
import com.example.settings.ManifestHttpFetcher
import com.example.settings.ManifestHttpResponse
import com.example.settings.SemanticVersion
import com.example.settings.UpdateCheckResult
import com.example.settings.UpdateManifestCache
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateCheckerTest {

    private class FakeManifestCache(
        var entry: CachedManifestEntry? = null
    ) : UpdateManifestCache {
        var writeCount: Int = 0
        override suspend fun read(): CachedManifestEntry? = entry
        override suspend fun write(entry: CachedManifestEntry) {
            this.entry = entry
            writeCount++
        }
    }

    private val validManifestV12 = """
        {
          "versionCode": 12,
          "versionName": "1.2.0",
          "downloadUrl": "https://github.com/OWNER/REPO/releases/download/v1.2.0/app-release.apk",
          "sha256": "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef",
          "changelog": "Bug fixes and improvements."
        }
    """.trimIndent()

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
    fun isValidUpdateUrl_and_isValidManifestUrl_enforceStrictHttps() {
        assertTrue(AppUpdateChecker.isValidUpdateUrl("https://example.com/releases/app.apk"))
        assertFalse(AppUpdateChecker.isValidUpdateUrl("http://example.com/releases/app.apk"))
        assertFalse(AppUpdateChecker.isValidUpdateUrl("https://user@example.com/releases/app.apk"))
        assertFalse(AppUpdateChecker.isValidUpdateUrl("javascript:alert(1)"))
        assertFalse(AppUpdateChecker.isValidManifestUrl("PASTE_YOUR_VERSION_JSON_URL_HERE"))
        assertFalse(AppUpdateChecker.isValidManifestUrl(""))
        assertTrue(AppUpdateChecker.isValidManifestUrl("https://example.com/version.json"))
    }

    @Test
    fun timeouts_areStrictlyTenSeconds() {
        assertEquals(10_000, AppUpdateChecker.CONNECT_TIMEOUT_MS)
        assertEquals(10_000, AppUpdateChecker.READ_TIMEOUT_MS)
    }

    @Test
    fun parseManifestJson_parsesFullManifestAndHandlesMissingOptionalFields() {
        val full = AppUpdateChecker.parseManifestJson(validManifestV12)
        assertNotNull(full)
        assertEquals(12, full!!.versionCode)
        assertEquals("1.2.0", full.versionName)
        assertEquals("https://github.com/OWNER/REPO/releases/download/v1.2.0/app-release.apk", full.downloadUrl)
        assertEquals("0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef", full.sha256)
        assertEquals("Bug fixes and improvements.", full.changelog)

        val minimal = AppUpdateChecker.parseManifestJson(
            """
            {
              "versionCode": 5,
              "versionName": "1.0.5",
              "downloadUrl": "https://cdn.example.com/app.apk"
            }
            """.trimIndent()
        )
        assertNotNull(minimal)
        assertNull(minimal!!.sha256)
        assertEquals("", minimal.changelog)
    }

    @Test
    fun parseManifestJson_rejectsMalformedOrInvalidManifests() {
        assertNull(AppUpdateChecker.parseManifestJson("{not-json"))
        assertNull(AppUpdateChecker.parseManifestJson("""{"versionName":"1.2","downloadUrl":"https://a.com/x.apk"}"""))
        assertNull(AppUpdateChecker.parseManifestJson("""{"versionCode":"12","versionName":"1.2","downloadUrl":"https://a.com/x.apk"}"""))
        assertNull(AppUpdateChecker.parseManifestJson("""{"versionCode":12.5,"versionName":"1.2","downloadUrl":"https://a.com/x.apk"}"""))
        assertNull(AppUpdateChecker.parseManifestJson("""{"versionCode":0,"versionName":"1.2","downloadUrl":"https://a.com/x.apk"}"""))
        assertNull(AppUpdateChecker.parseManifestJson("""{"versionCode":-2,"versionName":"1.2","downloadUrl":"https://a.com/x.apk"}"""))
        assertNull(AppUpdateChecker.parseManifestJson("""{"versionCode":12,"versionName":"","downloadUrl":"https://a.com/x.apk"}"""))
        assertNull(AppUpdateChecker.parseManifestJson("""{"versionCode":12,"versionName":"1.2","downloadUrl":"http://a.com/x.apk"}"""))
        assertNull(AppUpdateChecker.parseManifestJson("""{"versionCode":12,"versionName":"1.2","downloadUrl":"https://user@a.com/x.apk"}"""))
        assertNull(AppUpdateChecker.parseManifestJson("""{"versionCode":12,"versionName":"1.2","downloadUrl":"https://a.com/x.apk","sha256":"bad-checksum"}"""))
    }

    @Test
    fun evaluateManifest_usesIntegerVersionCodeNotAlphabeticalVersionName() {
        val manifest = AppUpdateChecker.parseManifestJson(
            """
            {
              "versionCode": 10,
              "versionName": "1.2.0",
              "downloadUrl": "https://example.com/v1.2.0.apk",
              "changelog": "Major internal upgrade."
            }
            """.trimIndent()
        )!!

        // Remote versionName "1.2.0" < "9.9.9" alphabetically, but versionCode 10 > 9 -> UpdateAvailable
        val newer = AppUpdateChecker.evaluateManifest(manifest, currentVersionName = "9.9.9", currentVersionCode = 9, checkedAtMs = 100L)
        assertTrue(newer is UpdateCheckResult.UpdateAvailable)
        val avail = newer as UpdateCheckResult.UpdateAvailable
        assertEquals("1.2.0", avail.release.versionName)
        assertEquals("Major internal upgrade.", avail.release.notes)
        assertEquals("https://example.com/v1.2.0.apk", avail.release.releaseUrl)
        assertEquals(10, avail.release.versionCode)

        // Equal or lower versionCode -> UpToDate
        assertTrue(AppUpdateChecker.evaluateManifest(manifest, currentVersionName = "0.1.0", currentVersionCode = 10, checkedAtMs = 100L) is UpdateCheckResult.UpToDate)
        assertTrue(AppUpdateChecker.evaluateManifest(manifest, currentVersionName = "0.1.0", currentVersionCode = 11, checkedAtMs = 100L) is UpdateCheckResult.UpToDate)
    }

    @Test
    fun checkForUpdates_respectsPlaceholderUrl() = runTest {
        assertTrue(AppUpdateChecker.isValidManifestUrl(AppUpdateChecker.MANIFEST_URL))
        assertTrue(AppUpdateChecker.MANIFEST_URL.endsWith("/releases/latest/download/version.json"))

        var calls = 0
        val result = AppUpdateChecker.checkForUpdates(
            manifestUrl = "PASTE_YOUR_VERSION_JSON_URL_HERE",
            currentVersionName = "1.0",
            currentVersionCode = 1,
            cache = FakeManifestCache(),
            fetcher = ManifestHttpFetcher { _, _, _ ->
                calls++
                ManifestHttpResponse.Offline
            }
        )
        assertTrue(result is UpdateCheckResult.NotConfigured)
        assertEquals(0, calls)
    }

    @Test
    fun checkForUpdates_uses15MinuteCacheAndForceRefreshBypassesIt() = runTest {
        val baseTime = 1_000_000L
        val cache = FakeManifestCache(
            CachedManifestEntry(
                manifestJson = validManifestV12,
                etag = "\"etag-v12\"",
                lastCheckedAtMs = baseTime
            )
        )
        var calls = 0
        val fetcher = ManifestHttpFetcher { _, _, _ ->
            calls++
            ManifestHttpResponse.Ok(validManifestV12, etag = "\"etag-v12-new\"")
        }

        // Within 15 minutes -> cached, zero network calls
        val cachedResult = AppUpdateChecker.checkForUpdates(
            manifestUrl = "https://example.com/version.json",
            currentVersionName = "1.0",
            currentVersionCode = 1,
            cache = cache,
            fetcher = fetcher,
            forceRefresh = false,
            nowMs = baseTime + AppUpdateChecker.CACHE_TTL_MS - 1L
        )
        assertTrue(cachedResult is UpdateCheckResult.UpdateAvailable)
        assertEquals(0, calls)

        // Force refresh inside 15-minute window -> hits network
        val forcedResult = AppUpdateChecker.checkForUpdates(
            manifestUrl = "https://example.com/version.json",
            currentVersionName = "1.0",
            currentVersionCode = 1,
            cache = cache,
            fetcher = fetcher,
            forceRefresh = true,
            nowMs = baseTime + 1_000L
        )
        assertTrue(forcedResult is UpdateCheckResult.UpdateAvailable)
        assertEquals(1, calls)
        assertEquals("\"etag-v12-new\"", cache.entry?.etag)
    }

    @Test
    fun checkForUpdates_sendsIfNoneMatchAndHandles304NotModified() = runTest {
        val baseTime = 1_000_000L
        val later = baseTime + AppUpdateChecker.CACHE_TTL_MS + 5_000L
        val cache = FakeManifestCache(
            CachedManifestEntry(
                manifestJson = validManifestV12,
                etag = "\"abc123\"",
                lastCheckedAtMs = baseTime
            )
        )
        var seenIfNoneMatch: String? = null
        val result = AppUpdateChecker.checkForUpdates(
            manifestUrl = "https://example.com/version.json",
            currentVersionName = "1.0",
            currentVersionCode = 1,
            cache = cache,
            fetcher = ManifestHttpFetcher { _, ifNoneMatch, _ ->
                seenIfNoneMatch = ifNoneMatch
                ManifestHttpResponse.NotModified(etag = null)
            },
            nowMs = later
        )

        assertEquals("\"abc123\"", seenIfNoneMatch)
        assertTrue(result is UpdateCheckResult.UpdateAvailable)
        assertEquals(later, (result as UpdateCheckResult.UpdateAvailable).checkedAtMs)
        assertEquals(later, cache.entry?.lastCheckedAtMs)
        assertEquals("\"abc123\"", cache.entry?.etag)
    }

    @Test
    fun checkForUpdates_fallsBackToValidCacheWithoutOverwritingOnErrorsOrInvalidJson() = runTest {
        val baseTime = 1_000_000L
        val later = baseTime + AppUpdateChecker.CACHE_TTL_MS + 5_000L
        val cache = FakeManifestCache(
            CachedManifestEntry(
                manifestJson = validManifestV12,
                etag = "\"keep-me\"",
                lastCheckedAtMs = baseTime
            )
        )

        val responses = listOf(
            ManifestHttpResponse.Offline,
            ManifestHttpResponse.Timeout,
            ManifestHttpResponse.HttpError(500),
            ManifestHttpResponse.Ok("{broken-json", etag = "\"bad\"")
        )

        responses.forEach { response ->
            val result = AppUpdateChecker.checkForUpdates(
                manifestUrl = "https://example.com/version.json",
                currentVersionName = "1.0",
                currentVersionCode = 1,
                cache = cache,
                fetcher = ManifestHttpFetcher { _, _, _ -> response },
                nowMs = later
            )
            assertTrue(result is UpdateCheckResult.UpdateAvailable)
            assertEquals(validManifestV12, cache.entry?.manifestJson)
            assertEquals("\"keep-me\"", cache.entry?.etag)
            assertEquals(baseTime, cache.entry?.lastCheckedAtMs)
        }
    }

    @Test
    fun checkForUpdates_returnsErrorWhenNoCacheAndRequestFails() = runTest {
        val result = AppUpdateChecker.checkForUpdates(
            manifestUrl = "https://example.com/version.json",
            currentVersionName = "1.0",
            currentVersionCode = 1,
            cache = FakeManifestCache(),
            fetcher = ManifestHttpFetcher { _, _, _ -> ManifestHttpResponse.Timeout },
            nowMs = 5_000L
        )
        assertTrue(result is UpdateCheckResult.Error)
    }

    @Test
    fun checkForUpdates_clearsStaleEtagWhen200ResponseOmitsEtag() = runTest {
        val cache = FakeManifestCache(
            CachedManifestEntry(
                manifestJson = validManifestV12,
                etag = "\"old-etag\"",
                lastCheckedAtMs = 0L
            )
        )
        val result = AppUpdateChecker.checkForUpdates(
            manifestUrl = "https://example.com/version.json",
            currentVersionName = "1.0",
            currentVersionCode = 1,
            cache = cache,
            fetcher = ManifestHttpFetcher { _, _, _ ->
                ManifestHttpResponse.Ok(validManifestV12, etag = null)
            },
            nowMs = AppUpdateChecker.CACHE_TTL_MS + 10_000L
        )
        assertTrue(result is UpdateCheckResult.UpdateAvailable)
        assertNull(cache.entry?.etag)
    }
}
