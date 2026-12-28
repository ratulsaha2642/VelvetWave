package com.example.lyrics

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.core.net.toUri
import java.io.File
import java.nio.charset.Charset
import java.util.Locale

/**
 * Searches local device folders and user-configured SAF lyrics directories for companion
 * .lrc and .txt lyrics files using case-insensitive and variation-tolerant filename matching.
 */
class LocalLyricsRepository(private val context: Context) {

    companion object {
        private const val MAX_LYRICS_FILE_BYTES = 512 * 1024
        private val SUPPORTED_EXTENSIONS = listOf("lrc", "txt")
    }

    fun findLocalLyrics(
        query: LyricsQuery,
        options: LyricsDiscoveryOptions,
        savedFolderUris: List<String> = emptyList()
    ): LyricsDocument? {
        if (!options.loadExternalLrcFiles && !options.loadPlainTextLyrics) return null
        val allowedExts = buildList {
            if (options.loadExternalLrcFiles) add("lrc")
            if (options.loadPlainTextLyrics) add("txt")
        }
        if (allowedExts.isEmpty()) return null

        val candidateKeys = buildCandidateKeys(query)

        // 1. Check same directory as file:// audio track
        if (options.searchMusicFolderForLyrics && query.audioUri.startsWith("file://", ignoreCase = true)) {
            val audioFile = runCatching { query.audioUri.toUri().path?.let(::File) }.getOrNull()
            val dir = audioFile?.parentFile
            if (dir != null && dir.isDirectory && dir.canRead()) {
                findInDirectory(dir, audioFile.nameWithoutExtension, candidateKeys, allowedExts, query, options)
                    ?.let { return it }
            }
        }

        // 2. Check configured custom lyrics folder (SAF tree URI or filesystem path)
        val customDir = options.customLyricsFolderUri.trim()
        if (customDir.isNotEmpty()) {
            if (customDir.startsWith("content://", ignoreCase = true)) {
                findInSafTree(customDir.toUri(), candidateKeys, allowedExts, query, options, "Custom Lyrics Folder")
                    ?.let { return it }
            } else {
                val fsDir = File(customDir)
                if (fsDir.isDirectory && fsDir.canRead()) {
                    findInDirectory(fsDir, null, candidateKeys, allowedExts, query, options)
                        ?.let { return it }
                }
            }
        }

        // 3. Check user's saved SAF music folders
        if (options.searchMusicFolderForLyrics) {
            savedFolderUris.forEach { rawUri ->
                if (rawUri.startsWith("content://", ignoreCase = true)) {
                    runCatching {
                        findInSafTree(rawUri.toUri(), candidateKeys, allowedExts, query, options, "Music Folder")
                    }.getOrNull()?.let { return it }
                }
            }
        }

        return null
    }

    fun readLyricsText(uri: Uri): String? = runCatching {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            val bytes = readBounded(stream, MAX_LYRICS_FILE_BYTES)
            decodeLyricsBytes(bytes)
        }
    }.getOrNull()?.takeIf { it.isNotBlank() }

    private fun findInDirectory(
        dir: File,
        exactAudioBaseName: String?,
        candidateKeys: Set<String>,
        allowedExts: List<String>,
        query: LyricsQuery,
        options: LyricsDiscoveryOptions
    ): LyricsDocument? {
        val files = dir.listFiles() ?: return null
        val lyricsFiles = files.filter { f ->
            f.isFile && f.canRead() && f.extension.lowercase(Locale.ROOT) in allowedExts
        }
        if (lyricsFiles.isEmpty()) return null

        // Prioritize .lrc over .txt, and exact filename match over title/artist variation
        val ordered = lyricsFiles.sortedBy { if (it.extension.equals("lrc", ignoreCase = true)) 0 else 1 }

        val exactHit = if (!exactAudioBaseName.isNullOrBlank()) {
            ordered.firstOrNull { it.nameWithoutExtension.equals(exactAudioBaseName, ignoreCase = true) }
        } else null

        val match = exactHit ?: ordered.firstOrNull { f ->
            val key = LyricsMatcher.filenameMatchKey(f.nameWithoutExtension)
            key.isNotEmpty() && key in candidateKeys
        } ?: return null

        val raw = runCatching {
            decodeLyricsBytes(match.inputStream().use { readBounded(it, MAX_LYRICS_FILE_BYTES) })
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: return null

        return buildLocalDocument(query, raw, match.name, match.extension.lowercase(Locale.ROOT), "Same Folder", options)
    }

    private fun findInSafTree(
        treeUri: Uri,
        candidateKeys: Set<String>,
        allowedExts: List<String>,
        query: LyricsQuery,
        options: LyricsDiscoveryOptions,
        sourceLabel: String
    ): LyricsDocument? {
        val rootDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull() ?: return null
        val queue = ArrayDeque<String>()
        val visited = HashSet<String>()
        queue.add(rootDocId)
        visited.add(rootDocId)

        var bestMatchUri: Uri? = null
        var bestMatchName = ""
        var bestMatchExt = ""
        var bestRank = Int.MAX_VALUE

        while (queue.isNotEmpty() && visited.size <= 32) {
            val parentId = queue.removeFirst()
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
                    val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                    if (idIdx < 0) return@use

                    while (cursor.moveToNext()) {
                        val docId = cursor.getString(idIdx) ?: continue
                        val name = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty() else ""
                        val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx).orEmpty() else ""
                        if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                            if (visited.size < 32 && visited.add(docId)) queue.add(docId)
                            continue
                        }
                        val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
                        if (ext !in allowedExts) continue
                        val baseName = name.substringBeforeLast('.')
                        val key = LyricsMatcher.filenameMatchKey(baseName)
                        val rank = when {
                            query.fileName != null && baseName.equals(query.fileName.substringBeforeLast('.'), ignoreCase = true) ->
                                if (ext == "lrc") 0 else 1
                            key in candidateKeys ->
                                if (ext == "lrc") 2 else 3
                            else -> Int.MAX_VALUE
                        }
                        if (rank < bestRank) {
                            bestRank = rank
                            bestMatchUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                            bestMatchName = name
                            bestMatchExt = ext
                            if (bestRank == 0) return@use
                        }
                    }
                }
            }
            if (bestRank == 0) break
        }

        val hitUri = bestMatchUri ?: return null
        val raw = readLyricsText(hitUri) ?: return null
        return buildLocalDocument(query, raw, bestMatchName, bestMatchExt, sourceLabel, options)
    }

    private fun buildLocalDocument(
        query: LyricsQuery,
        raw: String,
        fileName: String,
        ext: String,
        sourceLabel: String,
        options: LyricsDiscoveryOptions
    ): LyricsDocument? {
        val parsed = LyricsParser.parse(
            rawText = raw,
            trackDurationMs = query.durationMs,
            distributePlainEvenly = options.loadPlainTextLyrics
        )
        if (parsed.lines.isEmpty()) return null
        if (!parsed.isSynced && ext == "txt" && !options.loadPlainTextLyrics) return null

        return LyricsDocument(
            trackId = query.trackId,
            format = parsed.format,
            sourceType = LyricsSourceType.LOCAL_FILE,
            providerId = "local_file",
            providerName = "$sourceLabel ($fileName)",
            attributionText = "Loaded locally from $fileName",
            matchedTitle = parsed.titleTag ?: query.title,
            matchedArtist = parsed.artistTag ?: query.artist,
            matchedAlbum = parsed.albumTag ?: query.album,
            matchedDurationMs = query.durationMs,
            matchConfidence = LyricsMatchConfidence.EXACT,
            matchScore = 1.0,
            matchReason = "Matched local .$ext file",
            isSynced = parsed.isSynced,
            hasWordTiming = parsed.hasWordTiming,
            hasTranslation = parsed.hasTranslation,
            languageCode = parsed.languageCode,
            lines = parsed.lines,
            rawText = raw
        )
    }

    private fun buildCandidateKeys(query: LyricsQuery): Set<String> {
        val keys = linkedSetOf<String>()
        query.fileName?.substringBeforeLast('.')?.takeIf { it.isNotBlank() }?.let {
            keys.add(LyricsMatcher.filenameMatchKey(it))
        }
        val titleClean = LyricsMatcher.cleanTitleForSearch(query.title)
        val artistClean = LyricsMatcher.primaryArtistForSearch(query.artist)
        listOf(
            query.title,
            titleClean,
            if (artistClean.isNotBlank()) "$artistClean - ${query.title}" else "",
            if (artistClean.isNotBlank()) "$artistClean - $titleClean" else "",
            if (artistClean.isNotBlank()) "${query.title} - $artistClean" else "",
            if (artistClean.isNotBlank()) "$titleClean - $artistClean" else ""
        ).forEach { variant ->
            val key = LyricsMatcher.filenameMatchKey(variant)
            if (key.length >= 2) keys.add(key)
        }
        return keys
    }

    private fun readBounded(stream: java.io.InputStream, maxBytes: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(8 * 1024)
        var total = 0
        while (total < maxBytes) {
            val r = stream.read(buf, 0, minOf(buf.size, maxBytes - total))
            if (r <= 0) break
            out.write(buf, 0, r)
            total += r
        }
        return out.toByteArray()
    }

    private fun decodeLyricsBytes(bytes: ByteArray): String {
        if (bytes.isEmpty()) return ""
        return when {
            bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte() ->
                String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
            bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte() ->
                String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
            bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte() ->
                String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
            else -> {
                val utf8 = String(bytes, Charsets.UTF_8)
                if (utf8.contains('\uFFFD')) String(bytes, Charset.forName("ISO-8859-1")) else utf8
            }
        }
    }
}
