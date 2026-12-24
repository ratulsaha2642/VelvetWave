package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.media3.common.Metadata
import androidx.media3.extractor.metadata.vorbis.VorbisComment
import androidx.media3.extractor.metadata.id3.TextInformationFrame
import com.example.data.local.SeedCatalog
import com.example.data.local.TrackEntity
import com.example.data.model.EqualizerState
import com.example.data.model.PlayerPlaybackState
import com.example.player.DeviceProfileMatcher
import com.example.player.ReplayGainEngine
import com.example.settings.DeviceAudioProfile
import com.example.settings.ReplayGainMode
import com.example.settings.UserSettings
import com.example.ui.screens.EqualizerSheet
import com.example.ui.screens.NowPlayingSheet
import com.example.ui.theme.VelvetWaveTheme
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class AudiophileFeaturesTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `replay gain engine parses vorbis and id3 tags cleanly`() {
        val vorbisMeta = Metadata(
            VorbisComment("REPLAYGAIN_TRACK_GAIN", "-6.00 dB"),
            VorbisComment("REPLAYGAIN_ALBUM_GAIN", "-4.50 dB"),
            VorbisComment("REPLAYGAIN_TRACK_PEAK", "0.912")
        )
        val parsedVorbis = ReplayGainEngine.extractFromMedia3Metadata(vorbisMeta)
        assertNotNull(parsedVorbis)
        assertEquals(-6.0f, parsedVorbis!!.trackGainDb!!, 0.01f)
        assertEquals(-4.5f, parsedVorbis.albumGainDb!!, 0.01f)
        assertEquals(0.912f, parsedVorbis.peakLinear!!, 0.001f)

        val id3Meta = Metadata(
            TextInformationFrame("TXXX", "REPLAYGAIN_TRACK_GAIN", listOf("-3.2 dB")),
            TextInformationFrame("TXXX", "REPLAYGAIN_TRACK_PEAK", listOf("0.85"))
        )
        val parsedId3 = ReplayGainEngine.extractFromMedia3Metadata(id3Meta)
        assertNotNull(parsedId3)
        assertEquals(-3.2f, parsedId3!!.trackGainDb!!, 0.01f)
        assertEquals(0.85f, parsedId3.peakLinear!!, 0.01f)
    }

    @Test
    fun `replay gain applies track vs album gain, prevents clipping, falls back to 0 dB untagged, and bypasses in eco mode`() {
        val defaults = UserSettings()
        assertEquals(ReplayGainMode.TRACK, defaults.replayGainMode)
        assertTrue(defaults.autoSwitchDeviceProfiles)

        // Track gain (-6 dB => ~0.501x)
        val trackApplied = ReplayGainEngine.computeVolume(
            masterVolume = 1.0f,
            isMuted = false,
            replayGainMode = ReplayGainMode.TRACK,
            ecoHiFiMode = false,
            trackGainDb = -6.0f,
            albumGainDb = -3.0f,
            peakLinear = 0.9f
        )
        assertTrue(trackApplied.isActive)
        assertFalse(trackApplied.usedUntaggedFallback)
        assertEquals(0.501f, trackApplied.deckVolume, 0.02f)

        // Album mode selects album gain (-3 dB => ~0.708x)
        val albumApplied = ReplayGainEngine.computeVolume(
            masterVolume = 1.0f,
            isMuted = false,
            replayGainMode = ReplayGainMode.ALBUM,
            ecoHiFiMode = false,
            trackGainDb = -6.0f,
            albumGainDb = -3.0f,
            peakLinear = 0.8f
        )
        assertTrue(albumApplied.isActive)
        assertEquals(0.708f, albumApplied.deckVolume, 0.02f)

        // Positive gain capped by peak anti-clipping (peak = 0.9 => max gain = 1/0.9 ≈ +0.92 dB instead of +6.0 dB)
        val peakSafe = ReplayGainEngine.computeVolume(
            masterVolume = 0.8f,
            isMuted = false,
            replayGainMode = ReplayGainMode.TRACK,
            ecoHiFiMode = false,
            trackGainDb = 6.0f,
            albumGainDb = null,
            peakLinear = 0.9f
        )
        assertTrue(peakSafe.isActive)
        assertTrue(peakSafe.appliedDb < 1.0f)
        assertEquals(0.8f / 0.9f, peakSafe.deckVolume, 0.01f)

        // Untagged file falls back to 0 dB
        val untagged = ReplayGainEngine.computeVolume(
            masterVolume = 0.85f,
            isMuted = false,
            replayGainMode = ReplayGainMode.TRACK,
            ecoHiFiMode = false,
            trackGainDb = null,
            albumGainDb = null,
            peakLinear = null
        )
        assertFalse(untagged.isActive)
        assertTrue(untagged.usedUntaggedFallback)
        assertEquals(0.85f, untagged.deckVolume, 0.001f)
        assertEquals(0f, untagged.appliedDb, 0.001f)

        // Eco-HiFi mode bypasses ReplayGain cleanly
        val ecoBypassed = ReplayGainEngine.computeVolume(
            masterVolume = 0.9f,
            isMuted = false,
            replayGainMode = ReplayGainMode.TRACK,
            ecoHiFiMode = true,
            trackGainDb = -7.5f,
            albumGainDb = null,
            peakLinear = 0.9f
        )
        assertFalse(ecoBypassed.isActive)
        assertTrue(ecoBypassed.isBypassedForEco)
        assertEquals(0.9f, ecoBypassed.deckVolume, 0.001f)
    }

    @Test
    fun `device profile matcher prioritizes specific device key and name over broad route fallback`() {
        val deviceKey = DeviceProfileMatcher.buildDeviceKey("Sony WH-1000XM5 (Bluetooth)", "BLUETOOTH")
        val initialProfiles = UserSettings.defaultDeviceProfiles()

        // Falls back to broad BLUETOOTH route when no specific profile exists
        val fallbackResolved = DeviceProfileMatcher.resolveProfile(
            profiles = initialProfiles,
            activeDeviceKey = deviceKey,
            activeDeviceLabel = "Sony WH-1000XM5 (Bluetooth)",
            activeRouteKey = "BLUETOOTH"
        )
        assertNotNull(fallbackResolved)
        assertFalse(fallbackResolved!!.matchedSpecifically)
        assertEquals("BLUETOOTH", fallbackResolved.profile.routeKey)

        // Upsert specific profile for Sony WH-1000XM5
        val withSpecific = DeviceProfileMatcher.upsertSpecificDeviceProfile(
            existing = initialProfiles,
            deviceKey = deviceKey,
            deviceLabel = "Sony WH-1000XM5 (Bluetooth)",
            eqPresetId = "preset_velvet_warmth",
            bandLevelsMb = listOf(120, 60, 0, 80, 150),
            preampDb = -1.5f,
            bassBoostStrength = 350,
            virtualizerStrength = 180
        )

        val specificResolved = DeviceProfileMatcher.resolveProfile(
            profiles = withSpecific,
            activeDeviceKey = deviceKey,
            activeDeviceLabel = "Sony WH-1000XM5 (Bluetooth)",
            activeRouteKey = "BLUETOOTH"
        )
        assertNotNull(specificResolved)
        assertTrue(specificResolved!!.matchedSpecifically)
        assertEquals(listOf(120, 60, 0, 80, 150), DeviceProfileMatcher.parseBandsCsv(specificResolved.profile.customBandLevelsCsv))

        // Different Bluetooth headphones still use broad BLUETOOTH route fallback
        val otherKey = DeviceProfileMatcher.buildDeviceKey("Pixel Buds Pro (Bluetooth)", "BLUETOOTH")
        val otherResolved = DeviceProfileMatcher.resolveProfile(
            profiles = withSpecific,
            activeDeviceKey = otherKey,
            activeDeviceLabel = "Pixel Buds Pro (Bluetooth)",
            activeRouteKey = "BLUETOOTH"
        )
        assertNotNull(otherResolved)
        assertFalse(otherResolved!!.matchedSpecifically)
        assertEquals("BLUETOOTH", otherResolved.profile.routeKey)

        // Removing specific profile leaves broad fallback intact
        val afterRemove = DeviceProfileMatcher.removeSpecificDeviceProfile(withSpecific, deviceKey)
        assertTrue(afterRemove.any { it.routeKey == "BLUETOOTH" })
        val postRemove = DeviceProfileMatcher.resolveProfile(
            profiles = afterRemove,
            activeDeviceKey = deviceKey,
            activeDeviceLabel = "Sony WH-1000XM5 (Bluetooth)",
            activeRouteKey = "BLUETOOTH"
        )
        assertFalse(postRemove!!.matchedSpecifically)
        assertEquals("BLUETOOTH", postRemove.profile.routeKey)
    }

    @Test
    fun `now playing renders 4-pill quick toggle strip and moves ratings into track menu`() {
        val tracks = TestFixtures.sampleTracks()
        var cycledRg = false
        var ratedStars = 0
        composeRule.setContent {
            VelvetWaveTheme {
                NowPlayingSheet(
                    playbackState = PlayerPlaybackState(
                        currentTrack = tracks.first(),
                        queue = tracks,
                        isPlaying = true,
                        durationMs = 45_000L,
                        positionMs = 10_000L,
                        replayGainMode = ReplayGainMode.TRACK,
                        replayGainAppliedDb = -4.2f,
                        replayGainActive = true
                    ),
                    lyrics = emptyList(),
                    signalPath = null,
                    ecoMode = false,
                    eqEnabled = true,
                    activeEqPresetLabel = "Velvet Warmth",
                    onDismiss = {},
                    onTogglePlayPause = {},
                    onSkipNext = {},
                    onSkipPrevious = {},
                    onSeekTo = { _, _ -> },
                    onToggleShuffle = {},
                    onCycleRepeat = {},
                    onToggleFavorite = {},
                    onSetRating = { _, stars -> ratedStars = stars },
                    onPlayQueueItem = {},
                    onOpenEqualizer = {},
                    onCycleReplayGain = { cycledRg = true },
                    onOpenLyricCardStudio = { _, _ -> },
                    onImportLrcUri = { _, _ -> },
                    onHapticTick = {}
                )
            }
        }

        // Verify clean 4-pill control strip on stage
        composeRule.onNodeWithTag("np_quick_actions_row").assertIsDisplayed()
        composeRule.onNodeWithTag("np_pill_eq").assertIsDisplayed()
        composeRule.onNodeWithTag("np_pill_replaygain").assertIsDisplayed()
        composeRule.onNodeWithTag("np_pill_speed").assertIsDisplayed()
        composeRule.onNodeWithTag("np_sleep_timer_chip").assertIsDisplayed()

        // Tap ReplayGain pill
        composeRule.onNodeWithTag("np_pill_replaygain").performClick()
        assertTrue(cycledRg)

        // Open Track Menu and tap 4-star rating
        composeRule.onNodeWithTag("np_track_menu_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("np_track_menu_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("np_menu_ab_loop").assertIsDisplayed()
        composeRule.onNodeWithTag("np_rate_star_4").performClick()
        assertEquals(4, ratedStars)
    }

    @Test
    fun `equalizer sheet renders device profile card with save and reset controls`() {
        val presets = SeedCatalog.initialEqPresets()
        val dacKey = DeviceProfileMatcher.buildDeviceKey("FiiO KA13 USB DAC (USB DAC)", "USB_DAC")
        val profiles = DeviceProfileMatcher.upsertSpecificDeviceProfile(
            existing = UserSettings.defaultDeviceProfiles(),
            deviceKey = dacKey,
            deviceLabel = "FiiO KA13 USB DAC (USB DAC)",
            eqPresetId = "preset_flat",
            bandLevelsMb = listOf(0, 0, 0, 0, 0),
            preampDb = 0f,
            bassBoostStrength = 0,
            virtualizerStrength = 0
        )
        var saved = false
        var removed = false

        composeRule.setContent {
            VelvetWaveTheme {
                EqualizerSheet(
                    eqState = EqualizerState(),
                    presets = presets,
                    activeDeviceKey = dacKey,
                    activeDeviceLabel = "FiiO KA13 USB DAC (USB DAC)",
                    activeRouteKey = "USB_DAC",
                    deviceProfiles = profiles,
                    autoSwitchDeviceProfiles = true,
                    ecoMode = false,
                    onDismiss = {},
                    onSetEnabled = {},
                    onSetBandLevel = { _, _, _ -> },
                    onSetBassBoost = {},
                    onSetVirtualizer = {},
                    onSetPreamp = {},
                    onSelectPreset = {},
                    onResetToFlat = {},
                    onSaveCustomPreset = {},
                    onDeleteCustomPreset = {},
                    onSaveDeviceProfile = { saved = true },
                    onRemoveDeviceProfile = { removed = true }
                )
            }
        }

        composeRule.onNodeWithTag("eq_device_profile_card").assertIsDisplayed()
        composeRule.onNodeWithText("FiiO KA13 USB DAC (USB DAC)").assertIsDisplayed()
        composeRule.onNodeWithTag("eq_save_device_profile_button").performClick()
        assertTrue(saved)
        composeRule.onNodeWithTag("eq_remove_device_profile_button").performClick()
        assertTrue(removed)
    }
}
