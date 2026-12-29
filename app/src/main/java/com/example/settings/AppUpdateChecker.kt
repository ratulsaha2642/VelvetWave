package com.example.settings

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.URI
import java.net.URL
import java.net.UnknownHostException
import java.util.Locale
import javax.net.ssl.HttpsURLConnection

private val Context.updateManifestDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "velvetwave_update_cache"
)

/**
 * Comparable semantic version parsed from app version names or release tags
 * (e.g., "1.0", "v1.2.3", "2.0.0-beta.1").
 */
data class SemanticVersion(
    val major: Int,
    val minor: Int,
    val patch: Int,
    val preRelease: String? = null
) : Comparable<SemanticVersion> {

    override fun compareTo(other: SemanticVersion): Int {
        major.compareTo(other.major).takeIf { it != 0 }?.let { return it }
        minor.compareTo(other.minor).takeIf { it != 0 }?.let { return it }
        patch.compareTo(other.patch).takeIf { it != 0 }?.let { return it }

        val thisPre = preRelease
        val otherPre = other.preRelease
        return when {
            thisPre == null && otherPre == null -> 0
            thisPre == null -> 1 // stable > pre-release
            otherPre == null -> -1
            else -> comparePreRelease(thisPre, otherPre)
        }
    }

    private fun comparePreRelease(a: String, b: String): Int {
        val partsA = a.split('.')
        val partsB = b.split('.')
        val count = minOf(partsA.size, partsB.size)
        for (i in 0 until count) {
            val pa = partsA[i]
            val pb = partsB[i]
            val na = pa.toIntOrNull()
            val nb = pb.toIntOrNull()
            val cmp = when {
                na != null && nb != null -> na.compareTo(nb)
                na != null -> -1 // numeric identifiers have lower precedence
                nb != null -> 1
                else -> pa.compareTo(pb)
            }
            if (cmp != 0) return cmp
        }
        return partsA.size.compareTo(partsB.size)
    }

    companion object {
        private val regex = Regex("""^[vV]?(\d+)(?:\.(\d+))?(?:\.(\d+))?(?:-([0-9A-Za-z.-]+))?(?:\+[0-9A-Za-z.-]+)?$""")

        fun parse(raw: String): SemanticVersion? {
            val match = regex.matchEntire(raw.trim()) ?: return null
            val major = match.groupValues[1].toIntOrNull() ?: return null
            val minor = match.groupValues[2].takeIf { it.isNotEmpty() }?.toIntOrNull() ?: 0
            val patch = match.groupValues[3].takeIf { it.isNotEmpty() }?.toIntOrNull() ?: 0
            val pre = match.groupValues[4].takeIf { it.isNotEmpty() }
            return SemanticVersion(major, minor, patch, pre)
        }
    }
}

/**
 * Validated static update manifest loaded from version.json.
 */
data class UpdateManifest(
    val versionCode: Int,
    val versionName: String,
    val downloadUrl: String,
    val sha256: String? = null,
    val changelog: String = ""
)

data class CachedManifestEntry(
    val manifestJson: String,
    val etag: String? = null,
    val lastCheckedAtMs: Long = 0L
)

interface UpdateManifestCache {
    suspend fun read(): CachedManifestEntry?
    suspend fun write(entry: CachedManifestEntry)
}

internal class DataStoreUpdateManifestCache(context: Context) : UpdateManifestCache {
    private val appContext = context.applicationContext

    override suspend fun read(): CachedManifestEntry? {
        val prefs = appContext.updateManifestDataStore.data
            .catch { error ->
                if (error is IOException) emit(emptyPreferences()) else throw error
            }
            .first()
        val manifestJson = prefs[KEY_MANIFEST_JSON]?.takeIf { it.isNotBlank() } ?: return null
        val etag = prefs[KEY_ETAG]?.takeIf { it.isNotBlank() }
        val checkedAtMs = prefs[KEY_LAST_CHECKED_AT_MS] ?: 0L
        return CachedManifestEntry(
            manifestJson = manifestJson,
            etag = etag,
            lastCheckedAtMs = checkedAtMs
        )
    }

    override suspend fun write(entry: CachedManifestEntry) {
        try {
            appContext.updateManifestDataStore.edit { prefs ->
                prefs[KEY_MANIFEST_JSON] = entry.manifestJson
                prefs[KEY_LAST_CHECKED_AT_MS] = entry.lastCheckedAtMs
                val cleanEtag = entry.etag
                if (cleanEtag != null) {
                    prefs[KEY_ETAG] = cleanEtag
                } else {
                    prefs.remove(KEY_ETAG)
                }
            }
        } catch (_: IOException) {
            // Cache write failures should never break or crash the app.
        }
    }

    companion object {
        private val KEY_MANIFEST_JSON = stringPreferencesKey("cached_manifest_json")
        private val KEY_ETAG = stringPreferencesKey("cached_manifest_etag")
        private val KEY_LAST_CHECKED_AT_MS = longPreferencesKey("cached_manifest_checked_at_ms")
    }
}

sealed interface ManifestHttpResponse {
    data class Ok(val body: String, val etag: String?) : ManifestHttpResponse
    data class NotModified(val etag: String?) : ManifestHttpResponse
    data class HttpError(val statusCode: Int) : ManifestHttpResponse
    data object Offline : ManifestHttpResponse
    data object Timeout : ManifestHttpResponse
    data object NetworkError : ManifestHttpResponse
}

fun interface ManifestHttpFetcher {
    suspend fun fetch(url: String, ifNoneMatch: String?, userAgent: String): ManifestHttpResponse
}

data class AppReleaseInfo(
    val tagName: String,
    val versionName: String,
    val title: String,
    val notes: String,
    val publishedAt: String,
    val isPreRelease: Boolean,
    val releaseUrl: String,
    val apkAssetName: String? = null,
    val apkDownloadUrl: String? = null,
    val apkSizeBytes: Long = 0L,
    val checksumUrl: String? = null,
    val versionCode: Int = 0,
    val sha256: String? = null
)

sealed interface UpdateCheckResult {
    data object NotConfigured : UpdateCheckResult
    data class UpToDate(
        val currentVersion: String,
        val latestVersion: String,
        val checkedAtMs: Long,
        val releaseUrl: String?
    ) : UpdateCheckResult

    data class UpdateAvailable(
        val currentVersion: String,
        val release: AppReleaseInfo,
        val checkedAtMs: Long
    ) : UpdateCheckResult

    data class Error(val message: String) : UpdateCheckResult
}

/**
 * Checks a static version.json manifest over HTTPS without third-party networking libraries
 * or REQUEST_INSTALL_PACKAGES. Uses integer versionCode comparison, persistent DataStore caching
 * (15-minute TTL), conditional ETag/If-None-Match requests (HTTP 304), strict 10-second timeouts,
 * and falls back gracefully to the last valid cached manifest on failures.
 */
object AppUpdateChecker {

    /**
     * Static HTTPS URL for the update manifest (version.json) published automatically
     * by .github/workflows/android-build.yml on each signed GitHub Release.
     */
    val MANIFEST_URL: String
        get() = "https://github.com/$defaultRepository/releases/latest/download/version.json"

    const val CONNECT_TIMEOUT_MS: Int = 10_000
    const val READ_TIMEOUT_MS: Int = 10_000
    const val CACHE_TTL_MS: Long = 15 * 60 * 1_000L

    private const val MAX_RESPONSE_BYTES = 256 * 1024 // 256 KB cap for low-RAM safety
    private const val MAX_REDIRECTS = 3
    private const val MAX_CHANGELOG_CHARS = 4_000
    private const val MAX_VERSION_NAME_CHARS = 64
    private const val MAX_ETAG_CHARS = 256

    private val repoSegmentRegex = Regex("""^[A-Za-z0-9._-]+$""")
    private val sha256HexRegex = Regex("""^[0-9a-f]{64}$""")
    private val json = Json { ignoreUnknownKeys = true }
    private val checkMutex = Mutex()

    private val defaultHttpFetcher = ManifestHttpFetcher { url, ifNoneMatch, userAgent ->
        withContext(Dispatchers.IO) {
            executeManifestGet(url, ifNoneMatch, userAgent)
        }
    }

    val defaultRepository: String
        get() = normalizeGitHubRepo(BuildConfig.GITHUB_REPO) ?: "ratulsaha2642/VelvetWave"

    fun resolveRepository(configuredInput: String): String {
        return normalizeGitHubRepo(configuredInput) ?: defaultRepository
    }

    fun normalizeGitHubRepo(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null

        val path = when {
            trimmed.startsWith("https://github.com/", ignoreCase = true) -> {
                val uri = runCatching { URI(trimmed) }.getOrNull() ?: return null
                if (!uri.scheme.equals("https", ignoreCase = true) ||
                    !uri.host.equals("github.com", ignoreCase = true) ||
                    uri.userInfo != null ||
                    uri.rawQuery != null ||
                    uri.rawFragment != null
                ) {
                    return null
                }
                uri.path.trim('/')
            }
            trimmed.contains("://") -> return null
            else -> trimmed.trim('/')
        }.removeSuffix(".git").trimEnd('/')

        val segments = path.split('/').filter { it.isNotEmpty() }
        if (segments.size != 2) return null
        val owner = segments[0]
        val repo = segments[1]
        if (owner == "." || owner == ".." || repo == "." || repo == "..") return null
        if (!repoSegmentRegex.matches(owner) || !repoSegmentRegex.matches(repo)) return null
        return "$owner/$repo"
    }

    fun isTrustedGitHubUrl(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        if (!trimmed.startsWith("https://github.com/", ignoreCase = true)) return false
        val uri = runCatching { URI(trimmed) }.getOrNull() ?: return false
        return uri.scheme.equals("https", ignoreCase = true) &&
            uri.host.equals("github.com", ignoreCase = true) &&
            uri.userInfo == null
    }

    /**
     * Validates that a manifest or download URL is strictly HTTPS, has a valid host,
     * contains no userInfo credentials, and contains no control/whitespace characters.
     */
    fun isValidUpdateUrl(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty() || trimmed.any { it.isWhitespace() || it.isISOControl() }) {
            return false
        }
        val uri = runCatching { URI(trimmed) }.getOrNull() ?: return false
        val host = uri.host?.lowercase()?.trimEnd('.') ?: return false
        return uri.scheme.equals("https", ignoreCase = true) &&
            host.isNotBlank() &&
            uri.userInfo == null &&
            !isPrivateOrLoopbackHost(host)
    }

    private fun isPrivateOrLoopbackHost(host: String): Boolean {
        val unbracketed = host.removePrefix("[").removeSuffix("]")
        if (unbracketed == "localhost" ||
            unbracketed.endsWith(".localhost") ||
            unbracketed == "0.0.0.0" ||
            unbracketed == "::1" ||
            unbracketed == "::" ||
            unbracketed.startsWith("fe80:") ||
            unbracketed.startsWith("fc") ||
            unbracketed.startsWith("fd")
        ) {
            return true
        }
        val octets = unbracketed.split('.')
        if (octets.size == 4 && octets.all { it.toIntOrNull() in 0..255 }) {
            val a = octets[0].toInt()
            val b = octets[1].toInt()
            return a == 127 ||
                a == 10 ||
                (a == 169 && b == 254) ||
                (a == 172 && b in 16..31) ||
                (a == 192 && b == 168) ||
                a == 0
        }
        return false
    }

    fun isValidManifestUrl(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty() || trimmed.contains("PASTE_YOUR_VERSION_JSON_URL_HERE", ignoreCase = true)) {
            return false
        }
        return isValidUpdateUrl(trimmed)
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return ""
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb >= 1.0) {
            String.format(Locale.US, "%.1f MB", mb)
        } else {
            val kb = (bytes / 1024.0).coerceAtLeast(1.0)
            String.format(Locale.US, "%.0f KB", kb)
        }
    }

    /**
     * Safely retrieves the installed app's integer versionCode from Android package metadata.
     */
    fun getInstalledVersionCode(context: Context): Int {
        return runCatching {
            val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, 0)
            }
            PackageInfoCompat.getLongVersionCode(pkgInfo)
                .coerceIn(0L, Int.MAX_VALUE.toLong())
                .toInt()
        }.getOrDefault(BuildConfig.VERSION_CODE)
    }

    /**
     * Strictly parses and validates a static version.json manifest payload.
     * Returns null on malformed JSON, missing required fields, invalid versionCode,
     * invalid downloadUrl, or malformed non-empty sha256 digest.
     */
    fun parseManifestJson(rawJson: String): UpdateManifest? {
        val root = runCatching { json.parseToJsonElement(rawJson) as? JsonObject }.getOrNull()
            ?: return null

        val versionCode = root["versionCode"].asStrictPositiveInt() ?: return null
        val versionName = root["versionName"].asStrictNonBlankString()
            ?.take(MAX_VERSION_NAME_CHARS)
            ?: return null
        val downloadUrl = root["downloadUrl"].asStrictNonBlankString()
            ?.takeIf { isValidUpdateUrl(it) }
            ?: return null

        val sha256 = parseOptionalSha256(root["sha256"]) ?: run {
            val rawSha = root["sha256"]
            if (rawSha == null || rawSha is kotlinx.serialization.json.JsonNull) {
                null
            } else {
                val content = (rawSha as? JsonPrimitive)?.contentOrNull?.trim()
                if (content.isNullOrEmpty()) null else return null
            }
        }

        val changelog = (root["changelog"] as? JsonPrimitive)
            ?.takeIf { it.isString }
            ?.contentOrNull
            ?.trim()
            ?.take(MAX_CHANGELOG_CHARS)
            .orEmpty()

        return UpdateManifest(
            versionCode = versionCode,
            versionName = versionName,
            downloadUrl = downloadUrl,
            sha256 = sha256,
            changelog = changelog
        )
    }

    /**
     * Evaluates a validated manifest against the installed app versionCode using strict
     * integer comparison. Never compares versionName strings alphabetically.
     */
    fun evaluateManifest(
        manifest: UpdateManifest,
        currentVersionName: String,
        currentVersionCode: Int,
        checkedAtMs: Long = System.currentTimeMillis()
    ): UpdateCheckResult {
        val displayVersion = manifest.versionName.removePrefix("v").removePrefix("V")
        return if (manifest.versionCode > currentVersionCode) {
            UpdateCheckResult.UpdateAvailable(
                currentVersion = currentVersionName,
                release = AppReleaseInfo(
                    tagName = "v$displayVersion",
                    versionName = displayVersion,
                    title = "v$displayVersion",
                    notes = manifest.changelog,
                    publishedAt = "",
                    isPreRelease = false,
                    releaseUrl = manifest.downloadUrl,
                    apkAssetName = null,
                    apkDownloadUrl = null,
                    apkSizeBytes = 0L,
                    checksumUrl = null,
                    versionCode = manifest.versionCode,
                    sha256 = manifest.sha256
                ),
                checkedAtMs = checkedAtMs
            )
        } else {
            UpdateCheckResult.UpToDate(
                currentVersion = currentVersionName,
                latestVersion = displayVersion,
                checkedAtMs = checkedAtMs,
                releaseUrl = manifest.downloadUrl
            )
        }
    }

    /**
     * Checks for updates using the configured static version.json manifest with persistent
     * DataStore caching, 15-minute throttle, ETag/If-None-Match conditional requests,
     * strict 10-second timeouts, and graceful fallback to the last valid cache.
     */
    suspend fun checkForUpdates(
        context: Context,
        manifestUrl: String = MANIFEST_URL,
        currentVersionName: String = BuildConfig.VERSION_NAME,
        currentVersionCode: Int = getInstalledVersionCode(context),
        forceRefresh: Boolean = false
    ): UpdateCheckResult = checkForUpdates(
        manifestUrl = manifestUrl,
        currentVersionName = currentVersionName,
        currentVersionCode = currentVersionCode,
        cache = DataStoreUpdateManifestCache(context),
        fetcher = defaultHttpFetcher,
        forceRefresh = forceRefresh,
        nowMs = System.currentTimeMillis()
    )

    internal suspend fun checkForUpdates(
        manifestUrl: String,
        currentVersionName: String,
        currentVersionCode: Int,
        cache: UpdateManifestCache,
        fetcher: ManifestHttpFetcher,
        forceRefresh: Boolean = false,
        nowMs: Long = System.currentTimeMillis()
    ): UpdateCheckResult = checkMutex.withLock {
        if (!isValidManifestUrl(manifestUrl)) {
            return@withLock UpdateCheckResult.NotConfigured
        }

        val cachedEntry = withContext(Dispatchers.IO) {
            runCatching { cache.read() }.getOrNull()
        }
        val cachedManifest = cachedEntry?.manifestJson?.let { parseManifestJson(it) }
        val elapsedMs = if (cachedEntry != null) nowMs - cachedEntry.lastCheckedAtMs else Long.MAX_VALUE

        if (!forceRefresh && cachedEntry != null && cachedManifest != null && elapsedMs in 0 until CACHE_TTL_MS) {
            return@withLock evaluateManifest(
                manifest = cachedManifest,
                currentVersionName = currentVersionName,
                currentVersionCode = currentVersionCode,
                checkedAtMs = cachedEntry.lastCheckedAtMs
            )
        }

        val requestEtag = if (cachedManifest != null) sanitizeEtag(cachedEntry?.etag) else null
        val userAgent = "VelvetWave/$currentVersionName"
        val response = fetcher.fetch(
            url = manifestUrl.trim(),
            ifNoneMatch = requestEtag,
            userAgent = userAgent
        )

        when (response) {
            is ManifestHttpResponse.Ok -> {
                val parsed = parseManifestJson(response.body)
                if (parsed != null) {
                    val newEtag = sanitizeEtag(response.etag)
                    withContext(Dispatchers.IO) {
                        cache.write(
                            CachedManifestEntry(
                                manifestJson = response.body,
                                etag = newEtag,
                                lastCheckedAtMs = nowMs
                            )
                        )
                    }
                    evaluateManifest(
                        manifest = parsed,
                        currentVersionName = currentVersionName,
                        currentVersionCode = currentVersionCode,
                        checkedAtMs = nowMs
                    )
                } else {
                    fallbackToCacheOrError(
                        cachedManifest = cachedManifest,
                        cachedCheckedAtMs = cachedEntry?.lastCheckedAtMs ?: nowMs,
                        currentVersionName = currentVersionName,
                        currentVersionCode = currentVersionCode,
                        errorMessage = "Update information was incomplete or invalid."
                    )
                }
            }

            is ManifestHttpResponse.NotModified -> {
                if (cachedEntry != null && cachedManifest != null) {
                    val updatedEtag = sanitizeEtag(response.etag) ?: cachedEntry.etag
                    withContext(Dispatchers.IO) {
                        cache.write(
                            cachedEntry.copy(
                                etag = updatedEtag,
                                lastCheckedAtMs = nowMs
                            )
                        )
                    }
                    evaluateManifest(
                        manifest = cachedManifest,
                        currentVersionName = currentVersionName,
                        currentVersionCode = currentVersionCode,
                        checkedAtMs = nowMs
                    )
                } else {
                    UpdateCheckResult.Error("Unable to read update information right now.")
                }
            }

            is ManifestHttpResponse.HttpError -> fallbackToCacheOrError(
                cachedManifest = cachedManifest,
                cachedCheckedAtMs = cachedEntry?.lastCheckedAtMs ?: nowMs,
                currentVersionName = currentVersionName,
                currentVersionCode = currentVersionCode,
                errorMessage = when (response.statusCode) {
                    HttpsURLConnection.HTTP_NOT_FOUND -> "No updates available yet."
                    HttpsURLConnection.HTTP_FORBIDDEN, 429 -> "Too many checks. Please try again later."
                    else -> "Unable to check for updates right now (HTTP ${response.statusCode})."
                }
            )

            ManifestHttpResponse.Offline -> fallbackToCacheOrError(
                cachedManifest = cachedManifest,
                cachedCheckedAtMs = cachedEntry?.lastCheckedAtMs ?: nowMs,
                currentVersionName = currentVersionName,
                currentVersionCode = currentVersionCode,
                errorMessage = "No internet connection. Connect to check for updates."
            )

            ManifestHttpResponse.Timeout -> fallbackToCacheOrError(
                cachedManifest = cachedManifest,
                cachedCheckedAtMs = cachedEntry?.lastCheckedAtMs ?: nowMs,
                currentVersionName = currentVersionName,
                currentVersionCode = currentVersionCode,
                errorMessage = "Connection timed out while checking for updates."
            )

            ManifestHttpResponse.NetworkError -> fallbackToCacheOrError(
                cachedManifest = cachedManifest,
                cachedCheckedAtMs = cachedEntry?.lastCheckedAtMs ?: nowMs,
                currentVersionName = currentVersionName,
                currentVersionCode = currentVersionCode,
                errorMessage = "Could not check for updates right now."
            )
        }
    }

    private fun fallbackToCacheOrError(
        cachedManifest: UpdateManifest?,
        cachedCheckedAtMs: Long,
        currentVersionName: String,
        currentVersionCode: Int,
        errorMessage: String
    ): UpdateCheckResult {
        if (cachedManifest != null) {
            return evaluateManifest(
                manifest = cachedManifest,
                currentVersionName = currentVersionName,
                currentVersionCode = currentVersionCode,
                checkedAtMs = cachedCheckedAtMs
            )
        }
        return UpdateCheckResult.Error(errorMessage)
    }

    private fun executeManifestGet(
        initialUrl: String,
        ifNoneMatch: String?,
        userAgent: String
    ): ManifestHttpResponse {
        var currentUrl = initialUrl
        for (hop in 0..MAX_REDIRECTS) {
            var connection: HttpsURLConnection? = null
            try {
                if (!isValidUpdateUrl(currentUrl)) {
                    return ManifestHttpResponse.NetworkError
                }
                val endpoint = URL(currentUrl)
                connection = (endpoint.openConnection() as? HttpsURLConnection
                    ?: return ManifestHttpResponse.NetworkError).apply {
                    requestMethod = "GET"
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS
                    instanceFollowRedirects = false
                    useCaches = false
                    setRequestProperty("Accept", "application/json")
                    setRequestProperty("User-Agent", userAgent)
                    if (!ifNoneMatch.isNullOrBlank()) {
                        setRequestProperty("If-None-Match", ifNoneMatch)
                    }
                }

                when (val code = connection.responseCode) {
                    HttpsURLConnection.HTTP_OK -> {
                        val body = readBoundedUtf8(connection.inputStream)
                            ?: return ManifestHttpResponse.NetworkError
                        val etag = connection.getHeaderField("ETag")
                        return ManifestHttpResponse.Ok(body = body, etag = etag)
                    }

                    HttpsURLConnection.HTTP_NOT_MODIFIED -> {
                        val etag = connection.getHeaderField("ETag")
                        return ManifestHttpResponse.NotModified(etag = etag)
                    }

                    in 300..399 -> {
                        val location = connection.getHeaderField("Location")?.trim()
                        if (location.isNullOrEmpty() || hop == MAX_REDIRECTS) {
                            return ManifestHttpResponse.HttpError(code)
                        }
                        val nextUrl = runCatching {
                            URI(currentUrl).resolve(location).toString()
                        }.getOrNull() ?: return ManifestHttpResponse.HttpError(code)
                        if (!isValidUpdateUrl(nextUrl)) {
                            return ManifestHttpResponse.NetworkError
                        }
                        currentUrl = nextUrl
                    }

                    else -> return ManifestHttpResponse.HttpError(code)
                }
            } catch (_: UnknownHostException) {
                return ManifestHttpResponse.Offline
            } catch (_: SocketTimeoutException) {
                return ManifestHttpResponse.Timeout
            } catch (_: IOException) {
                return ManifestHttpResponse.NetworkError
            } catch (_: SecurityException) {
                return ManifestHttpResponse.NetworkError
            } finally {
                connection?.disconnect()
            }
        }
        return ManifestHttpResponse.NetworkError
    }

    private fun JsonElement?.asStrictPositiveInt(): Int? {
        val primitive = this as? JsonPrimitive ?: return null
        if (primitive.isString) return null
        val raw = primitive.content.trim()
        if (raw.isEmpty() || raw.contains('.') || raw.contains('e', ignoreCase = true)) {
            return null
        }
        val parsed = raw.toIntOrNull() ?: return null
        return parsed.takeIf { it > 0 }
    }

    private fun JsonElement?.asStrictNonBlankString(): String? {
        val primitive = this as? JsonPrimitive ?: return null
        if (!primitive.isString) return null
        return primitive.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
    }

    private fun parseOptionalSha256(element: JsonElement?): String? {
        val primitive = element as? JsonPrimitive ?: return null
        if (!primitive.isString) return null
        val normalized = primitive.contentOrNull?.trim()?.lowercase(Locale.US) ?: return null
        if (normalized.isEmpty()) return null
        return normalized.takeIf { sha256HexRegex.matches(it) }
    }

    private fun sanitizeEtag(raw: String?): String? {
        val trimmed = raw?.trim() ?: return null
        if (trimmed.isEmpty() || trimmed.length > MAX_ETAG_CHARS) return null
        if (trimmed.contains('\r') || trimmed.contains('\n')) return null
        return trimmed
    }

    private fun readBoundedUtf8(stream: java.io.InputStream): String? {
        stream.use { input ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(4096)
            var total = 0
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                total += read
                if (total > MAX_RESPONSE_BYTES) return null
                output.write(buffer, 0, read)
            }
            return output.toString(Charsets.UTF_8.name())
        }
    }
}
