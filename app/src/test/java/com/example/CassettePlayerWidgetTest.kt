package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.example.data.local.TrackEntity
import com.example.data.model.PlaybackProgress
import com.example.data.model.RepeatModeState
import com.example.data.model.ThemeMode
import com.example.ui.components.CassettePlayerWidget
import com.example.ui.components.CassetteWidgetColors
import com.example.ui.components.formatCassetteTime
import com.example.ui.components.rememberCassetteWidgetColors
import com.example.ui.theme.VelvetWaveTheme
import com.example.ui.theme.wcagContrastRatio
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class CassettePlayerWidgetTest {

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
    fun formatCassetteTime_formatsZeroPaddedMinutesAndHours() {
        assertEquals("00:00", formatCassetteTime(-500L))
        assertEquals("00:00", formatCassetteTime(0L))
        assertEquals("01:24", formatCassetteTime(84_000L))
        assertEquals("03:37", formatCassetteTime(217_000L))
        assertEquals("1:02:05", formatCassetteTime(3_725_000L))
    }

    @Test
    fun allTransportAndMenuControls_fireCallbacksAndUpdateProgressFlow() {
        var playPauseClicks = 0
        var prevClicks = 0
        var nextClicks = 0
        var shuffleClicks = 0
        var repeatClicks = 0
        var favClicks = 0
        var openPlayerClicks = 0
        var openAlbumClicks = 0
        var playNextClicks = 0
        var addQueueClicks = 0
        var eqClicks = 0

        val progressFlow = MutableStateFlow(
            PlaybackProgress(positionMs = 84_000L, durationMs = 217_000L)
        )

        composeRule.mainClock.autoAdvance = false
        try {
            composeRule.setContent {
                VelvetWaveTheme(themeMode = ThemeMode.LIGHT) {
                    CassettePlayerWidget(
                        track = sampleTrack(),
                        isPlaying = true,
                        positionMs = 0L,
                        durationMs = 217_000L,
                        shuffleEnabled = true,
                        repeatMode = RepeatModeState.ONE,
                        progressFlow = progressFlow,
                        onTogglePlayPause = { playPauseClicks++ },
                        onSkipPrevious = { prevClicks++ },
                        onSkipNext = { nextClicks++ },
                        onSeekTo = { _, _ -> },
                        onToggleShuffle = { shuffleClicks++ },
                        onCycleRepeat = { repeatClicks++ },
                        onToggleFavorite = { favClicks++ },
                        onOpenPlayer = { openPlayerClicks++ },
                        onOpenAlbum = { openAlbumClicks++ },
                        onPlayNext = { playNextClicks++ },
                        onAddToQueue = { addQueueClicks++ },
                        onOpenEqualizer = { eqClicks++ }
                    )
                }
            }

            composeRule.mainClock.advanceTimeBy(160L)
            composeRule.onNodeWithTag("cassette_time_current").assertTextEquals("01:24")
            composeRule.onNodeWithTag("cassette_time_total").assertTextEquals("03:37")
            composeRule.onNodeWithTag("cassette_window_visual").assertIsDisplayed()
            composeRule.onNodeWithTag("cassette_shuffle_button").assertIsSelected()
            composeRule.onNodeWithTag("cassette_repeat_button").assertIsSelected()

            composeRule.onNodeWithTag("cassette_shuffle_button").performClick()
            composeRule.onNodeWithTag("cassette_prev_button").performClick()
            composeRule.onNodeWithTag("hero_play_button").performClick()
            composeRule.onNodeWithTag("cassette_next_button").performClick()
            composeRule.onNodeWithTag("cassette_repeat_button").performClick()
            composeRule.onNodeWithTag("cassette_favorite_button").performClick()
            composeRule.onNodeWithTag("cassette_artwork_button").performClick()
            composeRule.mainClock.advanceTimeBy(200L)

            assertEquals(1, shuffleClicks)
            assertEquals(1, prevClicks)
            assertEquals(1, playPauseClicks)
            assertEquals(1, nextClicks)
            assertEquals(1, repeatClicks)
            assertEquals(1, favClicks)
            assertEquals(1, openPlayerClicks)

            // Verify live progress update reflects without restarting widget
            progressFlow.value = PlaybackProgress(positionMs = 135_000L, durationMs = 217_000L)
            composeRule.mainClock.advanceTimeBy(100L)
            composeRule.onNodeWithTag("cassette_time_current").assertTextEquals("02:15")

            // Verify More Options menu actions
            composeRule.onNodeWithTag("cassette_more_button").performClick()
            composeRule.mainClock.advanceTimeBy(150L)
            composeRule.onNodeWithText("Open album").performClick()
            composeRule.mainClock.advanceTimeBy(150L)
            composeRule.onNodeWithTag("cassette_more_button").performClick()
            composeRule.mainClock.advanceTimeBy(150L)
            composeRule.onNodeWithText("Play next").performClick()
            composeRule.mainClock.advanceTimeBy(150L)
            composeRule.onNodeWithTag("cassette_more_button").performClick()
            composeRule.mainClock.advanceTimeBy(150L)
            composeRule.onNodeWithText("Add to queue").performClick()
            composeRule.mainClock.advanceTimeBy(150L)
            composeRule.onNodeWithTag("cassette_more_button").performClick()
            composeRule.mainClock.advanceTimeBy(150L)
            composeRule.onNodeWithText("Equalizer").performClick()
            composeRule.mainClock.advanceTimeBy(150L)

            assertEquals(1, openAlbumClicks)
            assertEquals(1, playNextClicks)
            assertEquals(1, addQueueClicks)
            assertEquals(1, eqClicks)
        } finally {
            composeRule.mainClock.autoAdvance = true
        }
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp")
    fun narrowPhoneWithLongTitle_rendersAllControlsWithoutClipping() {
        val longTrack = sampleTrack(
            title = "An Extraordinarily Long Cassette Track Title That Should Ellipsize Cleanly",
            artist = "Collaborative Ensemble With A Very Long Artist Name"
        )
        composeRule.setContent {
            VelvetWaveTheme(themeMode = ThemeMode.DARK) {
                Box(modifier = Modifier.width(300.dp)) {
                    CassettePlayerWidget(
                        track = longTrack,
                        isPlaying = false,
                        positionMs = 30_000L,
                        durationMs = 240_000L,
                        shuffleEnabled = false,
                        repeatMode = RepeatModeState.OFF,
                        onTogglePlayPause = {},
                        onSkipPrevious = {},
                        onSkipNext = {},
                        onSeekTo = { _, _ -> },
                        onToggleShuffle = {},
                        onCycleRepeat = {},
                        onToggleFavorite = {},
                        onOpenPlayer = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("discover_hero_card").assertIsDisplayed()
        composeRule.onNodeWithTag("cassette_window_visual").assertIsDisplayed()
        composeRule.onNodeWithTag("cassette_progress_slider").assertIsDisplayed()
        composeRule.onNodeWithTag("cassette_shuffle_button").assertIsDisplayed()
        composeRule.onNodeWithTag("hero_play_button").assertIsDisplayed()
        composeRule.onNodeWithTag("cassette_repeat_button").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w840dp-h900dp")
    fun unavailableFile_disablesPlaybackSliderAndShowsStatus() {
        composeRule.setContent {
            VelvetWaveTheme(themeMode = ThemeMode.LIGHT) {
                CassettePlayerWidget(
                    track = sampleTrack(),
                    isPlaying = false,
                    positionMs = 0L,
                    durationMs = 180_000L,
                    shuffleEnabled = false,
                    repeatMode = RepeatModeState.OFF,
                    isFileAvailable = false,
                    onTogglePlayPause = {},
                    onSkipPrevious = {},
                    onSkipNext = {},
                    onSeekTo = { _, _ -> },
                    onToggleShuffle = {},
                    onCycleRepeat = {},
                    onToggleFavorite = {},
                    onOpenPlayer = {}
                )
            }
        }

        composeRule.onNodeWithText("File unavailable").assertIsDisplayed()
        composeRule.onNodeWithTag("cassette_progress_slider").assertIsNotEnabled()
    }

    @Test
    fun widgetPalette_maintainsAccessibleContrastInLightAndDarkModes() {
        lateinit var lightColors: CassetteWidgetColors
        lateinit var darkColors: CassetteWidgetColors
        lateinit var dynamicLightColors: CassetteWidgetColors

        composeRule.setContent {
            VelvetWaveTheme(themeMode = ThemeMode.LIGHT) {
                lightColors = rememberCassetteWidgetColors(useDynamicPalette = false)
                dynamicLightColors = rememberCassetteWidgetColors(useDynamicPalette = true)
            }
            VelvetWaveTheme(themeMode = ThemeMode.DARK) {
                darkColors = rememberCassetteWidgetColors(useDynamicPalette = false)
            }
        }

        composeRule.waitForIdle()

        assertTrue(wcagContrastRatio(lightColors.titleInk, lightColors.containerSurface) >= 4.5f)
        assertTrue(wcagContrastRatio(lightColors.subtitleInk, lightColors.containerSurface) >= 4.5f)
        assertTrue(wcagContrastRatio(lightColors.onPrimary, lightColors.primary) >= 4.5f)

        assertTrue(wcagContrastRatio(darkColors.titleInk, darkColors.containerSurface) >= 4.5f)
        assertTrue(wcagContrastRatio(darkColors.subtitleInk, darkColors.containerSurface) >= 4.5f)
        assertTrue(wcagContrastRatio(darkColors.onPrimary, darkColors.primary) >= 4.5f)

        assertTrue(wcagContrastRatio(dynamicLightColors.titleInk, dynamicLightColors.containerSurface) >= 4.5f)
        assertTrue(wcagContrastRatio(dynamicLightColors.subtitleInk, dynamicLightColors.containerSurface) >= 4.5f)
    }
}
