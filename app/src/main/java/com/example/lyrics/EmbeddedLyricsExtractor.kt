package com.example.lyrics

import android.content.Context
import androidx.core.net.toUri
import java.io.BufferedInputStream
import java.io.EOFException
import java.io.File
import java.io.InputStream
import java.nio.charset.Charset
import java.util.Locale

data class EmbeddedAudioTags(
    val syncedLyrics: String? = null,
    val plainLyrics: String? = null,
    val isrc: String? = null
) {
    val hasAnyLyrics: Boolean get() = !syncedLyrics.isNullOrBlank() || !plainLyrics.isNullOrBlank()
}

/**
 * Pure-Kotlin, bounds-checked extractor for embedded lyrics and ISRC metadata across
 * ID3v2 (MP3/WAV/AIFF), FLAC Vorbis Comments, OGG Vorbis/Opus, and MP4/M4A (©lyr).
 */
object EmbeddedLyricsExtractor {

    private const val MAX_HEADER_BYTES = 2 * 1024 * 1024 // 2 MB cap for safety on low-end devices
    private const val MAX_TEXT_FIELD_BYTES = 512 * 1024 // 512 KB cap per tag field

    fun extractFromUri(context: Context, uriString: String): EmbeddedAudioTags {
        if (uriString.isBlank() || uriString.startsWith("rawresource://")) return EmbeddedAudioTags()
        val uri = runCatching { uriString.toUri() }.getOrNull() ?: return EmbeddedAudioTags()
        return runCatching {
            val stream = if (uri.scheme.equals("file", ignoreCase = true)) {
                val path = uri.path ?: return@runCatching EmbeddedAudioTags()
                val f = File(path)
                if (!f.exists() || !f.canRead()) return@runCatching EmbeddedAudioTags()
                f.inputStream()
            } else {
                context.contentResolver.openInputStream(uri) ?: return@runCatching EmbeddedAudioTags()
            }
            stream.use { BufferedInputStream(it).let(::extractFromStream) }
        }.getOrDefault(EmbeddedAudioTags())
    }

    fun extractFromStream(input: BufferedInputStream): EmbeddedAudioTags {
        input.mark(64)
        val header = ByteArray(16)
        val read = readUpTo(input, header, 16)
        if (read < 4) return EmbeddedAudioTags()
        input.reset()

        return when {
            read >= 3 && header[0] == 'I'.code.toByte() && header[1] == 'D'.code.toByte() && header[2] == '3'.code.toByte() ->
                parseId3v2(input)
            read >= 4 && header[0] == 'f'.code.toByte() && header[1] == 'L'.code.toByte() && header[2] == 'a'.code.toByte() && header[3] == 'C'.code.toByte() ->
                parseFlac(input)
            read >= 4 && header[0] == 'O'.code.toByte() && header[1] == 'g'.code.toByte() && header[2] == 'g'.code.toByte() && header[3] == 'S'.code.toByte() ->
                parseOgg(input)
            read >= 8 && header[4] == 'f'.code.toByte() && header[5] == 't'.code.toByte() && header[6] == 'y'.code.toByte() && header[7] == 'p'.code.toByte() ->
                parseMp4(input)
            else -> EmbeddedAudioTags()
        }
    }

    // ---- ID3v2.3 / ID3v2.4 ----
    private fun parseId3v2(input: InputStream): EmbeddedAudioTags {
        val header = readExact(input, 10) ?: return EmbeddedAudioTags()
        val majorVersion = header[3].toInt() and 0xFF
        if (majorVersion !in 3..4) return EmbeddedAudioTags()
        val flags = header[5].toInt() and 0xFF
        val tagSize = readSynchSafeInt(header, 6).coerceIn(0, MAX_HEADER_BYTES)
        if (tagSize <= 0) return EmbeddedAudioTags()

        val tagBytes = readExact(input, tagSize) ?: return EmbeddedAudioTags()
        var pos = 0

        // Skip extended header if present
        if ((flags and 0x40) != 0 && tagBytes.size >= 4) {
            val extSize = if (majorVersion == 4) readSynchSafeInt(tagBytes, 0) else readBigEndianInt(tagBytes, 0)
            pos = if (majorVersion == 4) extSize.coerceAtLeast(4) else (extSize + 4).coerceAtLeast(4)
        }

        var syncedLyrics: String? = null
        var plainLyrics: String? = null
        var isrc: String? = null

        while (pos + 10 <= tagBytes.size) {
            val frameId = String(tagBytes, pos, 4, Charsets.ISO_8859_1)
            if (frameId.all { it == '\u0000' }) break
            val frameSize = if (majorVersion == 4) {
                readSynchSafeInt(tagBytes, pos + 4)
            } else {
                readBigEndianInt(tagBytes, pos + 4)
            }
            if (frameSize <= 0 || frameSize > MAX_TEXT_FIELD_BYTES || pos + 10 + frameSize > tagBytes.size) {
                break
            }
            val payloadStart = pos + 10
            val payloadEnd = payloadStart + frameSize
            val payload = tagBytes.copyOfRange(payloadStart, payloadEnd)

            when (frameId) {
                "USLT" -> {
                    val decoded = decodeUslt(payload)
                    if (!decoded.isNullOrBlank()) {
                        if (LyricsParser.detectIsSynced(decoded)) {
                            if (syncedLyrics == null) syncedLyrics = decoded
                        } else {
                            if (plainLyrics == null) plainLyrics = decoded
                        }
                    }
                }
                "SYLT" -> {
                    val decoded = decodeSylt(payload)
                    if (!decoded.isNullOrBlank() && syncedLyrics == null) {
                        syncedLyrics = decoded
                    }
                }
                "TSRC" -> {
                    val decoded = decodeTextFrame(payload)?.trim()
                    if (!decoded.isNullOrBlank() && isrc == null) isrc = decoded
                }
                "TXXX" -> {
                    val pair = decodeTxxx(payload)
                    if (pair != null) {
                        val key = pair.first.uppercase(Locale.US).trim()
                        val value = pair.second.trim()
                        when {
                            value.isBlank() -> Unit
                            key == "SYNCEDLYRICS" || key == "SYNCED_LYRICS" ->
                                if (syncedLyrics == null) syncedLyrics = value
                            key == "LYRICS" || key == "UNSYNCEDLYRICS" || key == "UNSYNCED_LYRICS" -> {
                                if (LyricsParser.detectIsSynced(value)) {
                                    if (syncedLyrics == null) syncedLyrics = value
                                } else if (plainLyrics == null) {
                                    plainLyrics = value
                                }
                            }
                            key == "ISRC" && isrc == null -> isrc = value
                        }
                    }
                }
            }
            pos = payloadEnd
        }

        return EmbeddedAudioTags(syncedLyrics = syncedLyrics, plainLyrics = plainLyrics, isrc = isrc)
    }

    private fun decodeUslt(payload: ByteArray): String? {
        if (payload.size < 5) return null
        val encoding = payload[0].toInt() and 0xFF
        val charset = id3Charset(encoding)
        val afterLang = 4 // 1 byte encoding + 3 bytes language
        val descEnd = findNullTerminator(payload, afterLang, isDoubleByte = encoding == 1 || encoding == 2)
        val textStart = if (descEnd < 0) afterLang else descEnd + (if (encoding == 1 || encoding == 2) 2 else 1)
        if (textStart >= payload.size) return null
        return decodeId3String(payload, textStart, payload.size, encoding, charset).trim().ifBlank { null }
    }

    private fun decodeSylt(payload: ByteArray): String? {
        if (payload.size < 7) return null
        val encoding = payload[0].toInt() and 0xFF
        val isWide = encoding == 1 || encoding == 2
        val charset = id3Charset(encoding)
        val timestampFormat = payload[4].toInt() and 0xFF // 2 = milliseconds
        if (timestampFormat != 2) return null

        val descEnd = findNullTerminator(payload, 6, isDoubleByte = isWide)
        var pos = if (descEnd < 0) return null else descEnd + (if (isWide) 2 else 1)
        val lines = mutableListOf<String>()
        while (pos < payload.size) {
            val textEnd = findNullTerminator(payload, pos, isDoubleByte = isWide)
            if (textEnd < 0) break
            val lineText = decodeId3String(payload, pos, textEnd, encoding, charset)
                .replace("\r", "")
                .replace("\n", " ")
                .trim()
            val tsPos = textEnd + (if (isWide) 2 else 1)
            if (tsPos + 4 > payload.size) break
            val tsMs = readBigEndianInt(payload, tsPos).toLong() and 0xFFFFFFFFL
            pos = tsPos + 4
            if (lineText.isNotEmpty()) {
                val sec = tsMs / 1000L
                val min = sec / 60L
                val remSec = sec % 60L
                val centi = (tsMs % 1000L) / 10L
                lines.add(String.format(Locale.US, "[%02d:%02d.%02d]%s", min, remSec, centi, lineText))
            }
        }
        return if (lines.isEmpty()) null else lines.joinToString("\n")
    }

    private fun decodeTxxx(payload: ByteArray): Pair<String, String>? {
        if (payload.size < 3) return null
        val encoding = payload[0].toInt() and 0xFF
        val isWide = encoding == 1 || encoding == 2
        val charset = id3Charset(encoding)
        val sep = findNullTerminator(payload, 1, isDoubleByte = isWide)
        if (sep < 0) return null
        val desc = decodeId3String(payload, 1, sep, encoding, charset)
        val valStart = sep + (if (isWide) 2 else 1)
        if (valStart >= payload.size) return null
        val value = decodeId3String(payload, valStart, payload.size, encoding, charset)
        return desc to value
    }

    private fun decodeTextFrame(payload: ByteArray): String? {
        if (payload.size < 2) return null
        val encoding = payload[0].toInt() and 0xFF
        val charset = id3Charset(encoding)
        return decodeId3String(payload, 1, payload.size, encoding, charset)
            .replace("\u0000", "")
            .trim()
            .ifBlank { null }
    }

    private fun id3Charset(encoding: Int): Charset = when (encoding) {
        1 -> Charsets.UTF_16
        2 -> Charsets.UTF_16BE
        3 -> Charsets.UTF_8
        else -> Charsets.ISO_8859_1
    }

    private fun decodeId3String(
        bytes: ByteArray,
        start: Int,
        end: Int,
        encoding: Int,
        defaultCharset: Charset
    ): String {
        if (start >= end) return ""
        return if (encoding == 1 && end - start >= 2) {
            val b0 = bytes[start].toInt() and 0xFF
            val b1 = bytes[start + 1].toInt() and 0xFF
            when {
                b0 == 0xFF && b1 == 0xFE -> String(bytes, start + 2, end - start - 2, Charsets.UTF_16LE)
                b0 == 0xFE && b1 == 0xFF -> String(bytes, start + 2, end - start - 2, Charsets.UTF_16BE)
                else -> String(bytes, start, end - start, defaultCharset)
            }
        } else {
            String(bytes, start, end - start, defaultCharset)
        }
    }

    private fun findNullTerminator(bytes: ByteArray, start: Int, isDoubleByte: Boolean): Int {
        var i = start
        if (isDoubleByte) {
            while (i + 1 < bytes.size) {
                if (bytes[i] == 0.toByte() && bytes[i + 1] == 0.toByte()) return i
                i += 2
            }
        } else {
            while (i < bytes.size) {
                if (bytes[i] == 0.toByte()) return i
                i++
            }
        }
        return -1
    }

    // ---- FLAC Vorbis Comment ----
    private fun parseFlac(input: InputStream): EmbeddedAudioTags {
        val magic = readExact(input, 4) ?: return EmbeddedAudioTags()
        if (String(magic, Charsets.ISO_8859_1) != "fLaC") return EmbeddedAudioTags()

        while (true) {
            val blockHeader = readExact(input, 4) ?: break
            val isLast = (blockHeader[0].toInt() and 0x80) != 0
            val blockType = blockHeader[0].toInt() and 0x7F
            val length = ((blockHeader[1].toInt() and 0xFF) shl 16) or
                ((blockHeader[2].toInt() and 0xFF) shl 8) or
                (blockHeader[3].toInt() and 0xFF)

            if (length < 0 || length > MAX_HEADER_BYTES) break
            if (blockType == 4) {
                val block = readExact(input, length) ?: break
                return parseVorbisCommentBlock(block, 0)
            } else {
                skipFully(input, length.toLong())
            }
            if (isLast) break
        }
        return EmbeddedAudioTags()
    }

    // ---- OGG Vorbis / Opus ----
    private fun parseOgg(input: InputStream): EmbeddedAudioTags {
        val buffer = readUpToByteArray(input, 256 * 1024)
        if (buffer.isEmpty()) return EmbeddedAudioTags()

        val vorbisMarker = byteArrayOf(0x03, 'v'.code.toByte(), 'o'.code.toByte(), 'r'.code.toByte(), 'b'.code.toByte(), 'i'.code.toByte(), 's'.code.toByte())
        val vIdx = indexOfBytes(buffer, vorbisMarker)
        if (vIdx >= 0) {
            return parseVorbisCommentBlock(buffer, vIdx + vorbisMarker.size)
        }
        val opusMarker = "OpusTags".toByteArray(Charsets.ISO_8859_1)
        val oIdx = indexOfBytes(buffer, opusMarker)
        if (oIdx >= 0) {
            return parseVorbisCommentBlock(buffer, oIdx + opusMarker.size)
        }
        return EmbeddedAudioTags()
    }

    private fun parseVorbisCommentBlock(bytes: ByteArray, startOffset: Int): EmbeddedAudioTags {
        var pos = startOffset
        if (pos + 4 > bytes.size) return EmbeddedAudioTags()
        val vendorLen = readLittleEndianInt(bytes, pos)
        pos += 4
        if (vendorLen < 0 || pos + vendorLen + 4 > bytes.size) return EmbeddedAudioTags()
        pos += vendorLen
        val count = readLittleEndianInt(bytes, pos).coerceIn(0, 2000)
        pos += 4

        var syncedLyrics: String? = null
        var plainLyrics: String? = null
        var isrc: String? = null

        repeat(count) {
            if (pos + 4 > bytes.size) return@repeat
            val entryLen = readLittleEndianInt(bytes, pos)
            pos += 4
            if (entryLen < 0 || entryLen > MAX_TEXT_FIELD_BYTES || pos + entryLen > bytes.size) return@repeat
            val entry = String(bytes, pos, entryLen, Charsets.UTF_8)
            pos += entryLen
            val eqIdx = entry.indexOf('=')
            if (eqIdx > 0) {
                val key = entry.substring(0, eqIdx).uppercase(Locale.US).trim()
                val value = entry.substring(eqIdx + 1).trim()
                when {
                    value.isBlank() -> Unit
                    key == "SYNCEDLYRICS" || key == "SYNCED_LYRICS" ->
                        if (syncedLyrics == null) syncedLyrics = value
                    key == "LYRICS" || key == "UNSYNCEDLYRICS" || key == "UNSYNCED_LYRICS" -> {
                        if (LyricsParser.detectIsSynced(value)) {
                            if (syncedLyrics == null) syncedLyrics = value
                        } else if (plainLyrics == null) {
                            plainLyrics = value
                        }
                    }
                    key == "ISRC" && isrc == null -> isrc = value
                }
            }
        }
        return EmbeddedAudioTags(syncedLyrics = syncedLyrics, plainLyrics = plainLyrics, isrc = isrc)
    }

    // ---- MP4 / M4A / ALAC (©lyr atom) ----
    private fun parseMp4(input: InputStream): EmbeddedAudioTags {
        val bytes = readUpToByteArray(input, MAX_HEADER_BYTES)
        if (bytes.isEmpty()) return EmbeddedAudioTags()
        val lyrMarker = byteArrayOf(0xA9.toByte(), 'l'.code.toByte(), 'y'.code.toByte(), 'r'.code.toByte())
        var searchFrom = 0
        while (searchFrom < bytes.size - 16) {
            val idx = indexOfBytes(bytes, lyrMarker, searchFrom)
            if (idx < 4) break
            val atomSize = readBigEndianInt(bytes, idx - 4)
            if (atomSize in 24..MAX_TEXT_FIELD_BYTES && idx - 4 + atomSize <= bytes.size) {
                val dataMarker = "data".toByteArray(Charsets.ISO_8859_1)
                val dataIdx = indexOfBytes(bytes, dataMarker, idx + 4, (idx - 4 + atomSize).coerceAtMost(bytes.size))
                if (dataIdx >= 4 && dataIdx + 12 <= bytes.size) {
                    val dataSize = readBigEndianInt(bytes, dataIdx - 4)
                    val textStart = dataIdx + 12 // 4 'data' + 4 type + 4 locale
                    val textEnd = (dataIdx - 4 + dataSize).coerceAtMost(bytes.size)
                    if (textEnd > textStart) {
                        val lyrics = String(bytes, textStart, textEnd - textStart, Charsets.UTF_8).trim()
                        if (lyrics.isNotEmpty()) {
                            return if (LyricsParser.detectIsSynced(lyrics)) {
                                EmbeddedAudioTags(syncedLyrics = lyrics)
                            } else {
                                EmbeddedAudioTags(plainLyrics = lyrics)
                            }
                        }
                    }
                }
            }
            searchFrom = idx + 4
        }
        return EmbeddedAudioTags()
    }

    private fun readExact(input: InputStream, size: Int): ByteArray? {
        if (size <= 0) return ByteArray(0)
        val out = ByteArray(size)
        var total = 0
        while (total < size) {
            val r = input.read(out, total, size - total)
            if (r < 0) return null
            total += r
        }
        return out
    }

    private fun readUpTo(input: InputStream, dst: ByteArray, limit: Int): Int {
        var total = 0
        while (total < limit) {
            val r = input.read(dst, total, limit - total)
            if (r <= 0) break
            total += r
        }
        return total
    }

    private fun readUpToByteArray(input: InputStream, maxBytes: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream(minOf(maxBytes, 64 * 1024))
        val chunk = ByteArray(16 * 1024)
        var total = 0
        while (total < maxBytes) {
            val want = minOf(chunk.size, maxBytes - total)
            val r = input.read(chunk, 0, want)
            if (r <= 0) break
            out.write(chunk, 0, r)
            total += r
        }
        return out.toByteArray()
    }

    private fun skipFully(input: InputStream, count: Long) {
        var remaining = count
        while (remaining > 0L) {
            val skipped = input.skip(remaining)
            if (skipped > 0L) {
                remaining -= skipped
            } else {
                val b = input.read()
                if (b < 0) throw EOFException()
                remaining -= 1L
            }
        }
    }

    private fun readSynchSafeInt(b: ByteArray, off: Int): Int =
        ((b[off].toInt() and 0x7F) shl 21) or
            ((b[off + 1].toInt() and 0x7F) shl 14) or
            ((b[off + 2].toInt() and 0x7F) shl 7) or
            (b[off + 3].toInt() and 0x7F)

    private fun readBigEndianInt(b: ByteArray, off: Int): Int =
        ((b[off].toInt() and 0xFF) shl 24) or
            ((b[off + 1].toInt() and 0xFF) shl 16) or
            ((b[off + 2].toInt() and 0xFF) shl 8) or
            (b[off + 3].toInt() and 0xFF)

    private fun readLittleEndianInt(b: ByteArray, off: Int): Int =
        (b[off].toInt() and 0xFF) or
            ((b[off + 1].toInt() and 0xFF) shl 8) or
            ((b[off + 2].toInt() and 0xFF) shl 16) or
            ((b[off + 3].toInt() and 0xFF) shl 24)

    private fun indexOfBytes(
        haystack: ByteArray,
        needle: ByteArray,
        fromIndex: Int = 0,
        toIndex: Int = haystack.size
    ): Int {
        val end = (toIndex - needle.size).coerceAtMost(haystack.size - needle.size)
        for (i in fromIndex.coerceAtLeast(0)..end) {
            var match = true
            for (j in needle.indices) {
                if (haystack[i + j] != needle[j]) {
                    match = false
                    break
                }
            }
            if (match) return i
        }
        return -1
    }
}
