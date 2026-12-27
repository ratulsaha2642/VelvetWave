package com.example

import android.content.Context
import android.graphics.Bitmap
import android.view.LayoutInflater
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasTestTag
import androidx.media3.common.Player
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.TrackEntity
import com.example.data.model.PlayerPlaybackState
import com.example.domain.DeviceMusicScanner
import com.example.domain.MediaStoreLibraryObserver
import com.example.home.HomeSectionId
import com.example.player.CrossfadeEngine
import com.example.settings.UserSettings
import com.example.ui.screens.DiscoverScreen
import com.example.ui.theme.VelvetWaveTheme
import com.example.widget.VelvetCassetteWidgetProvider
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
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
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class NextPhaseFeaturesTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleTracks(): List<TrackEntity> = listOf(
        TrackEntity(
            id = "t1",
            title = "Midnight Analog",
            artist = "Mira Solis",
            album = "Warm Resonance",
            durationMs = 210_000L,
            audioUri = "rawresource:///res/raw/velvet_chord",
            artworkKey = "",
            codec = "FLAC",
            sampleRateHz = 96_000,
            bitDepth = 24,
            bitrateKbps = 2116,
            genre = "Ambient Jazz",
            mood = "Calm",
            bpm = 84,
            playCount = 3,
            lastPlayedAt = System.currentTimeMillis() - 60_000L,
            isFavorite = true
        ),
        TrackEntity(
            id = "t2",
            title = "Glass Harbor",
            artist = "Kaelen Rowe",
            album = "Tidal Tape",
            durationMs = 195_000L,
            audioUri = "rawresource:///res/raw/velvet_chord",
            artworkKey = "",
            codec = "MP3",
            sampleRateHz = 44_100,
            bitDepth = 16,
            bitrateKbps = 320,
            genre = "Downtempo",
            mood = "Warm",
            bpm = 92,
            playCount = 2,
            lastPlayedAt = System.currentTimeMillis() - 120_000L
        )
    )

    @Test
    fun `home decluttering shows top 4 sections by default and opens customize sheet from footer pill`() {
        val defaults = UserSettings()
        assertEquals(6, defaults.hiddenHomeSections.size)
        assertTrue(HomeSectionId.CONTINUE_LISTENING !in defaults.hiddenHomeSections)
        assertTrue(HomeSectionId.QUICK_ACTIONS !in defaults.hiddenHomeSections)
        assertTrue(HomeSectionId.MADE_FOR_YOU !in defaults.hiddenHomeSections)
        assertTrue(HomeSectionId.RECENTLY_PLAYED !in defaults.hiddenHomeSections)
        assertTrue(HomeSectionId.LISTENING_INSIGHTS in defaults.hiddenHomeSections)
        assertTrue(HomeSectionId.RECENTLY_ADDED in defaults.hiddenHomeSections)

        val tracks = sampleTracks()
        composeRule.setContent {
            VelvetWaveTheme {
                DiscoverScreen(
                    tracks = tracks,
                    recentlyPlayed = tracks,
                    mixes = emptyList(),
                    playbackState = PlayerPlaybackState(currentTrack = tracks.first(), queue = tracks),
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
                    settings = defaults
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_band_compact").performScrollToNode(hasTestTag("home_footer_customize"))
        composeRule.onNodeWithTag("home_footer_customize").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_customize_sheet").assertIsDisplayed()
    }

    @Test
    fun `crossfade equal power curve preserves energy and gates low ram and short clips`() {
        val (outStart, inStart) = CrossfadeEngine.equalPowerGains(0f, 0.8f)
        assertEquals(0.8f, outStart, 0.001f)
        assertEquals(0f, inStart, 0.001f)

        val (outMid, inMid) = CrossfadeEngine.equalPowerGains(0.5f, 1.0f)
        val midPower = outMid * outMid + inMid * inMid
        assertTrue("Expected equal power (~1.0) at midpoint, got $midPower", abs(midPower - 1.0f) < 0.02f)

        val (outEnd, inEnd) = CrossfadeEngine.equalPowerGains(1f, 0.8f)
        assertEquals(0f, outEnd, 0.001f)
        assertEquals(0.8f, inEnd, 0.001f)

        assertTrue(
            CrossfadeEngine.shouldTriggerOverlapCrossfade(
                crossfadeEnabled = true,
                crossfadeSeconds = 4,
                isExtremeLowEnd = false,
                hasNextItem = true,
                repeatMode = Player.REPEAT_MODE_OFF,
                isPlaying = true,
                durationMs = 180_000L,
                positionMs = 177_000L
            )
        )
        assertFalse(
            CrossfadeEngine.shouldTriggerOverlapCrossfade(
                crossfadeEnabled = true,
                crossfadeSeconds = 4,
                isExtremeLowEnd = true,
                hasNextItem = true,
                repeatMode = Player.REPEAT_MODE_OFF,
                isPlaying = true,
                durationMs = 180_000L,
                positionMs = 177_000L
            )
        )
        assertFalse(
            CrossfadeEngine.shouldTriggerOverlapCrossfade(
                crossfadeEnabled = true,
                crossfadeSeconds = 4,
                isExtremeLowEnd = false,
                hasNextItem = true,
                repeatMode = Player.REPEAT_MODE_ONE,
                isPlaying = true,
                durationMs = 180_000L,
                positionMs = 177_000L
            )
        )

        val lowRamFade = CrossfadeEngine.computeTailFadeVolume(
            crossfadeEnabled = true,
            crossfadeSeconds = 4,
            fadeOutEnabled = false,
            fadeDurationSeconds = 2,
            isExtremeLowEnd = true,
            masterVolume = 1.0f,
            isMuted = false,
            durationMs = 180_000L,
            positionMs = 178_000L
        )
        assertNotNull(lowRamFade)
        assertEquals(0.5f, lowRamFade!!, 0.02f)

        val outsideTail = CrossfadeEngine.computeTailFadeVolume(
            crossfadeEnabled = true,
            crossfadeSeconds = 4,
            fadeOutEnabled = false,
            fadeDurationSeconds = 2,
            isExtremeLowEnd = true,
            masterVolume = 1.0f,
            isMuted = false,
            durationMs = 180_000L,
            positionMs = 60_000L
        )
        assertNull(outsideTail)
    }

    @Test
    fun `media store observer debounces burst events and delta scanner handles missing permission`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val delta = DeviceMusicScanner.scanMediaStoreDelta(context, existingTracks = sampleTracks())
        assertFalse(delta.querySucceeded)
        assertTrue(delta.addedOrUpdatedTracks.isEmpty())

        val triggers = AtomicInteger(0)
        val observer = MediaStoreLibraryObserver(
            context = context,
            scope = this,
            debounceMs = 60L,
            onLibraryChanged = { triggers.incrementAndGet() }
        )
        observer.scheduleDeltaTrigger()
        observer.scheduleDeltaTrigger()
        observer.scheduleDeltaTrigger()
        delay(150L)
        assertEquals(1, triggers.get())
        observer.stop()
    }

    @Test
    fun `home screen widget inflates cleanly and binds artwork, metadata, and idle states`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val inflated = LayoutInflater.from(context).inflate(R.layout.widget_velvet_cassette, null, false)
        assertNotNull(inflated)

        val artFile = File(context.cacheDir, "widget_art_test.png")
        try {
            val bmp = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
            FileOutputStream(artFile).use { out ->
                bmp.compress(Bitmap.CompressFormat.PNG, 90, out)
            }
            bmp.recycle()

            val activeTrack = sampleTracks().first().copy(artworkKey = "file://${artFile.absolutePath}")
            val activeState = PlayerPlaybackState(
                currentTrack = activeTrack,
                isPlaying = true,
                positionMs = 60_000L,
                durationMs = 240_000L
            )
            val activeViews = VelvetCassetteWidgetProvider.buildRemoteViews(
                context = context,
                state = activeState,
                layoutResId = R.layout.widget_velvet_cassette
            )
            assertNotNull(activeViews)
            assertEquals(R.layout.widget_velvet_cassette, activeViews.layoutId)

            val compactViews = VelvetCassetteWidgetProvider.buildRemoteViews(
                context = context,
                state = activeState,
                layoutResId = R.layout.widget_velvet_cassette_compact
            )
            assertNotNull(compactViews)
            assertEquals(R.layout.widget_velvet_cassette_compact, compactViews.layoutId)

            val miniViews = VelvetCassetteWidgetProvider.buildRemoteViews(
                context = context,
                state = activeState.copy(isPlaying = false),
                layoutResId = R.layout.widget_velvet_cassette_mini
            )
            assertNotNull(miniViews)
            assertEquals(R.layout.widget_velvet_cassette_mini, miniViews.layoutId)

            val idleViews = VelvetCassetteWidgetProvider.buildRemoteViews(
                context = context,
                state = PlayerPlaybackState(),
                layoutResId = R.layout.widget_velvet_cassette
            )
            assertNotNull(idleViews)
            assertEquals(R.layout.widget_velvet_cassette, idleViews.layoutId)

            val miniOpts = android.os.Bundle().apply {
                putInt(android.appwidget.AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 160)
                putInt(android.appwidget.AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 64)
            }
            assertEquals(
                R.layout.widget_velvet_cassette_mini,
                VelvetCassetteWidgetProvider.selectLayoutForOptions(miniOpts)
            )
            val compactOpts = android.os.Bundle().apply {
                putInt(android.appwidget.AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 240)
                putInt(android.appwidget.AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 72)
            }
            assertEquals(
                R.layout.widget_velvet_cassette_compact,
                VelvetCassetteWidgetProvider.selectLayoutForOptions(compactOpts)
            )
            val wideOpts = android.os.Bundle().apply {
                putInt(android.appwidget.AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 320)
                putInt(android.appwidget.AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 72)
            }
            assertEquals(
                R.layout.widget_velvet_cassette_wide,
                VelvetCassetteWidgetProvider.selectLayoutForOptions(wideOpts)
            )
            val squareOpts = android.os.Bundle().apply {
                putInt(android.appwidget.AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 150)
                putInt(android.appwidget.AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 150)
            }
            assertEquals(
                R.layout.widget_velvet_cassette_square,
                VelvetCassetteWidgetProvider.selectLayoutForOptions(squareOpts)
            )
            val fullOpts = android.os.Bundle().apply {
                putInt(android.appwidget.AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 260)
                putInt(android.appwidget.AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 140)
            }
            assertEquals(
                R.layout.widget_velvet_cassette,
                VelvetCassetteWidgetProvider.selectLayoutForOptions(fullOpts)
            )
            val largeOpts = android.os.Bundle().apply {
                putInt(android.appwidget.AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 300)
                putInt(android.appwidget.AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 200)
            }
            assertEquals(
                R.layout.widget_velvet_cassette_large,
                VelvetCassetteWidgetProvider.selectLayoutForOptions(largeOpts)
            )
        } finally {
            artFile.delete()
        }
    }
}
