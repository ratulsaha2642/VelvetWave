package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.TrackEntity
import com.example.lyrics.EmbeddedLyricsExtractor
import com.example.lyrics.LrcLibProvider
import com.example.lyrics.LyricWordSpan
import com.example.lyrics.LyricsCacheStore
import com.example.lyrics.LyricsCandidate
import com.example.lyrics.LyricsDocument
import com.example.lyrics.LyricsFormat
import com.example.lyrics.LyricsLoadState
import com.example.lyrics.LyricsMatchConfidence
import com.example.lyrics.LyricsMatcher
import com.example.lyrics.LyricsParser
import com.example.lyrics.LyricsProviderRegistry
import com.example.lyrics.LyricsQuery
import com.example.lyrics.LyricsSourceType
import com.example.lyrics.LyricsSyncEngine
import com.example.lyrics.RichLyricLine
import com.example.ui.screens.LyricsSearchSheet
import com.example.ui.screens.SyncedLyricsPane
import com.example.ui.theme.VelvetWaveTheme
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.BufferedInputStream
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class LyricsSystemTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleTrack() = TrackEntity(
        id = "track_test_1",
        title = "Midnight Echo",
        artist = "Aurora Vale",
        album = "Velvet Horizons",
        durationMs = 210_000L,
        audioUri = "content://media/external/audio/media/1",
        artworkKey = "art_1",
        codec = "FLAC",
        sampleRateHz = 48_000,
        bitDepth = 24,
        bitrateKbps = 1_411,
        genre = "Indie",
        mood = "Dreamy",
        bpm = 112
    )

    // ---- 1. LyricsParser ----

    @Test
    fun `parser parses standard lrc with metadata multi timestamp and offset`() {
        val raw = """
            [ti:Midnight Echo]
            [ar:Aurora Vale]
            [al:Velvet Horizons]
            [la:en]
            [offset:500]
            [00:05.00]City lights are fading
            [00:10.00][00:30.00]We drift into the glow
        """.trimIndent()

        val parsed = LyricsParser.parse(raw, trackDurationMs = 60_000L)
        assertEquals(LyricsFormat.LRC, parsed.format)
        assertTrue(parsed.isSynced)
        assertFalse(parsed.hasWordTiming)
        assertEquals("Midnight Echo", parsed.titleTag)
        assertEquals("Aurora Vale", parsed.artistTag)
        assertEquals("Velvet Horizons", parsed.albumTag)
        assertEquals("en", parsed.languageCode)
        assertEquals(500L, parsed.offsetTagMs)
        assertEquals(3, parsed.lines.size)
        assertEquals(4_500L, parsed.lines[0].timestampMs)
        assertEquals(9_500L, parsed.lines[1].timestampMs)
        assertEquals(29_500L, parsed.lines[2].timestampMs)
        assertEquals("We drift into the glow", parsed.lines[2].text)
    }

    @Test
    fun `parser parses enhanced word level lrc and bilingual translations`() {
        val raw = """
            [00:02.00]<00:02.00>Hello <00:02.60>world <00:03.20>tonight
            [00:02.00]Hola mundo esta noche
            [00:05.00]<00:05.00>Stars <00:05.50>align
        """.trimIndent()

        val parsed = LyricsParser.parse(raw, trackDurationMs = 15_000L)
        assertEquals(LyricsFormat.ENHANCED_LRC, parsed.format)
        assertTrue(parsed.isSynced)
        assertTrue(parsed.hasWordTiming)
        assertTrue(parsed.hasTranslation)
        assertEquals(2, parsed.lines.size)
        assertEquals("Hello world tonight", parsed.lines[0].text)
        assertEquals("Hola mundo esta noche", parsed.lines[0].translationText)
        assertEquals(3, parsed.lines[0].words.size)
        assertEquals(2_000L, parsed.lines[0].words[0].startMs)
        assertEquals(2_600L, parsed.lines[0].words[0].endMs)
        assertEquals("Stars align", parsed.lines[1].text)
        assertEquals(2, parsed.lines[1].words.size)

        val exported = LyricsParser.exportLrc(
            lines = parsed.lines,
            title = "Test",
            artist = "Artist",
            includeWordTimestamps = true,
            includeTranslation = true
        )
        assertTrue(exported.contains("[ti:Test]"))
        assertTrue(exported.contains("<00:02.60>world"))
        assertTrue(exported.contains("Hola mundo esta noche"))

        val plain = LyricsParser.toPlainText(parsed.lines, includeTranslation = true)
        assertTrue(plain.contains("Hello world tonight"))
        assertTrue(plain.contains("Hola mundo esta noche"))
    }

    @Test
    fun `parser handles plain text with section tags as unsynced`() {
        val raw = """
            [Verse 1]
            First line in the rain
            Second line in the night
            [Chorus]
            Hold on to the light
        """.trimIndent()

        val parsed = LyricsParser.parse(raw, trackDurationMs = 90_000L)
        assertEquals(LyricsFormat.PLAIN_TEXT, parsed.format)
        assertFalse(parsed.isSynced)
        assertEquals(3, parsed.lines.size)
        assertEquals("Verse 1", parsed.lines[0].sectionTag)
        assertEquals("Chorus", parsed.lines[2].sectionTag)
    }

    // ---- 2. LyricsMatcher ----

    @Test
    fun `matcher handles diacritics featured artists and remasters`() {
        val query = LyricsQuery(
            trackId = "t1",
            title = "Café Lights (2024 Remaster) (feat. Sol)",
            artist = "Zoë Vance feat. Sol",
            album = "Neon Dusk",
            durationMs = 200_000L
        )
        val eval = LyricsMatcher.evaluate(
            query = query,
            candidateTitle = "Cafe Lights",
            candidateArtist = "Zoe Vance",
            candidateAlbum = "Neon Dusk",
            candidateDurationMs = 201_000L,
            candidateIsSynced = true
        )
        assertEquals(LyricsMatchConfidence.EXACT, eval.confidence)
        assertFalse(eval.versionMismatch)
        assertTrue(eval.score >= 0.90)
    }

    @Test
    fun `matcher penalizes version mismatch and large duration gap`() {
        val query = LyricsQuery(
            trackId = "t2",
            title = "Midnight Echo",
            artist = "Aurora Vale",
            durationMs = 200_000L
        )
        val liveEval = LyricsMatcher.evaluate(
            query = query,
            candidateTitle = "Midnight Echo (Live at Red Rocks)",
            candidateArtist = "Aurora Vale",
            candidateDurationMs = 290_000L
        )
        assertTrue(liveEval.versionMismatch)
        assertTrue(
            liveEval.confidence != LyricsMatchConfidence.EXACT &&
                liveEval.confidence != LyricsMatchConfidence.HIGH
        )
    }

    @Test
    fun `matcher gives exact confidence on matching isrc and blocks ambiguous auto accept`() {
        val query = LyricsQuery(
            trackId = "t3",
            title = "Different Title",
            artist = "Artist",
            isrc = "USRC17607839"
        )
        val isrcEval = LyricsMatcher.evaluate(
            query = query,
            candidateTitle = "Localized Title",
            candidateArtist = "Translated Artist",
            candidateIsrc = "usrc17607839"
        )
        assertEquals(LyricsMatchConfidence.EXACT, isrcEval.confidence)
        assertEquals(1.0, isrcEval.score, 0.0001)

        val candA = LyricsCandidate(
            id = "a", providerId = "p1", providerName = "P1",
            title = "Echo", artist = "Band One", matchScore = 0.82,
            confidence = LyricsMatchConfidence.HIGH
        )
        val candB = LyricsCandidate(
            id = "b", providerId = "p1", providerName = "P1",
            title = "Echo", artist = "Band Two", matchScore = 0.80,
            confidence = LyricsMatchConfidence.HIGH
        )
        assertFalse(LyricsMatcher.shouldAutoAccept(candA, listOf(candA, candB)))

        val lowCand = candA.copy(confidence = LyricsMatchConfidence.LOW, matchScore = 0.52)
        assertFalse(LyricsMatcher.shouldAutoAccept(lowCand, listOf(lowCand)))
    }

    // ---- 3. LyricsSyncEngine ----

    @Test
    fun `sync engine binary searches forward backward seeks offsets and words`() {
        val lines = listOf(
            RichLyricLine(
                timestampMs = 5_000L,
                endMs = 10_000L,
                text = "One two",
                words = listOf(
                    LyricWordSpan("One ", 5_000L, 7_000L),
                    LyricWordSpan("two", 7_000L, 10_000L)
                )
            ),
            RichLyricLine(timestampMs = 10_000L, endMs = 16_000L, text = "Three four"),
            RichLyricLine(timestampMs = 16_000L, endMs = 22_000L, text = "Five six")
        )

        val beforeStart = LyricsSyncEngine.computeFrame(lines, playbackPositionMs = 1_000L, globalOffsetMs = 0L)
        assertEquals(-1, beforeStart.activeLineIndex)

        val wordTwo = LyricsSyncEngine.computeFrame(lines, playbackPositionMs = 7_500L, globalOffsetMs = 0L)
        assertEquals(0, wordTwo.activeLineIndex)
        assertEquals(1, wordTwo.activeWordIndex)

        val forwardSeek = LyricsSyncEngine.computeFrame(lines, playbackPositionMs = 18_000L, globalOffsetMs = 0L)
        assertEquals(2, forwardSeek.activeLineIndex)

        val backwardSeek = LyricsSyncEngine.computeFrame(lines, playbackPositionMs = 11_000L, globalOffsetMs = 0L)
        assertEquals(1, backwardSeek.activeLineIndex)

        val offsetFrame = LyricsSyncEngine.computeFrame(
            lines = lines,
            playbackPositionMs = 9_000L,
            globalOffsetMs = 1_000L,
            perTrackOffsetMs = 500L
        )
        assertEquals(1, offsetFrame.activeLineIndex)
        assertEquals(10_500L, offsetFrame.effectivePositionMs)

        val unsynced = LyricsSyncEngine.computeFrame(lines, playbackPositionMs = 11_000L, globalOffsetMs = 0L, isSynced = false)
        assertEquals(-1, unsynced.activeLineIndex)
        assertEquals(-1, unsynced.activeWordIndex)
    }

    // ---- 4. EmbeddedLyricsExtractor ----

    @Test
    fun `embedded extractor reads id3v23 uslt and tsrc frames`() {
        val usltPayload = buildUsltPayload("[00:01.00]Hello from ID3")
        val tsrcPayload = byteArrayOf(3) + "USABC2400001".toByteArray(Charsets.UTF_8)
        val frames = buildId3v23Frame("USLT", usltPayload) + buildId3v23Frame("TSRC", tsrcPayload)
        val id3 = buildId3Header(majorVersion = 3, size = frames.size) + frames

        val tags = EmbeddedLyricsExtractor.extractFromStream(BufferedInputStream(ByteArrayInputStream(id3)))
        assertEquals("[00:01.00]Hello from ID3", tags.syncedLyrics)
        assertEquals("USABC2400001", tags.isrc)
    }

    @Test
    fun `embedded extractor reads id3v24 sylt frame`() {
        val syltPayload = buildSyltPayload(listOf(2_500L to "Synced line one", 6_000L to "Synced line two"))
        val frames = buildId3v24Frame("SYLT", syltPayload)
        val id3 = buildId3Header(majorVersion = 4, size = frames.size) + frames

        val tags = EmbeddedLyricsExtractor.extractFromStream(BufferedInputStream(ByteArrayInputStream(id3)))
        assertNotNull(tags.syncedLyrics)
        assertTrue(tags.syncedLyrics!!.contains("[00:02.50]Synced line one"))
        assertTrue(tags.syncedLyrics!!.contains("[00:06.00]Synced line two"))
    }

    @Test
    fun `embedded extractor reads flac vorbis comments`() {
        val comments = buildFlacWithVorbisComments(
            listOf(
                "LYRICS=[00:03.00]Flac dream line",
                "ISRC=GBXYZ2500123"
            )
        )
        val tags = EmbeddedLyricsExtractor.extractFromStream(BufferedInputStream(ByteArrayInputStream(comments)))
        assertEquals("[00:03.00]Flac dream line", tags.syncedLyrics)
        assertEquals("GBXYZ2500123", tags.isrc)
    }

    // ---- 5. LyricsCacheStore ----

    @Test
    fun `cache store round trips preserves manual docs and tracks negative misses`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = LyricsCacheStore(context)
        store.clearAll()

        val onlineDoc = LyricsDocument(
            trackId = "online_1",
            format = LyricsFormat.PROVIDER_SYNCED,
            sourceType = LyricsSourceType.ONLINE_PROVIDER,
            providerId = "lrclib",
            providerName = "LRCLIB",
            isSynced = true,
            hasWordTiming = true,
            lines = listOf(
                RichLyricLine(
                    timestampMs = 1_000L,
                    endMs = 4_000L,
                    text = "Cached line",
                    translationText = "Linea guardada",
                    words = listOf(LyricWordSpan("Cached ", 1_000L, 2_000L), LyricWordSpan("line", 2_000L, 4_000L))
                )
            ),
            rawText = "[00:01.00]Cached line"
        )
        val manualDoc = onlineDoc.copy(
            trackId = "manual_1",
            sourceType = LyricsSourceType.MANUAL_USER,
            providerId = "manual",
            providerName = "Edited by you"
        )

        store.put(onlineDoc)
        store.put(manualDoc)

        val fetched = store.getCached("online_1")
        assertNotNull(fetched)
        assertEquals("Linea guardada", fetched!!.lines.first().translationText)
        assertEquals(2, fetched.lines.first().words.size)

        store.recordNegativeMiss("missing_1", "No Song", "No Artist", "Not found")
        assertTrue(store.hasFreshNegativeMiss("missing_1"))
        store.clearNegativeMiss("missing_1")
        assertFalse(store.hasFreshNegativeMiss("missing_1"))

        store.clearOnlineCache()
        assertNull(store.getCached("online_1"))
        assertNotNull(store.getCached("manual_1"))
        store.clearAll()
    }

    // ---- 6. LrcLibProvider & LyricsProviderRegistry ----

    @Test
    fun `lrclib provider parses synced and instrumental entries and registry filters disabled`() {
        val provider = LrcLibProvider()
        val query = LyricsQuery(trackId = "q1", title = "Midnight Echo", artist = "Aurora Vale", durationMs = 210_000L)

        val syncedJson = Json.parseToJsonElement(
            """
            {
              "id": 42,
              "trackName": "Midnight Echo",
              "artistName": "Aurora Vale",
              "albumName": "Velvet Horizons",
              "duration": 210.0,
              "instrumental": false,
              "syncedLyrics": "[00:01.00]First line\n[00:04.00]Second line",
              "plainLyrics": "First line\nSecond line"
            }
            """.trimIndent()
        ).jsonObject
        val cand = provider.parseEntry(syncedJson, query)
        assertNotNull(cand)
        assertTrue(cand!!.isSynced)
        assertEquals("First line", cand.previewLine)
        assertEquals(LyricsMatchConfidence.EXACT, cand.confidence)

        val instJson = Json.parseToJsonElement(
            """{"id": 99, "trackName": "Midnight Echo", "artistName": "Aurora Vale", "duration": 210.0, "instrumental": true}"""
        ).jsonObject
        val instCand = provider.parseEntry(instJson, query)
        assertNotNull(instCand)
        assertTrue(instCand!!.isInstrumental)

        val registry = LyricsProviderRegistry()
        val all = registry.allDescriptors()
        assertTrue(all.size >= 2)
        assertEquals("lrclib", all.first().id)
        val filtered = registry.activeProviders(setOf("lrclib"))
        assertTrue(filtered.none { it.descriptor.id == "lrclib" })
    }

    // ---- 7. Compose UI Tests ----

    @Test
    fun `lyrics pane renders loading state`() {
        val track = sampleTrack()
        composeRule.setContent {
            VelvetWaveTheme {
                SyncedLyricsPane(
                    track = track,
                    lyrics = emptyList(),
                    lyricsState = LyricsLoadState.Loading("Searching online lyrics…"),
                    progressFlow = null,
                    fallbackPositionMs = 0L,
                    lyricFontSizeSp = 18,
                    lyricOffsetMs = 0L,
                    isFullscreen = false,
                    onToggleFullscreen = {},
                    onSeekToLine = {},
                    onImportLrc = {},
                    onExportLrc = {},
                    onEditLyrics = {},
                    onAdjustOffset = {},
                    onAdjustFontSize = {},
                    onShareLyricLine = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("lyrics_loading_state").assertIsDisplayed()
    }

    @Test
    fun `lyrics pane renders low confidence state and selects candidate`() {
        val track = sampleTrack()
        val candidate = LyricsCandidate(
            id = "cand_1",
            providerId = "lrclib",
            providerName = "LRCLIB",
            title = "Midnight Echo",
            artist = "Aurora Vale",
            durationMs = 210_000L,
            isSynced = true,
            previewLine = "Into the blue",
            matchScore = 0.72,
            confidence = LyricsMatchConfidence.MEDIUM
        )
        var pickedCandidate: LyricsCandidate? = null

        composeRule.setContent {
            VelvetWaveTheme {
                SyncedLyricsPane(
                    track = track,
                    lyrics = emptyList(),
                    lyricsState = LyricsLoadState.LowConfidence(
                        candidates = listOf(candidate),
                        message = "Multiple possible matches found"
                    ),
                    progressFlow = null,
                    fallbackPositionMs = 0L,
                    lyricFontSizeSp = 18,
                    lyricOffsetMs = 0L,
                    isFullscreen = false,
                    onToggleFullscreen = {},
                    onSeekToLine = {},
                    onImportLrc = {},
                    onExportLrc = {},
                    onEditLyrics = {},
                    onSelectCandidate = { pickedCandidate = it },
                    onAdjustOffset = {},
                    onAdjustFontSize = {},
                    onShareLyricLine = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("lyrics_low_confidence_state").assertIsDisplayed()
        composeRule.onNodeWithTag("lyrics_candidate_cand_1").performClick()
        assertEquals("cand_1", pickedCandidate?.id)
    }

    @Test
    fun `lyrics pane renders error state`() {
        val track = sampleTrack()
        composeRule.setContent {
            VelvetWaveTheme {
                SyncedLyricsPane(
                    track = track,
                    lyrics = emptyList(),
                    lyricsState = LyricsLoadState.Error("Offline or unable to reach LRCLIB"),
                    progressFlow = null,
                    fallbackPositionMs = 0L,
                    lyricFontSizeSp = 18,
                    lyricOffsetMs = 0L,
                    isFullscreen = false,
                    onToggleFullscreen = {},
                    onSeekToLine = {},
                    onImportLrc = {},
                    onExportLrc = {},
                    onEditLyrics = {},
                    onAdjustOffset = {},
                    onAdjustFontSize = {},
                    onShareLyricLine = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("lyrics_error_state").assertIsDisplayed()
    }

    @Test
    fun `lyrics pane ready state shows source attribution mode toggle translation and fullscreen bar`() {
        val track = sampleTrack()
        val readyDoc = LyricsDocument(
            trackId = track.id,
            format = LyricsFormat.ENHANCED_LRC,
            sourceType = LyricsSourceType.ONLINE_PROVIDER,
            providerId = "lrclib",
            providerName = "LRCLIB",
            attributionText = "Lyrics provided by LRCLIB (lrclib.net)",
            isSynced = true,
            hasWordTiming = true,
            hasTranslation = true,
            lines = listOf(
                RichLyricLine(
                    timestampMs = 1_000L,
                    endMs = 5_000L,
                    text = "Echoes in the dark",
                    translationText = "Ecos en la oscuridad",
                    words = listOf(
                        LyricWordSpan("Echoes ", 1_000L, 2_000L),
                        LyricWordSpan("in the dark", 2_000L, 5_000L)
                    )
                )
            ),
            rawText = "[00:01.00]Echoes in the dark"
        )

        composeRule.setContent {
            VelvetWaveTheme {
                SyncedLyricsPane(
                    track = track,
                    lyrics = emptyList(),
                    lyricsState = LyricsLoadState.Ready(readyDoc),
                    progressFlow = null,
                    fallbackPositionMs = 1_500L,
                    isPlaying = true,
                    lyricFontSizeSp = 20,
                    lyricOffsetMs = 0L,
                    wordByWordEnabled = true,
                    showTranslationDefault = true,
                    isFullscreen = true,
                    onToggleFullscreen = {},
                    onSeekToLine = {},
                    onImportLrc = {},
                    onExportLrc = {},
                    onEditLyrics = {},
                    onAdjustOffset = {},
                    onAdjustFontSize = {},
                    onShareLyricLine = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("lyrics_source_label").assertIsDisplayed()
        composeRule.onNodeWithTag("lyrics_mode_toggle").assertIsDisplayed()
        composeRule.onNodeWithTag("lyric_line_0").assertIsDisplayed()
        composeRule.onNodeWithText("Ecos en la oscuridad").assertIsDisplayed()
        composeRule.onNodeWithTag("lyrics_fullscreen_controls").assertIsDisplayed()
    }

    @Test
    fun `lyrics search sheet displays candidates and invokes search`() {
        val track = sampleTrack()
        val candidate = LyricsCandidate(
            id = "s_1",
            providerId = "lrclib",
            providerName = "LRCLIB",
            title = "Midnight Echo",
            artist = "Aurora Vale",
            album = "Velvet Horizons",
            durationMs = 210_000L,
            isSynced = true,
            previewLine = "Drifting through velvet skies",
            matchScore = 0.94,
            confidence = LyricsMatchConfidence.EXACT
        )
        var searchedTitle = ""

        composeRule.setContent {
            VelvetWaveTheme {
                LyricsSearchSheet(
                    track = track,
                    initialAlternatives = listOf(candidate),
                    searchResults = emptyList(),
                    isSearching = false,
                    onSearch = { title, _, _ -> searchedTitle = title },
                    onSelectCandidate = {},
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("lyrics_search_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("lyrics_candidate_s_1").assertIsDisplayed()
        composeRule.onNodeWithTag("lyrics_search_submit_button").performClick()
        assertEquals("Midnight Echo", searchedTitle)
    }

    // ---- Synthetic binary builders ----

    private fun buildId3Header(majorVersion: Int, size: Int): ByteArray = byteArrayOf(
        'I'.code.toByte(), 'D'.code.toByte(), '3'.code.toByte(),
        majorVersion.toByte(), 0, 0,
        ((size shr 21) and 0x7F).toByte(),
        ((size shr 14) and 0x7F).toByte(),
        ((size shr 7) and 0x7F).toByte(),
        (size and 0x7F).toByte()
    )

    private fun buildId3v23Frame(id: String, payload: ByteArray): ByteArray {
        val size = payload.size
        return id.toByteArray(Charsets.ISO_8859_1) + byteArrayOf(
            ((size shr 24) and 0xFF).toByte(),
            ((size shr 16) and 0xFF).toByte(),
            ((size shr 8) and 0xFF).toByte(),
            (size and 0xFF).toByte(),
            0, 0
        ) + payload
    }

    private fun buildId3v24Frame(id: String, payload: ByteArray): ByteArray {
        val size = payload.size
        return id.toByteArray(Charsets.ISO_8859_1) + byteArrayOf(
            ((size shr 21) and 0x7F).toByte(),
            ((size shr 14) and 0x7F).toByte(),
            ((size shr 7) and 0x7F).toByte(),
            (size and 0x7F).toByte(),
            0, 0
        ) + payload
    }

    private fun buildUsltPayload(text: String): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(3) // UTF-8
        out.write("eng".toByteArray(Charsets.ISO_8859_1))
        out.write(0) // empty description null terminator
        out.write(text.toByteArray(Charsets.UTF_8))
        return out.toByteArray()
    }

    private fun buildSyltPayload(entries: List<Pair<Long, String>>): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(3) // UTF-8
        out.write("eng".toByteArray(Charsets.ISO_8859_1))
        out.write(2) // milliseconds
        out.write(1) // lyrics content type
        out.write(0) // empty description
        for ((ts, line) in entries) {
            out.write(line.toByteArray(Charsets.UTF_8))
            out.write(0)
            out.write(((ts shr 24) and 0xFF).toInt())
            out.write(((ts shr 16) and 0xFF).toInt())
            out.write(((ts shr 8) and 0xFF).toInt())
            out.write((ts and 0xFF).toInt())
        }
        return out.toByteArray()
    }

    private fun buildFlacWithVorbisComments(entries: List<String>): ByteArray {
        val body = ByteArrayOutputStream()
        val vendor = "VelvetWaveTest".toByteArray(Charsets.UTF_8)
        writeLeInt(body, vendor.size)
        body.write(vendor)
        writeLeInt(body, entries.size)
        for (entry in entries) {
            val bytes = entry.toByteArray(Charsets.UTF_8)
            writeLeInt(body, bytes.size)
            body.write(bytes)
        }
        val blockBytes = body.toByteArray()
        val out = ByteArrayOutputStream()
        out.write("fLaC".toByteArray(Charsets.ISO_8859_1))
        // Last block (0x80) | Vorbis Comment (type 4)
        out.write(0x84)
        out.write((blockBytes.size shr 16) and 0xFF)
        out.write((blockBytes.size shr 8) and 0xFF)
        out.write(blockBytes.size and 0xFF)
        out.write(blockBytes)
        return out.toByteArray()
    }

    private fun writeLeInt(out: ByteArrayOutputStream, value: Int) {
        out.write(value and 0xFF)
        out.write((value shr 8) and 0xFF)
        out.write((value shr 16) and 0xFF)
        out.write((value shr 24) and 0xFF)
    }
}
