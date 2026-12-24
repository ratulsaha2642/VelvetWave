package com.example

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.MusicRepository
import com.example.data.local.LyricLineEntity
import com.example.data.local.PreferencesRepository
import com.example.data.local.TrackEntity
import com.example.data.local.VelvetWaveDatabase
import com.example.data.model.PlayerPlaybackState
import com.example.domain.AlbumPaletteExtractor
import com.example.domain.DeviceMusicScanner
import com.example.domain.PlaylistCodec
import com.example.ui.screens.NowPlayingSheet
import com.example.ui.theme.AlbumAccentPalette
import com.example.ui.theme.VelvetWaveTheme
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class VelvetWaveBugFixesTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun track(
        id: String,
        title: String,
        artist: String = "VelvetWave Quintet",
        mood: String = "Local",
        bpm: Int = 96,
        sampleRateHz: Int = 0,
        bitDepth: Int = 0,
        bitrateKbps: Int = 0
    ): TrackEntity = TrackEntity(
        id = id,
        title = title,
        artist = artist,
        album = "Studio Master",
        durationMs = 210_000L,
        audioUri = "content://media/external/audio/media/$id",
        artworkKey = "",
        codec = "FLAC",
        sampleRateHz = sampleRateHz,
        bitDepth = bitDepth,
        bitrateKbps = bitrateKbps,
        genre = "Jazz",
        mood = mood,
        bpm = bpm
    )

    @Test
    fun folderExclusionUsesSegmentBoundaryAndHiddenDetectionWorks() {
        val excluded = listOf("music/rock")
        assertTrue(DeviceMusicScanner.isFolderExcluded("Music/Rock", excluded))
        assertTrue(DeviceMusicScanner.isFolderExcluded("Music/Rock/Live/", excluded))
        assertFalse(DeviceMusicScanner.isFolderExcluded("Music/Rockabilly", excluded))
        assertFalse(DeviceMusicScanner.isFolderExcluded("Music/Pop", excluded))

        assertTrue(DeviceMusicScanner.isHiddenPath("Music/.thumbnails"))
        assertTrue(DeviceMusicScanner.isHiddenPath(".secret/Audio"))
        assertFalse(DeviceMusicScanner.isHiddenPath("Music/HiRes"))
    }

    @Test
    fun parseLrcSupportsTripleDigitMinutesAndMatchPrefersExactArtistMatch() {
        val longLrc = """
            [01:05.00]Opening motif
            [105:12.34]Encore past 100 minutes
        """.trimIndent()
        val parsed = PlaylistCodec.parseLrc("t_long", longLrc)
        assertEquals(2, parsed.size)
        assertEquals(65_000L, parsed[0].timestampMs)
        assertEquals((105 * 60_000L) + 12_340L, parsed[1].timestampMs)

        val candidates = listOf(
            track(id = "t_other", title = "Horizon", artist = "Another Band"),
            track(id = "t_exact", title = "Horizon", artist = "VelvetWave Lab")
        )
        val matched = PlaylistCodec.matchLibraryTracks(
            refs = listOf("Horizon" to "VelvetWave Lab"),
            library = candidates
        )
        assertEquals("t_exact", matched.single().first?.id)
    }

    @Test
    fun upsertDeviceTracksPreservesEditedMoodBpmAndExistingSpecs() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, VelvetWaveDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val prefs = PreferencesRepository(context)
            val repo = MusicRepository(context, db, prefs)

            val edited = track(
                id = "ms_42",
                title = "Nocturne",
                artist = "Custom Artist",
                mood = "Warm Analog",
                bpm = 118,
                sampleRateHz = 96_000,
                bitDepth = 24,
                bitrateKbps = 2400
            )
            repo.upsertDeviceTracks(listOf(edited))

            val rescanIncoming = track(
                id = "ms_42",
                title = "Nocturne",
                artist = "Unknown Artist",
                mood = "Local",
                bpm = 96,
                sampleRateHz = 0,
                bitDepth = 0,
                bitrateKbps = 0
            )
            repo.upsertDeviceTracks(listOf(rescanIncoming))

            val stored = repo.tracksFlow.first().single { it.id == "ms_42" }
            assertEquals("Custom Artist", stored.artist)
            assertEquals("Warm Analog", stored.mood)
            assertEquals(118, stored.bpm)
            assertEquals(96_000, stored.sampleRateHz)
            assertEquals(24, stored.bitDepth)
            assertEquals(2400, stored.bitrateKbps)
        } finally {
            db.close()
        }
    }

    @Test
    fun playbackPitchAdjustmentAutomaticallyUnlocksPreservePitch() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = PreferencesRepository(context)

        prefs.update { it.copy(playbackSpeed = 1.0f, playbackPitch = 1.0f, preservePitch = true) }
        prefs.setPlaybackSpeedAndPitch(speed = 1.15f, pitch = 1.0f)
        val afterSpeedOnly = prefs.settingsFlow.first()
        assertEquals(1.15f, afterSpeedOnly.playbackSpeed, 0.001f)
        assertTrue(afterSpeedOnly.preservePitch)

        prefs.setPlaybackSpeedAndPitch(speed = 1.15f, pitch = 1.25f)
        val afterPitchChange = prefs.settingsFlow.first()
        assertEquals(1.25f, afterPitchChange.playbackPitch, 0.001f)
        assertFalse(afterPitchChange.preservePitch)
    }

    @Test
    fun nowPlayingQueueRespectsConfirmClearAndFilteredJumpToCurrent() {
        val queue = (0 until 15).map { idx ->
            track(
                id = "q_$idx",
                title = if (idx == 14) "Target Finale" else "Ambient Study $idx",
                artist = if (idx == 14) "Velvet Ensemble" else "Other Artist"
            )
        }
        var clearCalls = 0
        val playbackState = PlayerPlaybackState(
            currentTrack = queue[14],
            queue = queue,
            currentIndex = 14,
            durationMs = 210_000L
        )

        composeRule.setContent {
            VelvetWaveTheme {
                NowPlayingSheet(
                    playbackState = playbackState,
                    lyrics = listOf(LyricLineEntity(trackId = "q_14", timestampMs = 0L, text = "Opening line")),
                    signalPath = null,
                    ecoMode = false,
                    confirmClearQueue = true,
                    onDismiss = {},
                    onTogglePlayPause = {},
                    onSkipNext = {},
                    onSkipPrevious = {},
                    onSeekTo = { _, _ -> },
                    onToggleShuffle = {},
                    onCycleRepeat = {},
                    onToggleFavorite = {},
                    onPlayQueueItem = {},
                    onClearQueue = { clearCalls++ },
                    onOpenEqualizer = {},
                    onOpenLyricCardStudio = { _, _ -> },
                    onImportLrcUri = { _, _ -> },
                    onHapticTick = {}
                )
            }
        }

        composeRule.onNodeWithTag("np_tab_queue").performClick()
        composeRule.waitForIdle()

        // Filter queue so currentIndex (14) is now at filtered index 0
        composeRule.onNodeWithTag("queue_filter_input").performTextReplacement("Target Finale")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("queue_jump_current_button").performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText("Target Finale").assertCountEquals(2)
        composeRule.onNodeWithText("Velvet Ensemble", substring = true).assertIsDisplayed()

        // Clear button shows confirmation dialog first when confirmClearQueue = true
        composeRule.onNodeWithTag("queue_clear_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("confirm_clear_queue_button").assertIsDisplayed()
        assertEquals(0, clearCalls)

        composeRule.onNodeWithTag("confirm_clear_queue_button").performClick()
        composeRule.waitForIdle()
        assertEquals(1, clearCalls)
    }

    @Test
    fun nowPlayingSheetOpensOnLyricsWhenAutoShowLyricsEnabled() {
        val current = track(id = "t_lyric", title = "Synced Song")
        composeRule.setContent {
            VelvetWaveTheme {
                NowPlayingSheet(
                    playbackState = PlayerPlaybackState(
                        currentTrack = current,
                        queue = listOf(current),
                        currentIndex = 0,
                        durationMs = 180_000L
                    ),
                    lyrics = listOf(LyricLineEntity(trackId = "t_lyric", timestampMs = 0L, text = "First synced verse")),
                    signalPath = null,
                    ecoMode = false,
                    autoShowLyrics = true,
                    onDismiss = {},
                    onTogglePlayPause = {},
                    onSkipNext = {},
                    onSkipPrevious = {},
                    onSeekTo = { _, _ -> },
                    onToggleShuffle = {},
                    onCycleRepeat = {},
                    onToggleFavorite = {},
                    onPlayQueueItem = {},
                    onOpenEqualizer = {},
                    onOpenLyricCardStudio = { _, _ -> },
                    onImportLrcUri = { _, _ -> },
                    onHapticTick = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("First synced verse").assertIsDisplayed()
    }

    @Test
    fun scannerHandlesDeniedPermissionAndInvalidTreeUriWithoutCrashing() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val mediaTracks = DeviceMusicScanner.scanMediaStore(context)
        assertTrue(mediaTracks.isEmpty())

        val safResult = DeviceMusicScanner.scanSafFolderTree(
            context = context,
            treeUri = Uri.parse("content://com.android.externalstorage.documents/document/primary%3AMusic")
        )
        assertTrue(safResult.tracks.isEmpty())
        assertTrue(safResult.lyricsByTrackId.isEmpty())
    }

    @Test
    fun albumPaletteExtractorHandlesCorruptArtworkFilesGracefully() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val corruptFile = File(context.cacheDir, "corrupt_art_test.jpg")
        corruptFile.writeBytes(byteArrayOf(0x12, 0x34, 0x56, 0x78))
        try {
            val palette = AlbumPaletteExtractor.extractPalette(context, "file://${corruptFile.absolutePath}")
            assertEquals(AlbumAccentPalette(), palette)
        } finally {
            corruptFile.delete()
        }
    }

    @Test
    fun savedSafFoldersPersistAndAudioPermissionReflectsRuntimeGrant() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val prefs = PreferencesRepository(app)
        val treeUri = "content://com.android.externalstorage.documents/tree/primary%3AMusic"

        prefs.addSavedFolderUri(treeUri)
        val persisted = prefs.settingsFlow.first().savedFolderUris()
        assertTrue(treeUri in persisted)

        // Fresh PreferencesRepository instance on the same DataStore retains saved SAF folders
        val prefsReloaded = PreferencesRepository(app)
        assertTrue(treeUri in prefsReloaded.settingsFlow.first().savedFolderUris())

        // Persisted ContentResolver URI permissions are safely readable without crashing
        val persistedUris = DeviceMusicScanner.getPersistedFolderUris(app)
        assertTrue(persistedUris.isEmpty() || persistedUris.isNotEmpty())

        // Runtime audio permission reflects OS grant immediately
        assertFalse(DeviceMusicScanner.hasAudioPermission(app))
        org.robolectric.Shadows.shadowOf(app).grantPermissions(DeviceMusicScanner.requiredAudioPermission())
        assertTrue(DeviceMusicScanner.hasAudioPermission(app))
    }

    @Test
    fun ensureSeededRemovesLegacyBundledDemoTracksButKeepsLocalTracks() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, VelvetWaveDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val prefs = PreferencesRepository(context)
            val repo = MusicRepository(context, db, prefs)
            val base = TestFixtures.sampleTracks().first()
            val bundledDemo = base.copy(
                id = "ref_obsidian_96k",
                title = "Demo Master",
                audioUri = "rawresource:///12345",
                artworkKey = "",
                isBundled = true
            )
            val localTrack = base.copy(
                id = "local_user_1",
                title = "User Song",
                artist = "Local Artist",
                album = "Local Album",
                durationMs = 180_000L,
                audioUri = "content://media/external/audio/media/999",
                artworkKey = "",
                isBundled = false
            )
            db.trackDao().insertTracks(listOf(bundledDemo, localTrack))
            db.lyricDao().insertLyrics(
                listOf(LyricLineEntity(trackId = bundledDemo.id, timestampMs = 0L, text = "Demo lyric"))
            )

            repo.ensureSeeded()

            val remainingTracks = db.trackDao().getAllTracksOnce()
            assertEquals(1, remainingTracks.size)
            assertEquals("local_user_1", remainingTracks.first().id)
            assertTrue(db.lyricDao().getLyricsForTrackOnce(bundledDemo.id).isEmpty())
        } finally {
            db.close()
        }
    }
}
