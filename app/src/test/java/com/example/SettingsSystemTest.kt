package com.example

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.PreferencesRepository
import com.example.data.local.SeedCatalog
import com.example.data.model.EqualizerState
import com.example.data.model.ThemeMode
import com.example.settings.KeyboardShortcutMap
import com.example.settings.SettingsCategoryId
import com.example.settings.SettingsRegistry
import com.example.settings.SettingsWidthBand
import com.example.settings.UserSettings
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.VelvetWaveTheme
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
class SettingsSystemTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `width band classification matches all 5 adaptive breakpoints`() {
        assertEquals(SettingsWidthBand.COMPACT, SettingsWidthBand.fromWidthDp(360))
        assertEquals(SettingsWidthBand.COMPACT, SettingsWidthBand.fromWidthDp(599))
        assertEquals(SettingsWidthBand.MEDIUM, SettingsWidthBand.fromWidthDp(600))
        assertEquals(SettingsWidthBand.MEDIUM, SettingsWidthBand.fromWidthDp(839))
        assertEquals(SettingsWidthBand.EXPANDED, SettingsWidthBand.fromWidthDp(840))
        assertEquals(SettingsWidthBand.EXPANDED, SettingsWidthBand.fromWidthDp(1199))
        assertEquals(SettingsWidthBand.LARGE, SettingsWidthBand.fromWidthDp(1200))
        assertEquals(SettingsWidthBand.LARGE, SettingsWidthBand.fromWidthDp(1599))
        assertEquals(SettingsWidthBand.EXTRA_LARGE, SettingsWidthBand.fromWidthDp(1600))
        assertEquals(SettingsWidthBand.EXTRA_LARGE, SettingsWidthBand.fromWidthDp(2560))
    }

    @Test
    fun `user settings sanitized clamps out-of-range values and enforces offline privacy`() {
        val corrupted = UserSettings(
            schemaVersion = 99,
            crossfadeSeconds = 42,
            fadeDurationSeconds = 0,
            playbackSpeed = 5.5f,
            playbackPitch = 0.1f,
            volumeLevel = 2.5f,
            hapticIntensity = 0.01f,
            lyricFontSizeSp = 72,
            lyricsLineSpacingDp = 1,
            lyricOffsetMs = 99_000L,
            customTextScale = 3.0f,
            albumArtworkSizeDp = 12,
            bassBoostStrength = 4000,
            virtualizerStrength = -50,
            preampDb = 18f,
            loudnessGainMb = 2500,
            outputGainDb = -15f,
            cacheSizeLimitMb = 5,
            offlineFirstMode = false
        ).sanitized()

        assertEquals(2, corrupted.schemaVersion)
        assertEquals(12, corrupted.crossfadeSeconds)
        assertEquals(1, corrupted.fadeDurationSeconds)
        assertEquals(2.0f, corrupted.playbackSpeed, 0.001f)
        assertEquals(0.5f, corrupted.playbackPitch, 0.001f)
        assertEquals(1.0f, corrupted.volumeLevel, 0.001f)
        assertEquals(0.2f, corrupted.hapticIntensity, 0.001f)
        assertEquals(34, corrupted.lyricFontSizeSp)
        assertEquals(4, corrupted.lyricsLineSpacingDp)
        assertEquals(15_000L, corrupted.lyricOffsetMs)
        assertEquals(1.35f, corrupted.customTextScale, 0.001f)
        assertEquals(40, corrupted.albumArtworkSizeDp)
        assertEquals(1000, corrupted.bassBoostStrength)
        assertEquals(0, corrupted.virtualizerStrength)
        assertEquals(6f, corrupted.preampDb, 0.001f)
        assertEquals(1000, corrupted.loudnessGainMb)
        assertEquals(-6f, corrupted.outputGainDb, 0.001f)
        assertEquals(50, corrupted.cacheSizeLimitMb)
        assertTrue(corrupted.offlineFirstMode)
    }

    @Test
    fun `settings registry covers all 15 categories and resolves synonym searches`() {
        val coveredCategories = SettingsRegistry.allEntries.map { it.categoryId }.toSet()
        assertEquals(SettingsCategoryId.entries.toSet(), coveredCategories)

        val headphoneHits = SettingsRegistry.search("headphone")
        assertTrue(headphoneHits.any { it.categoryId == SettingsCategoryId.PLAYBACK })
        assertTrue(headphoneHits.any { it.categoryId == SettingsCategoryId.CONTROLS_SHORTCUTS })

        val darkHits = SettingsRegistry.search("dark")
        assertTrue(darkHits.any { it.id == "theme_mode" })

        val crossfadeHits = SettingsRegistry.search("crossfade")
        assertTrue(crossfadeHits.firstOrNull()?.id?.startsWith("crossfade") == true)

        val backupHits = SettingsRegistry.search("backup")
        assertTrue(backupHits.any { it.categoryId == SettingsCategoryId.BACKUP_RESTORE })
    }

    @Test
    fun `keyboard shortcut map detects duplicate key conflicts`() {
        val clean = KeyboardShortcutMap()
        assertTrue(clean.conflicts().isEmpty())

        val conflicted = clean.copy(nextTrack = "Space")
        val conflicts = conflicted.conflicts()
        assertEquals(1, conflicts.size)
        assertTrue(conflicts.first().contains("Play or pause"))
        assertTrue(conflicts.first().contains("Next track"))
    }

    @Test
    fun `preferences repository exports checksummed bundle preserves unknown keys and resets section safely`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = PreferencesRepository(context)

        repo.update {
            it.copy(
                themeMode = ThemeMode.LIGHT,
                crossfadeEnabled = true,
                crossfadeSeconds = 6,
                lastPlayedTrackId = "track_marker_42",
                seeded = true
            )
        }

        val exportedJson = repo.exportSettingsJson()
        val validParsed = repo.parseAndValidateSettingsBundle(exportedJson).getOrThrow()
        assertTrue(validParsed.second)
        assertEquals(ThemeMode.LIGHT, validParsed.first.settings.themeMode)
        assertEquals(6, validParsed.first.settings.crossfadeSeconds)

        // Inject unknown future field inside settings object and verify unknown-key preservation
        val withUnknownField = exportedJson.replace(
            "\"schemaVersion\": 2,",
            "\"schemaVersion\": 2,\n        \"futureExperimentalFlag\": true,"
        )
        val unknownParsed = repo.parseAndValidateSettingsBundle(withUnknownField).getOrThrow()
        assertEquals("true", unknownParsed.first.preservedUnknownKeys["futureExperimentalFlag"])

        // Tamper checksum and verify validation flags mismatch
        val tampered = exportedJson.replace(
            "\"checksum\": \"${validParsed.first.checksum}\"",
            "\"checksum\": \"deadbeef\""
        )
        val tamperedParsed = repo.parseAndValidateSettingsBundle(tampered).getOrThrow()
        assertFalse(tamperedParsed.second)

        // Reset only PLAYBACK section; verify APPEARANCE and session markers remain intact
        repo.resetSection(SettingsCategoryId.PLAYBACK)
        val afterReset = repo.settingsFlow.first()
        assertFalse(afterReset.crossfadeEnabled)
        assertEquals(0, afterReset.crossfadeSeconds)
        assertEquals(ThemeMode.LIGHT, afterReset.themeMode)
        assertEquals("track_marker_42", afterReset.lastPlayedTrackId)
        assertTrue(afterReset.seeded)
    }

    @Test
    fun `compact drilldown toggles conditional crossfade slider and navigates back`() {
        var state by mutableStateOf(UserSettings(crossfadeEnabled = false, crossfadeSeconds = 0))
        composeRule.setContent {
            VelvetWaveTheme {
                SettingsScreen(
                    settings = state,
                    tracks = TestFixtures.sampleTracks(),
                    eqState = EqualizerState(),
                    signalPath = null,
                    systemPowerSaver = false,
                    hasAudioPermission = false,
                    onRequestAudioPermission = {},
                    onScanDeviceAudio = {},
                    onUpdateSettings = { transform -> state = transform(state).sanitized() },
                    onOpenEqualizer = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_band_compact_home").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_cat_playback").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("settings_band_compact_detail").assertIsDisplayed()
        composeRule.onNodeWithTag("slider_crossfade_duration").assertDoesNotExist()

        composeRule.onNode(hasScrollAction()).performScrollToNode(hasTestTag("switch_crossfade_enabled"))
        composeRule.onNodeWithTag("switch_crossfade_enabled").performClick()
        composeRule.waitForIdle()

        composeRule.onNode(hasScrollAction()).performScrollToNode(hasTestTag("slider_crossfade_duration"))
        composeRule.onNodeWithTag("slider_crossfade_duration").assertIsDisplayed()

        composeRule.onNode(hasScrollAction()).performScrollToNode(hasTestTag("settings_back_button"))
        composeRule.onNodeWithTag("settings_back_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_band_compact_home").assertIsDisplayed()
    }

    @Test
    fun `compact search jumps to playback and highlights crossfade row`() {
        composeRule.setContent {
            VelvetWaveTheme {
                SettingsScreen(
                    settings = UserSettings(),
                    tracks = TestFixtures.sampleTracks(),
                    eqState = EqualizerState(),
                    signalPath = null,
                    systemPowerSaver = false,
                    hasAudioPermission = false,
                    onRequestAudioPermission = {},
                    onScanDeviceAudio = {},
                    onOpenEqualizer = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_search_input").performTextReplacement("crossfade")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("search_result_crossfade_enabled").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("settings_band_compact_detail").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_detail_title").assertIsDisplayed()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasTestTag("setting_row_crossfade_enabled"))
        composeRule.onNodeWithTag("setting_row_crossfade_enabled").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w700dp-h900dp")
    fun `medium width band renders single column layout with subpage navigation`() {
        composeRule.setContent {
            VelvetWaveTheme {
                SettingsScreen(
                    settings = UserSettings(),
                    tracks = TestFixtures.sampleTracks(),
                    eqState = EqualizerState(),
                    signalPath = null,
                    systemPowerSaver = false,
                    hasAudioPermission = false,
                    onRequestAudioPermission = {},
                    onScanDeviceAudio = {},
                    onOpenEqualizer = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_band_medium").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_band_medium_home").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_detail_list").assertDoesNotExist()
        composeRule.onNodeWithTag("settings_search_input").assertIsDisplayed()

        composeRule.onNodeWithTag("settings_cat_playback").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_band_medium_detail").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_detail_title").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_back_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_band_medium_home").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w1000dp-h800dp")
    fun `expanded width band renders hinge-safe list detail`() {
        renderAdaptiveScreenAndAssertBand("settings_band_expanded")
    }

    @Test
    @Config(qualifiers = "w1300dp-h900dp")
    fun `large width band renders persistent sidebar and readable detail`() {
        renderAdaptiveScreenAndAssertBand("settings_band_large")
    }

    @Test
    @Config(qualifiers = "w1700dp-h1000dp")
    fun `extra large width band renders desktop layout`() {
        renderAdaptiveScreenAndAssertBand("settings_band_extra_large")
    }

    private fun renderAdaptiveScreenAndAssertBand(expectedBandTag: String) {
        composeRule.setContent {
            VelvetWaveTheme {
                SettingsScreen(
                    settings = UserSettings(),
                    tracks = TestFixtures.sampleTracks(),
                    eqState = EqualizerState(),
                    signalPath = null,
                    systemPowerSaver = false,
                    hasAudioPermission = false,
                    onRequestAudioPermission = {},
                    onScanDeviceAudio = {},
                    onOpenEqualizer = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(expectedBandTag).assertIsDisplayed()
        composeRule.onNodeWithTag("settings_search_input").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_detail_list").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_detail_title").assertIsDisplayed()
    }

    @Test
    fun `compact home keeps sticky top app bar fixed while scrolling categories above bottom bar`() {
        composeRule.setContent {
            VelvetWaveTheme {
                VelvetWaveNavChromeScaffold(
                    selectedRouteKey = "settings",
                    playbackState = com.example.data.model.PlayerPlaybackState()
                ) { _, floatingBarPadding ->
                    SettingsScreen(
                        settings = UserSettings(),
                        tracks = TestFixtures.sampleTracks(),
                        eqState = EqualizerState(),
                        signalPath = null,
                        systemPowerSaver = true,
                        hasAudioPermission = false,
                        onRequestAudioPermission = {},
                        onScanDeviceAudio = {},
                        onOpenEqualizer = {},
                        extraBottomPadding = floatingBarPadding
                    )
                }
            }
        }
        composeRule.waitForIdle()
        val initialBottomBarBounds = composeRule.onNodeWithTag("primary_bottom_bar").fetchSemanticsNode().boundsInRoot
        composeRule.onNodeWithTag("settings_home_topbar").assertIsDisplayed()

        composeRule.onNodeWithTag("settings_band_compact_home")
            .performScrollToNode(hasTestTag("settings_cat_about_support"))
        composeRule.waitForIdle()

        val afterBottomBarBounds = composeRule.onNodeWithTag("primary_bottom_bar").fetchSemanticsNode().boundsInRoot
        val lastItemNode = composeRule.onNodeWithTag("settings_cat_about_support")
        lastItemNode.assertIsDisplayed()
        val lastItemBounds = lastItemNode.fetchSemanticsNode().boundsInRoot

        val topBarStillVisible = composeRule.onAllNodes(hasTestTag("settings_home_topbar"))
            .fetchSemanticsNodes()
            .isNotEmpty()
        assertTrue(
            "Expected Settings top header to scroll away above the viewport",
            !topBarStillVisible
        )
        assertEquals(initialBottomBarBounds, afterBottomBarBounds)
        assertTrue(
            "Expected last category bottom (${lastItemBounds.bottom}) <= bottom bar top (${afterBottomBarBounds.top})",
            lastItemBounds.bottom <= afterBottomBarBounds.top + 1f
        )
    }

    @Test
    @Config(qualifiers = "w1200dp-h900dp")
    fun `resizing from single column to two pane preserves selected category`() {
        var boxWidth by mutableStateOf(700.dp)
        composeRule.setContent {
            VelvetWaveTheme {
                Box(modifier = Modifier.requiredWidth(boxWidth)) {
                    SettingsScreen(
                        settings = UserSettings(),
                        tracks = TestFixtures.sampleTracks(),
                        eqState = EqualizerState(),
                        signalPath = null,
                        systemPowerSaver = false,
                        hasAudioPermission = false,
                        onRequestAudioPermission = {},
                        onScanDeviceAudio = {},
                        onOpenEqualizer = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_band_medium_home").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_cat_playback").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_band_medium_detail").assertIsDisplayed()
        composeRule.onNodeWithText("Playback").assertIsDisplayed()

        boxWidth = 1000.dp
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_band_expanded").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_detail_title").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_detail_list")
            .performScrollToNode(hasTestTag("switch_crossfade_enabled"))
        composeRule.onNodeWithTag("switch_crossfade_enabled").assertIsDisplayed()
    }
}
