package com.example.player

import android.content.Context
import androidx.core.net.toUri
import com.example.data.local.TrackEntity
import java.io.BufferedInputStream
import java.io.InputStream
import java.nio.charset.Charset
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

data class ReplayGainScanState(
    val isScanning: Boolean = false,
    val scannedCount: Int = 0,
    val totalCount: Int = 0,
    val taggedCount: Int = 0,
    val updatedCount: Int = 0,
    val lastSummary: String = ""
)

/**
 * Bounded, zero-crash binary tag scanner that reads ReplayGain / R128 loudness tags
 * directly from local FLAC, ID3v2 (MP3/WAV/AIFF), and Ogg Vorbis/Opus files without
 * decoding audio frames or buffering large files into RAM.
 */
object ReplayGainScanner {

    private const val MAX_HEADER_READ_BYTES = 256 * 1024 // 256 KB hard cap per file
    private const val MAX_SINGLE_FRAME_BYTES = 64 * 1024
    private const val MAX_VORBIS_BLOCK_BYTES = 128 * 1024

    suspend fun scanTracks(
        context: Context,
        tracks: List<TrackEntity>,
        forceRescan: Boolean = false,
        onProgress: (ReplayGainScanState) -> Unit,
        onTagFound: suspend (trackId: String, info: ReplayGainInfo) -> Unit
    ): ReplayGainScanState {
        val candidates = if (forceRescan) {
            tracks.filter { it.audioUri.isNotBlank() }
        } else {
            tracks.filter {
                it.audioUri.isNotBlank() &&
                    it.replayGainTrackDb == null &&
                    it.replayGainAlbumDb == null &&
                    it.replayGainPeak == null
            }
        }
        val alreadyTagged = tracks.count {
            it.replayGainTrackDb != null || it.replayGainAlbumDb != null || it.replayGainPeak != null
        }

        if (candidates.isEmpty()) {
            val summary = if (tracks.isEmpty()) {
                "No local songs in library yet"
            } else {
                "All $alreadyTagged song(s) already checked"
            }
            return ReplayGainScanState(
                isScanning = false,
                scannedCount = 0,
                totalCount = 0,
                taggedCount = alreadyTagged,
                updatedCount = 0,
                lastSummary = summary
            ).also(onProgress)
        }

        var scanned = 0
        var updated = 0
        var totalTagged = alreadyTagged

        onProgress(
            ReplayGainScanState(
                isScanning = true,
                scannedCount = 0,
                totalCount = candidates.size,
                taggedCount = totalTagged,
                updatedCount = 0,
                lastSummary = "Scanning 0 / ${candidates.size}…"
            )
        )

        for (track in candidates) {
            currentCoroutineContext().ensureActive()
            val found = try {
                scanUri(context, track.audioUri)
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                null
            }
            scanned++
            if (found != null && found.hasAnyTag) {
                val hadTag = track.replayGainTrackDb != null ||
                    track.replayGainAlbumDb != null ||
                    track.replayGainPeak != null
                runCatching { onTagFound(track.id, found) }
                updated++
                if (!hadTag) totalTagged++
            }
            if (scanned % 4 == 0 || scanned == candidates.size) {
                onProgress(
                    ReplayGainScanState(
                        isScanning = scanned < candidates.size,
                        scannedCount = scanned,
                        totalCount = candidates.size,
                        taggedCount = totalTagged,
                        updatedCount = updated,
                        lastSummary = if (scanned < candidates.size) {
                            "Scanning $scanned / ${candidates.size}…"
                        } else {
                            "Scanned $scanned • found tags on $updated"
                        }
                    )
                )
            }
        }

        return ReplayGainScanState(
            isScanning = false,
            scannedCount = scanned,
            totalCount = candidates.size,
            taggedCount = totalTagged,
            updatedCount = updated,
            lastSummary = "Scanned $scanned • found tags on $updated"
        )
    }

    fun scanUri(context: Context, audioUriString: String): ReplayGainInfo? {
        if (audioUriString.isBlank() || audioUriString.startsWith("rawresource://")) return null
        return runCatching {
            val uri = audioUriString.toUri()
            val stream: InputStream = when (uri.scheme?.lowercase()) {
                "file" -> {
                    val path = uri.path ?: return@runCatching null
                    java.io.File(path).takeIf { it.isFile && it.canRead() }?.inputStream()
                        ?: return@runCatching null
                }
                else -> context.contentResolver.openInputStream(uri) ?: return@runCatching null
            }
            stream.use { raw ->
                BufferedInputStream(raw, 16 * 1024).use { bis ->
                    val header = readUpTo(bis, MAX_HEADER_READ_BYTES)
                    if (header.size < 10) return@use null
                    parseBytes(header)
                }
            }
        }.getOrNull()
    }

    /**
     * Pure byte-array parser (also directly unit-testable on the JVM without Android IO).
     */
    fun parseBytes(data: ByteArray): ReplayGainInfo? {
        if (data.size < 10) return null

        // Check ID3v2 header first (MP3, WAV/AIFF with ID3, some FLACs with prepended ID3)
        if (data[0] == 'I'.code.toByte() && data[1] == 'D'.code.toByte() && data[2] == '3'.code.toByte()) {
            val id3Info = parseId3v2(data, 0)
            if (id3Info != null && id3Info.hasAnyTag) return id3Info
            val id3Size = 10 + decodeSynchsafe(data, 6)
            if (id3Size in 10 until data.size - 8 && isFlacMagic(data, id3Size)) {
                return parseFlac(data, id3Size)
            }
        }

        // Check FLAC metadata blocks
        if (isFlacMagic(data, 0)) {
            return parseFlac(data, 0)
        }

        // Check Ogg Vorbis / Opus header (best-effort comment scan)
        if (data[0] == 'O'.code.toByte() && data[1] == 'g'.code.toByte() &&
            data[2] == 'g'.code.toByte() && data[3] == 'S'.code.toByte()
        ) {
            return parseOggComments(data)
        }

        // Check RIFF/WAVE or FORM/AIFF embedded ID3 chunk
        if (data.size > 16 &&
            ((data[0] == 'R'.code.toByte() && data[1] == 'I'.code.toByte() && data[2] == 'F'.code.toByte() && data[3] == 'F'.code.toByte()) ||
                (data[0] == 'F'.code.toByte() && data[1] == 'O'.code.toByte() && data[2] == 'R'.code.toByte() && data[3] == 'M'.code.toByte()))
        ) {
            return scanEmbeddedTagKeyValues(data)
        }

        return null
    }

    private fun isFlacMagic(data: ByteArray, offset: Int): Boolean {
        return offset + 4 <= data.size &&
            data[offset] == 'f'.code.toByte() &&
            data[offset + 1] == 'L'.code.toByte() &&
            data[offset + 2] == 'a'.code.toByte() &&
            data[offset + 3] == 'C'.code.toByte()
    }

    private fun parseFlac(data: ByteArray, startOffset: Int): ReplayGainInfo? {
        var pos = startOffset + 4
        var trackDb: Float? = null
        var albumDb: Float? = null
        var peak: Float? = null

        var iterations = 0
        while (pos + 4 <= data.size && iterations < 32) {
            iterations++
            val header = data[pos].toInt() and 0xFF
            val isLast = (header and 0x80) != 0
            val blockType = header and 0x7F
            val blockLen = ((data[pos + 1].toInt() and 0xFF) shl 16) or
                ((data[pos + 2].toInt() and 0xFF) shl 8) or
                (data[pos + 3].toInt() and 0xFF)
            pos += 4
            if (blockLen < 0 || blockLen > MAX_VORBIS_BLOCK_BYTES || pos + blockLen > data.size) break

            if (blockType == 4) { // VORBIS_COMMENT
                val parsed = parseVorbisCommentBlock(data, pos, blockLen)
                if (parsed != null) {
                    trackDb = parsed.trackGainDb ?: trackDb
                    albumDb = parsed.albumGainDb ?: albumDb
                    peak = parsed.peakLinear ?: peak
                }
                break
            }
            pos += blockLen
            if (isLast) break
        }
        val info = ReplayGainInfo(trackDb, albumDb, peak)
        return if (info.hasAnyTag) info else null
    }

    private fun parseVorbisCommentBlock(data: ByteArray, start: Int, length: Int): ReplayGainInfo? {
        val end = (start + length).coerceAtMost(data.size)
        var pos = start
        if (pos + 4 > end) return null
        val vendorLen = readIntLE(data, pos)
        pos += 4
        if (vendorLen < 0 || pos + vendorLen + 4 > end) return null
        pos += vendorLen
        val commentCount = readIntLE(data, pos).coerceIn(0, 256)
        pos += 4

        var trackDb: Float? = null
        var albumDb: Float? = null
        var peak: Float? = null

        for (i in 0 until commentCount) {
            if (pos + 4 > end) break
            val itemLen = readIntLE(data, pos)
            pos += 4
            if (itemLen <= 0 || itemLen > 4096 || pos + itemLen > end) break
            val comment = String(data, pos, itemLen, Charsets.UTF_8)
            pos += itemLen
            val eqIdx = comment.indexOf('=')
            if (eqIdx <= 0) continue
            val key = comment.substring(0, eqIdx).trim().uppercase()
            val value = comment.substring(eqIdx + 1).trim()
            when (key) {
                "REPLAYGAIN_TRACK_GAIN" -> trackDb = ReplayGainEngine.parseDbTag(value) ?: trackDb
                "REPLAYGAIN_ALBUM_GAIN" -> albumDb = ReplayGainEngine.parseDbTag(value) ?: albumDb
                "REPLAYGAIN_TRACK_PEAK", "REPLAYGAIN_ALBUM_PEAK" ->
                    peak = ReplayGainEngine.parsePeakTag(value) ?: peak
                "R128_TRACK_GAIN" -> if (trackDb == null) trackDb = ReplayGainEngine.parseR128Tag(value)
                "R128_ALBUM_GAIN" -> if (albumDb == null) albumDb = ReplayGainEngine.parseR128Tag(value)
            }
        }
        val info = ReplayGainInfo(trackDb, albumDb, peak)
        return if (info.hasAnyTag) info else null
    }

    private fun parseId3v2(data: ByteArray, start: Int): ReplayGainInfo? {
        if (start + 10 > data.size) return null
        val major = data[start + 3].toInt() and 0xFF
        val flags = data[start + 5].toInt() and 0xFF
        val tagSize = decodeSynchsafe(data, start + 6)
        if (tagSize <= 0) return null
        val end = (start + 10 + tagSize).coerceAtMost(data.size)
        var pos = start + 10

        // Skip optional extended header
        if ((flags and 0x40) != 0 && pos + 4 <= end) {
            val extSize = if (major == 4) decodeSynchsafe(data, pos) else readIntBE(data, pos)
            if (extSize in 0..(end - pos)) {
                pos += if (major == 4) extSize else (extSize + 4)
            }
        }

        var trackDb: Float? = null
        var albumDb: Float? = null
        var peak: Float? = null
        var frames = 0

        while (pos + 10 <= end && frames < 256) {
            frames++
            val b0 = data[pos].toInt() and 0xFF
            if (b0 == 0) break // padding
            val frameId = String(data, pos, 4, Charsets.ISO_8859_1)
            val frameSize = if (major == 4) decodeSynchsafe(data, pos + 4) else readIntBE(data, pos + 4)
            pos += 10
            if (frameSize <= 0 || frameSize > MAX_SINGLE_FRAME_BYTES || pos + frameSize > end) break

            if (frameId == "TXXX" && frameSize >= 3) {
                val (desc, value) = decodeTxxxFrame(data, pos, frameSize)
                when (desc.trim().uppercase()) {
                    "REPLAYGAIN_TRACK_GAIN" -> trackDb = ReplayGainEngine.parseDbTag(value) ?: trackDb
                    "REPLAYGAIN_ALBUM_GAIN" -> albumDb = ReplayGainEngine.parseDbTag(value) ?: albumDb
                    "REPLAYGAIN_TRACK_PEAK", "REPLAYGAIN_ALBUM_PEAK" ->
                        peak = ReplayGainEngine.parsePeakTag(value) ?: peak
                    "R128_TRACK_GAIN" -> if (trackDb == null) trackDb = ReplayGainEngine.parseR128Tag(value)
                    "R128_ALBUM_GAIN" -> if (albumDb == null) albumDb = ReplayGainEngine.parseR128Tag(value)
                }
            }
            pos += frameSize
        }

        val info = ReplayGainInfo(trackDb, albumDb, peak)
        return if (info.hasAnyTag) info else null
    }

    private fun decodeTxxxFrame(data: ByteArray, offset: Int, length: Int): Pair<String, String> {
        val encodingByte = data[offset].toInt() and 0xFF
        val payloadStart = offset + 1
        val payloadEnd = offset + length
        if (payloadStart >= payloadEnd) return "" to ""

        return when (encodingByte) {
            1, 2 -> {
                val charset = if (encodingByte == 1) Charsets.UTF_16 else Charsets.UTF_16BE
                var split = -1
                var i = payloadStart
                while (i + 1 < payloadEnd) {
                    if (data[i].toInt() == 0 && data[i + 1].toInt() == 0) {
                        split = i
                        break
                    }
                    i += 2
                }
                if (split < 0) return "" to ""
                val desc = String(data, payloadStart, split - payloadStart, charset).trimEnd('\u0000')
                val valStart = (split + 2).coerceAtMost(payloadEnd)
                val value = String(data, valStart, payloadEnd - valStart, charset).trimEnd('\u0000')
                desc to value
            }
            else -> {
                val charset: Charset = if (encodingByte == 3) Charsets.UTF_8 else Charsets.ISO_8859_1
                var split = -1
                for (i in payloadStart until payloadEnd) {
                    if (data[i].toInt() == 0) {
                        split = i
                        break
                    }
                }
                if (split < 0) return "" to ""
                val desc = String(data, payloadStart, split - payloadStart, charset).trimEnd('\u0000')
                val valStart = (split + 1).coerceAtMost(payloadEnd)
                val value = String(data, valStart, payloadEnd - valStart, charset).trimEnd('\u0000')
                desc to value
            }
        }
    }

    private fun parseOggComments(data: ByteArray): ReplayGainInfo? {
        return scanEmbeddedTagKeyValues(data)
    }

    private val keyValueRegex = Regex(
        "(REPLAYGAIN_TRACK_GAIN|REPLAYGAIN_ALBUM_GAIN|REPLAYGAIN_TRACK_PEAK|REPLAYGAIN_ALBUM_PEAK|R128_TRACK_GAIN|R128_ALBUM_GAIN)=([+\\-]?[0-9]+(?:\\.[0-9]+)?(?:\\s*dB)?)",
        RegexOption.IGNORE_CASE
    )

    private fun scanEmbeddedTagKeyValues(data: ByteArray): ReplayGainInfo? {
        val text = runCatching { String(data, 0, data.size.coerceAtMost(128 * 1024), Charsets.ISO_8859_1) }
            .getOrNull() ?: return null
        var trackDb: Float? = null
        var albumDb: Float? = null
        var peak: Float? = null
        for (match in keyValueRegex.findAll(text)) {
            val key = match.groupValues[1].uppercase()
            val value = match.groupValues[2]
            when (key) {
                "REPLAYGAIN_TRACK_GAIN" -> trackDb = ReplayGainEngine.parseDbTag(value) ?: trackDb
                "REPLAYGAIN_ALBUM_GAIN" -> albumDb = ReplayGainEngine.parseDbTag(value) ?: albumDb
                "REPLAYGAIN_TRACK_PEAK", "REPLAYGAIN_ALBUM_PEAK" ->
                    peak = ReplayGainEngine.parsePeakTag(value) ?: peak
                "R128_TRACK_GAIN" -> if (trackDb == null) trackDb = ReplayGainEngine.parseR128Tag(value)
                "R128_ALBUM_GAIN" -> if (albumDb == null) albumDb = ReplayGainEngine.parseR128Tag(value)
            }
        }
        val info = ReplayGainInfo(trackDb, albumDb, peak)
        return if (info.hasAnyTag) info else null
    }

    private fun readUpTo(input: InputStream, maxBytes: Int): ByteArray {
        val buffer = ByteArray(minOf(maxBytes, 16 * 1024))
        val out = java.io.ByteArrayOutputStream(minOf(maxBytes, 32 * 1024))
        var remaining = maxBytes
        while (remaining > 0) {
            val read = input.read(buffer, 0, minOf(buffer.size, remaining))
            if (read <= 0) break
            out.write(buffer, 0, read)
            remaining -= read
        }
        return out.toByteArray()
    }

    private fun decodeSynchsafe(data: ByteArray, offset: Int): Int {
        if (offset + 4 > data.size) return 0
        return ((data[offset].toInt() and 0x7F) shl 21) or
            ((data[offset + 1].toInt() and 0x7F) shl 14) or
            ((data[offset + 2].toInt() and 0x7F) shl 7) or
            (data[offset + 3].toInt() and 0x7F)
    }

    private fun readIntBE(data: ByteArray, offset: Int): Int {
        if (offset + 4 > data.size) return 0
        return ((data[offset].toInt() and 0xFF) shl 24) or
            ((data[offset + 1].toInt() and 0xFF) shl 16) or
            ((data[offset + 2].toInt() and 0xFF) shl 8) or
            (data[offset + 3].toInt() and 0xFF)
    }

    private fun readIntLE(data: ByteArray, offset: Int): Int {
        if (offset + 4 > data.size) return 0
        return (data[offset].toInt() and 0xFF) or
            ((data[offset + 1].toInt() and 0xFF) shl 8) or
            ((data[offset + 2].toInt() and 0xFF) shl 16) or
            ((data[offset + 3].toInt() and 0xFF) shl 24)
    }
}
