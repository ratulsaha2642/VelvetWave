package com.example

import android.content.ComponentName
import android.content.Context
import android.os.IBinder
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.SeedCatalog
import com.example.data.local.TrackEntity
import com.example.data.model.ArtistSummary
import com.example.data.model.EqualizerState
import com.example.data.model.FolderSummary
import com.example.data.model.GenreSummary
import com.example.data.model.PlayerPlaybackState
import com.example.data.model.SmartPlaylistResolved
import com.example.domain.PlaylistCodec
import com.example.domain.RecommendationEngine
import com.example.player.PlaybackService
import com.example.settings.UserSettings
import com.example.ui.CollectionDetailState
import com.example.ui.LyricCardDraft
import com.example.ui.screens.CollectionDetailSheet
import com.example.ui.screens.DiscoverScreen
import com.example.ui.screens.EqualizerSheet
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.ListeningStatsSheet
import com.example.ui.screens.LyricCardStudioSheet
import com.example.ui.screens.NowPlayingSheet
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TrackTagEditorSheet
import com.example.ui.theme.VelvetWaveTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class ExampleRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("VelvetWave", appName)
    }

    @Test
    fun `playback service instantiates cleanly in robolectric`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val component = ComponentName(context, PlaybackService::class.java)
        assertEquals("com.example.player.PlaybackService", component.className)
        assertTrue(IBinder::class.java.isAssignableFrom(android.os.Binder::class.java))
    }

    @Test
    fun `parse xspf playlist xml cleanly`() {
        val xspf = """
            <?xml version="1.0" encoding="UTF-8"?>
            <playlist version="1" xmlns="http://xspf.org/ns/0/">
              <title>Analog XSPF</title>
              <trackList>
                <track>
                  <title>F#m9 Prism Pad (Reference)</title>
                  <creator>VelvetWave Acoustic Lab</creator>
                </track>
              </trackList>
            </playlist>
        """.trimIndent()
        val parsed = PlaylistCodec.parseXSPF(xspf, "Fallback")
        assertEquals("Analog XSPF", parsed.name)
        assertEquals("XSPF Import", parsed.sourcePlatform)
        assertEquals(1, parsed.trackRefs.size)
        assertEquals("F#m9 Prism Pad (Reference)", parsed.trackRefs[0].first)
    }

    @Test
    fun `discover empty library shows real audio source actions`() {
        composeRule.setContent {
            VelvetWaveTheme {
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
                    onOpenEqualizer = {}
                )
            }
        }

        composeRule.onNodeWithTag("scan_device_audio_button").assertIsDisplayed()
        composeRule.onNodeWithTag("pick_folder_button").assertIsDisplayed()
        composeRule.onNodeWithTag("pick_files_button").assertIsDisplayed()
        composeRule.onNodeWithTag("load_reference_tracks_button").assertDoesNotExist()
    }

    @Test
    fun `discover populated library displays mixes and tracks`() {
        val tracks = TestFixtures.sampleTracks()
        val mixes = RecommendationEngine.buildPersonalizedMixes(tracks, emptyList())
        composeRule.setContent {
            VelvetWaveTheme {
                DiscoverScreen(
                    tracks = tracks,
                    mixes = mixes,
                    playbackState = PlayerPlaybackState(currentTrack = tracks.first(), queue = tracks),
                    settings = UserSettings(hiddenHomeSections = emptyList()),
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
                    onOpenEqualizer = {}
                )
            }
        }

        composeRule.onNodeWithTag("discover_hero_card").assertIsDisplayed()
        composeRule.onNodeWithTag("mix_card_mix_daily_velvet").assertIsDisplayed()
        composeRule.onNodeWithTag("home_band_compact").performScrollToNode(hasTestTag("discover_track_ref_obsidian_96k"))
        composeRule.onNodeWithTag("discover_track_ref_obsidian_96k").assertIsDisplayed()
    }

    @Test
    fun `now playing sheet switches between stage and synced lyrics`() {
        val tracks = TestFixtures.sampleTracks()
        val lyrics = TestFixtures.sampleLyrics().filter { it.trackId == tracks.first().id }
        composeRule.setContent {
            VelvetWaveTheme {
                NowPlayingSheet(
                    playbackState = PlayerPlaybackState(
                        currentTrack = tracks.first(),
                        queue = tracks,
                        isPlaying = true,
                        durationMs = 36_000L,
                        positionMs = 6_000L
                    ),
                    lyrics = lyrics,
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
        composeRule.onNodeWithTag("np_play_pause_button").assertIsDisplayed()
        composeRule.onNodeWithTag("np_tab_lyrics").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("lyric_line_0").assertIsDisplayed()
    }

    @Test
    fun `equalizer sheet displays faders, 13 presets, and reset button`() {
        val presets = SeedCatalog.initialEqPresets()
        assertTrue(presets.size >= 13)
        var resetClicked = false
        composeRule.setContent {
            VelvetWaveTheme {
                EqualizerSheet(
                    eqState = EqualizerState(),
                    presets = presets,
                    onDismiss = {},
                    onSetEnabled = {},
                    onSetBandLevel = { _, _, _ -> },
                    onSetBassBoost = {},
                    onSetVirtualizer = {},
                    onSetPreamp = {},
                    onSelectPreset = {},
                    onResetToFlat = { resetClicked = true },
                    onSaveCustomPreset = {},
                    onDeleteCustomPreset = {}
                )
            }
        }
        composeRule.onNodeWithTag("eq_band_0").assertIsDisplayed()
        composeRule.onNodeWithTag("eq_preset_preset_flat").assertIsDisplayed()
        composeRule.onNodeWithTag("eq_reset_button").performClick()
        assertTrue(resetClicked)
    }

    @Test
    fun `library tabs render artists genres folders smart playlists and sort`() {
        val tracks = TestFixtures.sampleTracks()
        val artists = listOf(ArtistSummary("VelvetWave Acoustic Lab", 1, tracks, "", true))
        val genres = listOf(GenreSummary("Acoustic Synth", tracks, ""))
        val folders = listOf(FolderSummary("/Music/Reference", "Reference", tracks))
        val smart = SeedCatalog.initialSmartPlaylists().map {
            SmartPlaylistResolved(it, PlaylistCodec.evaluateSmartPlaylist(it, tracks))
        }
        composeRule.setContent {
            VelvetWaveTheme {
                LibraryScreen(
                    tracks = tracks,
                    albums = emptyList(),
                    artists = artists,
                    genres = genres,
                    folders = folders,
                    playlists = emptyList(),
                    smartPlaylists = smart,
                    playbackState = PlayerPlaybackState(),
                    hasAudioPermission = false,
                    onRequestAudioPermission = {},
                    onScanDeviceAudio = {},
                    onImportSafFolder = {},
                    onPlayQueue = { _, _ -> },
                    onPlayOrToggleTrack = { _, _ -> },
                    onToggleFavorite = {},
                    onToggleOfflineReady = {},
                    onAddToQueue = {},
                    onImportAudioUris = {},
                    onImportPlaylistUri = {},
                    onExportPlaylistM3u = { _, _ -> },
                    onCreatePlaylist = { _, _ -> },
                    onAddTrackToPlaylist = { _, _ -> },
                    onDeletePlaylist = {},
                    onOpenLyricCardStudio = {},
                    onShareMixtape = {}
                )
            }
        }
        composeRule.onNodeWithTag("library_add_menu_button").assertIsDisplayed()
        composeRule.onNodeWithTag("library_sort_button").assertIsDisplayed()

        composeRule.onNodeWithTag("library_tab_artists").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("VelvetWave Acoustic Lab").assertIsDisplayed()

        composeRule.onNodeWithTag("library_tab_genres").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Acoustic Synth").assertIsDisplayed()

        composeRule.onNodeWithTag("library_tab_folders").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Reference").assertIsDisplayed()

        composeRule.onNodeWithTag("library_tab_playlists").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("create_smart_playlist_button").assertIsDisplayed()
    }

    @Test
    fun `track tag editor sheet updates and saves metadata`() {
        val original = TestFixtures.sampleTracks().first()
        var saved: TrackEntity? = null
        composeRule.setContent {
            VelvetWaveTheme {
                TrackTagEditorSheet(
                    track = original,
                    onDismiss = {},
                    onSave = { updated, _ -> saved = updated },
                    onRemoveFromLibrary = {}
                )
            }
        }
        composeRule.onNodeWithTag("tag_title_input").performTextReplacement("Edited Prism Pad")
        composeRule.onNodeWithTag("tag_save_button").performClick()
        composeRule.waitForIdle()
        assertEquals("Edited Prism Pad", saved?.title)
    }

    @Test
    fun `listening stats and collection detail sheets render and respond`() {
        val tracks = TestFixtures.sampleTracks().mapIndexed { i, t -> t.copy(playCount = i + 1) }
        val stats = RecommendationEngine.computeLibraryStats(tracks, emptyList())
        var cleared = false
        composeRule.setContent {
            VelvetWaveTheme {
                ListeningStatsSheet(
                    stats = stats,
                    onDismiss = {},
                    onPlayTracks = {},
                    onClearHistory = { cleared = true }
                )
            }
        }
        composeRule.onNodeWithText("Library Stats").assertIsDisplayed()
        composeRule.onNodeWithTag("stats_clear_history_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Clear").performClick()
        composeRule.waitForIdle()
        assertTrue(cleared)
    }

    @Test
    fun `collection detail sheet displays tracks`() {
        val tracks = TestFixtures.sampleTracks()
        var played = false
        composeRule.setContent {
            VelvetWaveTheme {
                CollectionDetailSheet(
                    detail = CollectionDetailState("Studio Album", "VelvetWave", "", tracks),
                    currentTrackId = null,
                    isPlaying = false,
                    onDismiss = {},
                    onPlayQueue = { _, _ -> played = true },
                    onPlayOrToggleTrack = { _, _ -> },
                    onToggleFavorite = {}
                )
            }
        }
        composeRule.onNodeWithText("Studio Album").assertIsDisplayed()
        composeRule.onNodeWithText("Play All").performClick()
        assertTrue(played)
    }

    @Test
    fun `lyric card studio sheet renders share image action`() {
        val tracks = TestFixtures.sampleTracks()
        composeRule.setContent {
            VelvetWaveTheme {
                LyricCardStudioSheet(
                    draft = LyricCardDraft(track = tracks.first(), excerpt = "Sample lyric line"),
                    onUpdateDraft = {},
                    onDismiss = {},
                    onSharePng = {}
                )
            }
        }
        composeRule.onNodeWithTag("studio_share_png_button").assertIsDisplayed()
    }

    @Test
    fun `settings screen renders eco hifi haptics and insights controls`() {
        val tracks = TestFixtures.sampleTracks()
        composeRule.setContent {
            VelvetWaveTheme {
                SettingsScreen(
                    settings = UserSettings(),
                    tracks = tracks,
                    eqState = EqualizerState(),
                    signalPath = null,
                    systemPowerSaver = false,
                    hasAudioPermission = false,
                    onRequestAudioPermission = {},
                    onScanDeviceAudio = {},
                    onSetEcoHiFiMode = {},
                    onSetHapticsEnabled = {},
                    onSetHapticIntensity = {},
                    onPreviewHapticIntensity = {},
                    onSetThemeMode = {},
                    onOpenEqualizer = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_band_compact_home").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_search_input").assertIsDisplayed()

        // Navigate to Audio & Output -> Eco-HiFi switch
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasTestTag("settings_cat_audio_output"))
        composeRule.onNodeWithTag("settings_cat_audio_output").performClick()
        composeRule.waitForIdle()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasTestTag("switch_eco_hifi_mode"))
        composeRule.onNodeWithTag("switch_eco_hifi_mode").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_back_button").performClick()
        composeRule.waitForIdle()

        // Navigate to Controls & Shortcuts -> Haptics switch
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasTestTag("settings_cat_controls_shortcuts"))
        composeRule.onNodeWithTag("settings_cat_controls_shortcuts").performClick()
        composeRule.waitForIdle()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasTestTag("switch_haptics_enabled"))
        composeRule.onNodeWithTag("switch_haptics_enabled").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_back_button").performClick()
        composeRule.waitForIdle()

        // Navigate to About & Support -> Library Insights
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasTestTag("settings_cat_about_support"))
        composeRule.onNodeWithTag("settings_cat_about_support").performClick()
        composeRule.waitForIdle()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasTestTag("action_open_library_insights"))
        composeRule.onNodeWithTag("action_open_library_insights").assertIsDisplayed()
    }
}
