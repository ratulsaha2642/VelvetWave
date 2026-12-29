package com.example.lyrics

import com.example.BuildConfig
import com.example.domain.BoundedStreamReader
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.URI
import java.net.URL
import java.net.URLEncoder
import javax.net.ssl.HttpsURLConnection

sealed interface ProviderResult {
    data class Success(val candidates: List<LyricsCandidate>) : ProviderResult
    data object NotFound : ProviderResult
    data class RateLimited(val retryAfterMs: Long, val message: String) : ProviderResult
    data class Error(val message: String, val isNetworkError: Boolean = true) : ProviderResult
}

/**
 * Provider-independent interface allowing additional legitimate lyrics services to be
 * registered without modifying discovery, caching, matching, sync, or UI code.
 */
interface LyricsProvider {
    val descriptor: LyricsProviderDescriptor
    suspend fun lookup(query: LyricsQuery): ProviderResult
    suspend fun search(query: LyricsQuery): ProviderResult
}

class ProviderHttpClient(
    private val connectTimeoutMs: Int = 6_000,
    private val readTimeoutMs: Int = 8_000,
    private val minIntervalMs: Long = 350L
) {
    private val mutex = Mutex()
    private var lastRequestAtMs = 0L
    @Volatile
    private var rateLimitedUntilMs = 0L

    val userAgent: String =
        "VelvetWave/${BuildConfig.VERSION_NAME} (https://github.com/${BuildConfig.GITHUB_REPO})"

    data class HttpResponse(
        val code: Int,
        val body: String,
        val retryAfterMs: Long = 0L
    )

    companion object {
        private const val MAX_REDIRECTS = 3
        val DEFAULT_ALLOWED_HOSTS: Set<String> = setOf("lrclib.net", "api.lyrics.ovh")
    }

    internal fun isAllowedLyricsUrl(rawUrl: String, allowedHosts: Set<String> = DEFAULT_ALLOWED_HOSTS): Boolean {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty() || trimmed.any { it.isWhitespace() || it.isISOControl() }) return false
        val uri = runCatching { URI(trimmed) }.getOrNull() ?: return false
        if (!uri.scheme.equals("https", ignoreCase = true)) return false
        if (uri.userInfo != null) return false
        val host = uri.host?.lowercase()?.trimEnd('.') ?: return false
        return allowedHosts.any { allowed -> host == allowed || host.endsWith(".$allowed") }
    }

    suspend fun getJson(urlString: String): HttpResponse {
        val waitMs = mutex.withLock {
            val now = System.currentTimeMillis()
            if (now < rateLimitedUntilMs) {
                return HttpResponse(429, "", rateLimitedUntilMs - now)
            }
            val nextAllowed = lastRequestAtMs + minIntervalMs
            val delayNeeded = (nextAllowed - now).coerceAtLeast(0L)
            lastRequestAtMs = now + delayNeeded
            delayNeeded
        }
        if (waitMs > 0L) delay(waitMs)

        var currentUrl = urlString
        for (hop in 0..MAX_REDIRECTS) {
            if (!isAllowedLyricsUrl(currentUrl)) {
                throw SecurityException("Blocked non-HTTPS or disallowed lyrics URL")
            }
            var conn: HttpsURLConnection? = null
            try {
                conn = (URL(currentUrl).openConnection() as? HttpsURLConnection
                    ?: throw SecurityException("Expected HTTPS connection")).apply {
                    requestMethod = "GET"
                    connectTimeout = connectTimeoutMs
                    readTimeout = readTimeoutMs
                    setRequestProperty("Accept", "application/json")
                    setRequestProperty("User-Agent", userAgent)
                    instanceFollowRedirects = false
                }
                val code = conn.responseCode
                if (code in 300..399) {
                    val location = conn.getHeaderField("Location")?.trim()
                    if (location.isNullOrEmpty() || hop == MAX_REDIRECTS) {
                        return HttpResponse(code, "", 0L)
                    }
                    val nextUrl = runCatching {
                        URI(currentUrl).resolve(location).toString()
                    }.getOrNull() ?: return HttpResponse(code, "", 0L)
                    if (!isAllowedLyricsUrl(nextUrl)) {
                        throw SecurityException("Blocked unsafe redirect target")
                    }
                    currentUrl = nextUrl
                    continue
                }
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val body = stream?.use {
                    BoundedStreamReader.readUtf8(it, maxBytes = BoundedStreamReader.LYRICS_MAX_BYTES, truncate = false)
                }.orEmpty()
                val retryAfterMs = if (code == 429) {
                    val hdr = conn.getHeaderField("Retry-After")?.trim()?.toLongOrNull()
                    ((hdr ?: 10L) * 1000L).coerceIn(1_000L, 120_000L).also {
                        rateLimitedUntilMs = System.currentTimeMillis() + it
                    }
                } else 0L
                return HttpResponse(code, body, retryAfterMs)
            } finally {
                conn?.disconnect()
            }
        }
        return HttpResponse(508, "", 0L)
    }
}

/**
 * LRCLIB public open API (https://lrclib.net) — no API key required, returns synced LRC,
 * plain lyrics, instrumental flag, and track duration metadata.
 */
class LrcLibProvider(
    private val http: ProviderHttpClient = ProviderHttpClient(minIntervalMs = 300L),
    private val baseUrl: String = "https://lrclib.net/api"
) : LyricsProvider {

    private val json = Json { ignoreUnknownKeys = true }

    override val descriptor = LyricsProviderDescriptor(
        id = "lrclib",
        displayName = "LRCLIB",
        description = "Open-source synchronized & plain lyrics database",
        supportsSync = true,
        supportsSearch = true,
        attributionNotice = "Lyrics provided by LRCLIB (lrclib.net)",
        priority = 10,
        enabledByDefault = true
    )

    override suspend fun lookup(query: LyricsQuery): ProviderResult {
        val cleanTitle = LyricsMatcher.cleanTitleForSearch(query.title)
        val cleanArtist = LyricsMatcher.primaryArtistForSearch(query.artist)
        if (cleanTitle.isBlank()) return ProviderResult.NotFound

        // Attempt exact /get first when artist & duration are known
        if (cleanArtist.isNotBlank() && query.durationMs >= 10_000L) {
            val durSec = (query.durationMs / 1000L).coerceAtLeast(1L)
            val params = buildString {
                append("track_name=").append(encode(cleanTitle))
                append("&artist_name=").append(encode(cleanArtist))
                if (query.album.isNotBlank() && !query.album.equals("Unknown Album", ignoreCase = true)) {
                    append("&album_name=").append(encode(query.album))
                }
                append("&duration=").append(durSec)
            }
            val exactResult = executeSingle("$baseUrl/get?$params", query)
            if (exactResult is ProviderResult.Success && exactResult.candidates.isNotEmpty()) {
                return exactResult
            }
            if (exactResult is ProviderResult.RateLimited || exactResult is ProviderResult.Error) {
                return exactResult
            }
        }

        // Fall back to /search to discover transliterations, featured artists & alternatives
        return search(query)
    }

    override suspend fun search(query: LyricsQuery): ProviderResult {
        val cleanTitle = LyricsMatcher.cleanTitleForSearch(query.title)
        val cleanArtist = LyricsMatcher.primaryArtistForSearch(query.artist)
        if (cleanTitle.isBlank()) return ProviderResult.NotFound

        val url = if (cleanArtist.isNotBlank()) {
            "$baseUrl/search?track_name=${encode(cleanTitle)}&artist_name=${encode(cleanArtist)}"
        } else {
            "$baseUrl/search?q=${encode(cleanTitle)}"
        }
        val first = executeSearch(url, query)
        if (first is ProviderResult.Success && first.candidates.isNotEmpty()) return first
        if (first is ProviderResult.RateLimited || first is ProviderResult.Error) return first

        // Broader fallback search with combined query string
        if (cleanArtist.isNotBlank()) {
            return executeSearch("$baseUrl/search?q=${encode("$cleanTitle $cleanArtist")}", query)
        }
        return first
    }

    private suspend fun executeSingle(url: String, query: LyricsQuery): ProviderResult {
        return try {
            val resp = http.getJson(url)
            when (resp.code) {
                in 200..299 -> {
                    val obj = json.parseToJsonElement(resp.body) as? JsonObject
                        ?: return ProviderResult.NotFound
                    val cand = parseEntry(obj, query) ?: return ProviderResult.NotFound
                    ProviderResult.Success(listOf(cand))
                }
                404 -> ProviderResult.NotFound
                429 -> ProviderResult.RateLimited(resp.retryAfterMs, "LRCLIB rate limit reached")
                else -> ProviderResult.Error("LRCLIB returned HTTP ${resp.code}", isNetworkError = false)
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: SecurityException) {
            ProviderResult.Error("Blocked insecure LRCLIB connection", isNetworkError = false)
        } catch (_: SocketTimeoutException) {
            ProviderResult.Error("LRCLIB request timed out")
        } catch (_: IOException) {
            ProviderResult.Error("Offline or unable to reach LRCLIB")
        } catch (_: OutOfMemoryError) {
            ProviderResult.Error("Insufficient memory to parse LRCLIB response", isNetworkError = false)
        } catch (_: SerializationException) {
            ProviderResult.Error("Could not parse LRCLIB response", isNetworkError = false)
        } catch (_: IllegalArgumentException) {
            ProviderResult.Error("LRCLIB response was invalid or too large", isNetworkError = false)
        }
    }

    private suspend fun executeSearch(url: String, query: LyricsQuery): ProviderResult {
        return try {
            val resp = http.getJson(url)
            when (resp.code) {
                in 200..299 -> {
                    val arr = json.parseToJsonElement(resp.body) as? JsonArray
                        ?: return ProviderResult.NotFound
                    val list = arr.mapNotNull { el ->
                        (el as? JsonObject)?.let { parseEntry(it, query) }
                    }.sortedByDescending { it.matchScore }
                    if (list.isEmpty()) ProviderResult.NotFound else ProviderResult.Success(list)
                }
                404 -> ProviderResult.NotFound
                429 -> ProviderResult.RateLimited(resp.retryAfterMs, "LRCLIB rate limit reached")
                else -> ProviderResult.Error("LRCLIB returned HTTP ${resp.code}", isNetworkError = false)
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: SecurityException) {
            ProviderResult.Error("Blocked insecure LRCLIB search connection", isNetworkError = false)
        } catch (_: SocketTimeoutException) {
            ProviderResult.Error("LRCLIB search timed out")
        } catch (_: IOException) {
            ProviderResult.Error("Offline or unable to reach LRCLIB")
        } catch (_: OutOfMemoryError) {
            ProviderResult.Error("Insufficient memory to parse LRCLIB search response", isNetworkError = false)
        } catch (_: SerializationException) {
            ProviderResult.Error("Could not parse LRCLIB search response", isNetworkError = false)
        } catch (_: IllegalArgumentException) {
            ProviderResult.Error("LRCLIB search response was invalid or too large", isNetworkError = false)
        }
    }

    internal fun parseEntry(obj: JsonObject, query: LyricsQuery): LyricsCandidate? {
        val id = obj["id"]?.jsonPrimitive?.contentOrNull ?: return null
        val trackName = obj["trackName"]?.jsonPrimitive?.contentOrNull
            ?: obj["name"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val artistName = obj["artistName"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val albumName = obj["albumName"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val durationSec = obj["duration"]?.jsonPrimitive?.doubleOrNull ?: 0.0
        val durationMs = (durationSec * 1000.0).toLong().coerceAtLeast(0L)
        val instrumental = obj["instrumental"]?.jsonPrimitive?.booleanOrNull ?: false
        val synced = obj["syncedLyrics"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
        val plain = obj["plainLyrics"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }

        if (!instrumental && synced == null && plain == null) return null

        val eval = LyricsMatcher.evaluate(
            query = query,
            candidateTitle = trackName,
            candidateArtist = artistName,
            candidateAlbum = albumName,
            candidateDurationMs = durationMs,
            candidateIsSynced = synced != null
        )

        val preview = when {
            instrumental -> "Instrumental track"
            synced != null -> LyricsParser.parse(synced, durationMs).lines.firstOrNull()?.text.orEmpty()
            plain != null -> plain.lineSequence().firstOrNull { it.isNotBlank() }.orEmpty()
            else -> ""
        }

        return LyricsCandidate(
            id = "lrclib_$id",
            providerId = descriptor.id,
            providerName = descriptor.displayName,
            title = trackName.ifBlank { query.title },
            artist = artistName.ifBlank { query.artist },
            album = albumName,
            durationMs = durationMs,
            isSynced = synced != null,
            isInstrumental = instrumental,
            previewLine = preview.take(90),
            matchScore = eval.score,
            confidence = eval.confidence,
            matchReason = eval.reason,
            attributionUrl = "https://lrclib.net",
            attributionText = descriptor.attributionNotice,
            rawSyncedLyrics = synced,
            rawPlainLyrics = plain
        )
    }

    private fun encode(v: String): String = URLEncoder.encode(v, "UTF-8")
}

/**
 * Lyrics.ovh public REST API (https://lyrics.ovh) — free plain-text lyrics fallback.
 */
class LyricsOvhProvider(
    private val http: ProviderHttpClient = ProviderHttpClient(minIntervalMs = 500L),
    private val baseUrl: String = "https://api.lyrics.ovh/v1"
) : LyricsProvider {

    private val json = Json { ignoreUnknownKeys = true }

    override val descriptor = LyricsProviderDescriptor(
        id = "lyrics_ovh",
        displayName = "Lyrics.ovh",
        description = "Fallback unsynchronized plain-text lyrics API",
        supportsSync = false,
        supportsSearch = false,
        attributionNotice = "Lyrics provided by Lyrics.ovh (lyrics.ovh)",
        priority = 20,
        enabledByDefault = true
    )

    override suspend fun lookup(query: LyricsQuery): ProviderResult {
        val cleanTitle = LyricsMatcher.cleanTitleForSearch(query.title)
        val cleanArtist = LyricsMatcher.primaryArtistForSearch(query.artist)
        if (cleanTitle.isBlank() || cleanArtist.isBlank()) return ProviderResult.NotFound

        val url = "$baseUrl/${encodePath(cleanArtist)}/${encodePath(cleanTitle)}"
        return try {
            val resp = http.getJson(url)
            when (resp.code) {
                in 200..299 -> {
                    val obj = json.parseToJsonElement(resp.body) as? JsonObject
                        ?: return ProviderResult.NotFound
                    val lyrics = obj["lyrics"]?.jsonPrimitive?.contentOrNull?.trim()
                    if (lyrics.isNullOrBlank()) return ProviderResult.NotFound

                    val eval = LyricsMatcher.evaluate(
                        query = query,
                        candidateTitle = cleanTitle,
                        candidateArtist = cleanArtist,
                        candidateAlbum = query.album,
                        candidateDurationMs = 0L,
                        candidateIsSynced = false
                    )
                    val preview = lyrics.lineSequence().firstOrNull { it.isNotBlank() }.orEmpty()
                    val candidate = LyricsCandidate(
                        id = "ovh_${LyricsMatcher.normalizeText(cleanArtist)}_${LyricsMatcher.normalizeText(cleanTitle)}",
                        providerId = descriptor.id,
                        providerName = descriptor.displayName,
                        title = cleanTitle,
                        artist = cleanArtist,
                        durationMs = query.durationMs,
                        isSynced = false,
                        previewLine = preview.take(90),
                        matchScore = (eval.score * 0.90).coerceAtMost(0.84),
                        confidence = if (eval.confidence == LyricsMatchConfidence.EXACT) {
                            LyricsMatchConfidence.HIGH
                        } else {
                            eval.confidence
                        },
                        matchReason = "Title & artist lookup (unsynced)",
                        attributionUrl = "https://lyrics.ovh",
                        attributionText = descriptor.attributionNotice,
                        rawPlainLyrics = lyrics
                    )
                    ProviderResult.Success(listOf(candidate))
                }
                404 -> ProviderResult.NotFound
                429 -> ProviderResult.RateLimited(resp.retryAfterMs, "Lyrics.ovh rate limit reached")
                else -> ProviderResult.Error("Lyrics.ovh returned HTTP ${resp.code}", isNetworkError = false)
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: SecurityException) {
            ProviderResult.Error("Blocked insecure Lyrics.ovh connection", isNetworkError = false)
        } catch (_: SocketTimeoutException) {
            ProviderResult.Error("Lyrics.ovh request timed out")
        } catch (_: IOException) {
            ProviderResult.Error("Offline or unable to reach Lyrics.ovh")
        } catch (_: OutOfMemoryError) {
            ProviderResult.Error("Insufficient memory to parse Lyrics.ovh response", isNetworkError = false)
        } catch (_: SerializationException) {
            ProviderResult.Error("Could not parse Lyrics.ovh response", isNetworkError = false)
        } catch (_: IllegalArgumentException) {
            ProviderResult.Error("Lyrics.ovh response was invalid or too large", isNetworkError = false)
        }
    }

    override suspend fun search(query: LyricsQuery): ProviderResult = lookup(query)

    private fun encodePath(segment: String): String =
        URLEncoder.encode(segment, "UTF-8").replace("+", "%20")
}

/**
 * Thread-safe registry for ordering, enabling/disabling, and extending lyrics providers.
 */
class LyricsProviderRegistry(
    initialProviders: List<LyricsProvider> = defaultProviders()
) {
    private val lock = Any()
    private val providers = initialProviders.associateBy { it.descriptor.id }.toMutableMap()

    fun register(provider: LyricsProvider) {
        synchronized(lock) {
            providers[provider.descriptor.id] = provider
        }
    }

    fun unregister(providerId: String) {
        synchronized(lock) {
            providers.remove(providerId)
        }
    }

    fun allDescriptors(): List<LyricsProviderDescriptor> = synchronized(lock) {
        providers.values.map { it.descriptor }.sortedBy { it.priority }
    }

    fun activeProviders(disabledIds: Set<String>): List<LyricsProvider> = synchronized(lock) {
        providers.values
            .filter { it.descriptor.id !in disabledIds }
            .sortedBy { it.descriptor.priority }
    }

    companion object {
        fun defaultProviders(): List<LyricsProvider> = listOf(
            LrcLibProvider(),
            LyricsOvhProvider()
        )
    }
}
