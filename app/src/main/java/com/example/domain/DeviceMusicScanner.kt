package com.example.domain

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.util.Size
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import com.example.data.local.LyricLineEntity
import com.example.data.local.TrackEntity
import java.io.File
import java.io.FileOutputStream

data class FolderScanResult(
    val tracks: List<TrackEntity>,
    val lyricsByTrackId: Map<String, List<LyricLineEntity>>
)

data class MediaStoreDeltaScanResult(
    val addedOrUpdatedTracks: List<TrackEntity> = emptyList(),
    val removedTrackIds: List<String> = emptyList(),
    val scannedTotalCount: Int = 0,
    val querySucceeded: Boolean = false
)

object DeviceMusicScanner {

    private const val MAX_SAF_DIRS = 500
    private const val MAX_SAF_AUDIO_FILES = 5_000

    fun requiredAudioPermission(): String {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
    }

    fun hasAudioPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            requiredAudioPermission()
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun getPersistedFolderUris(context: Context): List<Uri> {
        return runCatching {
            context.contentResolver.persistedUriPermissions
                .filter { it.isReadPermission }
                .map { it.uri }
        }.getOrDefault(emptyList())
    }

    internal fun isFolderExcluded(folderPath: String, normalizedExcluded: List<String>): Boolean {
        if (normalizedExcluded.isEmpty()) return false
        val lower = folderPath.trim().trimEnd('/').lowercase()
        return normalizedExcluded.any { ex ->
            lower == ex || lower.startsWith("$ex/")
        }
    }

    internal fun isHiddenPath(folderPath: String): Boolean =
        folderPath.split('/').any { it.startsWith(".") }

    fun scanMediaStoreDelta(
        context: Context,
        existingTracks: List<TrackEntity>,
        excludedFolders: List<String> = emptyList(),
        excludedExtensions: List<String> = emptyList(),
        scanHiddenFolders: Boolean = false
    ): MediaStoreDeltaScanResult {
        if (!hasAudioPermission(context)) return MediaStoreDeltaScanResult()

        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }
        val selection =
            "(${MediaStore.Audio.Media.IS_MUSIC} != 0 OR ${MediaStore.Audio.Media.MIME_TYPE} LIKE 'audio/%' OR ${MediaStore.Audio.Media.MIME_TYPE} IN ('application/ogg','application/x-flac')) " +
                "AND (${MediaStore.Audio.Media.DURATION} IS NULL OR ${MediaStore.Audio.Media.DURATION} = 0 OR ${MediaStore.Audio.Media.DURATION} >= 3000)"

        val pathColName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.RELATIVE_PATH
        } else {
            @Suppress("DEPRECATION")
            MediaStore.Audio.Media.DATA
        }
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.DISPLAY_NAME,
            pathColName
        )
        val normalizedExcluded = excludedFolders.map { it.trim().trimEnd('/').lowercase() }.filter { it.isNotEmpty() }
        val normalizedExcludedExts = excludedExtensions.map { it.trim().trimStart('.').lowercase() }.filter { it.isNotEmpty() }.toSet()

        val cursor = runCatching {
            context.contentResolver.query(collection, projection, selection, null, null)
        }.getOrNull() ?: runCatching {
            context.contentResolver.query(
                collection,
                arrayOf(MediaStore.Audio.Media._ID, MediaStore.Audio.Media.DISPLAY_NAME),
                null,
                null,
                null
            )
        }.getOrNull() ?: return MediaStoreDeltaScanResult(querySucceeded = false)

        val liveIds = linkedSetOf<Long>()
        cursor.use { c ->
            val idCol = c.getColumnIndex(MediaStore.Audio.Media._ID)
            if (idCol < 0) return MediaStoreDeltaScanResult(querySucceeded = false)
            val displayCol = c.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)
            val pathCol = c.getColumnIndex(pathColName)
            while (c.moveToNext()) {
                val rawPath = if (pathCol >= 0) c.getString(pathCol).orEmpty() else ""
                val folderPath = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    rawPath.trimEnd('/')
                } else {
                    rawPath.substringBeforeLast('/', "")
                }
                if (isFolderExcluded(folderPath, normalizedExcluded)) continue
                if (!scanHiddenFolders && isHiddenPath(folderPath)) continue

                val displayName = if (displayCol >= 0) c.getString(displayCol).orEmpty() else ""
                val extLower = displayName.substringAfterLast(".", "").lowercase()
                if (extLower.isNotEmpty() && extLower in normalizedExcludedExts) continue

                liveIds.add(c.getLong(idCol))
            }
        }

        val existingMsIds = existingTracks
            .asSequence()
            .filter { it.id.startsWith("ms_") }
            .mapNotNull { it.id.removePrefix("ms_").toLongOrNull() }
            .toSet()

        val newIds = liveIds.filter { it !in existingMsIds }.toSet()
        val removedIds = existingMsIds.filter { it !in liveIds }.map { "ms_$it" }

        val newTracks = if (newIds.isNotEmpty()) {
            scanMediaStore(
                context = context,
                excludedFolders = excludedFolders,
                excludedExtensions = excludedExtensions,
                scanHiddenFolders = scanHiddenFolders,
                onlyIds = newIds
            )
        } else {
            emptyList()
        }

        return MediaStoreDeltaScanResult(
            addedOrUpdatedTracks = newTracks,
            removedTrackIds = removedIds,
            scannedTotalCount = liveIds.size,
            querySucceeded = true
        )
    }

    fun scanMediaStore(
        context: Context,
        excludedFolders: List<String> = emptyList(),
        excludedExtensions: List<String> = emptyList(),
        scanHiddenFolders: Boolean = false,
        onlyIds: Set<Long>? = null
    ): List<TrackEntity> {
        if (!hasAudioPermission(context)) return emptyList()

        val results = mutableListOf<TrackEntity>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val coreProjection = buildList {
            add(MediaStore.Audio.Media._ID)
            add(MediaStore.Audio.Media.TITLE)
            add(MediaStore.Audio.Media.ARTIST)
            add(MediaStore.Audio.Media.ALBUM)
            add(MediaStore.Audio.Media.ALBUM_ID)
            add(MediaStore.Audio.Media.DURATION)
            add(MediaStore.Audio.Media.MIME_TYPE)
            add(MediaStore.Audio.Media.DISPLAY_NAME)
            add(MediaStore.Audio.Media.DATE_ADDED)
            add(MediaStore.Audio.Media.SIZE)
            add(MediaStore.Audio.Media.TRACK)
            add(MediaStore.Audio.Media.YEAR)
            add(MediaStore.Audio.Media.COMPOSER)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Audio.Media.RELATIVE_PATH)
            } else {
                @Suppress("DEPRECATION")
                add(MediaStore.Audio.Media.DATA)
            }
        }

        val extendedProjection = buildList {
            addAll(coreProjection)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                add(MediaStore.Audio.Media.BITRATE)
                add(MediaStore.Audio.Media.GENRE)
                add(MediaStore.Audio.Media.ALBUM_ARTIST)
            }
        }.toTypedArray()

        // Include music and audio/* files, including files whose duration isn't populated yet (0 or NULL)
        // while still filtering out tiny <3s notification/ringtone clips when duration is known (> 0).
        val baseSelection =
            "(${MediaStore.Audio.Media.IS_MUSIC} != 0 OR ${MediaStore.Audio.Media.MIME_TYPE} LIKE 'audio/%' OR ${MediaStore.Audio.Media.MIME_TYPE} IN ('application/ogg','application/x-flac')) " +
                "AND (${MediaStore.Audio.Media.DURATION} IS NULL OR ${MediaStore.Audio.Media.DURATION} = 0 OR ${MediaStore.Audio.Media.DURATION} >= 3000)"
        val targetIds = onlyIds?.takeIf { it.size in 1..200 }
        val selection = if (targetIds != null) {
            val placeholders = targetIds.joinToString(",") { "?" }
            "$baseSelection AND ${MediaStore.Audio.Media._ID} IN ($placeholders)"
        } else {
            baseSelection
        }
        val selectionArgs = targetIds?.map { it.toString() }?.toTypedArray()
        val sortOrder = "${MediaStore.Audio.Media.DATE_ADDED} DESC"

        val profile = DevicePerformanceManager.detect(context)
        val albumArtCache = mutableMapOf<Long, String>()
        val artDir = File(context.filesDir, "artworks").apply { mkdirs() }
        val negativeArtFile = File(artDir, ".noart_keys")
        val negativeArtCache = loadNegativeArtCache(negativeArtFile)
        var negativeCacheDirty = false
        var inlineArtExtracts = 0
        val effectiveThumbMaxPx = if (profile.isExtremeLow) profile.thumbnailMaxPx.coerceAtMost(192) else profile.thumbnailMaxPx
        val normalizedExcluded = excludedFolders.map { it.trim().trimEnd('/').lowercase() }.filter { it.isNotEmpty() }
        val normalizedExcludedExts = excludedExtensions.map { it.trim().trimStart('.').lowercase() }.filter { it.isNotEmpty() }.toSet()

        val cursor = runCatching {
            context.contentResolver.query(collection, extendedProjection, selection, selectionArgs, sortOrder)
        }.getOrNull() ?: runCatching {
            context.contentResolver.query(collection, coreProjection.toTypedArray(), selection, selectionArgs, sortOrder)
        }.getOrNull() ?: runCatching {
            context.contentResolver.query(collection, arrayOf(MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE, MediaStore.Audio.Media.DISPLAY_NAME), null, null, null)
        }.getOrNull()

        cursor?.use { c ->
            val idCol = c.getColumnIndex(MediaStore.Audio.Media._ID)
            if (idCol < 0) return results
            val titleCol = c.getColumnIndex(MediaStore.Audio.Media.TITLE)
            val artistCol = c.getColumnIndex(MediaStore.Audio.Media.ARTIST)
            val albumCol = c.getColumnIndex(MediaStore.Audio.Media.ALBUM)
            val albumIdCol = c.getColumnIndex(MediaStore.Audio.Media.ALBUM_ID)
            val durationCol = c.getColumnIndex(MediaStore.Audio.Media.DURATION)
            val mimeCol = c.getColumnIndex(MediaStore.Audio.Media.MIME_TYPE)
            val displayCol = c.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)
            val addedCol = c.getColumnIndex(MediaStore.Audio.Media.DATE_ADDED)
            val sizeCol = c.getColumnIndex(MediaStore.Audio.Media.SIZE)
            val trackCol = c.getColumnIndex(MediaStore.Audio.Media.TRACK)
            val yearCol = c.getColumnIndex(MediaStore.Audio.Media.YEAR)
            val composerCol = c.getColumnIndex(MediaStore.Audio.Media.COMPOSER)
            val pathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                c.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
            } else {
                @Suppress("DEPRECATION")
                c.getColumnIndex(MediaStore.Audio.Media.DATA)
            }
            val bitrateCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                c.getColumnIndex(MediaStore.Audio.Media.BITRATE)
            } else -1
            val genreCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                c.getColumnIndex(MediaStore.Audio.Media.GENRE)
            } else -1
            val albumArtistCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                c.getColumnIndex(MediaStore.Audio.Media.ALBUM_ARTIST)
            } else -1

            while (c.moveToNext()) {
                if (Thread.currentThread().isInterrupted) break
                if (results.size > 0 && results.size % 24 == 0) {
                    Thread.yield()
                }
                runCatching {
                    val rawPath = if (pathCol >= 0) c.getString(pathCol).orEmpty() else ""
                    val folderPath = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        rawPath.trimEnd('/')
                    } else {
                        rawPath.substringBeforeLast('/', "")
                    }

                    if (isFolderExcluded(folderPath, normalizedExcluded)) {
                        return@runCatching
                    }
                    if (!scanHiddenFolders && isHiddenPath(folderPath)) {
                        return@runCatching
                    }

                    val displayName = if (displayCol >= 0) c.getString(displayCol).orEmpty() else ""
                    val extLower = displayName.substringAfterLast(".", "").lowercase()
                    if (extLower.isNotEmpty() && extLower in normalizedExcludedExts) {
                        return@runCatching
                    }

                    val id = c.getLong(idCol)
                    if (onlyIds != null && id !in onlyIds) {
                        return@runCatching
                    }
                    val contentUri = ContentUris.withAppendedId(collection, id)
                    val albumId = if (albumIdCol >= 0) c.getLong(albumIdCol) else 0L

                    val artKey = if (albumId > 0L) {
                        albumArtCache.getOrPut(albumId) {
                            val res = resolveAlbumArtFileUri(
                                context = context,
                                artDir = artDir,
                                cacheFileName = "album_$albumId.jpg",
                                albumId = albumId,
                                trackUri = contentUri,
                                negativeArtCache = negativeArtCache,
                                onMissRecorded = { negativeCacheDirty = true },
                                thumbMaxPx = effectiveThumbMaxPx,
                                thumbQuality = profile.thumbnailJpegQuality,
                                allowNewDecode = inlineArtExtracts < profile.maxInlineArtExtractsPerScan,
                                onNewDecodeAttempted = { inlineArtExtracts++ }
                            )
                            res
                        }
                    } else {
                        resolveAlbumArtFileUri(
                            context = context,
                            artDir = artDir,
                            cacheFileName = "track_$id.jpg",
                            albumId = albumId,
                            trackUri = contentUri,
                            negativeArtCache = negativeArtCache,
                            onMissRecorded = { negativeCacheDirty = true },
                            thumbMaxPx = effectiveThumbMaxPx,
                            thumbQuality = profile.thumbnailJpegQuality,
                            allowNewDecode = inlineArtExtracts < profile.maxInlineArtExtractsPerScan,
                            onNewDecodeAttempted = { inlineArtExtracts++ }
                        )
                    }

                    val title = (if (titleCol >= 0) c.getString(titleCol) else null)
                        ?.takeIf { it.isNotBlank() }
                        ?: displayName.substringBeforeLast(".").ifBlank { "Untitled" }
                    val artist = (if (artistCol >= 0) c.getString(artistCol) else null)
                        ?.takeIf { it.isNotBlank() && it != "<unknown>" } ?: "Unknown Artist"
                    val album = (if (albumCol >= 0) c.getString(albumCol) else null)
                        ?.takeIf { it.isNotBlank() && it != "<unknown>" } ?: "Unknown Album"
                    val durationMs = (if (durationCol >= 0) c.getLong(durationCol) else 0L).coerceAtLeast(1_000L)
                    val mime = (if (mimeCol >= 0) c.getString(mimeCol) else null)?.lowercase().orEmpty()
                    val ext = extLower.uppercase()
                    val codec = mapCodec(ext, mime)
                    val bitrateKbps = if (bitrateCol >= 0) (c.getInt(bitrateCol) / 1000).coerceAtLeast(0) else 0
                    val genre = if (genreCol >= 0) {
                        c.getString(genreCol)?.takeIf { it.isNotBlank() } ?: "Device Library"
                    } else "Device Library"
                    val albumArtist = if (albumArtistCol >= 0) {
                        c.getString(albumArtistCol)?.takeIf { it.isNotBlank() }.orEmpty()
                    } else ""
                    val composer = if (composerCol >= 0) {
                        c.getString(composerCol)?.takeIf { it.isNotBlank() }.orEmpty()
                    } else ""
                    val rawTrackNum = if (trackCol >= 0) c.getInt(trackCol) else 0
                    val discNumber = if (rawTrackNum >= 1000) rawTrackNum / 1000 else 1
                    val trackNumber = if (rawTrackNum >= 1000) rawTrackNum % 1000 else rawTrackNum
                    val releaseYear = if (yearCol >= 0) c.getInt(yearCol).coerceAtLeast(0) else 0
                    val fileSizeBytes = if (sizeCol >= 0) c.getLong(sizeCol).coerceAtLeast(0L) else 0L
                    val dateAddedMs = if (addedCol >= 0) c.getLong(addedCol) * 1000L else 0L

                    var sampleRateHz = 0
                    var bitDepth = 0
                    if (!profile.skipDeepLosslessProbeOnBulkScan &&
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                        AudioCodecCatalog.supportsBitDepthProbe(codec)
                    ) {
                        runCatching {
                            val mmr = MediaMetadataRetriever()
                            try {
                                mmr.setDataSource(context, contentUri)
                                sampleRateHz = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)
                                    ?.toIntOrNull() ?: 0
                                bitDepth = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITS_PER_SAMPLE)
                                    ?.toIntOrNull() ?: 0
                            } finally {
                                runCatching { mmr.release() }
                            }
                        }
                    }

                    results.add(
                        TrackEntity(
                            id = "ms_$id",
                            title = title,
                            artist = artist,
                            album = album,
                            albumArtist = albumArtist,
                            composer = composer,
                            releaseYear = releaseYear,
                            trackNumber = trackNumber,
                            discNumber = discNumber,
                            durationMs = durationMs,
                            audioUri = contentUri.toString(),
                            artworkKey = artKey,
                            codec = codec,
                            sampleRateHz = sampleRateHz,
                            bitDepth = bitDepth,
                            bitrateKbps = bitrateKbps,
                            genre = genre,
                            mood = "Local",
                            bpm = 96,
                            folderPath = folderPath.ifBlank { "Device Music" },
                            fileSizeBytes = fileSizeBytes,
                            offlineReady = true,
                            isBundled = false,
                            addedAt = if (dateAddedMs > 0) dateAddedMs else System.currentTimeMillis()
                        )
                    )
                }
            }
        }
        if (negativeCacheDirty) {
            saveNegativeArtCache(negativeArtFile, negativeArtCache)
        }
        return results
    }

    private fun loadNegativeArtCache(file: File): MutableSet<String> {
        if (!file.exists()) return linkedSetOf()
        return runCatching {
            file.readLines()
                .asSequence()
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .take(2_500)
                .toCollection(linkedSetOf())
        }.getOrDefault(linkedSetOf())
    }

    private fun saveNegativeArtCache(file: File, keys: Set<String>) {
        runCatching {
            val bounded = if (keys.size > 2_500) keys.toList().takeLast(2_000) else keys.toList()
            val tmp = File(file.parentFile, "${file.name}.tmp")
            tmp.writeText(bounded.joinToString("\n"))
            if (!tmp.renameTo(file)) {
                tmp.copyTo(file, overwrite = true)
                tmp.delete()
            }
        }
    }

    fun extractMissingMediaStoreArtworksBatch(
        context: Context,
        tracksNeedingArt: List<TrackEntity>
    ): List<Pair<String, String>> {
        if (tracksNeedingArt.isEmpty() || !hasAudioPermission(context)) return emptyList()
        val profile = DevicePerformanceManager.detect(context)
        val artDir = File(context.filesDir, "artworks").apply { mkdirs() }
        val negativeArtFile = File(artDir, ".noart_keys")
        val negativeArtCache = loadNegativeArtCache(negativeArtFile)
        var negativeCacheDirty = false
        val thumbMaxPx = if (profile.isExtremeLow) profile.thumbnailMaxPx.coerceAtMost(192) else profile.thumbnailMaxPx
        val updates = mutableListOf<Pair<String, String>>()

        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        for ((index, track) in tracksNeedingArt.withIndex()) {
            if (Thread.currentThread().isInterrupted) break
            if (index > 0 && index % 16 == 0) Thread.yield()
            val msId = track.id.removePrefix("ms_").toLongOrNull() ?: continue
            val contentUri = runCatching { track.audioUri.toUri() }.getOrNull()
                ?: ContentUris.withAppendedId(collection, msId)
            val albumId = runCatching {
                context.contentResolver.query(
                    contentUri,
                    arrayOf(MediaStore.Audio.Media.ALBUM_ID),
                    null,
                    null,
                    null
                )?.use { c ->
                    val idx = c.getColumnIndex(MediaStore.Audio.Media.ALBUM_ID)
                    if (idx >= 0 && c.moveToFirst()) c.getLong(idx) else 0L
                } ?: 0L
            }.getOrDefault(0L)
            val cacheFileName = if (albumId > 0L) "album_$albumId.jpg" else "track_$msId.jpg"
            val resolved = resolveAlbumArtFileUri(
                context = context,
                artDir = artDir,
                cacheFileName = cacheFileName,
                albumId = albumId,
                trackUri = contentUri,
                negativeArtCache = negativeArtCache,
                onMissRecorded = { negativeCacheDirty = true },
                thumbMaxPx = thumbMaxPx,
                thumbQuality = profile.thumbnailJpegQuality,
                allowNewDecode = true
            )
            if (resolved.isNotBlank()) {
                updates.add(track.id to resolved)
            }
        }
        if (negativeCacheDirty) {
            saveNegativeArtCache(negativeArtFile, negativeArtCache)
        }
        return updates
    }

    private fun resolveAlbumArtFileUri(
        context: Context,
        artDir: File,
        cacheFileName: String,
        albumId: Long,
        trackUri: Uri,
        negativeArtCache: MutableSet<String>,
        onMissRecorded: () -> Unit,
        thumbMaxPx: Int = 512,
        thumbQuality: Int = 88,
        allowNewDecode: Boolean = true,
        onNewDecodeAttempted: () -> Unit = {}
    ): String {
        val target = File(artDir, cacheFileName)
        if (target.exists() && target.length() > 0L) {
            return "file://${target.absolutePath}"
        }
        if (cacheFileName in negativeArtCache || !allowNewDecode) {
            return ""
        }
        onNewDecodeAttempted()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val bmp = try {
                context.contentResolver.loadThumbnail(trackUri, Size(thumbMaxPx, thumbMaxPx), null)
            } catch (_: OutOfMemoryError) {
                return ""
            } catch (_: Throwable) {
                null
            }
            if (bmp != null) {
                val saved = try {
                    runCatching {
                        FileOutputStream(target).use { out ->
                            if (!bmp.compress(Bitmap.CompressFormat.JPEG, thumbQuality, out)) {
                                error("JPEG compression failed")
                            }
                        }
                        if (target.exists() && target.length() > 0L) {
                            "file://${target.absolutePath}"
                        } else {
                            runCatching { target.delete() }
                            null
                        }
                    }.onFailure {
                        runCatching { target.delete() }
                    }.getOrNull()
                } catch (_: OutOfMemoryError) {
                    runCatching { target.delete() }
                    null
                } finally {
                    if (!bmp.isRecycled) bmp.recycle()
                }
                if (saved != null) return saved
            }
        } else if (albumId > 0L) {
            val legacyUri = ContentUris.withAppendedId(
                "content://media/external/audio/albumart".toUri(),
                albumId
            )
            val exists = runCatching {
                context.contentResolver.openInputStream(legacyUri)?.use { true } ?: false
            }.getOrDefault(false)
            if (exists) return legacyUri.toString()
        }
        negativeArtCache.add(cacheFileName)
        onMissRecorded()
        return ""
    }

    fun scanSafFolderTree(
        context: Context,
        treeUri: Uri,
        includeSubfolders: Boolean = true,
        scanHiddenFolders: Boolean = false,
        excludedExtensions: List<String> = emptyList()
    ): FolderScanResult {
        val rootDocId = runCatching {
            DocumentsContract.getTreeDocumentId(treeUri)
        }.getOrNull()?.takeIf { it.isNotBlank() }
            ?: return FolderScanResult(tracks = emptyList(), lyricsByTrackId = emptyMap())

        val tracks = mutableListOf<TrackEntity>()
        val lrcMap = mutableMapOf<String, Uri>()
        val audioDocs = mutableListOf<Triple<String, Uri, String>>()
        val normalizedExcludedExts = excludedExtensions.map { it.trim().trimStart('.').lowercase() }.filter { it.isNotEmpty() }.toSet()

        val rootFolderLabel = rootDocId.substringAfterLast(':').ifBlank { "Picked Folder" }
        val queue = ArrayDeque<Pair<String, String>>()
        val visitedDirs = HashSet<String>()
        visitedDirs.add(rootDocId)
        queue.add(rootDocId to rootFolderLabel)

        while (queue.isNotEmpty() && visitedDirs.size <= MAX_SAF_DIRS && audioDocs.size < MAX_SAF_AUDIO_FILES) {
            if (Thread.currentThread().isInterrupted) break
            val (parentId, folderLabel) = queue.removeFirst()
            val childrenUri = runCatching {
                DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentId)
            }.getOrNull() ?: continue
            runCatching {
                context.contentResolver.query(
                    childrenUri,
                    arrayOf(
                        DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                        DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                        DocumentsContract.Document.COLUMN_MIME_TYPE
                    ),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                    if (idIdx < 0) return@use
                    val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)

                    while (cursor.moveToNext() && audioDocs.size < MAX_SAF_AUDIO_FILES) {
                        runCatching {
                            val docId = cursor.getString(idIdx)?.takeIf { it.isNotBlank() } ?: return@runCatching
                            val name = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty() else ""
                            val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx).orEmpty() else ""
                            if (!scanHiddenFolders && name.startsWith(".")) {
                                return@runCatching
                            }
                            if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                                if (includeSubfolders && visitedDirs.size < MAX_SAF_DIRS && visitedDirs.add(docId)) {
                                    queue.add(docId to "$folderLabel/${name.ifBlank { "Folder" }}")
                                }
                            } else {
                                val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                                val ext = name.substringAfterLast(".", "").lowercase()
                                if (ext.isNotEmpty() && ext in normalizedExcludedExts) {
                                    return@runCatching
                                }
                                when {
                                    ext == "lrc" || ext == "txt" -> {
                                        val key = name.substringBeforeLast(".").lowercase()
                                        // Always prefer .lrc over .txt when both exist
                                        if (ext == "lrc" || key !in lrcMap) {
                                            lrcMap[key] = docUri
                                        }
                                    }
                                    AudioCodecCatalog.isSupportedAudioFile(name, mime) -> {
                                        audioDocs.add(Triple(name, docUri, folderLabel))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        val lyricsByTrackId = mutableMapOf<String, List<LyricLineEntity>>()
        var processed = 0
        for ((name, docUri, folderLabel) in audioDocs) {
            if (Thread.currentThread().isInterrupted) break
            if (processed > 0 && processed % 16 == 0) Thread.yield()
            processed++
            val track = runCatching {
                MetadataExtractor.extractTrackFromUri(context, docUri, folderLabel)
            }.getOrNull() ?: continue
            tracks.add(track)
            val baseName = name.substringBeforeLast(".").lowercase()
            val lrcUri = lrcMap[baseName]
            if (lrcUri != null) {
                runCatching {
                    val raw = context.contentResolver.openInputStream(lrcUri)?.use {
                        BoundedStreamReader.readUtf8(it, maxBytes = BoundedStreamReader.LYRICS_MAX_BYTES, truncate = false)
                    }
                    if (!raw.isNullOrBlank()) {
                        val parsed = com.example.lyrics.LyricsParser.parse(
                            rawText = raw,
                            trackDurationMs = track.durationMs,
                            distributePlainEvenly = true
                        )
                        if (parsed.lines.isNotEmpty()) {
                            lyricsByTrackId[track.id] = com.example.lyrics.LyricsParser.toEntities(track.id, parsed.lines)
                        }
                    }
                }
            }
        }

        return FolderScanResult(tracks = tracks, lyricsByTrackId = lyricsByTrackId)
    }

    private fun mapCodec(ext: String, mime: String): String =
        AudioCodecCatalog.resolveCodec(ext, mime)
}
