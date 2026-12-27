package com.example.domain

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream

/**
 * Shared bounded UTF-8 reader that protects low-RAM devices from unbounded
 * string allocations and OutOfMemoryError when reading external files, backups,
 * LRC sidecars, cached JSON, or network responses.
 */
object BoundedStreamReader {

    const val DEFAULT_MAX_BYTES: Int = 512 * 1024 // 512 KB
    const val LYRICS_MAX_BYTES: Int = 512 * 1024 // 512 KB
    const val MISS_ENTRY_MAX_BYTES: Int = 64 * 1024 // 64 KB
    const val SETTINGS_IMPORT_MAX_BYTES: Int = 1 * 1024 * 1024 // 1 MB
    const val PLAYLIST_IMPORT_MAX_BYTES: Int = 2 * 1024 * 1024 // 2 MB
    const val BACKUP_IMPORT_MAX_BYTES: Int = 4 * 1024 * 1024 // 4 MB

    /**
     * Reads at most [maxBytes] from [stream] and decodes as UTF-8.
     * Throws [IllegalArgumentException] if the stream exceeds [maxBytes] and [truncate] is false.
     */
    fun readUtf8(
        stream: InputStream,
        maxBytes: Int = DEFAULT_MAX_BYTES,
        truncate: Boolean = false
    ): String {
        val safeLimit = maxBytes.coerceAtLeast(1)
        val buffer = ByteArray(minOf(8192, safeLimit))
        val out = ByteArrayOutputStream(minOf(4096, safeLimit))
        var total = 0
        while (true) {
            val remaining = safeLimit - total
            if (remaining <= 0) {
                if (truncate) break
                val probe = stream.read()
                if (probe == -1) break
                throw IllegalArgumentException("Input exceeds maximum allowed size ($safeLimit bytes)")
            }
            val read = stream.read(buffer, 0, minOf(buffer.size, remaining))
            if (read <= 0) break
            out.write(buffer, 0, read)
            total += read
        }
        return out.toString(Charsets.UTF_8.name())
    }

    /**
     * Reads a file as UTF-8 if it exists and does not exceed [maxBytes]; returns null otherwise.
     */
    fun readFileUtf8OrNull(file: File, maxBytes: Int = DEFAULT_MAX_BYTES): String? {
        if (!file.exists() || !file.isFile) return null
        val len = file.length()
        if (len <= 0L || len > maxBytes.toLong()) return null
        return runCatching {
            file.inputStream().use { readUtf8(it, maxBytes = maxBytes, truncate = false) }
        }.getOrNull()
    }
}
