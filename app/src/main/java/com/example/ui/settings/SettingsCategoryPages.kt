package com.example.ui.settings

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.player.MediaNotificationManager
import com.example.player.ReplayGainScanState
import com.example.data.local.EqPresetEntity
import com.example.data.model.AudioOutputDeviceInfo
import com.example.data.model.EqualizerState
import com.example.data.model.SignalPathInfo
import com.example.data.model.ThemeMode
import com.example.settings.AppStartBehavior
import com.example.settings.AudioFocusBehavior
import com.example.settings.CardShapeStyle
import com.example.settings.FontPreference
import com.example.settings.InterfaceDensity
import com.example.settings.LibraryViewStyle
import com.example.settings.NavigationLayoutPref
import com.example.settings.PlaylistStartBehavior
import com.example.settings.ReplayGainMode
import com.example.settings.SettingsCategoryId
import com.example.settings.UserSettings
import com.example.ui.theme.LocalVelvetMotion
import java.util.Locale
import kotlin.math.roundToInt

@Composable
private fun SettingsConditionalBlock(
    visible: Boolean,
    content: @Composable () -> Unit
) {
    val motion = LocalVelvetMotion.current
    if (motion.isLowEndDevice || motion.isReduced || motion.disableAnimations) {
        if (visible) content()
    } else {
        AnimatedVisibility(
            visible = visible,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            content()
        }
    }
}

@Composable
fun GeneralCategoryPage(
    settings: UserSettings,
    highlightedSettingId: String?,
    onUpdate: ((UserSettings) -> UserSettings) -> Unit,
    onRequestResetSection: (SettingsCategoryId) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(18.dp), modifier = Modifier.fillMaxWidth()) {
        SettingsSectionCard(
            title = "Language & Startup",
            density = settings.interfaceDensity,
            onResetSection = { onRequestResetSection(SettingsCategoryId.GENERAL) }
        ) {
            SettingsDropdownRow(
                settingId = "app_language",
                title = stringResource(R.string.setting_app_language_title),
                subtitle = stringResource(R.string.setting_app_language_subtitle),
                selectedLabel = if (settings.appLanguage.equals("Bengali", ignoreCase = true) || settings.appLanguage == "বাংলা") {
                    "বাংলা (Bengali)"
                } else {
                    "English"
                },
                options = listOf("English" to "English", "Bengali" to "বাংলা (Bengali)"),
                onSelect = { lang -> onUpdate { it.copy(appLanguage = lang, followSystemLanguage = false) } },
                highlightedSettingId = highlightedSettingId
            )
            SettingsSwitchRow(
                settingId = "follow_system_language",
                title = "Follow system language",
                subtitle = "Match your Android system language when available",
                checked = settings.followSystemLanguage,
                onCheckedChange = { v -> onUpdate { it.copy(followSystemLanguage = v) } },
                highlightedSettingId = highlightedSettingId
            )
            SettingsDropdownRow(
                settingId = "start_behavior",
                title = "Startup screen",
                subtitle = "Screen opened when VelvetWave starts",
                selectedLabel = settings.startBehavior.label,
                options = AppStartBehavior.entries.map { it to it.label },
                onSelect = { b -> onUpdate { it.copy(startBehavior = b) } },
                highlightedSettingId = highlightedSettingId
            )
            SettingsSwitchRow(
                settingId = "remember_last_screen",
                title = "Remember last visited screen",
                subtitle = "Reopen the last tab you used",
                checked = settings.rememberLastScreen,
                onCheckedChange = { v -> onUpdate { it.copy(rememberLastScreen = v) } },
                highlightedSettingId = highlightedSettingId
            )
        }

        SettingsSectionCard(title = "Session Behavior", density = settings.interfaceDensity) {
            SettingsSwitchRow(
                settingId = "restore_last_playback",
                title = "Restore last playback",
                subtitle = "Load your previous queue and position on startup",
                checked = settings.restorePreviousQueue,
                onCheckedChange = { v -> onUpdate { it.copy(restorePreviousQueue = v, resumeAfterRestart = v) } },
                highlightedSettingId = highlightedSettingId
            )
            SettingsSwitchRow(
                settingId = "keep_screen_on",
                title = "Keep screen on while playing",
                subtitle = "Keep the screen awake during playback",
                checked = settings.keepScreenOnWhilePlaying,
                onCheckedChange = { v -> onUpdate { it.copy(keepScreenOnWhilePlaying = v) } },
                highlightedSettingId = highlightedSettingId
            )
            SettingsSwitchRow(
                settingId = "confirm_before_exit",
                title = "Confirm before exit",
                subtitle = "Ask before closing while audio is playing",
                checked = settings.confirmBeforeExit,
                onCheckedChange = { v -> onUpdate { it.copy(confirmBeforeExit = v) } },
                highlightedSettingId = highlightedSettingId
            )
        }
    }
}

@Composable
fun PlaybackCategoryPage(
    settings: UserSettings,
    highlightedSettingId: String?,
    onUpdate: ((UserSettings) -> UserSettings) -> Unit,
    onRequestResetSection: (SettingsCategoryId) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(18.dp), modifier = Modifier.fillMaxWidth()) {
        SettingsSectionCard(
            title = "General Playback & Queue",
            density = settings.interfaceDensity,
            onResetSection = { onRequestResetSection(SettingsCategoryId.PLAYBACK) }
        ) {
            SettingsSwitchRow(
                settingId = "autoplay_selected",
                title = "Autoplay selected song",
                subtitle = "Begin playing immediately when tapping a song",
                checked = settings.autoplaySelectedSong,
                onCheckedChange = { v -> onUpdate { it.copy(autoplaySelectedSong = v) } },
                highlightedSettingId = highlightedSettingId
            )
            SettingsSwitchRow(
                settingId = "autoplay_next_track",
                title = "Automatically play next track",
                subtitle = "Continue seamlessly through Up Next queue",
                checked = settings.autoplayNextTrack,
                onCheckedChange = { v -> onUpdate { it.copy(autoplayNextTrack = v) } },
                highlightedSettingId = highlightedSettingId
            )
            SettingsSwitchRow(
                settingId = "remember_playback_pos",
                title = "Remember playback position",
                subtitle = "Persist track progress across restarts",
                checked = settings.rememberPlaybackPosition,
                onCheckedChange = { v -> onUpdate { it.copy(rememberPlaybackPosition = v) } },
                highlightedSettingId = highlightedSettingId
            )
            SettingsDropdownRow(
                settingId = "playlist_start_behavior",
                title = "Playlist start behavior",
                subtitle = "How playlist playback begins",
                selectedLabel = settings.playlistStartBehavior.label,
                options = PlaylistStartBehavior.entries.map { it to it.label },
                onSelect = { b -> onUpdate { it.copy(playlistStartBehavior = b) } },
                highlightedSettingId = highlightedSettingId
            )
            SettingsSwitchRow(
                settingId = "confirm_clear_queue",
                title = "Confirm before clearing queue",
                subtitle = "Ask before wiping the active Up Next list",
                checked = settings.confirmClearQueue,
                onCheckedChange = { v -> onUpdate { it.copy(confirmClearQueue = v) } },
                highlightedSettingId = highlightedSettingId
            )
            SettingsSwitchRow(
                settingId = "default_shuffle",
                title = "Default shuffle on",
                subtitle = "Start new queues shuffled",
                checked = settings.defaultShuffleOn,
                onCheckedChange = { v -> onUpdate { it.copy(defaultShuffleOn = v) } },
                highlightedSettingId = highlightedSettingId
            )
            SettingsSegmentedRow(
                settingId = "default_repeat_mode",
                title = "Default repeat mode",
                subtitle = "Initial repeat mode when opening the player",
                options = listOf("OFF" to "Off", "ALL" to "All", "ONE" to "One"),
                selected = settings.defaultRepeatModeName,
                onSelect = { m -> onUpdate { it.copy(defaultRepeatModeName = m) } },
                highlightedSettingId = highlightedSettingId
            )
        }

        SettingsSectionCard(title = "Transitions, Speed & Normalization", density = settings.interfaceDensity) {
            SettingsSwitchRow(
                settingId = "gapless_playback",
                title = "Gapless playback",
                subtitle = "Remove gaps between consecutive tracks",
                checked = settings.gaplessPlayback,
                onCheckedChange = { v -> onUpdate { it.copy(gaplessPlayback = v) } },
                highlightedSettingId = highlightedSettingId
            )
            SettingsSwitchRow(
                settingId = "crossfade_enabled",
                title = "Crossfade",
                subtitle = "Blend track transitions smoothly",
                checked = settings.crossfadeEnabled,
                onCheckedChange = { v ->
                    onUpdate {
                        it.copy(
                            crossfadeEnabled = v,
                            crossfadeSeconds = if (v && it.crossfadeSeconds == 0) 4 else if (!v) 0 else it.crossfadeSeconds
                        )
                    }
                },
                highlightedSettingId = highlightedSettingId
            )
            SettingsConditionalBlock(visible = settings.crossfadeEnabled) {
                SettingsSliderRow(
                    settingId = "crossfade_duration",
                    title = "Crossfade duration",
                    subtitle = "Blend overlap in seconds",
                    value = settings.crossfadeSeconds.toFloat(),
                    valueRange = 1f..12f,
                    steps = 10,
                    valueLabel = "${settings.crossfadeSeconds}s",
                    onValueChange = { s -> onUpdate { it.copy(crossfadeSeconds = s.roundToInt()) } },
                    highlightedSettingId = highlightedSettingId
                )
            }
            SettingsSwitchRow(
                settingId = "fade_in_enabled",
                title = "Fade-in on track transition",
                subtitle = "Gradually ramp volume on playback start",
                checked = settings.fadeInEnabled,
                onCheckedChange = { v -> onUpdate { it.copy(fadeInEnabled = v) } },
                highlightedSettingId = highlightedSettingId
            )
            SettingsConditionalBlock(visible = settings.fadeInEnabled || settings.fadeOutEnabled) {
                SettingsSliderRow(
                    settingId = "fade_duration",
                    title = "Fade duration",
                    subtitle = "Envelope ramp duration",
                    value = settings.fadeDurationSeconds.toFloat(),
                    valueRange = 1f..8f,
                    steps = 6,
                    valueLabel = "${settings.fadeDurationSeconds}s",
                    onValueChange = { s -> onUpdate { it.copy(fadeDurationSeconds = s.roundToInt()) } },
                    highlightedSettingId = highlightedSettingId
                )
            }
            SettingsSliderRow(
                settingId = "playback_speed",
                title = "Playback speed",
                subtitle = "Default speed multiplier (0.5x – 2.0x)",
                value = settings.playbackSpeed,
                valueRange = 0.5f..2.0f,
                valueLabel = String.format(Locale.getDefault(), "%.2fx", settings.playbackSpeed),
                onValueChange = { s -> onUpdate { it.copy(playbackSpeed = (s * 20f).roundToInt() / 20f) } },
                highlightedSettingId = highlightedSettingId
            )
            SettingsSwitchRow(
                settingId = "preserve_pitch",
                title = "Preserve musical pitch",
                subtitle = "Lock pitch to 1.0x when adjusting speed",
                checked = settings.preservePitch,
                onCheckedChange = { v -> onUpdate { it.copy(preservePitch = v) } },
                highlightedSettingId = highlightedSettingId
            )
            SettingsSwitchRow(
                settingId = "silence_skipping",
                title = "Silence skipping",
                subtitle = "Trim quiet pauses automatically",
                checked = settings.skipSilenceEnabled,
                onCheckedChange = { v -> onUpdate { it.copy(skipSilenceEnabled = v) } },
                highlightedSettingId = highlightedSettingId
            )
            SettingsDropdownRow(
                settingId = "replaygain_mode",
                title = "ReplayGain mode",
                subtitle = "Loudness leveling profile",
                selectedLabel = settings.replayGainMode.label,
                options = ReplayGainMode.entries.map { it to it.label },
                onSelect = { m -> onUpdate { it.copy(replayGainMode = m, loudnessNormalization = m != ReplayGainMode.OFF) } },
                highlightedSettingId = highlightedSettingId
            )
            SettingsSwitchRow(
                settingId = "volume_normalization",
                title = "Volume normalization",
                subtitle = "Balance volume across songs",
                checked = settings.loudnessNormalization,
                onCheckedChange = { v -> onUpdate { it.copy(loudnessNormalization = v) } },
                highlightedSettingId = highlightedSettingId
            )
            SettingsSliderRow(
                settingId = "sleep_timer_fade_out",
                title = "Sleep timer fade-out",
                subtitle = "Gradually soften audio before pausing (0s turns fade off)",
                value = settings.sleepTimerFadeOutSeconds.toFloat(),
                valueRange = 0f..30f,
                steps = 5,
                valueLabel = if (settings.sleepTimerFadeOutSeconds <= 0) "Off" else "${settings.sleepTimerFadeOutSeconds}s",
                onValueChange = { s -> onUpdate { it.copy(sleepTimerFadeOutSeconds = s.roundToInt()) } },
                highlightedSettingId = highlightedSettingId
            )
        }

        SettingsSectionCard(title = "Audio Interruptions & Headphones", density = settings.interfaceDensity) {
            SettingsSwitchRow(
                settingId = "pause_on_headphone_disconnect",
                title = "Pause when headphones disconnect",
                subtitle = "Pause automatically when headphones unplug",
                checked = settings.pauseOnHeadphoneDisconnect,
                onCheckedChange = { v -> onUpdate { it.copy(pauseOnHeadphoneDisconnect = v) } },
                highlightedSettingId = highlightedSettingId
            )
            SettingsSwitchRow(
                settingId = "resume_on_headphone_reconnect",
                title = "Resume when headphones reconnect",
                subtitle = "Off by default to prevent surprise playback",
                checked = settings.resumeOnHeadphoneReconnect,
                onCheckedChange = { v -> onUpdate { it.copy(resumeOnHeadphoneReconnect = v) } },
                highlightedSettingId = highlightedSettingId
            )
            SettingsDropdownRow(
                settingId = "other_app_audio_behavior",
                title = "Other app audio behavior",
                subtitle = "Pause or lower volume for calls and other apps",
                selectedLabel = settings.otherAppAudioBehavior.label,
                options = AudioFocusBehavior.entries.map { it to it.label },
                onSelect = { b -> onUpdate { it.copy(otherAppAudioBehavior = b) } },
                highlightedSettingId = highlightedSettingId
            )
        }
    }
}

@Composable
fun AudioOutputCategoryPage(
    settings: UserSettings,
    signalPath: SignalPathInfo?,
    outputDevices: List<AudioOutputDeviceInfo>,
    replayGainScanState: ReplayGainScanState = ReplayGainScanState(),
    onScanReplayGain: () -> Unit = {},
    highlightedSettingId: String?,
    onUpdate: ((UserSettings) -> UserSettings) -> Unit,
    onOpenDiagnostics: () -> Unit,
    onRequestResetSection: (SettingsCategoryId) -> Unit
) {
    val activeDevice = outputDevices.firstOrNull { it.isUsbOrWired } ?: outputDevices.firstOrNull { it.isWireless } ?: outputDevices.firstOrNull()
    val hasUsbDac = outputDevices.any { it.typeLabel.contains("USB", ignoreCase = true) }

    Column(verticalArrangement = Arrangement.spacedBy(18.dp), modifier = Modifier.fillMaxWidth()) {
        SettingsSectionCard(
            title = "Audio Device & Hardware Status",
            density = settings.interfaceDensity,
            onResetSection = { onRequestResetSection(SettingsCategoryId.AUDIO_OUTPUT) }
        ) {
            SettingsStatusRow(
                settingId = "current_output_device",
                title = "Current audio output device",
                subtitle = signalPath?.outputDeviceLabel ?: activeDevice?.name ?: "Device Speaker",
                statusLabel = if (activeDevice != null) "Connected" else "Speaker",
                isPositive = true,
                highlightedSettingId = highlightedSettingId
            )
            SettingsStatusRow(
                settingId = "usb_dac_output_support",
                title = "USB DAC & external routes",
                subtitle = if (hasUsbDac) "USB audio device connected" else "Managed by Android audio routing",
                statusLabel = if (hasUsbDac) "Connected" else "System",
                isPositive = hasUsbDac,
                isWarning = !hasUsbDac,
                highlightedSettingId = highlightedSettingId
            )
            SettingsStatusRow(
                settingId = "high_resolution_audio_status",
                title = "High-resolution audio status",
                subtitle = "Shows source format details alongside device output capabilities",
                statusLabel = if (settings.ecoHiFiMode) "Offload" else "Standard",
                isPositive = true,
                highlightedSettingId = highlightedSettingId
            )
            SettingsSwitchRow(
                settingId = "eco_hifi_mode",
                title = stringResource(R.string.settings_eco_hifi),
                subtitle = stringResource(R.string.settings_eco_hifi_desc),
                checked = settings.ecoHiFiMode,
                onCheckedChange = { v -> onUpdate { it.copy(ecoHiFiMode = v) } },
                highlightedSettingId = highlightedSettingId
            )
            SettingsConditionalBlock(visible = settings.ecoHiFiMode) {
                SettingsStatusRow(
                    settingId = "eco_active_savings_summary",
                    title = "Active Eco savings",
                    subtitle = "Audio offload enabled • EQ & ReplayGain bypassed • Single-deck playback • Reduced motion • 2s widget updates",
                    statusLabel = "Manual",
                    isPositive = true,
                    highlightedSettingId = highlightedSettingId
                )
                SettingsSwitchRow(
                    settingId = "show_eco_badge_in_player",
                    title = "Show Eco indicator in player",
                    subtitle = "Display a single subtle Eco pill beside audio details when active",
                    checked = settings.showEcoBadgeInPlayer,
                    onCheckedChange = { v -> onUpdate { it.copy(showEcoBadgeInPlayer = v) } },
                    highlightedSettingId = highlightedSettingId
                )
            }
        }

        SettingsSectionCard(title = "Gain, Protection & Details", density = settings.interfaceDensity) {
            SettingsSliderRow(
                settingId = "output_gain",
                title = "Output preamp gain",
                subtitle = "Master volume trim (-6.0 to +6.0 dB)",
                value = settings.outputGainDb,
                valueRange = -6f..6f,
                valueLabel = String.format(Locale.getDefault(), "%+.1f dB", settings.outputGainDb),
                onValueChange = { g -> onUpdate { it.copy(outputGainDb = (g * 2f).roundToInt() / 2f) } },
                highlightedSettingId = highlightedSettingId
            )
            SettingsSwitchRow(
                settingId = "soft_clipping_protection",
                title = "Clipping protection",
                subtitle = "Prevents distortion when EQ and preamp are boosted",
                checked = settings.softClippingProtection,
                onCheckedChange = { v -> onUpdate { it.copy(softClippingProtection = v) } },
                highlightedSettingId = highlightedSettingId
            )
            SettingsActionRow(
                settingId = "replaygain_library_scan",
                title = "Scan ReplayGain tags",
                subtitle = replayGainScanState.lastSummary.ifBlank {
                    "Read ReplayGain & R128 loudness tags from local FLAC, MP3, and Ogg files"
                },
                icon = Icons.Filled.Tune,
                badge = if (replayGainScanState.isScanning) {
                    "${replayGainScanState.scannedCount}/${replayGainScanState.totalCount}"
                } else if (replayGainScanState.taggedCount > 0) {
                    "${replayGainScanState.taggedCount} tagged"
                } else {
                    "Scan"
                },
                onClick = onScanReplayGain,
                highlightedSettingId = highlightedSettingId
            )
            SettingsActionRow(
                settingId = "audio_diagnostics_page",
                title = "Audio Details",
                subtitle = "View codec, sample rate, bit depth, channels, and output",
                icon = Icons.Filled.GraphicEq,
                badge = signalPath?.codec ?: "Inspect",
                onClick = onOpenDiagnostics,
                highlightedSettingId = highlightedSettingId
            )
        }
    }
}

@Composable
fun EqualizerCategoryPage(
    settings: UserSettings,
    eqState: EqualizerState,
    eqPresets: List<EqPresetEntity>,
    highlightedSettingId: String?,
    onUpdate: ((UserSettings) -> UserSettings) -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenDeviceProfiles: () -> Unit,
    onRequestResetSection: (SettingsCategoryId) -> Unit
) {
    val activePresetName = eqPresets.firstOrNull { it.id == eqState.activePresetId }?.name ?: "Custom"
    Column(verticalArrangement = Arrangement.spacedBy(18.dp), modifier = Modifier.fillMaxWidth()) {
        SettingsSectionCard(
            title = "Equalizer & Effects",
            density = settings.interfaceDensity,
            onResetSection = { onRequestResetSection(SettingsCategoryId.EQUALIZER_EFFECTS) }
        ) {
            SettingsSwitchRow(
                settingId = "equalizer_enabled",
                title = "Enable equalizer",
                subtitle = "Turn on the 5-band equalizer, bass boost, and spatializer",
                checked = settings.eqEnabled,
                onCheckedChange = { v -> onUpdate { it.copy(eqEnabled = v) } },
                highlightedSettingId = highlightedSettingId
            )
            SettingsActionRow(
                settingId = "equalizer_preset",
                title = "5-Band Equalizer & Presets",
                subtitle = "Preset: $activePresetName • Bass ${(eqState.bassBoostStrength / 10)}% • Spatial ${(eqState.virtualizerStrength / 10)}%",
                icon = Icons.Filled.Tune,
                badge = activePresetName,
                onClick = onOpenEqualizer,
                highlightedSettingId = highlightedSettingId
            )
            SettingsSliderRow(
                settingId = "loudness_enhancer",
                title = "Loudness boost",
                subtitle = "Extra gain for quiet recordings (0 – 10 dB)",
                value = settings.loudnessGainMb.toFloat(),
                valueRange = 0f..1000f,
                valueLabel = String.format(Locale.getDefault(), "+%.1f dB", settings.loudnessGainMb / 100f),
                onValueChange = { mb -> onUpdate { it.copy(loudnessGainMb = mb.roundToInt()) } },
                highlightedSettingId = highlightedSettingId
            )
        }

        SettingsSectionCard(title = "Device Profiles", density = settings.interfaceDensity) {
            SettingsSwitchRow(
                settingId = "device_specific_audio_profiles",
                title = "Auto-switch EQ by output device",
                subtitle = "Remember separate presets for Speaker, Wired, Bluetooth, and USB DAC",
                checked = settings.autoSwitchDeviceProfiles,
                onCheckedChange = { v -> onUpdate { it.copy(autoSwitchDeviceProfiles = v) } },
                highlightedSettingId = highlightedSettingId
            )
            SettingsActionRow(
                settingId = "manage_device_profiles",
                title = "Manage Device Profiles",
                subtitle = "${settings.deviceProfiles.size} ${if (settings.deviceProfiles.size == 1) "profile" else "profiles"} saved",
                icon = Icons.Filled.Headphones,
                onClick = onOpenDeviceProfiles,
                highlightedSettingId = highlightedSettingId
            )
        }
    }
}

@Composable
fun AppearanceCategoryPage(
    settings: UserSettings,
    highlightedSettingId: String?,
    onUpdate: ((UserSettings) -> UserSettings) -> Unit,
    onRequestResetSection: (SettingsCategoryId) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(18.dp), modifier = Modifier.fillMaxWidth()) {
        SettingsPreviewPanel(settings = settings)

        SettingsSectionCard(
            title = "Theme & Colors",
            density = settings.interfaceDensity,
            onResetSection = { onRequestResetSection(SettingsCategoryId.APPEARANCE) }
        ) {
            SettingsSegmentedRow(
                settingId = "theme_mode",
                title = "Theme",
                subtitle = "Studio Dark, Alabaster Light, or follow Android system",
                options = ThemeMode.entries.map { it to it.label },
                selected = settings.themeMode,
                onSelect = { m -> onUpdate { it.copy(themeMode = m) } },
                highlightedSettingId = highlightedSettingId
            )
            SettingsSwitchRow(
                settingId = "dynamic_color",
                title = "Material You Dynamic Color",
                subtitle = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) "Use Android 12+ wallpaper palette" else "Requires Android 12 or higher",
                checked = settings.dynamicColorEnabled,
                enabled = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
                onCheckedChange = { v -> onUpdate { it.copy(dynamicColorEnabled = v) } },
                highlightedSettingId = highlightedSettingId
            )
            SettingsColorAccentPickerRow(
                settingId = "custom_accent",
                selectedAccentArgb = settings.customAccentArgb,
                onSelectAccent = { c -> onUpdate { it.copy(customAccentArgb = c) } },
                highlightedSettingId = highlightedSettingId
            )
            SettingsSwitchRow(
                settingId = "widget_dynamic_colors",
                title = "Widget dynamic music colors",
                subtitle = "Tint the home-screen widget using the active album cover palette",
                checked = settings.widgetDynamicColors,
                onCheckedChange = { v -> onUpdate { it.copy(widgetDynamicColors = v) } },
                highlightedSettingId = highlightedSettingId
            )
        }

        SettingsSectionCard(title = "Interface Layout & Player Stage", density = settings.interfaceDensity) {
            SettingsSegmentedRow(
                settingId = "interface_density",
                title = "Interface density",
                subtitle = "Adjust spacing across lists and settings cards",
                options = InterfaceDensity.entries.map { it to it.label },
                selected = settings.interfaceDensity,
                onSelect = { d -> onUpdate { it.copy(interfaceDensity = d) } },
                highlightedSettingId = highlightedSettingId
            )
            SettingsSegmentedRow(
                settingId = "card_shape_style",
                title = "Card corner style",
                subtitle = "Rounded, Soft, or Crisp surface corners",
                options = CardShapeStyle.entries.map { it to it.label },
                selected = settings.cardShapeStyle,
                onSelect = { c -> onUpdate { it.copy(cardShapeStyle = c) } },
                highlightedSettingId = highlightedSettingId
            )
            SettingsDropdownRow(
                settingId = "navigation_layout_pref",
                title = "Navigation chrome preference",
                subtitle = "Choose adaptive bar or rail/sidebar behavior",
                selectedLabel = settings.navigationLayoutPref.label,
                options = NavigationLayoutPref.entries.map { it to it.label },
                onSelect = { p -> onUpdate { it.copy(navigationLayoutPref = p) } },
                highlightedSettingId = highlightedSettingId
            )
            SettingsDropdownRow(
                settingId = "library_view_style",
                title = "Preferred library layout",
                subtitle = "List, grid, or folder emphasis",
                selectedLabel = settings.libraryViewStyle.label,
                options = LibraryViewStyle.entries.map { it to it.label },
                onSelect = { s -> onUpdate { it.copy(libraryViewStyle = s) } },
                highlightedSettingId = highlightedSettingId
            )
            SettingsSwitchRow(
                settingId = "show_metadata_labels",
                title = "Show lossless format labels",
                subtitle = "Display codec, bit-depth & sample rate pills on track rows",
                checked = settings.showMetadataLabels,
                onCheckedChange = { v -> onUpdate { it.copy(showMetadataLabels = v) } },
                highlightedSettingId = highlightedSettingId
            )
            SettingsSwitchRow(
                settingId = "show_alphabet_index_rail",
                title = "Alphabetical A–Z index rail",
                subtitle = "Show the fast-scroll A–Z rail when browsing alphabetically",
                checked = settings.showAlphabetIndexRail,
                onCheckedChange = { v -> onUpdate { it.copy(showAlphabetIndexRail = v) } },
                highlightedSettingId = highlightedSettingId
            )
            SettingsSwitchRow(
                settingId = "library_quick_alpha_sort",
                title = "Quick A–Z sort chip in Library",
                subtitle = "Show a one-tap A–Z sort toggle in the Library header",
                checked = settings.libraryQuickAlphaSort,
                onCheckedChange = { v -> onUpdate { it.copy(libraryQuickAlphaSort = v) } },
                highlightedSettingId = highlightedSettingId
            )
            SettingsSwitchRow(
                settingId = "visualizer_enabled",
                title = "Now Playing spectrum visualizer",
                subtitle = "Real-time beat-synced spectrum bar on stage",
                checked = settings.visualizerEnabled,
                onCheckedChange = { v -> onUpdate { it.copy(visualizerEnabled = v) } },
                highlightedSettingId = highlightedSettingId
            )
            SettingsSwitchRow(
                settingId = "artwork_derived_bg",
                title = "Artwork-derived stage backdrop",
                subtitle = "Tint Now Playing gradient from active album cover",
                checked = settings.artworkDerivedBackground,
                onCheckedChange = { v -> onUpdate { it.copy(artworkDerivedBackground = v) } },
                highlightedSettingId = highlightedSettingId
            )
            SettingsSwitchRow(
                settingId = "fullscreen_artwork",
                title = "Tap artwork for fullscreen sleeve",
                subtitle = "Expand cover art to full screen on tap",
                checked = settings.fullscreenArtworkEnabled,
                onCheckedChange = { v -> onUpdate { it.copy(fullscreenArtworkEnabled = v) } },
                highlightedSettingId = highlightedSettingId
            )
        }

        SettingsSectionCard(title = "Typography, Motion & Contrast", density = settings.interfaceDensity) {
            SettingsDropdownRow(
                settingId = "font_preference",
                title = "Font style",
                subtitle = "Choose display, body, and accent fonts",
                selectedLabel = settings.fontPreference.label,
                options = FontPreference.entries.map { it to it.label },
                onSelect = { f -> onUpdate { it.copy(fontPreference = f) } },
                highlightedSettingId = highlightedSettingId
            )
            SettingsSwitchRow(
                settingId = "follow_system_font_scale",
                title = "Follow system font scale",
                subtitle = "Inherit Android accessibility text size",
                checked = settings.followSystemFontScale,
                onCheckedChange = { v -> onUpdate { it.copy(followSystemFontScale = v) } },
                highlightedSettingId = highlightedSettingId
            )
            SettingsConditionalBlock(visible = !settings.followSystemFontScale) {
                SettingsSliderRow(
                    settingId = "custom_text_scale",
                    title = "In-app text scale",
                    subtitle = "Scale VelvetWave text independently",
                    value = settings.customTextScale,
                    valueRange = 0.85f..1.35f,
                    valueLabel = "${(settings.customTextScale * 100).roundToInt()}%",
                    onValueChange = { s -> onUpdate { it.copy(customTextScale = (s * 20f).roundToInt() / 20f) } },
                    highlightedSettingId = highlightedSettingId
                )
            }
            SettingsSwitchRow(
                settingId = "reduce_motion",
                title = "Reduce motion",
                subtitle = "Shorten transitions and spring bounces",
                checked = settings.reduceMotion,
                onCheckedChange = { v -> onUpdate { it.copy(reduceMotion = v) } },
                highlightedSettingId = highlightedSettingId
            )
            SettingsSwitchRow(
                settingId = "disable_animations",
                title = "Disable theme animations",
                subtitle = "Snap color transitions immediately",
                checked = settings.disableAnimations,
                onCheckedChange = { v -> onUpdate { it.copy(disableAnimations = v) } },
                highlightedSettingId = highlightedSettingId
            )
            SettingsSwitchRow(
                settingId = "high_contrast",
                title = "High-contrast surfaces & borders",
                subtitle = "Maximize text contrast and card outlines",
                checked = settings.highContrastAppearance,
                onCheckedChange = { v -> onUpdate { it.copy(highContrastAppearance = v) } },
                highlightedSettingId = highlightedSettingId
            )
        }
    }
}

@Composable
fun ControlsShortcutsCategoryPage(
    settings: UserSettings,
    highlightedSettingId: String?,
    onUpdate: ((UserSettings) -> UserSettings) -> Unit,
    onPreviewHaptics: () -> Unit,
    onOpenShortcutEditor: () -> Unit,
    onRequestResetSection: (SettingsCategoryId) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(18.dp), modifier = Modifier.fillMaxWidth()) {
        SettingsSectionCard(
            title = "Touch, Gestures & Haptics",
            density = settings.interfaceDensity,
            onResetSection = { onRequestResetSection(SettingsCategoryId.CONTROLS_SHORTCUTS) }
        ) {
            SettingsSwitchRow(
                settingId = "haptics_enabled",
                title = "Track navigation haptics",
                subtitle = "Tactile feedback on swipe skips, scrubber milestones & EQ detents",
                checked = settings.hapticsEnabled,
                onCheckedChange = { v -> onUpdate { it.copy(hapticsEnabled = v) } },
                highlightedSettingId = highlightedSettingId
            )
            SettingsConditionalBlock(visible = settings.hapticsEnabled) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SettingsSliderRow(
                        settingId = "haptic_intensity",
                        title = "Haptic feedback intensity",
                        subtitle = "Scale pulse strength",
                        value = settings.hapticIntensity,
                        valueRange = 0.25f..1.0f,
                        valueLabel = "${(settings.hapticIntensity * 100).roundToInt()}%",
                        onValueChange = { v -> onUpdate { it.copy(hapticIntensity = v) } },
                        highlightedSettingId = highlightedSettingId
                    )
                    TextButton(
                        onClick = onPreviewHaptics,
                        modifier = Modifier.padding(start = 8.dp, bottom = 6.dp)
                    ) {
                        Text("Test Haptic Pulse")
                    }
                }
            }
            SettingsSwitchRow(
                settingId = "swipe_track_nav",
                title = "Swipe artwork for next / previous track",
                subtitle = "Drag album sleeve horizontally in Now Playing",
                checked = settings.swipeTrackNavigation,
                onCheckedChange = { v -> onUpdate { it.copy(swipeTrackNavigation = v) } },
                highlightedSettingId = highlightedSettingId
            )
            SettingsSwitchRow(
                settingId = "mini_player_swipe_skip",
                title = "Swipe mini-player to skip tracks",
                subtitle = "Swipe the bottom player bar left or right to change songs",
                checked = settings.miniPlayerSwipeSkip,
                onCheckedChange = { v -> onUpdate { it.copy(miniPlayerSwipeSkip = v) } },
                highlightedSettingId = highlightedSettingId
            )
            SettingsSwitchRow(
                settingId = "double_tap_play_pause",
                title = "Double-tap stage play/pause",
                subtitle = "Allow double-tap play/pause gesture on stage artwork",
                checked = settings.doubleTapPlayPause,
                onCheckedChange = { v -> onUpdate { it.copy(doubleTapPlayPause = v) } },
                highlightedSettingId = highlightedSettingId
            )
        }

        SettingsSectionCard(title = "Headphones, Keyboard & Pointer", density = settings.interfaceDensity) {
            SettingsSwitchRow(
                settingId = "bluetooth_media_buttons",
                title = "Bluetooth & wired media buttons",
                subtitle = "Handle MediaSession play/pause/skip keys from headsets",
                checked = settings.bluetoothMediaButtons,
                onCheckedChange = { v -> onUpdate { it.copy(bluetoothMediaButtons = v, wiredHeadsetControls = v) } },
                highlightedSettingId = highlightedSettingId
            )
            SettingsSwitchRow(
                settingId = "keyboard_shortcuts_enabled",
                title = "Hardware keyboard shortcuts",
                subtitle = "Enable Space, Ctrl+Left/Right, Ctrl+F, Ctrl+E, Ctrl+L, Ctrl+,",
                checked = settings.keyboardShortcutsEnabled,
                onCheckedChange = { v -> onUpdate { it.copy(keyboardShortcutsEnabled = v) } },
                highlightedSettingId = highlightedSettingId
            )
            SettingsActionRow(
                settingId = "keyboard_shortcut_editor",
                title = "View & Customize Keyboard Shortcuts",
                subtitle = "Play: ${settings.shortcuts.playPause} • Search: ${settings.shortcuts.search} • Settings: ${settings.shortcuts.openSettings}",
                icon = Icons.Filled.Keyboard,
                onClick = onOpenShortcutEditor,
                highlightedSettingId = highlightedSettingId
            )
            SettingsSwitchRow(
                settingId = "show_hover_info",
                title = "Hover highlights & tooltips",
                subtitle = "Desktop pointer hover feedback on large screens",
                checked = settings.showHoverInfo,
                onCheckedChange = { v -> onUpdate { it.copy(showHoverInfo = v) } },
                highlightedSettingId = highlightedSettingId
            )
        }
    }
}

@Composable
fun NotificationsBackgroundCategoryPage(
    settings: UserSettings,
    highlightedSettingId: String?,
    onUpdate: ((UserSettings) -> UserSettings) -> Unit,
    onRequestResetSection: (SettingsCategoryId) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var notifGranted by remember {
        mutableStateOf(MediaNotificationManager.hasNotificationPermission(context))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notifGranted = MediaNotificationManager.hasNotificationPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted -> notifGranted = granted || MediaNotificationManager.hasNotificationPermission(context) }
    )

    Column(verticalArrangement = Arrangement.spacedBy(18.dp), modifier = Modifier.fillMaxWidth()) {
        SettingsSectionCard(
            title = "Media Notification & System Permissions",
            density = settings.interfaceDensity,
            onResetSection = { onRequestResetSection(SettingsCategoryId.NOTIFICATIONS_BACKGROUND) }
        ) {
            SettingsStatusRow(
                settingId = "notification_permission_status",
                title = "Notification permission",
                subtitle = if (notifGranted) "Playback controls and lock screen artwork enabled" else "Allow notifications for lock screen and shade controls",
                statusLabel = if (notifGranted) "Allowed" else "Needed",
                isPositive = notifGranted,
                isWarning = !notifGranted,
                highlightedSettingId = highlightedSettingId
            )
            if (!notifGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                SettingsActionRow(
                    settingId = "request_notif_permission",
                    title = stringResource(R.string.notification_grant_permission),
                    subtitle = "Enable lock screen and notification playback controls",
                    icon = Icons.Filled.NotificationsActive,
                    onClick = {
                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    },
                    highlightedSettingId = highlightedSettingId
                )
            }
            SettingsActionRow(
                settingId = "open_system_notif_settings",
                title = "Android Notification Settings",
                subtitle = "Manage lock screen visibility in system settings",
                icon = Icons.Filled.NotificationsActive,
                onClick = {
                    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    } else {
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.fromParts("package", context.packageName, null)
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    }
                    runCatching { context.startActivity(intent) }
                },
                highlightedSettingId = highlightedSettingId
            )
            SettingsSwitchRow(
                settingId = "notification_album_artwork",
                title = "Show album artwork on lock screen",
                subtitle = "Display cover art in the notification and lock screen player",
                checked = settings.notificationAlbumArtwork,
                onCheckedChange = { v -> onUpdate { it.copy(notificationAlbumArtwork = v) } },
                highlightedSettingId = highlightedSettingId
            )
            SettingsSwitchRow(
                settingId = "notification_track_info",
                title = "Show song info on lock screen",
                subtitle = "Show title, artist, and album in system media controls",
                checked = settings.notificationTrackInfo,
                onCheckedChange = { v -> onUpdate { it.copy(notificationTrackInfo = v) } },
                highlightedSettingId = highlightedSettingId
            )
        }

        SettingsSectionCard(title = "Background Playback", density = settings.interfaceDensity) {
            SettingsSwitchRow(
                settingId = "continue_playing_minimized",
                title = "Continue playing in background",
                subtitle = "Keep music playing when you leave the app",
                checked = settings.continuePlayingMinimized,
                onCheckedChange = { v -> onUpdate { it.copy(continuePlayingMinimized = v) } },
                highlightedSettingId = highlightedSettingId
            )
            SettingsSwitchRow(
                settingId = "restore_after_recreation",
                title = "Restore session after restart",
                subtitle = "Reconnect playback and queue after system cleanup",
                checked = settings.restoreAfterProcessRecreation,
                onCheckedChange = { v -> onUpdate { it.copy(restoreAfterProcessRecreation = v) } },
                highlightedSettingId = highlightedSettingId
            )
            SettingsSwitchRow(
                settingId = "stop_when_queue_ends",
                title = "Stop when queue finishes",
                subtitle = "Pause cleanly after the last song finishes",
                checked = settings.stopWhenQueueEnds,
                onCheckedChange = { v -> onUpdate { it.copy(stopWhenQueueEnds = v) } },
                highlightedSettingId = highlightedSettingId
            )
        }
    }
}
