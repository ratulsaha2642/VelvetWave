package com.example

import com.example.data.VelvetLibraryBackup
import com.example.data.local.ListeningEventEntity
import com.example.data.local.PlaylistEntity
import com.example.data.local.SmartPlaylistEntity
import com.example.domain.PlaylistCodec
import com.example.domain.RecommendationEngine
import com.example.settings.UserSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VelvetWaveDomainTest {

    @Test
    fun parseM3uAndMatchCatalogTracks() {
        val m3u = """
            #EXTM3U
            #PLAYLIST:Late Night FLAC
            #EXTINF:36,VelvetWave Acoustic Lab - F#m9 Prism Pad (Reference)
            /music/ref_obsidian.flac
            #EXTINF:190,External Artist - Unmatched Dream
            /music/unmatched.flac
        """.trimIndent()

        val parsed = PlaylistCodec.parseM3U(m3u, "Fallback")
        assertEquals("Late Night FLAC", parsed.name)
        assertEquals("M3U Import", parsed.sourcePlatform)
        assertEquals(2, parsed.trackRefs.size)

        val catalog = TestFixtures.sampleTracks()
        val matched = PlaylistCodec.matchLibraryTracks(parsed.trackRefs, catalog)
        assertNotNull(matched[0].first)
        assertEquals("ref_obsidian_96k", matched[0].first?.id)
        assertEquals(null, matched[1].first)
    }

    @Test
    fun parsePlsPlaylistCorrectly() {
        val pls = """
            [playlist]
            File1=/music/prism.flac
            Title1=VelvetWave Acoustic Lab - F#m9 Prism Pad (Reference)
            File2=/music/warm.wav
            Title2=VelvetWave Acoustic Lab - Ebmaj9 Warm Rhodes (Reference)
            NumberOfEntries=2
            Version=2
        """.trimIndent()

        val parsed = PlaylistCodec.parsePLS(pls, "Studio PLS")
        assertEquals("Studio PLS", parsed.name)
        assertEquals("PLS Import", parsed.sourcePlatform)
        assertEquals(2, parsed.trackRefs.size)
        assertEquals("F#m9 Prism Pad (Reference)", parsed.trackRefs[0].first)
        assertEquals("VelvetWave Acoustic Lab", parsed.trackRefs[0].second)
    }

    @Test
    fun parseJsonSpotifyAndMixtapeRoundTrip() {
        val spotifyJson = """
            {
              "name": "Spotify Export Mix",
              "tracks": [
                { "track": { "name": "Dmaj9 Shimmer Harmonic (Reference)", "artists": [{"name": "VelvetWave Acoustic Lab"}] } },
                { "track": { "name": "Ebmaj9 Warm Rhodes (Reference)", "artists": [{"name": "VelvetWave Acoustic Lab"}] } }
              ]
            }
        """.trimIndent()

        val parsed = PlaylistCodec.parseJsonPlaylist(spotifyJson, "Fallback")
        assertEquals("Spotify Export Mix", parsed.name)
        assertEquals(2, parsed.trackRefs.size)
        assertEquals("Dmaj9 Shimmer Harmonic (Reference)", parsed.trackRefs[0].first)

        val tracks = TestFixtures.sampleTracks()
        val matched = PlaylistCodec.matchLibraryTracks(parsed.trackRefs, tracks)
        assertEquals("ref_aurora_48k", matched[0].first?.id)
        assertEquals("ref_velvet_48k", matched[1].first?.id)

        val exported = PlaylistCodec.exportMixtapeJson(
            playlistName = "Night Tape",
            authorName = "Tester",
            note = "24-bit session",
            lyricExcerpt = "Hold the chord",
            cardStyle = "OBSIDIAN_VINYL",
            tracks = tracks.take(2)
        )
        val roundTrip = PlaylistCodec.tryParseMixtapePayload(exported)
        assertNotNull(roundTrip)
        assertEquals("Night Tape", roundTrip?.playlistName)
        assertEquals(2, roundTrip?.tracks?.size)
    }

    @Test
    fun parseLrcPlainTextAndExportRoundTrip() {
        val lrc = """
            [00:04.20]Violet frequencies spill across the floor
            [00:13.40]Uncompressed light in a velvet haze
        """.trimIndent()

        val lines = PlaylistCodec.parseLrc("track_1", lrc)
        assertEquals(2, lines.size)
        assertEquals(4_200L, lines[0].timestampMs)
        assertEquals(13_400L, lines[1].timestampMs)

        val exported = PlaylistCodec.exportLrc(lines)
        assertTrue(exported.contains("[00:04.20]Violet frequencies spill across the floor"))
        val reparsed = PlaylistCodec.parseLrc("track_1", exported)
        assertEquals(lines.map { it.text }, reparsed.map { it.text })

        val plain = PlaylistCodec.parsePlainLyricsOrLrc(
            trackId = "track_2",
            rawText = "Line one\nLine two\nLine three",
            trackDurationMs = 30_000L
        )
        assertEquals(3, plain.size)
        assertEquals(0L, plain[0].timestampMs)
        assertEquals(10_000L, plain[1].timestampMs)
        assertEquals(20_000L, plain[2].timestampMs)
    }

    @Test
    fun evaluateSmartPlaylistRules() {
        val tracks = TestFixtures.sampleTracks().mapIndexed { idx, track ->
            track.copy(
                playCount = idx * 3,
                rating = if (idx == 0) 5 else 2,
                genre = if (idx % 2 == 0) "Ambient" else "Jazz"
            )
        }

        val losslessRule = SmartPlaylistEntity(
            id = "s1",
            name = "HiRes",
            description = "HiRes",
            ruleType = "LOSSLESS_ONLY",
            losslessOnly = true,
            limitCount = 10
        )
        assertEquals(4, PlaylistCodec.evaluateSmartPlaylist(losslessRule, tracks).size)

        val mostPlayedRule = SmartPlaylistEntity(
            id = "s2",
            name = "Top",
            description = "Top",
            ruleType = "MOST_PLAYED",
            limitCount = 2
        )
        val top = PlaylistCodec.evaluateSmartPlaylist(mostPlayedRule, tracks)
        assertEquals(2, top.size)
        assertTrue(top[0].playCount >= top[1].playCount)

        val genreRule = SmartPlaylistEntity(
            id = "s3",
            name = "Ambient",
            description = "Ambient",
            ruleType = "GENRE_MATCH",
            ruleValue = "ambient",
            limitCount = 10
        )
        val ambient = PlaylistCodec.evaluateSmartPlaylist(genreRule, tracks)
        assertEquals(2, ambient.size)
        assertTrue(ambient.all { it.genre == "Ambient" })
    }

    @Test
    fun fullBackupEncodeAndParseRoundTrip() {
        val tracks = TestFixtures.sampleTracks()
        val backup = VelvetLibraryBackup(
            settings = UserSettings(crossfadeSeconds = 6, skipSilenceEnabled = true),
            tracks = tracks,
            playlists = listOf(
                PlaylistEntity(
                    id = "pl_1",
                    name = "Master Tape",
                    description = "Saved",
                    sourcePlatform = "VelvetWave",
                    accentHex = "#E5BA73"
                )
            )
        )
        val encoded = PlaylistCodec.encodeFullBackup(backup)
        val decoded = PlaylistCodec.tryParseFullBackup(encoded)
        assertNotNull(decoded)
        assertEquals(tracks.size, decoded?.tracks?.size)
        assertEquals(6, decoded?.settings?.crossfadeSeconds)
        assertEquals(true, decoded?.settings?.skipSilenceEnabled)
        assertEquals("Master Tape", decoded?.playlists?.firstOrNull()?.name)
    }

    @Test
    fun recommendationEngineRanksFavoritesAndComputesStats() {
        val baseTracks = TestFixtures.sampleTracks()
        val dupTrack = baseTracks.first().copy(id = "dup_1")
        val tracks = (baseTracks + dupTrack).mapIndexed { i, t ->
            t.copy(playCount = if (i == 1) 4 else 0, fileSizeBytes = 10_000_000L)
        }
        val now = System.currentTimeMillis()
        val events = listOf(
            ListeningEventEntity(trackId = "ref_aurora_48k", eventType = "PLAY", timestamp = now, hourOfDay = 21, durationListenedMs = 45_000L),
            ListeningEventEntity(trackId = "ref_analog_44k", eventType = "SKIP", timestamp = now, hourOfDay = 21)
        )
        val mixes = RecommendationEngine.buildPersonalizedMixes(tracks, events, now)
        assertTrue(mixes.size >= 3)
        assertEquals("Daily Velvet Mix", mixes.first().title)
        assertTrue(mixes.any { it.moodTag == "Lossless" })
        assertTrue(mixes.any { it.moodTag == "Rediscover" })

        val stats = RecommendationEngine.computeLibraryStats(tracks, events)
        assertEquals(5, stats.totalTracks)
        assertEquals(5, stats.losslessCount)
        assertEquals(4, stats.totalPlays)
        assertEquals(45_000L, stats.totalListeningMs)
        assertEquals(1, stats.duplicateGroups.size)
        assertEquals(4, stats.neverPlayedCount)
    }

    @Test
    fun blankTrackReferenceDoesNotFalseMatch() {
        val catalog = TestFixtures.sampleTracks()
        val matched = PlaylistCodec.matchLibraryTracks(listOf("" to "", "  " to "Unknown"), catalog)
        assertEquals(null, matched[0].first)
        assertEquals(null, matched[1].first)
    }

    @Test
    fun formatSummaryOmitsUnknownZeroSpecs() {
        val track = TestFixtures.sampleTracks().first().copy(sampleRateHz = 0, bitDepth = 0)
        assertEquals("FLAC • Lossless", track.formatSummary)
    }
}
