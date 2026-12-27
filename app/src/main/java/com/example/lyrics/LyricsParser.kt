package com.example.lyrics

import com.example.data.local.LyricLineEntity
import java.util.Locale

data class ParsedLyricsPayload(
    val format: LyricsFormat,
    val isSynced: Boolean,
    val hasWordTiming: Boolean,
    val hasTranslation: Boolean,
    val languageCode: String?,
    val titleTag: String?,
    val artistTag: String?,
    val albumTag: String?,
    val offsetTagMs: Long,
    val lines: List<RichLyricLine>
)

object LyricsParser {

    private val LINE_TIMESTAMP_REGEX = Regex("""\[(\d{1,4}):(\d{2})(?:[.:](\d{1,3}))?]""")
    private val WORD_TIMESTAMP_REGEX = Regex("""<(\d{1,4}):(\d{2})(?:[.:](\d{1,3}))?>""")
    private val META_TAG_REGEX = Regex("""^\[([a-zA-Z]{2,8}):\s*(.*?)\s*]$""")
    private val SECTION_TAG_REGEX = Regex("""^\[(verse|chorus|bridge|intro|outro|pre-chorus|hook|refrain|interlude|solo)[^]]*]$""", RegexOption.IGNORE_CASE)
    private val WHITESPACE_REGEX = Regex("""\s+""")

    fun parse(
        rawText: String,
        trackDurationMs: Long = 0L,
        preferEmbeddedLabel: Boolean = false,
        preferProviderLabel: Boolean = false,
        distributePlainEvenly: Boolean = true
    ): ParsedLyricsPayload {
        val normalizedRaw = rawText
            .removePrefix("\uFEFF")
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .trim()

        if (normalizedRaw.isEmpty()) {
            return ParsedLyricsPayload(
                format = LyricsFormat.PLAIN_TEXT,
                isSynced = false,
                hasWordTiming = false,
                hasTranslation = false,
                languageCode = null,
                titleTag = null,
                artistTag = null,
                albumTag = null,
                offsetTagMs = 0L,
                lines = emptyList()
            )
        }

        var titleTag: String? = null
        var artistTag: String? = null
        var albumTag: String? = null
        var langTag: String? = null
        var offsetTagMs = 0L

        val rawSynced = mutableListOf<Triple<Long, String, List<LyricWordSpan>>>()
        var currentSection = ""

        normalizedRaw.lines().forEach { originalLine ->
            val trimmed = originalLine.trim()
            if (trimmed.isEmpty()) return@forEach

            val metaMatch = META_TAG_REGEX.matchEntire(trimmed)
            if (metaMatch != null) {
                val key = metaMatch.groupValues[1].lowercase(Locale.US)
                val value = metaMatch.groupValues[2].trim()
                when (key) {
                    "ti", "title" -> if (value.isNotEmpty()) titleTag = value
                    "ar", "artist" -> if (value.isNotEmpty()) artistTag = value
                    "al", "album" -> if (value.isNotEmpty()) albumTag = value
                    "la", "lang" -> if (value.isNotEmpty()) langTag = value
                    "offset" -> value.toLongOrNull()?.let { offsetTagMs = it.coerceIn(-30_000L, 30_000L) }
                }
                return@forEach
            }

            if (SECTION_TAG_REGEX.matches(trimmed)) {
                currentSection = trimmed.trim('[', ']').trim()
                return@forEach
            }

            val timeMatches = LINE_TIMESTAMP_REGEX.findAll(trimmed).toList()
            if (timeMatches.isNotEmpty()) {
                val contentAfterLineTags = trimmed.replace(LINE_TIMESTAMP_REGEX, "").trim()
                if (contentAfterLineTags.isEmpty()) return@forEach

                val hasWordTags = WORD_TIMESTAMP_REGEX.containsMatchIn(contentAfterLineTags)
                val cleanedLineText = if (hasWordTags) {
                    normalizeWhitespace(contentAfterLineTags.replace(WORD_TIMESTAMP_REGEX, ""))
                } else {
                    contentAfterLineTags
                }
                if (cleanedLineText.isEmpty()) return@forEach

                for (match in timeMatches) {
                    val baseMs = parseTimestampMs(match.groupValues[1], match.groupValues[2], match.groupValues[3])
                    val wordSpans = if (hasWordTags) {
                        parseWordSpans(contentAfterLineTags, fallbackStartMs = baseMs)
                    } else {
                        emptyList()
                    }
                    rawSynced.add(Triple(baseMs, cleanedLineText, wordSpans))
                }
            }
        }

        if (rawSynced.isNotEmpty()) {
            val sorted = rawSynced.sortedBy { it.first }
            val merged = mutableListOf<RichLyricLine>()
            var hasTranslation = false
            var hasWordTiming = false

            var i = 0
            while (i < sorted.size) {
                val (ts, text, words) = sorted[i]
                val adjustedTs = (ts - offsetTagMs).coerceAtLeast(0L)
                // Combine consecutive duplicate timestamps into main line + translation
                val next = sorted.getOrNull(i + 1)
                if (next != null && next.first == ts && next.second != text && next.second.isNotBlank()) {
                    hasTranslation = true
                    val adjustedWords = shiftWords(words, -offsetTagMs)
                    if (adjustedWords.isNotEmpty()) hasWordTiming = true
                    merged.add(
                        RichLyricLine(
                            timestampMs = adjustedTs,
                            text = text,
                            sectionTag = currentSection,
                            translationText = next.second,
                            words = adjustedWords
                        )
                    )
                    i += 2
                } else {
                    val adjustedWords = shiftWords(words, -offsetTagMs)
                    if (adjustedWords.isNotEmpty()) hasWordTiming = true
                    merged.add(
                        RichLyricLine(
                            timestampMs = adjustedTs,
                            text = text,
                            sectionTag = currentSection,
                            words = adjustedWords
                        )
                    )
                    i += 1
                }
            }

            // Fill endMs for each line and finalize last word endMs
            val finalized = merged.mapIndexed { idx, line ->
                val nextStart = merged.getOrNull(idx + 1)?.timestampMs
                val computedEnd = when {
                    nextStart != null && nextStart > line.timestampMs -> nextStart
                    trackDurationMs > line.timestampMs -> trackDurationMs
                    else -> line.timestampMs + 4_000L
                }
                val finalizedWords = if (line.words.isEmpty()) {
                    emptyList()
                } else {
                    line.words.mapIndexed { wIdx, word ->
                        val nextWordStart = line.words.getOrNull(wIdx + 1)?.startMs
                        val wordEnd = when {
                            nextWordStart != null && nextWordStart > word.startMs -> nextWordStart
                            computedEnd > word.startMs -> computedEnd
                            else -> word.startMs + 350L
                        }
                        word.copy(endMs = wordEnd)
                    }
                }
                line.copy(endMs = computedEnd, words = finalizedWords)
            }

            val format = when {
                hasWordTiming -> LyricsFormat.ENHANCED_LRC
                preferEmbeddedLabel -> LyricsFormat.EMBEDDED_SYNCED
                preferProviderLabel -> LyricsFormat.PROVIDER_SYNCED
                else -> LyricsFormat.LRC
            }

            return ParsedLyricsPayload(
                format = format,
                isSynced = true,
                hasWordTiming = hasWordTiming,
                hasTranslation = hasTranslation,
                languageCode = langTag,
                titleTag = titleTag,
                artistTag = artistTag,
                albumTag = albumTag,
                offsetTagMs = offsetTagMs,
                lines = finalized
            )
        }

        // Plain-text lyrics fallback
        val plainEntries = mutableListOf<Pair<String, String>>()
        var activeSection = ""
        normalizedRaw.lines().forEach { originalLine ->
            val trimmed = originalLine.trim()
            if (trimmed.isEmpty()) return@forEach
            if (META_TAG_REGEX.matches(trimmed)) {
                if (SECTION_TAG_REGEX.matches(trimmed)) {
                    activeSection = trimmed.trim('[', ']').trim()
                }
                return@forEach
            }
            if (SECTION_TAG_REGEX.matches(trimmed)) {
                activeSection = trimmed.trim('[', ']').trim()
                return@forEach
            }
            plainEntries.add(activeSection to trimmed)
        }

        val step = if (distributePlainEvenly && plainEntries.isNotEmpty()) {
            val safeDuration = trackDurationMs.coerceAtLeast(plainEntries.size * 3_000L)
            (safeDuration / plainEntries.size).coerceAtLeast(1_000L)
        } else {
            0L
        }

        val plainLines = plainEntries.mapIndexed { idx, (section, text) ->
            val start = idx * step
            val end = if (step > 0L) start + step else 0L
            RichLyricLine(
                timestampMs = start,
                endMs = end,
                text = text,
                sectionTag = section
            )
        }

        val format = when {
            preferEmbeddedLabel -> LyricsFormat.EMBEDDED_PLAIN
            preferProviderLabel -> LyricsFormat.PROVIDER_PLAIN
            else -> LyricsFormat.PLAIN_TEXT
        }

        return ParsedLyricsPayload(
            format = format,
            isSynced = false,
            hasWordTiming = false,
            hasTranslation = false,
            languageCode = langTag,
            titleTag = titleTag,
            artistTag = artistTag,
            albumTag = albumTag,
            offsetTagMs = offsetTagMs,
            lines = plainLines
        )
    }

    fun attachTranslation(
        primaryLines: List<RichLyricLine>,
        rawTranslation: String
    ): List<RichLyricLine> {
        if (primaryLines.isEmpty() || rawTranslation.isBlank()) return primaryLines
        val parsedTrans = parse(rawTranslation, distributePlainEvenly = false)
        if (parsedTrans.lines.isEmpty()) return primaryLines

        return if (parsedTrans.isSynced) {
            val byTimestamp = parsedTrans.lines.associateBy { it.timestampMs }
            primaryLines.map { line ->
                val exact = byTimestamp[line.timestampMs]
                    ?: parsedTrans.lines.minByOrNull { kotlin.math.abs(it.timestampMs - line.timestampMs) }
                        ?.takeIf { kotlin.math.abs(it.timestampMs - line.timestampMs) <= 600L }
                if (exact != null && exact.text.isNotBlank() && exact.text != line.text) {
                    line.copy(translationText = exact.text)
                } else {
                    line
                }
            }
        } else {
            primaryLines.mapIndexed { idx, line ->
                val trText = parsedTrans.lines.getOrNull(idx)?.text
                if (!trText.isNullOrBlank() && trText != line.text) line.copy(translationText = trText) else line
            }
        }
    }

    fun toEntities(trackId: String, lines: List<RichLyricLine>): List<LyricLineEntity> =
        lines.map { line ->
            LyricLineEntity(
                trackId = trackId,
                timestampMs = line.timestampMs.coerceAtLeast(0L),
                text = line.text,
                sectionTag = line.sectionTag
            )
        }

    fun fromEntities(entities: List<LyricLineEntity>): List<RichLyricLine> {
        val sorted = entities.sortedBy { it.timestampMs }
        return sorted.mapIndexed { idx, e ->
            val nextTs = sorted.getOrNull(idx + 1)?.timestampMs
            RichLyricLine(
                timestampMs = e.timestampMs,
                endMs = if (nextTs != null && nextTs > e.timestampMs) nextTs else e.timestampMs + 4_000L,
                text = e.text,
                sectionTag = e.sectionTag
            )
        }
    }

    fun exportLrc(
        lines: List<RichLyricLine>,
        title: String? = null,
        artist: String? = null,
        album: String? = null,
        includeWordTimestamps: Boolean = true,
        includeTranslation: Boolean = true
    ): String = buildString {
        if (!title.isNullOrBlank()) appendLine("[ti:$title]")
        if (!artist.isNullOrBlank()) appendLine("[ar:$artist]")
        if (!album.isNullOrBlank()) appendLine("[al:$album]")
        lines.sortedBy { it.timestampMs }.forEach { line ->
            val lineStamp = formatLrcTimestamp(line.timestampMs)
            if (includeWordTimestamps && line.words.isNotEmpty()) {
                val wordBody = line.words.joinToString("") { w ->
                    "${formatWordTimestamp(w.startMs)}${w.text}"
                }
                appendLine("$lineStamp$wordBody")
            } else {
                appendLine("$lineStamp${line.text}")
            }
            if (includeTranslation && !line.translationText.isNullOrBlank()) {
                appendLine("$lineStamp${line.translationText}")
            }
        }
    }.trimEnd()

    fun toPlainText(lines: List<RichLyricLine>, includeTranslation: Boolean = false): String =
        buildString {
            lines.forEach { line ->
                appendLine(line.text)
                if (includeTranslation && !line.translationText.isNullOrBlank()) {
                    appendLine(line.translationText)
                }
            }
        }.trimEnd()

    fun detectIsSynced(rawText: String): Boolean = LINE_TIMESTAMP_REGEX.containsMatchIn(rawText)

    private fun parseWordSpans(content: String, fallbackStartMs: Long): List<LyricWordSpan> {
        val matches = WORD_TIMESTAMP_REGEX.findAll(content).toList()
        if (matches.isEmpty()) return emptyList()
        val spans = mutableListOf<LyricWordSpan>()

        val prefix = content.substring(0, matches.first().range.first)
        if (prefix.isNotEmpty() && prefix.isNotBlank()) {
            spans.add(LyricWordSpan(text = prefix, startMs = fallbackStartMs, endMs = fallbackStartMs))
        }

        for (i in matches.indices) {
            val match = matches[i]
            val startMs = parseTimestampMs(match.groupValues[1], match.groupValues[2], match.groupValues[3])
            val textEnd = matches.getOrNull(i + 1)?.range?.first ?: content.length
            val chunk = content.substring(match.range.last + 1, textEnd)
            if (chunk.isNotEmpty()) {
                spans.add(LyricWordSpan(text = chunk, startMs = startMs, endMs = startMs))
            }
        }
        return spans.filter { it.text.isNotEmpty() }
    }

    private fun shiftWords(words: List<LyricWordSpan>, deltaMs: Long): List<LyricWordSpan> {
        if (words.isEmpty() || deltaMs == 0L) return words
        return words.map { w ->
            w.copy(
                startMs = (w.startMs + deltaMs).coerceAtLeast(0L),
                endMs = (w.endMs + deltaMs).coerceAtLeast(0L)
            )
        }
    }

    private fun parseTimestampMs(minStr: String, secStr: String, fracStr: String): Long {
        val min = minStr.toLongOrNull() ?: 0L
        val sec = secStr.toLongOrNull() ?: 0L
        val ms = when (fracStr.length) {
            1 -> (fracStr.toLongOrNull() ?: 0L) * 100L
            2 -> (fracStr.toLongOrNull() ?: 0L) * 10L
            3 -> fracStr.toLongOrNull() ?: 0L
            else -> 0L
        }
        return (min * 60_000L) + (sec * 1_000L) + ms
    }

    private fun formatLrcTimestamp(ms: Long): String {
        val safe = ms.coerceAtLeast(0L)
        val totalSec = safe / 1000L
        val min = totalSec / 60L
        val sec = totalSec % 60L
        val centi = ((safe % 1000L) / 10L).coerceIn(0L, 99L)
        return String.format(Locale.US, "[%02d:%02d.%02d]", min, sec, centi)
    }

    private fun formatWordTimestamp(ms: Long): String {
        val safe = ms.coerceAtLeast(0L)
        val totalSec = safe / 1000L
        val min = totalSec / 60L
        val sec = totalSec % 60L
        val centi = ((safe % 1000L) / 10L).coerceIn(0L, 99L)
        return String.format(Locale.US, "<%02d:%02d.%02d>", min, sec, centi)
    }

    private fun normalizeWhitespace(value: String): String =
        value.replace(WHITESPACE_REGEX, " ").trim()
}
