package com.example.domain

import com.example.data.VelvetLibraryBackup
import com.example.data.local.LyricLineEntity
import com.example.data.local.SmartPlaylistEntity
import com.example.data.local.TrackEntity
import com.example.data.model.PlaylistWithItems
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import java.util.Locale

@Serializable
data class VelvetMixtapePayload(
    val format: String = "velvetwave_mixtape_v1",
    val playlistName: String,
    val authorName: String = "You",
    val sourcePlatform: String = "VelvetWave",
    val note: String = "",
    val lyricExcerpt: String = "",
    val cardStyle: String = "OBSIDIAN_VINYL",
    val tracks: List<MixtapeTrackRef> = emptyList()
)

@Serializable
data class MixtapeTrackRef(
    val title: String,
    val artist: String,
    val album: String = "",
    val codec: String = "FLAC"
)

data class ParsedPlaylistImport(
    val name: String,
    val description: String,
    val sourcePlatform: String,
    val trackRefs: List<Pair<String, String>> // (title, artist)
)

object PlaylistCodec {

    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
    }
    private val lrcTimeRegex = Regex("""\[(\d{1,4}):(\d{2})(?:[.:](\d{1,3}))?]""")

    fun parseM3U(rawText: String, fallbackName: String): ParsedPlaylistImport {
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        var playlistTitle = fallbackName.ifBlank { "Imported M3U Mix" }
        val results = mutableListOf<Pair<String, String>>()
        var pendingMeta: Pair<String, String>? = null

        for (line in lines) {
            when {
                line.startsWith("#PLAYLIST:", ignoreCase = true) -> {
                    playlistTitle = line.substringAfter(":").trim().ifBlank { playlistTitle }
                }
                line.startsWith("#EXTINF:", ignoreCase = true) -> {
                    val info = line.substringAfter(",").trim()
                    pendingMeta = if (" - " in info) {
                        val artist = info.substringBefore(" - ").trim()
                        val title = info.substringAfter(" - ").trim()
                        title to artist
                    } else {
                        info to "Unknown Artist"
                    }
                }
                line.startsWith("#") -> Unit
                else -> {
                    val item = pendingMeta ?: run {
                        val cleanFile = line.substringAfterLast('/').substringAfterLast('\\')
                            .substringBeforeLast('.')
                        if (" - " in cleanFile) {
                            cleanFile.substringAfter(" - ").trim() to cleanFile.substringBefore(" - ").trim()
                        } else {
                            cleanFile.ifBlank { "Untitled Track" } to "Unknown Artist"
                        }
                    }
                    results.add(item)
                    pendingMeta = null
                }
            }
        }

        return ParsedPlaylistImport(
            name = playlistTitle,
            description = "Imported M3U/M3U8 playlist (${results.size} tracks)",
            sourcePlatform = "M3U Import",
            trackRefs = results
        )
    }

    fun parsePLS(rawText: String, fallbackName: String): ParsedPlaylistImport {
        val titles = mutableMapOf<Int, String>()
        val files = mutableMapOf<Int, String>()
        rawText.lines().forEach { rawLine ->
            val line = rawLine.trim()
            val eqIdx = line.indexOf('=')
            if (eqIdx > 0) {
                val key = line.substring(0, eqIdx).trim().lowercase()
                val value = line.substring(eqIdx + 1).trim()
                when {
                    key.startsWith("title") -> {
                        key.removePrefix("title").toIntOrNull()?.let { titles[it] = value }
                    }
                    key.startsWith("file") -> {
                        key.removePrefix("file").toIntOrNull()?.let { files[it] = value }
                    }
                }
            }
        }
        val indices = (titles.keys + files.keys).toSortedSet()
        val refs = indices.mapNotNull { idx ->
            val rawTitle = titles[idx]?.takeIf { it.isNotBlank() }
                ?: files[idx]?.substringAfterLast('/')?.substringAfterLast('\\')?.substringBeforeLast('.')
                ?: return@mapNotNull null
            if (" - " in rawTitle) {
                rawTitle.substringAfter(" - ").trim() to rawTitle.substringBefore(" - ").trim()
            } else {
                rawTitle to "Unknown Artist"
            }
        }
        return ParsedPlaylistImport(
            name = fallbackName.ifBlank { "Imported PLS Playlist" },
            description = "Imported PLS playlist (${refs.size} tracks)",
            sourcePlatform = "PLS Import",
            trackRefs = refs
        )
    }

    fun parseXSPF(rawText: String, fallbackName: String): ParsedPlaylistImport {
        val refs = mutableListOf<Pair<String, String>>()
        var playlistTitle = fallbackName.ifBlank { "Imported XSPF Playlist" }
        runCatching {
            val factory = XmlPullParserFactory.newInstance()
            val parser = factory.newPullParser()
            parser.setInput(StringReader(rawText))
            var eventType = parser.eventType
            var inTrack = false
            var trackTitle = ""
            var trackCreator = ""
            var currentTag = ""

            while (eventType != XmlPullParser.END_DOCUMENT) {
                when (eventType) {
                    XmlPullParser.START_TAG -> {
                        currentTag = parser.name.orEmpty().lowercase()
                        if (currentTag == "track") {
                            inTrack = true
                            trackTitle = ""
                            trackCreator = ""
                        }
                    }
                    XmlPullParser.TEXT -> {
                        val txt = parser.text?.trim().orEmpty()
                        if (txt.isNotEmpty()) {
                            if (inTrack) {
                                when (currentTag) {
                                    "title" -> trackTitle = txt
                                    "creator" -> trackCreator = txt
                                }
                            } else if (currentTag == "title") {
                                playlistTitle = txt
                            }
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        if (parser.name.equals("track", ignoreCase = true) && inTrack) {
                            if (trackTitle.isNotBlank()) {
                                refs.add(trackTitle to trackCreator.ifBlank { "Unknown Artist" })
                            }
                            inTrack = false
                        }
                        currentTag = ""
                    }
                }
                eventType = parser.next()
            }
        }
        return ParsedPlaylistImport(
            name = playlistTitle,
            description = "Imported XSPF playlist (${refs.size} tracks)",
            sourcePlatform = "XSPF Import",
            trackRefs = refs
        )
    }

    fun parseJsonPlaylist(rawText: String, fallbackName: String): ParsedPlaylistImport {
        val root = json.parseToJsonElement(rawText)
        if (root is JsonObject) {
            val format = root["format"]?.jsonPrimitive?.content.orEmpty()
            if (format.startsWith("velvetwave")) {
                val payload = json.decodeFromString<VelvetMixtapePayload>(rawText)
                return ParsedPlaylistImport(
                    name = payload.playlistName.ifBlank { fallbackName },
                    description = payload.note.ifBlank { "Imported VelvetWave Mixtape by ${payload.authorName}" },
                    sourcePlatform = payload.sourcePlatform.ifBlank { "VelvetWave Mix" },
                    trackRefs = payload.tracks.map { it.title to it.artist }
                )
            }

            val name = root["name"]?.jsonPrimitive?.content
                ?: root["playlistName"]?.jsonPrimitive?.content
                ?: root["title"]?.jsonPrimitive?.content
                ?: fallbackName.ifBlank { "Cross-Platform Mix" }

            val platformHint = when {
                root.containsKey("spotifyUri") || rawText.contains("spotify", ignoreCase = true) -> "Spotify JSON"
                rawText.contains("apple", ignoreCase = true) -> "Apple Music JSON"
                else -> "JSON Import"
            }

            val tracksArray = root["tracks"]?.jsonArray
                ?: root["items"]?.jsonArray
                ?: JsonArray(emptyList())

            val parsedRefs = extractTrackRefs(tracksArray)
            return ParsedPlaylistImport(
                name = name,
                description = "Cross-platform playlist from $platformHint (${parsedRefs.size} items)",
                sourcePlatform = platformHint,
                trackRefs = parsedRefs
            )
        } else if (root is JsonArray) {
            val parsedRefs = extractTrackRefs(root)
            return ParsedPlaylistImport(
                name = fallbackName.ifBlank { "JSON Playlist" },
                description = "Imported JSON tracklist (${parsedRefs.size} items)",
                sourcePlatform = "JSON Import",
                trackRefs = parsedRefs
            )
        }
        return ParsedPlaylistImport(
            name = fallbackName,
            description = "Imported playlist",
            sourcePlatform = "JSON Import",
            trackRefs = emptyList()
        )
    }

    private fun extractTrackRefs(array: JsonArray): List<Pair<String, String>> {
        return array.mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            val nestedTrack = (obj["track"] as? JsonObject) ?: obj
            val title = nestedTrack["title"]?.jsonPrimitive?.content
                ?: nestedTrack["name"]?.jsonPrimitive?.content
                ?: nestedTrack["trackName"]?.jsonPrimitive?.content
                ?: return@mapNotNull null
            val artist = nestedTrack["artist"]?.jsonPrimitive?.content
                ?: nestedTrack["artistName"]?.jsonPrimitive?.content
                ?: (nestedTrack["artists"] as? JsonArray)
                    ?.firstOrNull()?.jsonObject?.get("name")?.jsonPrimitive?.content
                ?: "Unknown Artist"
            title to artist
        }
    }

    fun tryParseMixtapePayload(rawText: String): VelvetMixtapePayload? {
        return runCatching {
            json.decodeFromString<VelvetMixtapePayload>(rawText)
        }.getOrNull()
    }

    fun encodeFullBackup(backup: VelvetLibraryBackup): String = json.encodeToString(backup)

    fun tryParseFullBackup(rawText: String): VelvetLibraryBackup? {
        return runCatching {
            val parsed = json.decodeFromString<VelvetLibraryBackup>(rawText)
            if (parsed.format.startsWith("velvetwave_backup")) parsed else null
        }.getOrNull()
    }

    fun exportPlaylistToM3U(playlist: PlaylistWithItems): String {
        return buildString {
            appendLine("#EXTM3U")
            appendLine("#PLAYLIST:${playlist.playlist.name}")
            for (item in playlist.entries) {
                val track = item.track
                val seconds = ((track?.durationMs ?: 180_000L) / 1000L).coerceAtLeast(1L)
                val artist = track?.artist ?: item.entry.externalArtist
                val title = track?.title ?: item.entry.externalTitle
                appendLine("#EXTINF:$seconds,$artist - $title")
                appendLine(track?.audioUri ?: "${artist}_$title.flac")
            }
        }
    }

    fun exportMixtapeJson(
        playlistName: String,
        authorName: String,
        note: String,
        lyricExcerpt: String,
        cardStyle: String,
        tracks: List<TrackEntity>
    ): String {
        val payload = VelvetMixtapePayload(
            playlistName = playlistName,
            authorName = authorName,
            sourcePlatform = "VelvetWave",
            note = note,
            lyricExcerpt = lyricExcerpt,
            cardStyle = cardStyle,
            tracks = tracks.map {
                MixtapeTrackRef(
                    title = it.title,
                    artist = it.artist,
                    album = it.album,
                    codec = it.codec
                )
            }
        )
        return json.encodeToString(payload)
    }

    fun matchLibraryTracks(
        refs: List<Pair<String, String>>,
        library: List<TrackEntity>
    ): List<Pair<TrackEntity?, Pair<String, String>>> {
        return refs.map { (title, artist) ->
            val cleanTitle = title.trim()
            val cleanArtist = artist.trim()
            val hasKnownArtist = cleanArtist.isNotBlank() && !cleanArtist.equals("Unknown Artist", ignoreCase = true)
            val artistToken = cleanArtist.substringBefore(" ")
            val match = if (cleanTitle.isBlank()) null else {
                val exactTitleMatches = library.filter { it.title.equals(cleanTitle, ignoreCase = true) }
                val exactWithArtist = if (hasKnownArtist) {
                    exactTitleMatches.firstOrNull { track ->
                        track.artist.equals(cleanArtist, ignoreCase = true) ||
                            (artistToken.isNotBlank() && track.artist.contains(artistToken, ignoreCase = true))
                    }
                } else null
                exactWithArtist
                    ?: exactTitleMatches.firstOrNull()
                    ?: if (cleanTitle.length >= 3) {
                        library.firstOrNull { track ->
                            track.title.contains(cleanTitle, ignoreCase = true) &&
                                (!hasKnownArtist ||
                                    track.artist.equals(cleanArtist, ignoreCase = true) ||
                                    (artistToken.isNotBlank() && track.artist.contains(artistToken, ignoreCase = true)))
                        }
                    } else null
            }
            match to (title to artist)
        }
    }

    fun parseLrc(trackId: String, rawLrc: String): List<LyricLineEntity> {
        val lines = mutableListOf<LyricLineEntity>()
        rawLrc.lines().forEach { rawLine ->
            val matches = lrcTimeRegex.findAll(rawLine).toList()
            if (matches.isNotEmpty()) {
                val lyricText = rawLine.replace(lrcTimeRegex, "").trim()
                if (lyricText.isNotEmpty()) {
                    for (m in matches) {
                        val min = m.groupValues[1].toLongOrNull() ?: 0L
                        val sec = m.groupValues[2].toLongOrNull() ?: 0L
                        val fracStr = m.groupValues[3]
                        val ms = when (fracStr.length) {
                            1 -> (fracStr.toLongOrNull() ?: 0L) * 100L
                            2 -> (fracStr.toLongOrNull() ?: 0L) * 10L
                            3 -> fracStr.toLongOrNull() ?: 0L
                            else -> 0L
                        }
                        val totalMs = (min * 60_000L) + (sec * 1_000L) + ms
                        lines.add(
                            LyricLineEntity(
                                trackId = trackId,
                                timestampMs = totalMs,
                                text = lyricText
                            )
                        )
                    }
                }
            }
        }
        return lines.sortedBy { it.timestampMs }
    }

    fun parsePlainLyricsOrLrc(trackId: String, rawText: String, trackDurationMs: Long): List<LyricLineEntity> {
        val synced = parseLrc(trackId, rawText)
        if (synced.isNotEmpty()) return synced
        val plainLines = rawText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (plainLines.isEmpty()) return emptyList()
        val safeDuration = trackDurationMs.coerceAtLeast(plainLines.size * 3_000L)
        val step = safeDuration / plainLines.size
        return plainLines.mapIndexed { idx, line ->
            LyricLineEntity(
                trackId = trackId,
                timestampMs = idx * step,
                text = line
            )
        }
    }

    fun exportLrc(lines: List<LyricLineEntity>): String {
        return lines.sortedBy { it.timestampMs }.joinToString("\n") { line ->
            val totalSec = (line.timestampMs / 1000L).coerceAtLeast(0L)
            val min = totalSec / 60L
            val sec = totalSec % 60L
            val centi = ((line.timestampMs % 1000L) / 10L).coerceIn(0L, 99L)
            String.format(Locale.US, "[%02d:%02d.%02d]%s", min, sec, centi, line.text)
        }
    }

    fun evaluateSmartPlaylist(
        rule: SmartPlaylistEntity,
        tracks: List<TrackEntity>
    ): List<TrackEntity> {
        val baseFiltered = tracks.filter { track ->
            (!rule.losslessOnly || track.isLossless) &&
                (rule.minRating <= 0 || track.rating >= rule.minRating || (rule.minRating <= 4 && track.isFavorite))
        }
        val matched = when (rule.ruleType) {
            "MOST_PLAYED" -> baseFiltered.filter { it.playCount > 0 }.sortedByDescending { it.playCount }
            "RECENTLY_ADDED" -> baseFiltered.sortedByDescending { it.addedAt }
            "RECENTLY_PLAYED" -> baseFiltered.filter { it.lastPlayedAt > 0L }.sortedByDescending { it.lastPlayedAt }
            "NEVER_PLAYED" -> baseFiltered.filter { it.playCount == 0 }.sortedByDescending { it.addedAt }
            "MIN_RATING" -> baseFiltered.sortedByDescending { it.rating * 10 + (if (it.isFavorite) 5 else 0) }
            "LOSSLESS_ONLY" -> baseFiltered.filter { it.isLossless }.sortedByDescending { it.sampleRateHz }
            "FAVORITES_ONLY" -> baseFiltered.filter { it.isFavorite }.sortedByDescending { it.addedAt }
            "ARTIST_MATCH" -> baseFiltered.filter {
                rule.ruleValue.isNotBlank() && it.artist.contains(rule.ruleValue, ignoreCase = true)
            }
            "GENRE_MATCH" -> baseFiltered.filter {
                rule.ruleValue.isNotBlank() && it.genre.contains(rule.ruleValue, ignoreCase = true)
            }
            "YEAR_MATCH" -> {
                val yr = rule.ruleValue.trim().toIntOrNull()
                if (yr != null) baseFiltered.filter { it.releaseYear == yr } else baseFiltered
            }
            "SHORT_TRACKS" -> {
                val maxMin = rule.ruleValue.toLongOrNull() ?: 3L
                baseFiltered.filter { it.durationMs <= maxMin * 60_000L }
            }
            "LONG_TRACKS" -> {
                val minMin = rule.ruleValue.toLongOrNull() ?: 5L
                baseFiltered.filter { it.durationMs >= minMin * 60_000L }
            }
            else -> baseFiltered
        }
        return matched.take(rule.limitCount.coerceIn(1, 500))
    }
}
