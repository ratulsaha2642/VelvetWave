package com.example

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.example.data.local.TrackEntity
import com.example.data.model.PlayerPlaybackState
import com.example.data.model.ThemeMode
import com.example.settings.UserSettings
import com.example.ui.screens.DiscoverScreen
import com.example.ui.screens.StagePlaybackPane
import com.example.ui.theme.VelvetWaveTheme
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
class VelvetPlayerWidgetTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleTrack(
        title: String = "Dream Again",
        artist: String = "Ratul Saha",
        isFavorite: Boolean = true,
        durationMs: Long = 217_000L
    ): TrackEntity = TrackEntity(
        id = "track_dream_again",
        title = title,
        artist = artist,
        album = "Midnight Echoes",
        durationMs = durationMs,
        audioUri = "content://media/external/audio/media/42",
        artworkKey = "",
        isFavorite = isFavorite,
        codec = "FLAC",
        sampleRateHz = 48_000,
        bitDepth = 24,
        bitrateKbps = 1411,
        genre = "Lo-Fi",
        mood = "Dreamy",
        bpm = 92
    )

    @Test
    fun settingsDefaults_ecoOffAndDynamicWidgetAndAlphaRailOn() {
        val defaults = UserSettings()
        assertFalse(defaults.ecoHiFiMode)
        assertFalse(defaults.showEcoBadgeInPlayer)
        assertTrue(defaults.widgetDynamicColors)
        assertTrue(defaults.showAlphabetIndexRail)
        assertTrue(defaults.libraryQuickAlphaSort)
        assertTrue(defaults.miniPlayerSwipeSkip)
    }

    @Test
    fun discoverScreen_showsCleanHeroCardWithoutLegacyCassette() {
        var playClicks = 0
        var openPlayerClicks = 0
        val track = sampleTrack()
        val playbackState = PlayerPlaybackState(
            currentTrack = track,
            queue = listOf(track),
            currentIndex = 0,
            isPlaying = false,
            positionMs = 45_000L,
            durationMs = track.durationMs
        )

        composeRule.setContent {
            VelvetWaveTheme(themeMode = ThemeMode.LIGHT) {
                DiscoverScreen(
                    tracks = listOf(track),
                    recentlyPlayed = listOf(track),
                    mixes = emptyList(),
                    playbackState = playbackState,
                    hasAudioPermission = true,
                    isScanning = false,
                    onRequestAudioPermission = {},
                    onScanDeviceAudio = {},
                    onImportSafFolder = {},
                    onImportAudioFiles = {},
                    onPlayQueue = { _, _ -> },
                    onPlayOrToggleTrack = { _, _ -> playClicks++ },
                    onToggleFavorite = {},
                    onOpenNowPlaying = { openPlayerClicks++ },
                    onOpenEqualizer = {},
                    onOpenStats = {}
                )
            }
        }

        composeRule.onNodeWithTag("discover_hero_card").assertIsDisplayed()
        composeRule.onNodeWithTag("hero_play_button").assertIsDisplayed()
        composeRule.onNodeWithTag("cassette_window_visual").assertDoesNotExist()

        composeRule.onNodeWithTag("hero_play_button").performClick()
        composeRule.onNodeWithTag("discover_hero_card").performClick()
        assertEquals(1, playClicks)
        assertEquals(1, openPlayerClicks)
    }

    @Test
    fun stagePlaybackPane_neverShowsTwoEcoPillsAndRespectsOptionalBadgeSetting() {
        val track = sampleTrack()
        val playbackState = PlayerPlaybackState(
            currentTrack = track,
            queue = listOf(track),
            currentIndex = 0,
            isPlaying = true,
            positionMs = 30_000L,
            durationMs = track.durationMs
        )

        // Eco enabled, optional badge OFF (default)
        composeRule.setContent {
            VelvetWaveTheme(themeMode = ThemeMode.LIGHT) {
                StagePlaybackPane(
                    track = track,
                    playbackState = playbackState,
                    progressFlow = null,
                    signalPath = null,
                    ecoMode = true,
                    showEcoBadgeInPlayer = false,
                    visualizerEnabled = false,
                    eqEnabled = true,
                    activeEqPresetLabel = "Studio",
                    onTogglePlayPause = {},
                    onSkipNext = {},
                    onSkipPrevious = {},
                    onSeekTo = { _, _ -> },
                    onToggleShuffle = {},
                    onCycleRepeat = {},
                    onToggleFavorite = {},
                    onOpenEqualizer = {},
                    onCycleReplayGain = {},
                    onShowSignalPath = {},
                    onShowAudioControls = {},
                    onShowSleepTimer = {},
                    onOpenTrackMenu = {},
                    onOpenFullscreenArtwork = {},
                    onOpenLyricCardStudio = {},
                    onHapticTick = {}
                )
            }
        }

        composeRule.onNodeWithTag("np_single_eco_badge").assertDoesNotExist()
        composeRule.onAllNodesWithText("Eco").assertCountEquals(0)
        composeRule.onNodeWithTag("np_pill_eq").assertIsDisplayed()
        composeRule.onNodeWithTag("np_pill_replaygain").assertDoesNotExist()
    }

    @Test
    fun stagePlaybackPane_showsAtMostOneEcoBadgeWhenOptedIn() {
        val track = sampleTrack()
        val playbackState = PlayerPlaybackState(
            currentTrack = track,
            queue = listOf(track),
            currentIndex = 0,
            isPlaying = true,
            positionMs = 30_000L,
            durationMs = track.durationMs
        )

        composeRule.setContent {
            VelvetWaveTheme(themeMode = ThemeMode.DARK) {
                StagePlaybackPane(
                    track = track,
                    playbackState = playbackState,
                    progressFlow = null,
                    signalPath = null,
                    ecoMode = true,
                    showEcoBadgeInPlayer = true,
                    visualizerEnabled = false,
                    eqEnabled = true,
                    activeEqPresetLabel = "Warm",
                    onTogglePlayPause = {},
                    onSkipNext = {},
                    onSkipPrevious = {},
                    onSeekTo = { _, _ -> },
                    onToggleShuffle = {},
                    onCycleRepeat = {},
                    onToggleFavorite = {},
                    onOpenEqualizer = {},
                    onCycleReplayGain = {},
                    onShowSignalPath = {},
                    onShowAudioControls = {},
                    onShowSleepTimer = {},
                    onOpenTrackMenu = {},
                    onOpenFullscreenArtwork = {},
                    onOpenLyricCardStudio = {},
                    onHapticTick = {}
                )
            }
        }

        composeRule.onNodeWithTag("np_single_eco_badge").assertIsDisplayed()
        composeRule.onAllNodesWithText("Eco").assertCountEquals(1)
    }
}
