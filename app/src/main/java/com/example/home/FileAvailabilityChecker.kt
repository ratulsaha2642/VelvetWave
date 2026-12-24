package com.example.home

import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.core.net.toUri
import com.example.data.local.TrackEntity
import java.io.File

object FileAvailabilityChecker {

    private const val MEDIA_QUERY_CHUNK_SIZE = 200

    /**
     * Checks local audio URI availability without moving, editing, or modifying files.
     * Batches MediaStore queries by collection URI so large libraries avoid N+1 Binder IPC overhead.
     */
    fun findUnavailableTrackIds(context: Context, tracks: List<TrackEntity>): Set<String> {
        if (tracks.isEmpty()) return emptySet()
        val unavailable = mutableSetOf<String>()
        val mediaBuckets = linkedMapOf<Uri, MutableList<Pair<Long, TrackEntity>>>()

        for (track in tracks) {
            val raw = track.audioUri.trim()
            when {
                raw.isEmpty() -> unavailable.add(track.id)
                track.isBundled || raw.startsWith("rawresource:///") -> Unit
                raw.startsWith("file://") -> {
                    val path = runCatching { raw.toUri().path }.getOrNull()
                    val ok = path != null && File(path).let { it.exists() && it.canRead() }
                    if (!ok) unavailable.add(track.id)
                }
                raw.startsWith("content://") -> {
                    val parsed = parseMediaStoreAudioEntry(raw)
                    if (parsed != null) {
                        mediaBuckets.getOrPut(parsed.first) { mutableListOf() }.add(parsed.second to track)
                    } else if (!isTrackUriAvailable(context, track)) {
                        unavailable.add(track.id)
                    }
                }
                else -> {
                    if (!File(raw).exists()) unavailable.add(track.id)
                }
            }
        }

        for ((collectionUri, entries) in mediaBuckets) {
            entries.chunked(MEDIA_QUERY_CHUNK_SIZE).forEach { chunk ->
                val idsArg = chunk.map { it.first }
                val presentIds = queryExistingMediaIds(context, collectionUri, idsArg)
                if (presentIds != null) {
                    for ((mediaId, track) in chunk) {
                        if (mediaId !in presentIds) {
                            unavailable.add(track.id)
                        }
                    }
                } else {
                    for ((_, track) in chunk) {
                        if (!isTrackUriAvailable(context, track)) {
                            unavailable.add(track.id)
                        }
                    }
                }
            }
        }

        return unavailable
    }

    private fun parseMediaStoreAudioEntry(rawUri: String): Pair<Uri, Long>? {
        val uri = runCatching { rawUri.toUri() }.getOrNull() ?: return null
        if (uri.authority != MediaStore.AUTHORITY) return null
        val segments = uri.pathSegments ?: return null
        if (segments.size < 4) return null
        val mediaId = segments.last().toLongOrNull() ?: return null
        if (segments[segments.size - 2] != "media" || segments[segments.size - 3] != "audio") {
            return null
        }
        val collectionSegments = segments.subList(0, segments.size - 1)
        val collectionUri = Uri.Builder()
            .scheme("content")
            .authority(uri.authority)
            .apply { collectionSegments.forEach { appendPath(it) } }
            .build()
        return collectionUri to mediaId
    }

    private fun queryExistingMediaIds(
        context: Context,
        collectionUri: Uri,
        ids: List<Long>
    ): Set<Long>? {
        if (ids.isEmpty()) return emptySet()
        val placeholders = ids.joinToString(",") { "?" }
        val selection = "${MediaStore.Audio.Media._ID} IN ($placeholders)"
        val selectionArgs = ids.map { it.toString() }.toTypedArray()
        return runCatching {
            val found = HashSet<Long>(ids.size)
            val cursor = context.contentResolver.query(
                collectionUri,
                arrayOf(MediaStore.Audio.Media._ID),
                selection,
                selectionArgs,
                null
            ) ?: return null
            cursor.use { c ->
                val colIdx = c.getColumnIndex(MediaStore.Audio.Media._ID)
                if (colIdx < 0) return null
                while (c.moveToNext()) {
                    found.add(c.getLong(colIdx))
                }
            }
            found
        }.getOrNull()
    }

    fun isTrackUriAvailable(context: Context, track: TrackEntity): Boolean {
        val raw = track.audioUri.trim()
        if (raw.isEmpty()) return false
        return when {
            track.isBundled || raw.startsWith("rawresource:///") -> true
            raw.startsWith("file://") -> {
                val path = runCatching { raw.toUri().path }.getOrNull() ?: return false
                File(path).let { it.exists() && it.canRead() }
            }
            raw.startsWith("content://") -> {
                runCatching {
                    val uri = raw.toUri()
                    context.contentResolver.query(
                        uri,
                        arrayOf(OpenableColumns.DISPLAY_NAME),
                        null,
                        null,
                        null
                    )?.use { cursor -> cursor.moveToFirst() } ?: false
                }.getOrDefault(false)
            }
            else -> File(raw).exists()
        }
    }
}
