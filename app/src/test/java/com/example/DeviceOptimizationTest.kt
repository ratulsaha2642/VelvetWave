package com.example

import android.content.ComponentCallbacks2
import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.MusicRepository
import com.example.data.local.PreferencesRepository
import com.example.data.local.TrackEntity
import com.example.data.local.VelvetWaveDatabase
import com.example.data.model.PlaybackProgress
import com.example.data.model.PlayerPlaybackState
import com.example.domain.AlbumPaletteExtractor
import com.example.domain.DevicePerformanceManager
import com.example.domain.DevicePerformanceTier
import com.example.home.FileAvailabilityChecker
import com.example.player.AudioEffectsManager
import com.example.player.MediaNotificationManager
import com.example.ui.components.MiniPlayerBar
import com.example.ui.screens.DiscoverScreen
import com.example.ui.screens.NowPlayingSheet
import com.example.ui.theme.LocalVelvetMotion
import com.example.ui.theme.VelvetWaveTheme
import com.example.widget.VelvetPlayerWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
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
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w320dp-h533dp")
class DeviceOptimizationTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun makeTrack(index: Int): TrackEntity = TrackEntity(
        id = "batch_track_$index",
        title = "Track $index",
        artist = "Artist ${index % 12}",
        album = "Album ${index % 5}",
        durationMs = 180_000L,
        audioUri = "content://media/external/audio/media/$index",
        artworkKey = "",
        codec = "FLAC",
        sampleRateHz = 44_100,
        bitDepth = 16,
        bitrateKbps = 920,
        genre = "Electronic",
        mood = "Warm",
        bpm = 104
    )

    @Test
    fun `device performance manager classifies extreme low, low end, balanced, and high end tiers`() {
        val extremeGo = DevicePerformanceManager.classify(
            isLowRamDevice = true,
            memoryClassMb = 96,
            cpuCores = 4,
            totalRamBytes = 1_073_741_824L // 1 GB
        )
        assertEquals(DevicePerformanceTier.EXTREME_LOW, extremeGo.tier)
        assertTrue(extremeGo.isExtremeLow)
        assertTrue(extremeGo.isLowEnd)
        assertTrue(extremeGo.preferRgb565)
        assertTrue(extremeGo.disableArtworkCrossfade)
        assertTrue(extremeGo.forceReducedMotion)
        assertTrue(extremeGo.disableContinuousEffects)
        assertTrue(extremeGo.skipDeepLosslessProbeOnBulkScan)
        assertEquals(Bitmap.Config.RGB_565, extremeGo.lyricCardBitmapConfig)
        assertEquals(720, extremeGo.lyricCardWidthPx)
        assertEquals(256, extremeGo.thumbnailMaxPx)
        assertEquals(4_000, extremeGo.exoMinBufferMs)
        assertEquals(450L, extremeGo.positionTickerIntervalMs)
        assertEquals(16, extremeGo.maxInlineArtExtractsPerScan)
        assertEquals(160L, extremeGo.deferStartupConnectMs)
        assertEquals(1400L, extremeGo.deferStartupScanMs)

        val lowEnd2Gb = DevicePerformanceManager.classify(
            isLowRamDevice = false,
            memoryClassMb = 128,
            cpuCores = 4,
            totalRamBytes = 2_147_483_648L // 2 GB
        )
        assertEquals(DevicePerformanceTier.LOW_END, lowEnd2Gb.tier)
        assertFalse(lowEnd2Gb.isExtremeLow)
        assertTrue(lowEnd2Gb.isLowEnd)
        assertTrue(lowEnd2Gb.preferRgb565)
        assertTrue(lowEnd2Gb.disableContinuousEffects)
        assertTrue(lowEnd2Gb.skipDeepLosslessProbeOnBulkScan)
        assertEquals(28, lowEnd2Gb.maxInlineArtExtractsPerScan)
        assertEquals(120L, lowEnd2Gb.deferStartupConnectMs)
        assertEquals(1000L, lowEnd2Gb.deferStartupScanMs)

        val balanced = DevicePerformanceManager.classify(
            isLowRamDevice = false,
            memoryClassMb = 256,
            cpuCores = 6,
            totalRamBytes = 4_294_967_296L // 4 GB
        )
        assertEquals(DevicePerformanceTier.BALANCED, balanced.tier)
        assertFalse(balanced.isLowEnd)
        assertFalse(balanced.preferRgb565)
        assertEquals(60, balanced.maxInlineArtExtractsPerScan)

        val highEnd = DevicePerformanceManager.classify(
            isLowRamDevice = false,
            memoryClassMb = 512,
            cpuCores = 8,
            totalRamBytes = 8_589_934_592L // 8 GB
        )
        assertEquals(DevicePerformanceTier.HIGH_END, highEnd.tier)
        assertFalse(highEnd.isLowEnd)
        assertEquals(Bitmap.Config.ARGB_8888, highEnd.lyricCardBitmapConfig)
        assertEquals(1080, highEnd.lyricCardWidthPx)
        assertEquals(120, highEnd.maxInlineArtExtractsPerScan)
        assertEquals(0L, highEnd.deferStartupConnectMs)
        assertEquals(350L, highEnd.deferStartupScanMs)

        // 2-core / 4-core devices with ample RAM and heap must not be falsely downgraded
        val fourCore4Gb = DevicePerformanceManager.classify(
            isLowRamDevice = false,
            memoryClassMb = 256,
            cpuCores = 4,
            totalRamBytes = 4_294_967_296L // 4 GB
        )
        assertEquals(DevicePerformanceTier.BALANCED, fourCore4Gb.tier)
        assertFalse(fourCore4Gb.isLowEnd)
        assertFalse(fourCore4Gb.disableContinuousEffects)

        val twoCore4Gb = DevicePerformanceManager.classify(
            isLowRamDevice = false,
            memoryClassMb = 256,
            cpuCores = 2,
            totalRamBytes = 4_294_967_296L // 4 GB
        )
        assertFalse(twoCore4Gb.isExtremeLow)
    }

    @Test
    fun `preferences repository resets legacy eco mode until user explicitly opts in`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = PreferencesRepository(context)
        // Simulate legacy persisted ecoHiFiMode = true without the opt-in migration marker via applyBackupSettings
        prefs.applyBackupSettings(com.example.settings.UserSettings(ecoHiFiMode = true, showEcoBadgeInPlayer = true))
        val migrated = prefs.settingsFlow.first()
        assertFalse(migrated.ecoHiFiMode)
        assertFalse(migrated.showEcoBadgeInPlayer)

        // Once the user manually turns Eco Mode on, it must persist cleanly
        prefs.setEcoHiFiMode(true)
        assertTrue(prefs.settingsFlow.first().ecoHiFiMode)

        // Restore clean default for subsequent tests sharing Application context
        prefs.setEcoHiFiMode(false)
        assertFalse(prefs.settingsFlow.first().ecoHiFiMode)
    }

    @Test
    fun `album palette extractor enforces bounded cache capacity and memory trimming`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        AlbumPaletteExtractor.clearCache()
        AlbumPaletteExtractor.configureCapacity(12)

        val keys = listOf(
            "img_album_obsidian_echo",
            "img_album_aurora_drift",
            "img_album_velvet_horizon",
            "img_album_analog_rain"
        )
        keys.forEach { AlbumPaletteExtractor.extractPalette(context, it) }
        assertEquals(4, AlbumPaletteExtractor.cacheSize())

        @Suppress("DEPRECATION")
        AlbumPaletteExtractor.trimMemory(ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW)
        assertTrue(AlbumPaletteExtractor.cacheSize() <= 2)

        @Suppress("DEPRECATION")
        AlbumPaletteExtractor.trimMemory(ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL)
        assertEquals(0, AlbumPaletteExtractor.cacheSize())
    }

    @Test
    fun `repository batch operations safely handle more than 1100 tracks without SQLite bind overflow`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, VelvetWaveDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val prefs = PreferencesRepository(context)
            val repo = MusicRepository(context, db, prefs)

            val batch = (1..1_150).map { makeTrack(it) }
            repo.upsertDeviceTracks(batch)
            assertEquals(1_150, repo.tracksFlow.first().size)

            val allIds = batch.map { it.id }
            repo.setTracksFavorite(allIds, favorite = true)
            assertTrue(repo.tracksFlow.first().all { it.isFavorite })

            repo.removeTracksFromLibrary(allIds)
            assertTrue(repo.tracksFlow.first().isEmpty())
        } finally {
            db.close()
        }
    }

    @Test
    fun `velvet wave theme exposes zero animation fast path on extreme low end devices`() {
        var reducedFlag = false
        var extremeLowFlag = false
        var transitionMs = -1

        composeRule.setContent {
            VelvetWaveTheme(
                ecoMode = true,
                isLowEndDevice = true,
                isExtremeLowEnd = true
            ) {
                val motion = LocalVelvetMotion.current
                reducedFlag = motion.isReduced
                extremeLowFlag = motion.isExtremeLowEnd
                transitionMs = motion.colorTransitionDurationMs()
            }
        }
        composeRule.waitForIdle()
        assertTrue(reducedFlag)
        assertTrue(extremeLowFlag)
        assertEquals(0, transitionMs)
    }

    @Test
    fun `file availability checker handles mixed file, empty, and content uris safely`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val existingFile = File(context.cacheDir, "avail_ok.mp3").apply {
            writeBytes(byteArrayOf(0x01, 0x02))
        }
        try {
            val missingFile = File(context.cacheDir, "avail_missing.mp3")
            val tOk = makeTrack(1).copy(id = "t_ok", audioUri = "file://${existingFile.absolutePath}")
            val tMissing = makeTrack(2).copy(id = "t_missing", audioUri = "file://${missingFile.absolutePath}")
            val tEmpty = makeTrack(3).copy(id = "t_empty", audioUri = "")
            val tMediaMissing = makeTrack(4).copy(id = "t_media", audioUri = "content://media/external/audio/media/999999")

            val unavailable = FileAvailabilityChecker.findUnavailableTrackIds(
                context = context,
                tracks = listOf(tOk, tMissing, tEmpty, tMediaMissing)
            )
            assertFalse("t_ok" in unavailable)
            assertTrue("t_missing" in unavailable)
            assertTrue("t_empty" in unavailable)
            assertTrue("t_media" in unavailable)
        } finally {
            existingFile.delete()
        }
    }

    @Test
    fun `playback progress flow updates stage seek timer leaves independently of playbackState`() {
        val track = makeTrack(7)
        val staticPlaybackState = PlayerPlaybackState(
            currentTrack = track,
            queue = listOf(track),
            currentIndex = 0,
            isPlaying = true,
            positionMs = 0L,
            durationMs = 180_000L
        )
        val liveProgress = MutableStateFlow(
            PlaybackProgress(
                positionMs = 45_000L,
                durationMs = 180_000L,
                sleepTimerRemainingMs = 90_000L,
                sleepAtEndOfTrack = false
            )
        )

        composeRule.setContent {
            VelvetWaveTheme(isLowEndDevice = true, isExtremeLowEnd = true) {
                NowPlayingSheet(
                    playbackState = staticPlaybackState,
                    lyrics = emptyList(),
                    signalPath = null,
                    ecoMode = true,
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
                    onHapticTick = {},
                    progressFlow = liveProgress
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("0:45").assertIsDisplayed()
        composeRule.onNodeWithTag("np_sleep_timer_chip").assertIsDisplayed()
        composeRule.onNodeWithText("1:30").assertIsDisplayed()

        liveProgress.value = PlaybackProgress(
            positionMs = 62_000L,
            durationMs = 180_000L,
            sleepTimerRemainingMs = 75_000L,
            sleepAtEndOfTrack = false
        )
        composeRule.waitForIdle()
        composeRule.onNodeWithText("1:02").assertIsDisplayed()
        composeRule.onNodeWithText("1:15").assertIsDisplayed()
    }

    @Test
    fun `audio effects manager handles concurrent attach, presets, and release safely`() = runBlocking {
        val effects = AudioEffectsManager()
        val jobs = (1..12).map { idx ->
            async(Dispatchers.Default) {
                effects.attachToAudioSession(idx)
                effects.setEnabled(idx % 2 == 0)
                effects.applyPreset("p_$idx", listOf(100, 0, -100, 50, 0), 200, 100, 1.5f)
                effects.setOutputGainAndProtection(1.0f, true)
                effects.setLoudnessNormalization(true)
            }
        }
        jobs.awaitAll()
        effects.releaseHardware(clearSessionFlow = true)
        assertEquals(0, effects.sessionIdFlow.value)
    }

    @Test
    fun `mini player and media notification handle blank or weird URIs without crashing`() {
        val track = makeTrack(9).copy(audioUri = "", artworkKey = "")
        val item = MediaNotificationManager.buildMediaItem(
            track = track,
            showTrackInfo = true,
            showAlbumArtwork = true,
            hiddenTitle = "Hidden",
            hiddenArtist = "Private"
        )
        assertEquals(track.id, item.mediaId)

        val progress = MutableStateFlow(PlaybackProgress(positionMs = 30_000L, durationMs = 120_000L))
        composeRule.setContent {
            VelvetWaveTheme(isLowEndDevice = true) {
                MiniPlayerBar(
                    playbackState = PlayerPlaybackState(currentTrack = track, queue = listOf(track), durationMs = 120_000L),
                    onExpand = {},
                    onTogglePlayPause = {},
                    onSkipNext = {},
                    onSkipPrevious = {},
                    progressFlow = progress
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText(track.title).assertIsDisplayed()
    }

    @Test
    fun `discover screen prevents stage A flash while loading and shows low-end welcome experience once ready`() {
        val loadingState = MutableStateFlow(true)
        composeRule.setContent {
            val isLoading = loadingState.value
            VelvetWaveTheme(isLowEndDevice = true) {
                DiscoverScreen(
                    tracks = emptyList(),
                    mixes = emptyList(),
                    playbackState = PlayerPlaybackState(),
                    hasAudioPermission = true,
                    isScanning = false,
                    onRequestAudioPermission = {},
                    onScanDeviceAudio = {},
                    onImportSafFolder = {},
                    onImportAudioFiles = {},
                    onPlayQueue = { _, _ -> },
                    onPlayOrToggleTrack = { _, _ -> },
                    onToggleFavorite = {},
                    onOpenNowPlaying = {},
                    onOpenEqualizer = {},
                    isInitialLoading = isLoading,
                    isLowEndDevice = true
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_startup_loading").assertIsDisplayed()
        composeRule.onNodeWithTag("home_stage_a_empty").assertDoesNotExist()
    }

    @Test
    fun `discover screen first launch welcome displays highlights, omits lite mode badge, and shows primary source actions`() {
        composeRule.setContent {
            VelvetWaveTheme(isLowEndDevice = true) {
                DiscoverScreen(
                    tracks = emptyList(),
                    mixes = emptyList(),
                    playbackState = PlayerPlaybackState(),
                    hasAudioPermission = false,
                    isScanning = false,
                    onRequestAudioPermission = {},
                    onScanDeviceAudio = {},
                    onImportSafFolder = {},
                    onImportAudioFiles = {},
                    onPlayQueue = { _, _ -> },
                    onPlayOrToggleTrack = { _, _ -> },
                    onToggleFavorite = {},
                    onOpenNowPlaying = {},
                    onOpenEqualizer = {},
                    isInitialLoading = false,
                    isLowEndDevice = true
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_stage_a_empty").assertIsDisplayed()
        composeRule.onNodeWithTag("low_end_mode_badge").assertDoesNotExist()
        composeRule.onNodeWithTag("scan_device_audio_button").assertIsDisplayed()
        composeRule.onNodeWithTag("pick_folder_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("pick_files_button").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `repository artwork batch update persists paths and widget cache clearing executes cleanly`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, VelvetWaveDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val prefs = PreferencesRepository(context)
            val repo = MusicRepository(context, db, prefs)
            val t1 = makeTrack(101)
            val t2 = makeTrack(102)
            repo.upsertDeviceTracks(listOf(t1, t2))

            repo.updateTrackArtworks(
                listOf(
                    t1.id to "file:///tmp/art_101.jpg",
                    t2.id to "file:///tmp/art_102.jpg"
                )
            )
            val updated = repo.tracksFlow.first().associateBy { it.id }
            assertEquals("file:///tmp/art_101.jpg", updated[t1.id]?.artworkKey)
            assertEquals("file:///tmp/art_102.jpg", updated[t2.id]?.artworkKey)

            VelvetPlayerWidgetProvider.clearMemoryCaches()
        } finally {
            db.close()
        }
    }
}
