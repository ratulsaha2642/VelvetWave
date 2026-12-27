package com.example.lyrics

import android.content.ComponentCallbacks2
import android.content.Context
import android.util.LruCache
import com.example.domain.BoundedStreamReader
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.security.MessageDigest

/**
 * Persistent offline cache backed by filesDir/lyrics_cache (already tracked by
 * StorageAndDiagnosticsManager) plus an in-memory LRU cache.
 */
class LyricsCacheStore(context: Context) {

    companion object {
        private const val CACHE_DIR_NAME = "lyrics_cache"
        private const val MISS_DIR_NAME = "misses"
        private const val NEGATIVE_TTL_MS = 7L * 24L * 60L * 60L * 1000L // 7 days
        private const val MEMORY_CACHE_LIMIT = 48
    }

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }

    private val rootDir: File by lazy {
        File(context.filesDir, CACHE_DIR_NAME).apply { mkdirs() }
    }
    private val missDir: File by lazy {
        File(rootDir, MISS_DIR_NAME).apply { mkdirs() }
    }
    private val memoryCache = LruCache<String, LyricsDocument>(MEMORY_CACHE_LIMIT)

    fun getCached(trackId: String): LyricsDocument? {
        if (trackId.isBlank()) return null
        memoryCache.get(trackId)?.let { return it }
        val file = docFile(trackId)
        val raw = BoundedStreamReader.readFileUtf8OrNull(file, BoundedStreamReader.LYRICS_MAX_BYTES) ?: return null
        return runCatching {
            val doc = json.decodeFromString<LyricsDocument>(raw)
            memoryCache.put(trackId, doc)
            doc
        }.getOrNull()
    }

    fun put(document: LyricsDocument) {
        if (document.trackId.isBlank()) return
        memoryCache.put(document.trackId, document)
        clearNegativeMiss(document.trackId)
        runCatching {
            rootDir.mkdirs()
            val target = docFile(document.trackId)
            val tmp = File(rootDir, "${target.name}.tmp")
            tmp.writeText(json.encodeToString(document), Charsets.UTF_8)
            if (target.exists() && !target.delete()) {
                tmp.delete()
                return@runCatching
            }
            if (!tmp.renameTo(target)) {
                tmp.delete()
            }
        }
    }

    fun clearMemory() {
        memoryCache.evictAll()
    }

    fun trimMemory(level: Int) {
        @Suppress("DEPRECATION")
        when {
            level >= ComponentCallbacks2.TRIM_MEMORY_MODERATE ||
                level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL -> {
                memoryCache.evictAll()
            }
            level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND ||
                level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW -> {
                memoryCache.trimToSize((memoryCache.size() / 2).coerceAtLeast(0))
            }
        }
    }

    fun updatePerTrackOffset(trackId: String, offsetMs: Long): LyricsDocument? {
        val current = getCached(trackId) ?: return null
        val updated = current.copy(perTrackOffsetMs = offsetMs.coerceIn(-30_000L, 30_000L))
        put(updated)
        return updated
    }

    fun remove(trackId: String) {
        memoryCache.remove(trackId)
        runCatching { docFile(trackId).delete() }
        clearNegativeMiss(trackId)
    }

    fun hasFreshNegativeMiss(trackId: String, nowMs: Long = System.currentTimeMillis()): Boolean {
        val raw = BoundedStreamReader.readFileUtf8OrNull(missFile(trackId), BoundedStreamReader.MISS_ENTRY_MAX_BYTES)
            ?: return false
        val entry = runCatching {
            json.decodeFromString<NegativeLyricsCacheEntry>(raw)
        }.getOrNull() ?: return false
        return (nowMs - entry.recordedAtMs) in 0L until NEGATIVE_TTL_MS
    }

    fun recordNegativeMiss(trackId: String, title: String, artist: String, reason: String) {
        runCatching {
            missDir.mkdirs()
            val entry = NegativeLyricsCacheEntry(
                trackId = trackId,
                title = title,
                artist = artist,
                recordedAtMs = System.currentTimeMillis(),
                reason = reason
            )
            missFile(trackId).writeText(json.encodeToString(entry), Charsets.UTF_8)
        }
    }

    fun clearNegativeMiss(trackId: String) {
        runCatching { missFile(trackId).delete() }
    }

    fun clearOnlineCache(): Int {
        var deleted = 0
        rootDir.listFiles()?.forEach { file ->
            if (file.isFile && file.extension == "json") {
                val raw = BoundedStreamReader.readFileUtf8OrNull(file, BoundedStreamReader.LYRICS_MAX_BYTES)
                val doc = if (raw != null) {
                    runCatching { json.decodeFromString<LyricsDocument>(raw) }.getOrNull()
                } else null
                if (doc == null || doc.sourceType == LyricsSourceType.ONLINE_PROVIDER || doc.sourceType == LyricsSourceType.CACHE) {
                    if (doc != null) memoryCache.remove(doc.trackId)
                    if (file.delete()) deleted++
                }
            }
        }
        missDir.listFiles()?.forEach { if (it.delete()) deleted++ }
        return deleted
    }

    fun clearAll(): Int {
        memoryCache.evictAll()
        var deleted = 0
        rootDir.listFiles()?.forEach { file ->
            if (file.isFile && file.delete()) deleted++
        }
        missDir.listFiles()?.forEach { if (it.delete()) deleted++ }
        return deleted
    }

    fun cacheSizeBytes(): Long {
        var total = 0L
        rootDir.listFiles()?.forEach { if (it.isFile) total += it.length() }
        missDir.listFiles()?.forEach { if (it.isFile) total += it.length() }
        return total
    }

    private fun docFile(trackId: String): File = File(rootDir, "${sha256Short(trackId)}.json")
    private fun missFile(trackId: String): File = File(missDir, "${sha256Short(trackId)}.miss")

    private fun sha256Short(raw: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        val hexChars = "0123456789abcdef"
        val len = minOf(12, digest.size)
        val out = CharArray(len * 2)
        for (i in 0 until len) {
            val v = digest[i].toInt() and 0xFF
            out[i * 2] = hexChars[v ushr 4]
            out[i * 2 + 1] = hexChars[v and 0x0F]
        }
        return String(out)
    }
}
