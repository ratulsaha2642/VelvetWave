package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import com.example.data.local.ListeningEventEntity
import com.example.data.local.SeedCatalog
import com.example.data.local.TrackEntity
import com.example.data.model.AlbumSummary
import com.example.data.model.PlayerPlaybackState
import com.example.home.ForgottenGemsSubgroup
import com.example.home.HomeDashboardState
import com.example.home.HomeSectionId
import com.example.home.HomeWidthBand
import com.example.home.IntelligentHomeEngine
import com.example.home.LocalRadioConfig
import com.example.home.LocalRadioSeedType
import com.example.home.PendingQueueConfirmation
import com.example.home.PersonalizationStage
import com.example.home.QuickMixConfig
import com.example.home.QuickMixStrategy
import com.example.home.SessionBuilderConfig
import com.example.player.PlaybackController
import com.example.settings.UserSettings
import com.example.ui.home.QueueSafetyDialog
import com.example.ui.screens.DiscoverScreen
import com.example.ui.theme.VelvetWaveTheme
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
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
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class IntelligentHomeTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleLibrary(playCount: Int = 0, lastPlayedAt: Long = 0L): List<TrackEntity> {
        return listOf(
            TrackEntity(
                id = "t1",
                title = "Nocturne in Velvet",
                artist = "Mira Solis",
                album = "Midnight Pressings",
                durationMs = 210_000L,
                audioUri = "rawresource:///res/raw/velvet_chord",
                artworkKey = "",
                codec = "FLAC",
                sampleRateHz = 96_000,
                bitDepth = 24,
                bitrateKbps = 2116,
                genre = "Ambient Jazz",
                mood = "Calm",
                bpm = 78,
                playCount = playCount,
                lastPlayedAt = lastPlayedAt,
                isFavorite = true,
                rating = 5,
                addedAt = 1_000_000L
            ),
            TrackEntity(
                id = "t2",
                title = "Glass Harbor",
                artist = "Kaelen Rowe",
                album = "Tidal Tape",
                durationMs = 240_000L,
                audioUri = "rawresource:///res/raw/velvet_chord",
                artworkKey = "",
                codec = "FLAC",
                sampleRateHz = 48_000,
                bitDepth = 24,
                bitrateKbps = 1500,
                genre = "Downtempo",
                mood = "Warm",
                bpm = 92,
                playCount = playCount,
                lastPlayedAt = lastPlayedAt,
                addedAt = 1_000_500L
            ),
            TrackEntity(
                id = "t3",
                title = "Rain on Brass",
                artist = "Elena Vance",
                album = "Midnight Pressings",
                durationMs = 195_000L,
                audioUri = "rawresource:///res/raw/velvet_chord",
                artworkKey = "",
                codec = "WAV",
                sampleRateHz = 44_100,
                bitDepth = 16,
                bitrateKbps = 1411,
                genre = "Ambient Jazz",
                mood = "Mellow",
                bpm = 84,
                playCount = 0,
                lastPlayedAt = 0L,
                addedAt = 1_001_000L
            ),
            TrackEntity(
                id = "t4",
                title = "Cedar Pulse",
                artist = "Sora Takahashi",
                album = "Wood & Wire",
                durationMs = 180_000L,
                audioUri = "rawresource:///res/raw/velvet_chord",
                artworkKey = "",
                codec = "MP3",
                sampleRateHz = 44_100,
                bitDepth = 16,
                bitrateKbps = 320,
                genre = "Acoustic Synth",
                mood = "Focus",
                bpm = 110,
                playCount = playCount,
                lastPlayedAt = lastPlayedAt,
                addedAt = 1_002_000L
            ),
            TrackEntity(
                id = "t5",
                title = "Analog Dawn",
                artist = "Nadia Okafor",
                album = "Tape Loops",
                durationMs = 200_000L,
                audioUri = "rawresource:///res/raw/velvet_chord",
                artworkKey = "",
                codec = "FLAC",
                sampleRateHz = 96_000,
                bitDepth = 24,
                bitrateKbps = 2304,
                genre = "Electronic",
                mood = "Bright",
                bpm = 118,
                playCount = playCount,
                lastPlayedAt = lastPlayedAt,
                addedAt = 1_003_000L
            )
        )
    }

    @Test
    fun `width band classification covers all 5 adaptive breakpoints`() {
        assertEquals(HomeWidthBand.COMPACT, HomeWidthBand.fromWidthDp(411))
        assertEquals(HomeWidthBand.MEDIUM, HomeWidthBand.fromWidthDp(600))
        assertEquals(HomeWidthBand.EXPANDED, HomeWidthBand.fromWidthDp(840))
        assertEquals(HomeWidthBand.LARGE, HomeWidthBand.fromWidthDp(1200))
        assertEquals(HomeWidthBand.EXTRA_LARGE, HomeWidthBand.fromWidthDp(1600))
    }

    @Test
    fun `play threshold policy rejects quick skips and accepts real listens`() {
        assertFalse(PlaybackController.PlayThresholdPolicy.shouldCountAsPlay(500L, 180_000L))
        assertFalse(PlaybackController.PlayThresholdPolicy.shouldCountAsPlay(1_900L, 180_000L))
        assertTrue(PlaybackController.PlayThresholdPolicy.shouldCountAsPlay(10_000L, 180_000L))
        assertTrue(PlaybackController.PlayThresholdPolicy.shouldCountAsPlay(2_500L, 6_000L))
    }

    @Test
    fun `stage progression transitions cleanly from empty to mature history and respects privacy toggle`() {
        val emptyState = IntelligentHomeEngine.buildDashboardState(
            tracks = emptyList(),
            events = emptyList(),
            albums = emptyList(),
            playlists = emptyList(),
            smartPlaylists = emptyList(),
            playbackState = PlayerPlaybackState(),
            settings = UserSettings()
        )
        assertEquals(PersonalizationStage.STAGE_A_EMPTY, emptyState.stage)
        assertTrue(emptyState.visibleSectionsInOrder.isEmpty())

        val noHistoryTracks = sampleLibrary(playCount = 0, lastPlayedAt = 0L)
        val stageB = IntelligentHomeEngine.buildDashboardState(
            tracks = noHistoryTracks,
            events = emptyList(),
            albums = emptyList(),
            playlists = emptyList(),
            smartPlaylists = emptyList(),
            playbackState = PlayerPlaybackState(),
            settings = UserSettings()
        )
        assertEquals(PersonalizationStage.STAGE_B_IMPORTED_NO_HISTORY, stageB.stage)
        assertFalse(HomeSectionId.RECENTLY_PLAYED in stageB.visibleSectionsInOrder)
        assertFalse(HomeSectionId.LISTENING_INSIGHTS in stageB.visibleSectionsInOrder)
        assertNull(stageB.musicDna)
        assertNull(stageB.timeCapsule)

        val now = System.currentTimeMillis()
        val matureTracks = sampleLibrary(playCount = 4, lastPlayedAt = now - 3_600_000L)
        val stageD = IntelligentHomeEngine.buildDashboardState(
            tracks = matureTracks,
            events = emptyList(),
            albums = emptyList(),
            playlists = emptyList(),
            smartPlaylists = emptyList(),
            playbackState = PlayerPlaybackState(),
            settings = UserSettings()
        )
        assertEquals(PersonalizationStage.STAGE_D_MATURE_HISTORY, stageD.stage)
        assertNotNull(stageD.musicDna)
        assertFalse(HomeSectionId.LISTENING_INSIGHTS in stageD.visibleSectionsInOrder)
        assertTrue(stageD.visibleSectionsInOrder.all { it.defaultVisible })

        val stageDWithOptional = IntelligentHomeEngine.buildDashboardState(
            tracks = matureTracks,
            events = emptyList(),
            albums = emptyList(),
            playlists = emptyList(),
            smartPlaylists = emptyList(),
            playbackState = PlayerPlaybackState(),
            settings = UserSettings(hiddenHomeSections = emptyList())
        )
        assertTrue(HomeSectionId.LISTENING_INSIGHTS in stageDWithOptional.visibleSectionsInOrder)

        val pausedHistory = IntelligentHomeEngine.buildDashboardState(
            tracks = matureTracks,
            events = emptyList(),
            albums = emptyList(),
            playlists = emptyList(),
            smartPlaylists = emptyList(),
            playbackState = PlayerPlaybackState(),
            settings = UserSettings(statsTrackingEnabled = false)
        )
        assertEquals(PersonalizationStage.STAGE_B_IMPORTED_NO_HISTORY, pausedHistory.stage)
        assertNull(pausedHistory.musicDna)
        assertFalse(HomeSectionId.RECENTLY_PLAYED in pausedHistory.visibleSectionsInOrder)
    }

    @Test
    fun `time capsule is strictly null without prior date events and populates when historical match exists`() {
        val tracks = sampleLibrary(playCount = 2)
        val nowCal = Calendar.getInstance().apply {
            set(2026, Calendar.MAY, 15, 14, 0, 0)
        }
        val noMatch = IntelligentHomeEngine.buildTimeCapsule(
            tracks = tracks,
            playEvents = listOf(
                ListeningEventEntity(
                    trackId = "t1",
                    eventType = "PLAY",
                    durationListenedMs = 60_000L,
                    timestamp = nowCal.timeInMillis - 2 * 86_400_000L
                )
            ),
            unavailableTrackIds = emptySet(),
            nowMs = nowCal.timeInMillis
        )
        assertNull(noMatch)

        val lastYearCal = Calendar.getInstance().apply {
            set(2025, Calendar.MAY, 15, 18, 0, 0)
        }
        val matched = IntelligentHomeEngine.buildTimeCapsule(
            tracks = tracks,
            playEvents = listOf(
                ListeningEventEntity(
                    trackId = "t1",
                    eventType = "PLAY",
                    durationListenedMs = 90_000L,
                    timestamp = lastYearCal.timeInMillis
                )
            ),
            unavailableTrackIds = emptySet(),
            nowMs = nowCal.timeInMillis
        )
        assertNotNull(matched)
        assertEquals("t1", matched!!.tracks.first().id)
    }

    @Test
    fun `forgotten gems separates stale plays from never played and respects exclusions`() {
        val now = 2_000_000_000_000L
        val oldTime = now - 45L * 86_400_000L
        val tracks = listOf(
            sampleLibrary()[0].copy(id = "old_fav", playCount = 5, lastPlayedAt = oldTime, isFavorite = true),
            sampleLibrary()[1].copy(id = "never_1", playCount = 0, lastPlayedAt = 0L),
            sampleLibrary()[2].copy(id = "excluded_track", artist = "Blocked Artist", playCount = 3, lastPlayedAt = oldTime)
        )
        val filtered = IntelligentHomeEngine.buildDashboardState(
            tracks = tracks,
            events = emptyList(),
            albums = emptyList(),
            playlists = emptyList(),
            smartPlaylists = emptyList(),
            playbackState = PlayerPlaybackState(),
            settings = UserSettings(excludedArtists = listOf("Blocked Artist")),
            nowMs = now
        )
        val gems = filtered.forgottenGems
        assertTrue(gems.subgroups[ForgottenGemsSubgroup.OLD_FAVORITES]?.any { it.id == "old_fav" } == true)
        assertTrue(gems.subgroups[ForgottenGemsSubgroup.NEVER_PLAYED]?.any { it.id == "never_1" } == true)
        assertFalse(gems.subgroups.values.flatten().any { it.id == "excluded_track" })
    }

    @Test
    fun `local radio and session builder compute accurate durations and non-empty explanations`() {
        val tracks = sampleLibrary(playCount = 2)
        val radio = IntelligentHomeEngine.generateLocalRadio(
            allTracks = tracks,
            playlists = emptyList(),
            config = LocalRadioConfig(
                seedType = LocalRadioSeedType.TRACK,
                seedValue = "t1",
                seedLabel = "Nocturne in Velvet"
            ),
            settings = UserSettings()
        )
        assertTrue(radio.tracks.isNotEmpty())
        assertEquals(radio.tracks.sumOf { it.durationMs }, radio.totalDurationMs)
        assertTrue(radio.summaryExplanation.contains("Nocturne in Velvet"))

        val session = IntelligentHomeEngine.generateSession(
            allTracks = tracks,
            playlists = emptyList(),
            config = SessionBuilderConfig(targetMinutes = 15),
            settings = UserSettings()
        )
        assertEquals(tracks.size, session.tracks.size)
        assertEquals(tracks.sumOf { it.durationMs }, session.actualDurationMs)

        val quick = IntelligentHomeEngine.generateQuickMix(
            tracks = tracks,
            config = QuickMixConfig(strategy = QuickMixStrategy.FAVORITES_BLEND),
            settings = UserSettings()
        )
        assertEquals("t1", quick.first().id)
    }

    @Test
    fun `user settings serialization roundtrip preserves home customization fields`() {
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val original = UserSettings(
            hiddenHomeSections = listOf(HomeSectionId.TIME_CAPSULE),
            homeCompactDensity = true,
            excludedArtists = listOf("Sample Artist")
        )
        val encoded = json.encodeToString(original)
        val decoded = json.decodeFromString<UserSettings>(encoded)
        assertEquals(listOf(HomeSectionId.TIME_CAPSULE), decoded.hiddenHomeSections)
        assertTrue(decoded.homeCompactDensity)
        assertEquals(listOf("Sample Artist"), decoded.excludedArtists)
    }

    @Test
    fun `primary navigation strictly contains 3 items Home Library Settings`() {
        composeRule.setContent {
            VelvetWaveTheme {
                VelvetWaveNavChromeScaffold { _, _ -> }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("primary_bottom_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_discover").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_library").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_settings").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_social").assertDoesNotExist()
    }

    @Test
    fun `queue safety dialog offers replace play next and add without silent overwrite`() {
        var replaced = false
        var playNext = false
        var added = false
        val tracks = TestFixtures.sampleTracks()
        composeRule.setContent {
            VelvetWaveTheme {
                QueueSafetyDialog(
                    pending = PendingQueueConfirmation(
                        title = "Quick Mix",
                        subtitle = "Varied",
                        tracks = tracks
                    ),
                    onReplaceQueue = { replaced = true },
                    onPlayNext = { playNext = true },
                    onAddToQueue = { added = true },
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("queue_confirm_replace").assertIsDisplayed()
        composeRule.onNodeWithTag("queue_confirm_play_next").assertIsDisplayed()
        composeRule.onNodeWithTag("queue_confirm_add").assertIsDisplayed()
        composeRule.onNodeWithTag("queue_confirm_play_next").performClick()
        assertTrue(playNext)
        assertFalse(replaced)
        assertFalse(added)
    }

    @Test
    fun `global search sheet opens from home and filters local tracks`() {
        val tracks = sampleLibrary(playCount = 3)
        composeRule.setContent {
            VelvetWaveTheme {
                DiscoverScreen(
                    tracks = tracks,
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
                    albums = listOf(AlbumSummary("Midnight Pressings", "Mira Solis", "", tracks.take(1), 96_000, true))
                )
            }
        }
        composeRule.onNodeWithTag("home_search_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_search_input").performTextReplacement("Nocturne")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("search_result_track_t1").assertIsDisplayed()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w700dp-h900dp")
    fun `medium tablet width renders home_band_medium and navigation rail`() {
        val tracks = sampleLibrary(playCount = 3, lastPlayedAt = 1_500_000L)
        composeRule.setContent {
            VelvetWaveTheme {
                VelvetWaveNavChromeScaffold { _, floatingPad ->
                    DiscoverScreen(
                        tracks = tracks,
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
                        homeState = HomeDashboardState(stage = PersonalizationStage.STAGE_D_MATURE_HISTORY, totalTrackCount = tracks.size, playableTrackCount = tracks.size),
                        extraBottomPadding = floatingPad
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("primary_nav_rail").assertIsDisplayed()
        composeRule.onNodeWithTag("home_band_medium").assertIsDisplayed()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w1000dp-h800dp")
    fun `expanded tablet width renders home_band_expanded`() {
        renderHomeForWidthTag("home_band_expanded")
    }

    @Test
    @Config(sdk = [36], qualifiers = "w1300dp-h900dp")
    fun `large desktop width renders persistent sidebar supporting queue and adapts center pane`() {
        val tracks = sampleLibrary(playCount = 3, lastPlayedAt = 1_500_000L)
        composeRule.setContent {
            VelvetWaveTheme {
                VelvetWaveNavChromeScaffold(
                    playbackState = PlayerPlaybackState(currentTrack = tracks.first(), queue = tracks),
                    showSupportingQueuePane = true
                ) { _, floatingPad ->
                    DiscoverScreen(
                        tracks = tracks,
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
                        homeState = HomeDashboardState(stage = PersonalizationStage.STAGE_D_MATURE_HISTORY, totalTrackCount = tracks.size, playableTrackCount = tracks.size),
                        extraBottomPadding = floatingPad
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("primary_nav_sidebar").assertIsDisplayed()
        composeRule.onNodeWithTag("desktop_queue_pane").assertIsDisplayed()
        composeRule.onNodeWithTag("home_band_medium").assertIsDisplayed()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w1300dp-h900dp")
    fun `large desktop width standalone home renders home_band_large`() {
        renderHomeForWidthTag("home_band_large")
    }

    @Test
    @Config(sdk = [36], qualifiers = "w1700dp-h1000dp")
    fun `extra large desktop width renders home_band_extra_large`() {
        renderHomeForWidthTag("home_band_extra_large")
    }

    @Test
    @Config(sdk = [36], qualifiers = "w800dp-h400dp")
    fun `compact landscape height renders without clipping primary header controls`() {
        renderHomeForWidthTag("home_band_medium")
        composeRule.onNodeWithTag("home_search_button").assertIsDisplayed()
        composeRule.onNodeWithTag("home_customize_button").assertIsDisplayed()
    }

    private fun renderHomeForWidthTag(expectedTag: String) {
        val tracks = sampleLibrary(playCount = 3, lastPlayedAt = 1_500_000L)
        composeRule.setContent {
            VelvetWaveTheme {
                DiscoverScreen(
                    tracks = tracks,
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
                    homeState = HomeDashboardState(
                        stage = PersonalizationStage.STAGE_D_MATURE_HISTORY,
                        totalTrackCount = tracks.size,
                        playableTrackCount = tracks.size,
                        losslessCount = 4
                    )
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(expectedTag).assertIsDisplayed()
    }
}
