package com.example

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.local.LyricLineEntity
import com.example.data.local.TrackEntity
import com.example.data.model.AlbumSummary
import com.example.data.model.PlayerPlaybackState
import com.example.data.model.ThemeMode
import com.example.home.AlbumJourneyItem
import com.example.home.DiscoveryExperienceKind
import com.example.home.HomeCollectionPreviewItem
import com.example.home.HomeDiscoveryCard
import com.example.home.HomeWidthBand
import com.example.ui.home.AlbumJourneySection
import com.example.ui.home.CollectionsPreviewSection
import com.example.ui.home.MadeForYouSection
import com.example.ui.home.RecentlyPlayedSection
import com.example.ui.screens.DiscoverScreen
import com.example.ui.screens.NowPlayingSheet
import com.example.ui.theme.VelvetWaveTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class HomeAndMiniPlayerFixesTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleTrack(id: String = "t1", title: String = "Track One"): TrackEntity = TrackEntity(
        id = id,
        title = title,
        artist = "Artist",
        album = "Album",
        durationMs = 180_000L,
        audioUri = "content://media/external/audio/media/$id",
        artworkKey = "",
        codec = "FLAC",
        sampleRateHz = 44_100,
        bitDepth = 16,
        bitrateKbps = 900,
        genre = "Indie",
        mood = "Calm",
        bpm = 100
    )

    @Test
    fun compactBottomBar_hidesMiniPlayerOnSettingsAndShowsOnDiscoverAndLibrary() {
        val playback = PlayerPlaybackState(
            currentTrack = sampleTrack(),
            queue = listOf(sampleTrack()),
            currentIndex = 0,
            isPlaying = false
        )
        var routeKey by mutableStateOf("discover")

        composeRule.setContent {
            VelvetWaveTheme(themeMode = ThemeMode.LIGHT) {
                VelvetWaveNavChromeScaffold(
                    selectedRouteKey = routeKey,
                    playbackState = playback
                ) { _, _ -> }
            }
        }

        composeRule.onNodeWithTag("mini_player_bar").assertIsDisplayed()

        composeRule.runOnIdle { routeKey = "library" }
        composeRule.onNodeWithTag("mini_player_bar").assertIsDisplayed()

        composeRule.runOnIdle { routeKey = "settings" }
        composeRule.onNodeWithTag("mini_player_bar").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w1024dp-h768dp")
    fun expandedRailMode_hidesFloatingMiniPlayerAndClearsBottomPaddingOnSettings() {
        val playback = PlayerPlaybackState(
            currentTrack = sampleTrack(),
            queue = listOf(sampleTrack()),
            currentIndex = 0,
            isPlaying = false
        )
        var routeKey by mutableStateOf("discover")
        var observedPadding: Dp = (-1).dp

        composeRule.setContent {
            VelvetWaveTheme(themeMode = ThemeMode.LIGHT) {
                VelvetWaveNavChromeScaffold(
                    selectedRouteKey = routeKey,
                    playbackState = playback
                ) { _, floatingPadding ->
                    observedPadding = floatingPadding
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("mini_player_bar").assertIsDisplayed()
        assertEquals(88.dp, observedPadding)

        composeRule.runOnIdle { routeKey = "settings" }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("mini_player_bar").assertDoesNotExist()
        assertEquals(0.dp, observedPadding)
    }

    @Test
    fun homeSectionsAndDiscoverScreen_handleDuplicateKeysWithoutCrashing() {
        val dupTrack = sampleTrack(id = "dup_1", title = "Duplicate Song")
        val dupCard = HomeDiscoveryCard(
            id = "dup_card",
            kind = DiscoveryExperienceKind.QUICK_MIX,
            title = "Quick Mix",
            subtitle = "Sub",
            explanation = "Expl",
            tracks = listOf(dupTrack),
            totalDurationMs = 180_000L,
            artworkKeys = emptyList()
        )
        val dupCol = HomeCollectionPreviewItem(
            id = "dup_col",
            title = "Favorites",
            subtitle = "1 song",
            artworkKey = "",
            tracks = listOf(dupTrack),
            isFavorites = true
        )
        val dupAlbum = AlbumSummary(
            name = "Echoes",
            artist = "Artist",
            artworkKey = "",
            tracks = listOf(dupTrack, dupTrack),
            highestSampleRateHz = 44_100,
            isLossless = true
        )
        val dupJourney = AlbumJourneyItem(
            album = dupAlbum,
            playedTrackCount = 1,
            totalTrackCount = 2,
            progressFraction = 0.5f,
            lastPlayedTrack = dupTrack,
            resumeTrack = dupTrack,
            isMarkedComplete = false
        )

        composeRule.setContent {
            VelvetWaveTheme(themeMode = ThemeMode.LIGHT) {
                Column {
                    MadeForYouSection(
                        cards = listOf(dupCard, dupCard),
                        widthBand = HomeWidthBand.COMPACT,
                        onPlayCard = {},
                        onOpenCardDetail = {},
                        onWhyThis = {},
                        onRefresh = {},
                        onHideCard = {},
                        onDisableType = {}
                    )
                    RecentlyPlayedSection(
                        tracks = listOf(dupTrack, dupTrack),
                        onPlayTrack = {},
                        onPlayNext = {},
                        onAddToQueue = {},
                        onExcludeTrack = {}
                    )
                    CollectionsPreviewSection(
                        collections = listOf(dupCol, dupCol),
                        onOpenCollection = {},
                        onPlayCollection = {}
                    )
                    AlbumJourneySection(
                        journeys = listOf(dupJourney, dupJourney),
                        onResumeAlbum = {},
                        onToggleComplete = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("mix_card_dup_card").assertIsDisplayed()
    }

    @Test
    fun discoverScreen_handlesDuplicateRecentlyAddedTracksWithoutCrashing() {
        val dupTrack = sampleTrack(id = "dup_recent", title = "Duplicate Recent")
        composeRule.setContent {
            VelvetWaveTheme(themeMode = ThemeMode.LIGHT) {
                DiscoverScreen(
                    tracks = listOf(dupTrack, dupTrack),
                    recentlyPlayed = listOf(dupTrack, dupTrack),
                    mixes = emptyList(),
                    playbackState = PlayerPlaybackState(currentTrack = dupTrack),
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
                    onOpenEqualizer = {}
                )
            }
        }

        composeRule.onNodeWithTag("discover_hero_card").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w800dp-h360dp")
    fun landscapePhone_usesCompactFloatingMiniPlayerPaddingAndDisplaysRail() {
        val playback = PlayerPlaybackState(
            currentTrack = sampleTrack(),
            queue = listOf(sampleTrack()),
            currentIndex = 0,
            isPlaying = false
        )
        var observedPadding: Dp = (-1).dp

        composeRule.setContent {
            VelvetWaveTheme(themeMode = ThemeMode.LIGHT) {
                VelvetWaveNavChromeScaffold(
                    selectedRouteKey = "discover",
                    playbackState = playback
                ) { _, floatingPadding ->
                    observedPadding = floatingPadding
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("primary_nav_rail").assertIsDisplayed()
        composeRule.onNodeWithTag("mini_player_bar").assertIsDisplayed()
        assertEquals(76.dp, observedPadding)
    }

    @Test
    @Config(qualifiers = "w800dp-h360dp")
    fun nowPlayingSheet_landscapeShortHeight_keepsQuickActionsAndPlayButtonVisible() {
        val track = sampleTrack(id = "land_1", title = "Landscape Song")
        val playback = PlayerPlaybackState(
            currentTrack = track,
            queue = listOf(track),
            currentIndex = 0,
            isPlaying = true,
            durationMs = 200_000L,
            positionMs = 45_000L
        )

        composeRule.setContent {
            VelvetWaveTheme(themeMode = ThemeMode.DARK) {
                NowPlayingSheet(
                    playbackState = playback,
                    lyrics = listOf(LyricLineEntity(trackId = track.id, timestampMs = 5_000L, text = "Line one")),
                    signalPath = null,
                    ecoMode = false,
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
        composeRule.onNodeWithTag("np_stage_split_pane").assertIsDisplayed()
        composeRule.onNodeWithTag("signal_path_badge").assertIsDisplayed()
        composeRule.onNodeWithTag("np_quick_actions_row").assertIsDisplayed()
        composeRule.onNodeWithTag("np_play_pause_button").assertIsDisplayed()
    }
}
