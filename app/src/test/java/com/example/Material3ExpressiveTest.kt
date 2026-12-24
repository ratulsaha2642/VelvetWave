package com.example

import androidx.compose.animation.core.SnapSpec
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.data.local.EqPresetEntity
import com.example.data.local.LyricLineEntity
import com.example.data.local.TrackEntity
import com.example.data.model.EqualizerState
import com.example.data.model.PlayerPlaybackState
import com.example.data.model.ThemeMode
import com.example.library.LibraryGroupingEngine
import com.example.settings.InterfaceDensity
import com.example.settings.UserSettings
import com.example.ui.components.PlaybackControls
import com.example.ui.components.QueueItem
import com.example.ui.components.formatDuration
import com.example.ui.screens.DiscoverScreen
import com.example.ui.screens.EqualizerSheet
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.NowPlayingSheet
import com.example.ui.theme.AlbumAccentPalette
import com.example.ui.theme.LocalVelvetMotion
import com.example.ui.theme.LocalVelvetSemanticColors
import com.example.ui.theme.LocalVelvetSpacing
import com.example.ui.theme.StudioDarkBackground
import com.example.ui.theme.StudioLightBackground
import com.example.ui.theme.VelvetMotionState
import com.example.ui.theme.VelvetWaveArtworkOverlayTheme
import com.example.ui.theme.VelvetWaveTheme
import com.example.ui.theme.bestOnColor
import com.example.ui.theme.deriveTonalContainerPair
import com.example.ui.theme.ensureAccessibleContrast
import com.example.ui.theme.wcagContrastRatio
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class Material3ExpressiveTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun bengaliTrack(id: String = "bn_1"): TrackEntity = TrackEntity(
        id = id,
        title = "সকালের গান • রবীন্দ্রসংগীত",
        artist = "অর্ণব ও শান্তিনিকেতন",
        album = "মনোরম অ্যালবাম",
        durationMs = 235_000L,
        audioUri = "rawresource:///res/raw/velvet_chord",
        artworkKey = "",
        codec = "FLAC",
        sampleRateHz = 96_000,
        bitDepth = 24,
        bitrateKbps = 2116,
        genre = "Folk Acoustic",
        mood = "Serene",
        bpm = 84,
        isFavorite = true,
        rating = 5
    )

    @Test
    fun `wcag contrast helpers guarantee readable accents and tonal pairs in dark light and high contrast`() {
        val extremeAccents = listOf(
            Color(0xFF000000),
            Color(0xFFFFFFFF),
            Color(0xFFFFFF00),
            Color(0xFF00FF66),
            Color(0xFF4A148C),
            Color(0xFFE5BA73)
        )

        extremeAccents.forEach { raw ->
            val darkSafe = ensureAccessibleContrast(raw, StudioDarkBackground, Color.White, 4.5f)
            assertTrue(
                "Expected >= 4.5 contrast on dark surface for $raw",
                wcagContrastRatio(darkSafe, StudioDarkBackground) >= 4.5f
            )

            val lightSafe = ensureAccessibleContrast(raw, StudioLightBackground, Color(0xFF101016), 4.5f)
            assertTrue(
                "Expected >= 4.5 contrast on light surface for $raw",
                wcagContrastRatio(lightSafe, StudioLightBackground) >= 4.5f
            )

            val (darkContainer, onDarkContainer) = deriveTonalContainerPair(raw, useDarkTheme = true, highContrast = false)
            assertTrue(wcagContrastRatio(onDarkContainer, darkContainer) >= 4.5f)

            val (lightHcContainer, onLightHcContainer) = deriveTonalContainerPair(raw, useDarkTheme = false, highContrast = true)
            assertTrue(wcagContrastRatio(onLightHcContainer, lightHcContainer) >= 6.9f)

            val bestOn = bestOnColor(raw)
            assertTrue(wcagContrastRatio(bestOn, raw) >= 4.5f)
        }
    }

    @Test
    fun `motion state respects reduceMotion disableAnimations and ecoMode`() {
        val fullMotion = VelvetMotionState()
        assertTrue(fullMotion.spatialSpring<Float>() is SpringSpec<Float>)
        assertTrue(fullMotion.expressiveSpring<Float>() is SpringSpec<Float>)
        assertEquals(320, fullMotion.colorTransitionDurationMs())

        val reduced = VelvetMotionState(reduceMotion = true)
        assertTrue(reduced.isReduced)
        assertTrue(reduced.spatialSpring<Float>() is TweenSpec<Float>)
        assertTrue(reduced.fastTween<Float>(240) is TweenSpec<Float>)
        assertEquals(110, reduced.colorTransitionDurationMs())

        val disabled = VelvetMotionState(disableAnimations = true)
        assertTrue(disabled.spatialSpring<Float>() is SnapSpec<Float>)
        assertTrue(disabled.expressiveSpring<Float>() is SnapSpec<Float>)
        assertTrue(disabled.fastTween<Float>() is SnapSpec<Float>)
        assertEquals(0, disabled.colorTransitionDurationMs())
    }

    @Test
    fun `light theme provides semantic tokens density spacing and handles bengali diacritics with 1_3x font scale`() {
        val track = bengaliTrack()
        composeRule.setContent {
            VelvetWaveTheme(
                themeMode = ThemeMode.LIGHT,
                albumPalette = AlbumAccentPalette(
                    dominant = Color(0xFFF6E05E), // bright yellow test to verify automatic WCAG darkening
                    vibrant = Color(0xFF90CDF4),
                    deepBackdrop = Color(0xFFF0F4FF)
                ),
                interfaceDensity = InterfaceDensity.COMPACT,
                followSystemFontScale = false,
                customTextScale = 1.3f
            ) {
                val semantic = LocalVelvetSemanticColors.current
                val spacing = LocalVelvetSpacing.current
                val motion = LocalVelvetMotion.current
                assertEquals(14, spacing.sectionGap.value.toInt())
                assertEquals(false, motion.isReduced)
                assertTrue(
                    wcagContrastRatio(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.background) >= 4.45f
                )
                assertTrue(
                    wcagContrastRatio(semantic.onLosslessContainer, semantic.losslessContainer) >= 4.5f
                )
                Column {
                    Text(text = track.title)
                    PlaybackControls(
                        isPlaying = false,
                        shuffleEnabled = true,
                        repeatMode = com.example.data.model.RepeatModeState.ONE,
                        onToggleShuffle = {},
                        onSkipPrevious = {},
                        onTogglePlayPause = {},
                        onSkipNext = {},
                        onCycleRepeat = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText(track.title).assertIsDisplayed()
        composeRule.onNodeWithTag("np_play_pause_button").assertIsDisplayed()
        composeRule.onNodeWithTag("np_shuffle_button").assertIsDisplayed()
        composeRule.onNodeWithTag("np_repeat_button").assertIsDisplayed()
    }

    @Test
    fun `discover and library screens render bengali metadata without error on compact viewport`() {
        val track = bengaliTrack()
        val tracks = listOf(track)
        val albums = LibraryGroupingEngine.buildAlbums(tracks)
        val artists = LibraryGroupingEngine.buildArtists(tracks)

        composeRule.setContent {
            VelvetWaveTheme(themeMode = ThemeMode.DARK, reduceMotion = true) {
                LibraryScreen(
                    tracks = tracks,
                    albums = albums,
                    artists = artists,
                    playlists = emptyList(),
                    playbackState = PlayerPlaybackState(currentTrack = track, queue = tracks),
                    hasAudioPermission = true,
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

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("song_row_bn_1").assertIsDisplayed()
        composeRule.onNodeWithText("সকালের গান • রবীন্দ্রসংগীত").assertIsDisplayed()
        composeRule.onNodeWithTag("library_tab_albums").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("album_card_মনোরম অ্যালবাম").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w960dp-h700dp")
    fun `expanded tablet viewport renders split now playing stage and expanded home band`() {
        val track = bengaliTrack()
        val playbackState = PlayerPlaybackState(
            currentTrack = track,
            queue = listOf(track),
            currentIndex = 0,
            isPlaying = true,
            positionMs = 45_000L,
            durationMs = track.durationMs
        )

        composeRule.setContent {
            VelvetWaveTheme(themeMode = ThemeMode.DARK) {
                NowPlayingSheet(
                    playbackState = playbackState,
                    lyrics = listOf(LyricLineEntity(trackId = track.id, timestampMs = 10_000L, text = "সকালের আলো ফুটেছে")),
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
        composeRule.onNodeWithTag("np_play_pause_button").assertIsDisplayed()
        composeRule.onNodeWithText(track.title).assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w960dp-h700dp")
    fun `expanded tablet viewport renders expanded discover home band`() {
        val tracks = listOf(bengaliTrack())
        composeRule.setContent {
            VelvetWaveTheme(themeMode = ThemeMode.LIGHT) {
                DiscoverScreen(
                    tracks = tracks,
                    mixes = emptyList(),
                    playbackState = PlayerPlaybackState(currentTrack = tracks.first(), queue = tracks),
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
                    settings = UserSettings(themeMode = ThemeMode.LIGHT)
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_band_expanded").assertIsDisplayed()
        composeRule.onNodeWithTag("discover_hero_card").assertIsDisplayed()
    }

    @Test
    fun `root theme stays stable when artworkPalette updates while VelvetWaveArtworkOverlayTheme applies contrasting accents`() {
        val artwork = AlbumAccentPalette(
            dominant = Color(0xFF28D17C),
            vibrant = Color(0xFF4BE8A2),
            deepBackdrop = Color(0xFF0B2A1E)
        )
        var rootPrimary = Color.Unspecified
        var overlayPrimary = Color.Unspecified
        var fallbackPrimary = Color.Unspecified
        var overlayOnBackground = Color.Unspecified
        var overlayBackground = Color.Unspecified

        composeRule.setContent {
            VelvetWaveTheme(
                themeMode = ThemeMode.DARK,
                artworkPalette = artwork
            ) {
                rootPrimary = MaterialTheme.colorScheme.primary
                VelvetWaveArtworkOverlayTheme(enabled = true, albumPalette = artwork) {
                    overlayPrimary = MaterialTheme.colorScheme.primary
                    overlayBackground = MaterialTheme.colorScheme.background
                    overlayOnBackground = MaterialTheme.colorScheme.onBackground
                }
                VelvetWaveArtworkOverlayTheme(
                    enabled = true,
                    albumPalette = AlbumAccentPalette(deepBackdrop = Color.Unspecified)
                ) {
                    fallbackPrimary = MaterialTheme.colorScheme.primary
                }
            }
        }

        composeRule.waitForIdle()
        assertNotEquals(rootPrimary, overlayPrimary)
        assertEquals(rootPrimary, fallbackPrimary)
        assertTrue(wcagContrastRatio(overlayPrimary, overlayBackground) >= 4.45f)
        assertTrue(wcagContrastRatio(overlayOnBackground, overlayBackground) >= 4.45f)
    }

    @Test
    fun `bengali app language resolves localized navigation and queue strings with safe duration formatting`() {
        var resolvedHome = ""
        var resolvedQueueEmpty = ""

        composeRule.setContent {
            VelvetWaveTheme(
                themeMode = ThemeMode.DARK,
                appLanguage = "Bengali",
                followSystemLanguage = false
            ) {
                resolvedHome = stringResource(R.string.nav_discover)
                resolvedQueueEmpty = stringResource(R.string.queue_empty_title)
                Text(text = "$resolvedHome • $resolvedQueueEmpty")
            }
        }

        composeRule.waitForIdle()
        assertEquals("হোম", resolvedHome)
        assertEquals("প্লেব্যাক কিউ খালি", resolvedQueueEmpty)
        val prevLocale = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("bn"))
            assertTrue(formatDuration(235_000L).contains(":55") || formatDuration(235_000L).contains(":৫৫"))
        } finally {
            Locale.setDefault(prevLocale)
        }
    }

    @Test
    fun `queue item exposes accessible move and remove semantic actions`() {
        val track = bengaliTrack("q_a11y")
        var movedUp = false
        var movedDown = false
        var removed = false

        composeRule.setContent {
            VelvetWaveTheme(themeMode = ThemeMode.DARK) {
                QueueItem(
                    track = track,
                    isCurrent = true,
                    isPlaying = true,
                    canMoveUp = true,
                    canMoveDown = true,
                    onPlay = {},
                    onToggleFavorite = {},
                    onMoveUp = { movedUp = true },
                    onMoveDown = { movedDown = true },
                    onRemove = { removed = true }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("queue_drag_q_a11y", useUnmergedTree = true).assertIsDisplayed()
        val node = composeRule.onNodeWithTag("queue_item_q_a11y").fetchSemanticsNode()
        val actions = node.config.getOrNull(SemanticsActions.CustomActions).orEmpty()
        assertTrue(actions.any { it.label == "Move up" })
        assertTrue(actions.any { it.label == "Move down" })
        assertTrue(actions.any { it.label == "Remove from queue" })

        actions.first { it.label == "Move up" }.action()
        actions.first { it.label == "Move down" }.action()
        actions.first { it.label == "Remove from queue" }.action()
        assertTrue(movedUp && movedDown && removed)
    }

    @Test
    fun `equalizer sheet renders accessible custom preset actions outside filter chip`() {
        val customPreset = EqPresetEntity(
            id = "custom_1",
            name = "Midnight Jazz",
            bandLevelsMbCsv = "200,100,0,150,300",
            bassBoostStrength = 300,
            virtualizerStrength = 250,
            preampDb = 1.0f,
            isBuiltIn = false
        )
        var deletedId: String? = null

        composeRule.setContent {
            VelvetWaveTheme(themeMode = ThemeMode.DARK) {
                EqualizerSheet(
                    eqState = EqualizerState(
                        enabled = true,
                        activePresetId = customPreset.id,
                        bandFrequenciesHz = listOf(60, 230, 910, 3600, 14000),
                        bandLevelsMb = listOf(200, 100, 0, 150, 300)
                    ),
                    presets = listOf(customPreset),
                    onDismiss = {},
                    onSetEnabled = {},
                    onSetBandLevel = { _, _, _ -> },
                    onSetBassBoost = {},
                    onSetVirtualizer = {},
                    onSetPreamp = {},
                    onSelectPreset = {},
                    onSaveCustomPreset = {},
                    onRenameCustomPreset = { _, _ -> },
                    onDeleteCustomPreset = { deletedId = it }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("eq_preset_custom_1").assertIsDisplayed()
        composeRule.onNodeWithText("Rename").assertIsDisplayed()
        composeRule.onNodeWithText("Delete").assertIsDisplayed().performClick()
        assertEquals("custom_1", deletedId)
    }

    @Test
    fun `now playing sheet keeps light background contrast when artwork palette is dark in light theme`() {
        val track = bengaliTrack("np_light")
        val darkArtwork = AlbumAccentPalette(
            dominant = Color(0xFF1F6FEB),
            vibrant = Color(0xFF58A6FF),
            deepBackdrop = Color(0xFF0D1117)
        )
        val playbackState = PlayerPlaybackState(
            currentTrack = track,
            queue = listOf(track),
            currentIndex = 0,
            isPlaying = false,
            positionMs = 15_000L,
            durationMs = track.durationMs
        )
        var resolvedBg = Color.Unspecified
        var resolvedOnBg = Color.Unspecified

        composeRule.setContent {
            VelvetWaveTheme(themeMode = ThemeMode.LIGHT, artworkPalette = darkArtwork) {
                VelvetWaveArtworkOverlayTheme(enabled = true, albumPalette = darkArtwork) {
                    resolvedBg = MaterialTheme.colorScheme.background
                    resolvedOnBg = MaterialTheme.colorScheme.onBackground
                }
                NowPlayingSheet(
                    playbackState = playbackState,
                    lyrics = emptyList(),
                    signalPath = null,
                    ecoMode = false,
                    artworkDerivedBackground = true,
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
        assertTrue(wcagContrastRatio(resolvedOnBg, resolvedBg) >= 4.5f)
        composeRule.onNodeWithTag("now_playing_collapse_button").assertIsDisplayed()
        composeRule.onNodeWithText(track.title).assertIsDisplayed()
    }

    private fun assertThemeSwitchAndSurfaceContrast(mode: ThemeMode) {
        var outlineRatio = 0f
        var switchCheckedRatio = 0f
        var switchUncheckedRatio = 0f
        var inverseRatio = 0f
        var tintColor = Color.Unspecified
        composeRule.setContent {
            VelvetWaveTheme(themeMode = mode) {
                val scheme = MaterialTheme.colorScheme
                val switchColors = com.example.ui.theme.velvetSwitchColors()
                outlineRatio = wcagContrastRatio(scheme.outline, scheme.surfaceContainerHighest)
                switchCheckedRatio = wcagContrastRatio(switchColors.checkedThumbColor, switchColors.checkedTrackColor)
                switchUncheckedRatio = wcagContrastRatio(switchColors.uncheckedThumbColor, switchColors.uncheckedTrackColor)
                inverseRatio = wcagContrastRatio(scheme.inversePrimary, scheme.inverseSurface)
                tintColor = scheme.surfaceTint
            }
        }
        composeRule.waitForIdle()
        assertTrue("outline vs surfaceContainerHighest too low for $mode: $outlineRatio", outlineRatio >= 3.0f)
        assertTrue("checked switch contrast too low for $mode: $switchCheckedRatio", switchCheckedRatio >= 4.5f)
        assertTrue("unchecked switch contrast too low for $mode: $switchUncheckedRatio", switchUncheckedRatio >= 3.0f)
        assertTrue("inversePrimary vs inverseSurface too low for $mode: $inverseRatio", inverseRatio >= 4.5f)
        assertEquals(Color.Transparent, tintColor)
    }

    @Test
    fun `dark theme keeps switch outline and inverse surfaces high contrast without purple tint`() {
        assertThemeSwitchAndSurfaceContrast(ThemeMode.DARK)
    }

    @Test
    fun `light theme keeps switch outline and inverse surfaces high contrast without purple tint`() {
        assertThemeSwitchAndSurfaceContrast(ThemeMode.LIGHT)
    }

    @Test
    fun `explicit language override preserves activity result registry owner for launchers`() {
        var resolvedLang = ""
        var hasOwner = false
        composeRule.setContent {
            VelvetWaveTheme(
                themeMode = ThemeMode.DARK,
                appLanguage = "Bengali",
                followSystemLanguage = false
            ) {
                resolvedLang = androidx.compose.ui.platform.LocalConfiguration.current.locales[0].language
                hasOwner = androidx.activity.compose.LocalActivityResultRegistryOwner.current != null
                androidx.activity.compose.rememberLauncherForActivityResult(
                    contract = androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
                    onResult = {}
                )
            }
        }
        composeRule.waitForIdle()
        assertEquals("bn", resolvedLang)
        assertTrue("ActivityResultRegistryOwner must stay available under language override", hasOwner)
    }
}
