package com.example.domain

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import com.example.data.local.TrackEntity
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest

object MetadataExtractor {

    private fun stableIdForUri(uri: Uri): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(uri.toString().toByteArray(Charsets.UTF_8))
        val hex = digest.take(8).joinToString("") { "%02x".format(it) }
        return "saf_$hex"
    }

    fun extractTrackFromUri(
        context: Context,
        uri: Uri,
        folderPathOverride: String = ""
    ): TrackEntity {
        val retriever = MediaMetadataRetriever()
        val id = stableIdForUri(uri)
        var displayName = "Imported Track"
        var fileSizeBytes = 0L
        if (uri.scheme.equals("file", ignoreCase = true)) {
            val file = uri.path?.let { File(it) }
            if (file != null) {
                if (file.name.isNotBlank()) displayName = file.name
                if (file.exists()) fileSizeBytes = file.length().coerceAtLeast(0L)
            }
        } else {
            runCatching {
                context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (cursor.moveToFirst()) {
                        if (nameIdx >= 0) {
                            cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let { displayName = it }
                        }
                        if (sizeIdx >= 0) fileSizeBytes = cursor.getLong(sizeIdx).coerceAtLeast(0L)
                    }
                }
            }
        }
        if (displayName == "Imported Track") {
            uri.lastPathSegment
                ?.substringAfterLast('/')
                ?.takeIf { it.isNotBlank() }
                ?.let { displayName = it }
        }

        var title = displayName.substringBeforeLast(".").ifBlank { displayName }
        var artist = "Unknown Artist"
        var album = "Unknown Album"
        var albumArtist = ""
        var composer = ""
        var releaseYear = 0
        var trackNumber = 0
        var discNumber = 1
        var durationMs = 0L
        var bitrateKbps = 0
        var sampleRateHz = 0
        var bitDepth = 0
        var genre = "Local"
        var artworkKey = ""

        val ext = displayName.substringAfterLast(".", "").uppercase()
        val mime = runCatching { context.contentResolver.getType(uri)?.lowercase().orEmpty() }.getOrDefault("")
        var codec = AudioCodecCatalog.resolveCodec(ext, mime)

        try {
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                ?.takeIf { it.isNotBlank() }?.let { title = it }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                ?.takeIf { it.isNotBlank() }?.let { artist = it }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                ?.takeIf { it.isNotBlank() }?.let { album = it }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST)
                ?.takeIf { it.isNotBlank() }?.let { albumArtist = it }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_COMPOSER)
                ?.takeIf { it.isNotBlank() }?.let { composer = it }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_YEAR)
                ?.take(4)?.toIntOrNull()?.let { releaseYear = it }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER)
                ?.substringBefore("/")?.trim()?.toIntOrNull()?.let { trackNumber = it }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DISC_NUMBER)
                ?.substringBefore("/")?.trim()?.toIntOrNull()?.let { discNumber = it.coerceAtLeast(1) }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()?.let { durationMs = it }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
                ?.toIntOrNull()?.let { bitrateKbps = (it / 1000).coerceAtLeast(0) }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_GENRE)
                ?.takeIf { it.isNotBlank() }?.let { genre = it }

            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE)
                ?.takeIf { it.isNotBlank() }?.let { retrievedMime ->
                    val refined = AudioCodecCatalog.resolveCodec(ext, retrievedMime)
                    if (refined != "AUDIO" && (codec == "AUDIO" || codec == "AAC" || codec == "OGG" || codec == "MKA")) {
                        codec = refined
                    }
                }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)
                    ?.toIntOrNull()?.let { sampleRateHz = it }
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITS_PER_SAMPLE)
                    ?.toIntOrNull()?.let { bitDepth = it }
            }

            retriever.embeddedPicture?.let { bytes ->
                val profile = DevicePerformanceManager.detect(context)
                val artDir = File(context.filesDir, "artworks").apply { mkdirs() }
                val artFile = File(artDir, "$id.jpg")
                if (saveOptimizedEmbeddedArtwork(
                        bytes = bytes,
                        targetFile = artFile,
                        maxPx = profile.thumbnailMaxPx,
                        jpegQuality = profile.thumbnailJpegQuality
                    )
                ) {
                    artworkKey = "file://${artFile.absolutePath}"
                }
            }
        } catch (_: Throwable) {
            // Keep safe defaults derived from display name, MIME type, and valid metadata fields
        } finally {
            runCatching { retriever.release() }
        }

        return TrackEntity(
            id = id,
            title = title,
            artist = artist,
            album = album,
            albumArtist = albumArtist,
            composer = composer,
            releaseYear = releaseYear,
            trackNumber = trackNumber,
            discNumber = discNumber,
            durationMs = durationMs.coerceAtLeast(1_000L),
            audioUri = uri.toString(),
            artworkKey = artworkKey,
            codec = codec,
            sampleRateHz = sampleRateHz,
            bitDepth = if (AudioCodecCatalog.supportsBitDepthProbe(codec)) bitDepth else 0,
            bitrateKbps = bitrateKbps,
            genre = genre,
            mood = "Local",
            bpm = 90,
            folderPath = folderPathOverride.ifBlank { "Imported Files" },
            fileSizeBytes = fileSizeBytes,
            offlineReady = true,
            isBundled = false
        )
    }

    private fun saveOptimizedEmbeddedArtwork(
        bytes: ByteArray,
        targetFile: File,
        maxPx: Int,
        jpegQuality: Int
    ): Boolean {
        if (bytes.isEmpty()) return false
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        val boundsOk = runCatching {
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, boundsOpts)
            boundsOpts.outWidth > 0 && boundsOpts.outHeight > 0
        }.getOrDefault(false)
        if (!boundsOk) return false

        val w = boundsOpts.outWidth
        val h = boundsOpts.outHeight
        if (bytes.size <= 160 * 1024 && w <= maxPx && h <= maxPx) {
            return runCatching {
                targetFile.writeBytes(bytes)
                targetFile.exists() && targetFile.length() > 0L
            }.getOrDefault(false)
        }

        var sample = 1
        while (w / (sample * 2) >= maxPx && h / (sample * 2) >= maxPx) {
            sample *= 2
        }

        var decoded: Bitmap? = null
        var attempt = 0
        while (decoded == null && attempt < 3) {
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            decoded = try {
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
            } catch (_: OutOfMemoryError) {
                sample *= 2
                null
            } catch (_: Throwable) {
                return false
            }
            attempt++
        }
        if (decoded == null || decoded.isRecycled) return false

        return try {
            FileOutputStream(targetFile).use { out ->
                decoded.compress(Bitmap.CompressFormat.JPEG, jpegQuality, out)
            }
            targetFile.exists() && targetFile.length() > 0L
        } catch (_: Throwable) {
            false
        } finally {
            if (!decoded.isRecycled) decoded.recycle()
        }
    }
}
