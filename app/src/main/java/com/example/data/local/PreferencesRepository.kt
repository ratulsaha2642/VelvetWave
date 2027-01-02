package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.BuildConfig
import com.example.data.model.LibrarySortOption
import com.example.data.model.ThemeMode
import com.example.settings.ScanHistoryRecord
import com.example.settings.SettingsCategoryId
import com.example.settings.SettingsExportBundle
import com.example.settings.UserSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import java.io.IOException
import java.security.MessageDigest

private val Context.velvetDataStore: DataStore<Preferences> by preferencesDataStore(name = "velvetwave_prefs")

class PreferencesRepository(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }

    private val prettyJson = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    private object Keys {
        // Version 2 unified JSON payload + future-key preservation
        val SETTINGS_JSON_V2 = stringPreferencesKey("settings_json_v2")
        val PRESERVED_UNKNOWN_JSON = stringPreferencesKey("settings_unknown_v2")
        val SCAN_HISTORY_JSON = stringPreferencesKey("scan_history_json_v1")
        val ECO_OPT_IN_MIGRATED_V1 = booleanPreferencesKey("eco_opt_in_migrated_v1")

        // Legacy v1 keys for seamless migration
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ECO_HIFI_MODE = booleanPreferencesKey("eco_hifi_mode")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val HAPTIC_INTENSITY = floatPreferencesKey("haptic_intensity")
        val EQ_ENABLED = booleanPreferencesKey("eq_enabled")
        val ACTIVE_EQ_PRESET_ID = stringPreferencesKey("active_eq_preset_id")
        val CUSTOM_BAND_LEVELS_CSV = stringPreferencesKey("custom_band_levels_csv")
        val BASS_BOOST_STRENGTH = intPreferencesKey("bass_boost_strength")
        val VIRTUALIZER_STRENGTH = intPreferencesKey("virtualizer_strength")
        val PREAMP_DB = floatPreferencesKey("preamp_db")
        val LOUDNESS_GAIN_MB = intPreferencesKey("loudness_gain_mb")
        val PLAYBACK_SPEED = floatPreferencesKey("playback_speed")
        val PLAYBACK_PITCH = floatPreferencesKey("playback_pitch")
        val SKIP_SILENCE = booleanPreferencesKey("skip_silence_enabled")
        val CROSSFADE_SECONDS = intPreferencesKey("crossfade_seconds")
        val VOLUME_LEVEL = floatPreferencesKey("volume_level")
        val IS_MUTED = booleanPreferencesKey("is_muted")
        val LOUDNESS_NORM = booleanPreferencesKey("loudness_normalization")
        val LYRIC_FONT_SP = intPreferencesKey("lyric_font_sp")
        val LYRIC_OFFSET_MS = longPreferencesKey("lyric_offset_ms")
        val VISUALIZER_ENABLED = booleanPreferencesKey("visualizer_enabled")
        val STATS_TRACKING = booleanPreferencesKey("stats_tracking_enabled")
        val SORT_OPTION = stringPreferencesKey("library_sort_option")
        val SORT_ASCENDING = booleanPreferencesKey("library_sort_ascending")
        val EXCLUDED_FOLDERS = stringPreferencesKey("excluded_folders_csv")
        val RECENT_SEARCHES = stringPreferencesKey("recent_searches_csv")
        val LAST_PLAYED_TRACK_ID = stringPreferencesKey("last_played_track_id")
        val LAST_POSITION_MS = longPreferencesKey("last_position_ms")
        val SEEDED = booleanPreferencesKey("catalog_seeded_v1")
        val SMART_SEEDED = booleanPreferencesKey("smart_playlists_seeded_v1")
    }

    val settingsFlow: Flow<UserSettings> = context.velvetDataStore.data
        .catch { err ->
            if (err is IOException) emit(emptyPreferences()) else throw err
        }
        .map { prefs -> decodeSettings(prefs) }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)

    val scanHistoryFlow: Flow<List<ScanHistoryRecord>> = context.velvetDataStore.data
        .catch { err ->
            if (err is IOException) emit(emptyPreferences()) else throw err
        }
        .map { prefs ->
            val raw = prefs[Keys.SCAN_HISTORY_JSON] ?: return@map emptyList()
            runCatching { json.decodeFromString<List<ScanHistoryRecord>>(raw) }.getOrDefault(emptyList())
        }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)

    private fun decodeSettings(prefs: Preferences): UserSettings {
        val ecoMigrated = prefs[Keys.ECO_OPT_IN_MIGRATED_V1] == true
        val rawV2 = prefs[Keys.SETTINGS_JSON_V2]
        if (!rawV2.isNullOrBlank()) {
            val decoded = runCatching { json.decodeFromString<UserSettings>(rawV2) }.getOrNull()
            if (decoded != null) {
                val withHome = if (!decoded.homeSectionsInitialized && decoded.hiddenHomeSections.isEmpty()) {
                    decoded.copy(
                        hiddenHomeSections = com.example.home.HomeSectionId.defaultHiddenSections(),
                        homeSectionsInitialized = true
                    )
                } else {
                    decoded.copy(homeSectionsInitialized = true)
                }
                // One-time reset of any legacy persisted ecoHiFiMode = true from earlier builds.
                // Once the user manually toggles Eco Mode, ECO_OPT_IN_MIGRATED_V1 is set to true.
                val migrated = if (!ecoMigrated && withHome.ecoHiFiMode) {
                    withHome.copy(ecoHiFiMode = false, showEcoBadgeInPlayer = false)
                } else {
                    withHome
                }
                val primTrackId = prefs[Keys.LAST_PLAYED_TRACK_ID]
                val primPosMs = prefs[Keys.LAST_POSITION_MS]
                val withPlayback = if (primTrackId != null || primPosMs != null) {
                    migrated.copy(
                        lastPlayedTrackId = primTrackId ?: migrated.lastPlayedTrackId,
                        lastPositionMs = primPosMs ?: migrated.lastPositionMs
                    )
                } else {
                    migrated
                }
                return withPlayback.sanitized()
            }
        }
        return migrateFromV1(prefs).sanitized()
    }

    private fun migrateFromV1(prefs: Preferences): UserSettings {
        val themeStr = prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.name
        val themeMode = runCatching { ThemeMode.valueOf(themeStr) }.getOrDefault(ThemeMode.DARK)
        val sortStr = prefs[Keys.SORT_OPTION] ?: LibrarySortOption.ADDED_DESC.name
        val sortOpt = runCatching { LibrarySortOption.valueOf(sortStr) }.getOrDefault(LibrarySortOption.ADDED_DESC)
        val xfadeSec = prefs[Keys.CROSSFADE_SECONDS] ?: 0
        return UserSettings(
            schemaVersion = 2,
            themeMode = themeMode,
            ecoHiFiMode = false,
            showEcoBadgeInPlayer = false,
            hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
            hapticIntensity = prefs[Keys.HAPTIC_INTENSITY] ?: 0.85f,
            eqEnabled = prefs[Keys.EQ_ENABLED] ?: true,
            activeEqPresetId = prefs[Keys.ACTIVE_EQ_PRESET_ID] ?: "preset_velvet_warmth",
            customBandLevelsCsv = prefs[Keys.CUSTOM_BAND_LEVELS_CSV] ?: "280,150,-40,120,220",
            bassBoostStrength = prefs[Keys.BASS_BOOST_STRENGTH] ?: 200,
            virtualizerStrength = prefs[Keys.VIRTUALIZER_STRENGTH] ?: 140,
            preampDb = prefs[Keys.PREAMP_DB] ?: 0f,
            loudnessGainMb = prefs[Keys.LOUDNESS_GAIN_MB] ?: 0,
            playbackSpeed = prefs[Keys.PLAYBACK_SPEED] ?: 1.0f,
            playbackPitch = prefs[Keys.PLAYBACK_PITCH] ?: 1.0f,
            skipSilenceEnabled = prefs[Keys.SKIP_SILENCE] ?: false,
            crossfadeEnabled = xfadeSec > 0,
            crossfadeSeconds = xfadeSec,
            volumeLevel = prefs[Keys.VOLUME_LEVEL] ?: 1.0f,
            isMuted = prefs[Keys.IS_MUTED] ?: false,
            loudnessNormalization = prefs[Keys.LOUDNESS_NORM] ?: false,
            lyricFontSizeSp = prefs[Keys.LYRIC_FONT_SP] ?: 22,
            lyricOffsetMs = prefs[Keys.LYRIC_OFFSET_MS] ?: 0L,
            visualizerEnabled = prefs[Keys.VISUALIZER_ENABLED] ?: true,
            statsTrackingEnabled = prefs[Keys.STATS_TRACKING] ?: true,
            sortOption = sortOpt,
            sortAscending = prefs[Keys.SORT_ASCENDING] ?: false,
            excludedFoldersCsv = prefs[Keys.EXCLUDED_FOLDERS] ?: "",
            recentSearchesCsv = prefs[Keys.RECENT_SEARCHES] ?: "",
            lastPlayedTrackId = prefs[Keys.LAST_PLAYED_TRACK_ID],
            lastPositionMs = prefs[Keys.LAST_POSITION_MS] ?: 0L,
            seeded = prefs[Keys.SEEDED] ?: false,
            smartSeeded = prefs[Keys.SMART_SEEDED] ?: false
        )
    }

    suspend fun update(transform: (UserSettings) -> UserSettings) {
        context.velvetDataStore.edit { prefs ->
            val current = decodeSettings(prefs)
            val updated = transform(current).sanitized()
            prefs[Keys.SETTINGS_JSON_V2] = json.encodeToString(updated)
            if (updated.lastPlayedTrackId != current.lastPlayedTrackId) {
                if (updated.lastPlayedTrackId != null) {
                    prefs[Keys.LAST_PLAYED_TRACK_ID] = updated.lastPlayedTrackId
                } else {
                    prefs.remove(Keys.LAST_PLAYED_TRACK_ID)
                }
            }
            if (updated.lastPositionMs != current.lastPositionMs) {
                prefs[Keys.LAST_POSITION_MS] = updated.lastPositionMs
            }
        }
    }

    suspend fun resetSection(categoryId: SettingsCategoryId) {
        val defaults = UserSettings()
        update { cur ->
            when (categoryId) {
                SettingsCategoryId.GENERAL -> cur.copy(
                    appLanguage = defaults.appLanguage,
                    followSystemLanguage = defaults.followSystemLanguage,
                    startBehavior = defaults.startBehavior,
                    rememberLastScreen = defaults.rememberLastScreen,
                    keepScreenOnWhilePlaying = defaults.keepScreenOnWhilePlaying,
                    confirmBeforeExit = defaults.confirmBeforeExit
                )
                SettingsCategoryId.PLAYBACK -> cur.copy(
                    autoplaySelectedSong = defaults.autoplaySelectedSong,
                    autoplayNextTrack = defaults.autoplayNextTrack,
                    rememberPlaybackPosition = defaults.rememberPlaybackPosition,
                    resumeAfterRestart = defaults.resumeAfterRestart,
                    restorePreviousQueue = defaults.restorePreviousQueue,
                    playlistStartBehavior = defaults.playlistStartBehavior,
                    confirmClearQueue = defaults.confirmClearQueue,
                    preventAccidentalChanges = defaults.preventAccidentalChanges,
                    defaultShuffleOn = defaults.defaultShuffleOn,
                    defaultRepeatModeName = defaults.defaultRepeatModeName,
                    shuffleAlbumsOnly = defaults.shuffleAlbumsOnly,
                    gaplessPlayback = defaults.gaplessPlayback,
                    crossfadeEnabled = defaults.crossfadeEnabled,
                    crossfadeSeconds = defaults.crossfadeSeconds,
                    fadeInEnabled = defaults.fadeInEnabled,
                    fadeOutEnabled = defaults.fadeOutEnabled,
                    fadeDurationSeconds = defaults.fadeDurationSeconds,
                    playbackSpeed = defaults.playbackSpeed,
                    playbackPitch = defaults.playbackPitch,
                    preservePitch = defaults.preservePitch,
                    skipSilenceEnabled = defaults.skipSilenceEnabled,
                    replayGainMode = defaults.replayGainMode,
                    loudnessNormalization = defaults.loudnessNormalization,
                    sleepTimerFadeOutSeconds = defaults.sleepTimerFadeOutSeconds,
                    pauseOnHeadphoneDisconnect = defaults.pauseOnHeadphoneDisconnect,
                    pauseOnBluetoothDisconnect = defaults.pauseOnBluetoothDisconnect,
                    resumeOnHeadphoneReconnect = defaults.resumeOnHeadphoneReconnect,
                    pauseDuringPhoneCall = defaults.pauseDuringPhoneCall,
                    resumeAfterPhoneCall = defaults.resumeAfterPhoneCall,
                    audioFocusDucking = defaults.audioFocusDucking,
                    otherAppAudioBehavior = defaults.otherAppAudioBehavior
                )
                SettingsCategoryId.AUDIO_OUTPUT -> cur.copy(
                    rememberPreferredOutput = defaults.rememberPreferredOutput,
                    outputGainDb = defaults.outputGainDb,
                    softClippingProtection = defaults.softClippingProtection,
                    ecoHiFiMode = defaults.ecoHiFiMode,
                    showEcoBadgeInPlayer = defaults.showEcoBadgeInPlayer
                )
                SettingsCategoryId.EQUALIZER_EFFECTS -> cur.copy(
                    eqEnabled = defaults.eqEnabled,
                    activeEqPresetId = defaults.activeEqPresetId,
                    customBandLevelsCsv = defaults.customBandLevelsCsv,
                    eqFine10BandMode = defaults.eqFine10BandMode,
                    eqTenBandLevelsCsv = defaults.eqTenBandLevelsCsv,
                    eqParametricQ = defaults.eqParametricQ,
                    bassBoostStrength = defaults.bassBoostStrength,
                    virtualizerStrength = defaults.virtualizerStrength,
                    preampDb = defaults.preampDb,
                    loudnessGainMb = defaults.loudnessGainMb,
                    autoSwitchDeviceProfiles = defaults.autoSwitchDeviceProfiles,
                    deviceProfiles = defaults.deviceProfiles
                )
                SettingsCategoryId.LIBRARY_SCANNING -> cur.copy(
                    includeSubfolders = defaults.includeSubfolders,
                    excludedExtensionsCsv = defaults.excludedExtensionsCsv,
                    automaticScanning = defaults.automaticScanning,
                    scanAtStartup = defaults.scanAtStartup,
                    backgroundScanning = defaults.backgroundScanning,
                    incrementalScanning = defaults.incrementalScanning,
                    scanHiddenFolders = defaults.scanHiddenFolders,
                    skipUnsupportedFiles = defaults.skipUnsupportedFiles,
                    duplicateDetection = defaults.duplicateDetection,
                    missingFileDetection = defaults.missingFileDetection
                )
                SettingsCategoryId.METADATA_ARTWORK -> cur.copy(
                    readEmbeddedTags = defaults.readEmbeddedTags,
                    preserveExistingTags = defaults.preserveExistingTags,
                    autoGroupArtistAlbum = defaults.autoGroupArtistAlbum,
                    filenameTemplate = defaults.filenameTemplate,
                    fileOrganizationTemplate = defaults.fileOrganizationTemplate,
                    extractEmbeddedArtwork = defaults.extractEmbeddedArtwork,
                    artworkThumbnailQuality = defaults.artworkThumbnailQuality,
                    artworkFitPreference = defaults.artworkFitPreference,
                    onlineArtworkLookup = defaults.onlineArtworkLookup
                )
                SettingsCategoryId.LYRICS -> cur.copy(
                    useEmbeddedLyrics = defaults.useEmbeddedLyrics,
                    loadExternalLrcFiles = defaults.loadExternalLrcFiles,
                    loadPlainTextLyrics = defaults.loadPlainTextLyrics,
                    searchMusicFolderForLyrics = defaults.searchMusicFolderForLyrics,
                    autoShowLyrics = defaults.autoShowLyrics,
                    highlightCurrentLyric = defaults.highlightCurrentLyric,
                    synchronizedScrolling = defaults.synchronizedScrolling,
                    lyricFontSizeSp = defaults.lyricFontSizeSp,
                    lyricsAlignment = defaults.lyricsAlignment,
                    lyricsLineSpacingDp = defaults.lyricsLineSpacingDp,
                    lyricOffsetMs = defaults.lyricOffsetMs
                )
                SettingsCategoryId.PLAYLISTS -> cur.copy(
                    defaultPlaylistSort = defaults.defaultPlaylistSort,
                    autosavePlaylistChanges = defaults.autosavePlaylistChanges,
                    smartPlaylistAutoUpdate = defaults.smartPlaylistAutoUpdate,
                    confirmPlaylistDeletion = defaults.confirmPlaylistDeletion,
                    playlistExportFormat = defaults.playlistExportFormat,
                    duplicateImportHandling = defaults.duplicateImportHandling
                )
                SettingsCategoryId.APPEARANCE -> cur.copy(
                    themeMode = defaults.themeMode,
                    dynamicColorEnabled = defaults.dynamicColorEnabled,
                    customAccentArgb = defaults.customAccentArgb,
                    navigationLayoutPref = defaults.navigationLayoutPref,
                    interfaceDensity = defaults.interfaceDensity,
                    cardShapeStyle = defaults.cardShapeStyle,
                    libraryViewStyle = defaults.libraryViewStyle,
                    albumArtworkSizeDp = defaults.albumArtworkSizeDp,
                    showMetadataLabels = defaults.showMetadataLabels,
                    showPlaybackBar = defaults.showPlaybackBar,
                    visualizerEnabled = defaults.visualizerEnabled,
                    artworkDerivedBackground = defaults.artworkDerivedBackground,
                    fullscreenArtworkEnabled = defaults.fullscreenArtworkEnabled,
                    followSystemFontScale = defaults.followSystemFontScale,
                    customTextScale = defaults.customTextScale,
                    fontPreference = defaults.fontPreference,
                    reduceMotion = defaults.reduceMotion,
                    disableAnimations = defaults.disableAnimations,
                    highContrastAppearance = defaults.highContrastAppearance,
                    widgetDynamicColors = defaults.widgetDynamicColors,
                    showAlphabetIndexRail = defaults.showAlphabetIndexRail,
                    libraryQuickAlphaSort = defaults.libraryQuickAlphaSort
                )
                SettingsCategoryId.CONTROLS_SHORTCUTS -> cur.copy(
                    hapticsEnabled = defaults.hapticsEnabled,
                    hapticIntensity = defaults.hapticIntensity,
                    swipeTrackNavigation = defaults.swipeTrackNavigation,
                    miniPlayerSwipeSkip = defaults.miniPlayerSwipeSkip,
                    swipePlayerDismiss = defaults.swipePlayerDismiss,
                    doubleTapPlayPause = defaults.doubleTapPlayPause,
                    bluetoothMediaButtons = defaults.bluetoothMediaButtons,
                    wiredHeadsetControls = defaults.wiredHeadsetControls,
                    keyboardShortcutsEnabled = defaults.keyboardShortcutsEnabled,
                    shortcuts = defaults.shortcuts,
                    mouseDoubleClickPlay = defaults.mouseDoubleClickPlay,
                    showHoverInfo = defaults.showHoverInfo
                )
                SettingsCategoryId.NOTIFICATIONS_BACKGROUND -> cur.copy(
                    notificationAlbumArtwork = defaults.notificationAlbumArtwork,
                    notificationTrackInfo = defaults.notificationTrackInfo,
                    continuePlayingMinimized = defaults.continuePlayingMinimized,
                    restoreAfterProcessRecreation = defaults.restoreAfterProcessRecreation,
                    stopWhenQueueEnds = defaults.stopWhenQueueEnds
                )
                SettingsCategoryId.STORAGE_CACHE -> cur.copy(
                    cacheSizeLimitMb = defaults.cacheSizeLimitMb,
                    autoCacheCleanup = defaults.autoCacheCleanup
                )
                SettingsCategoryId.PRIVACY_ACCESSIBILITY_ADVANCED -> cur.copy(
                    offlineFirstMode = true,
                    shareDiagnostics = false,
                    shareCrashReports = false,
                    usageAnalytics = false,
                    statsTrackingEnabled = defaults.statsTrackingEnabled,
                    debugLogLevel = defaults.debugLogLevel
                )
                else -> cur
            }
        }
    }

    suspend fun resetAllSettings() {
        update { cur ->
            UserSettings(
                // Preserve non-preference session/catalog markers
                seeded = cur.seeded,
                smartSeeded = cur.smartSeeded,
                lastPlayedTrackId = cur.lastPlayedTrackId,
                lastPositionMs = cur.lastPositionMs,
                savedFolderUrisCsv = cur.savedFolderUrisCsv
            )
        }
    }

    suspend fun recordScanHistory(record: ScanHistoryRecord) {
        context.velvetDataStore.edit { prefs ->
            val current = runCatching {
                prefs[Keys.SCAN_HISTORY_JSON]?.let { json.decodeFromString<List<ScanHistoryRecord>>(it) }
            }.getOrNull().orEmpty()
            val updated = (listOf(record) + current).take(20)
            prefs[Keys.SCAN_HISTORY_JSON] = json.encodeToString(updated)
        }
    }

    suspend fun exportSettingsJson(): String {
        val current = settingsFlow.first()
        val settingsStr = json.encodeToString(current)
        val unknownMap = context.velvetDataStore.data.first()[Keys.PRESERVED_UNKNOWN_JSON]
            ?.let { runCatching { json.decodeFromString<Map<String, String>>(it) }.getOrNull() }
            .orEmpty()
        val bundle = SettingsExportBundle(
            format = "velvetwave_settings_v2",
            schemaVersion = 2,
            exportedAtMs = System.currentTimeMillis(),
            appVersion = BuildConfig.VERSION_NAME,
            checksum = sha256Short(settingsStr),
            settings = current,
            preservedUnknownKeys = unknownMap
        )
        return prettyJson.encodeToString(bundle)
    }

    fun parseAndValidateSettingsBundle(rawText: String): Result<Pair<SettingsExportBundle, Boolean>> {
        return runCatching {
            val bundle = json.decodeFromString<SettingsExportBundle>(rawText)
            require(bundle.format.startsWith("velvetwave_settings")) {
                "Unsupported settings bundle format"
            }
            val expectedChecksum = sha256Short(json.encodeToString(bundle.settings))
            val checksumValid = bundle.checksum.isBlank() || bundle.checksum == expectedChecksum

            // Preserve any unknown fields in top-level "settings" JSON object if coming from newer version
            val extraUnknowns = mutableMapOf<String, String>()
            extraUnknowns.putAll(bundle.preservedUnknownKeys)
            val rootObj = runCatching { json.parseToJsonElement(rawText).jsonObject }.getOrNull()
            val settingsObj = rootObj?.get("settings") as? JsonObject
            val knownKeys = runCatching {
                json.parseToJsonElement(json.encodeToString(UserSettings())).jsonObject.keys
            }.getOrDefault(emptySet())
            settingsObj?.forEach { (k, v) ->
                if (k !in knownKeys) extraUnknowns[k] = v.toString()
            }

            bundle.copy(
                settings = bundle.settings.sanitized(),
                preservedUnknownKeys = extraUnknowns
            ) to checksumValid
        }
    }

    suspend fun applyImportedSettingsBundle(bundle: SettingsExportBundle) {
        context.velvetDataStore.edit { prefs ->
            val cur = decodeSettings(prefs)
            val merged = bundle.settings.copy(
                seeded = cur.seeded,
                smartSeeded = cur.smartSeeded,
                lastPlayedTrackId = cur.lastPlayedTrackId,
                lastPositionMs = cur.lastPositionMs
            ).sanitized()
            prefs[Keys.SETTINGS_JSON_V2] = json.encodeToString(merged)
            if (bundle.preservedUnknownKeys.isNotEmpty()) {
                prefs[Keys.PRESERVED_UNKNOWN_JSON] = json.encodeToString(bundle.preservedUnknownKeys)
            }
        }
    }

    private fun sha256Short(text: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
        return digest.take(8).joinToString("") { "%02x".format(it) }
    }

    // Backwards-compatible typed convenience mutators
    suspend fun setThemeMode(mode: ThemeMode) = update { it.copy(themeMode = mode) }
    suspend fun setEcoHiFiMode(enabled: Boolean) {
        context.velvetDataStore.edit { prefs ->
            val current = decodeSettings(prefs)
            val updated = current.copy(ecoHiFiMode = enabled).sanitized()
            prefs[Keys.ECO_OPT_IN_MIGRATED_V1] = true
            prefs[Keys.SETTINGS_JSON_V2] = json.encodeToString(updated)
        }
    }
    suspend fun setHapticsEnabled(enabled: Boolean) = update { it.copy(hapticsEnabled = enabled) }
    suspend fun setHapticIntensity(intensity: Float) = update { it.copy(hapticIntensity = intensity) }
    suspend fun setEqEnabled(enabled: Boolean) = update { it.copy(eqEnabled = enabled) }

    suspend fun saveEqState(
        presetId: String,
        bandLevelsMb: List<Int>,
        bassBoost: Int,
        virtualizer: Int,
        preampDb: Float,
        loudnessGainMb: Int = 0,
        fine10BandMode: Boolean? = null,
        tenBandLevelsMb: List<Int>? = null,
        parametricQ: Float? = null
    ) = update { cur ->
        cur.copy(
            activeEqPresetId = presetId,
            customBandLevelsCsv = bandLevelsMb.joinToString(","),
            bassBoostStrength = bassBoost,
            virtualizerStrength = virtualizer,
            preampDb = preampDb,
            loudnessGainMb = loudnessGainMb,
            eqFine10BandMode = fine10BandMode ?: cur.eqFine10BandMode,
            eqTenBandLevelsCsv = tenBandLevelsMb?.joinToString(",") ?: cur.eqTenBandLevelsCsv,
            eqParametricQ = parametricQ ?: cur.eqParametricQ
        )
    }

    suspend fun setPlaybackSpeedAndPitch(
        speed: Float,
        pitch: Float,
        preservePitch: Boolean? = null
    ) = update { cur ->
        val nextPreserve = preservePitch ?: if (kotlin.math.abs(pitch - 1.0f) > 0.01f) false else cur.preservePitch
        cur.copy(playbackSpeed = speed, playbackPitch = pitch, preservePitch = nextPreserve)
    }

    suspend fun setSkipSilenceEnabled(enabled: Boolean) = update { it.copy(skipSilenceEnabled = enabled) }

    suspend fun setCrossfadeSeconds(seconds: Int) = update {
        it.copy(crossfadeSeconds = seconds, crossfadeEnabled = seconds > 0)
    }

    suspend fun setVolumeAndMute(volume: Float, muted: Boolean) = update {
        it.copy(volumeLevel = volume, isMuted = muted)
    }

    suspend fun setLoudnessNormalization(enabled: Boolean) = update { it.copy(loudnessNormalization = enabled) }
    suspend fun setLyricFontSizeSp(sp: Int) = update { it.copy(lyricFontSizeSp = sp) }
    suspend fun setLyricOffsetMs(offsetMs: Long) = update { it.copy(lyricOffsetMs = offsetMs) }
    suspend fun setVisualizerEnabled(enabled: Boolean) = update { it.copy(visualizerEnabled = enabled) }
    suspend fun setStatsTrackingEnabled(enabled: Boolean) = update { it.copy(statsTrackingEnabled = enabled) }

    suspend fun setLibrarySort(option: LibrarySortOption, ascending: Boolean) = update {
        it.copy(sortOption = option, sortAscending = ascending)
    }

    suspend fun setLastLibraryCategory(categoryName: String) = update {
        it.copy(lastLibraryCategoryName = categoryName)
    }

    suspend fun setSongsLayoutMode(modeName: String) = update {
        it.copy(songsLayoutModeName = modeName)
    }

    suspend fun setAlbumsLayoutMode(modeName: String) = update {
        it.copy(albumsLayoutModeName = modeName)
    }

    suspend fun setAlbumSort(optionName: String, ascending: Boolean) = update {
        it.copy(albumSortOptionName = optionName, albumSortAscending = ascending)
    }

    suspend fun setArtistSort(optionName: String, ascending: Boolean) = update {
        it.copy(artistSortOptionName = optionName, artistSortAscending = ascending)
    }

    suspend fun setPlaylistSort(optionName: String, ascending: Boolean) = update {
        it.copy(playlistSortOptionName = optionName, playlistSortAscending = ascending)
    }

    suspend fun setGenreSort(optionName: String, ascending: Boolean) = update {
        it.copy(genreSortOptionName = optionName, genreSortAscending = ascending)
    }

    suspend fun setFolderSort(optionName: String, ascending: Boolean) = update {
        it.copy(folderSortOptionName = optionName, folderSortAscending = ascending)
    }

    suspend fun setExcludedFolders(folders: List<String>) = update {
        it.copy(excludedFoldersCsv = folders.distinct().joinToString("|"))
    }

    suspend fun addSavedFolderUri(uriStr: String) = update { cur ->
        val list = (cur.savedFolderUris() + uriStr).distinct()
        cur.copy(savedFolderUrisCsv = list.joinToString("|"))
    }

    suspend fun removeSavedFolderUri(uriStr: String) = update { cur ->
        val list = cur.savedFolderUris().filterNot { it == uriStr }
        cur.copy(savedFolderUrisCsv = list.joinToString("|"))
    }

    suspend fun addRecentSearch(query: String) {
        val clean = query.trim().replace("|", " ")
        if (clean.length < 2) return
        update { cur ->
            val next = listOf(clean) + cur.recentSearches().filterNot { it.equals(clean, ignoreCase = true) }
            cur.copy(recentSearchesCsv = next.take(8).joinToString("|"))
        }
    }

    suspend fun clearRecentSearches() = update { it.copy(recentSearchesCsv = "") }

    suspend fun addSettingsSearchHistory(query: String) {
        val clean = query.trim().replace("|", " ")
        if (clean.length < 2) return
        update { cur ->
            val next = listOf(clean) + cur.settingsRecentSearches().filterNot { it.equals(clean, ignoreCase = true) }
            cur.copy(settingsRecentSearchesCsv = next.take(6).joinToString("|"))
        }
    }

    suspend fun clearSettingsSearchHistory() = update { it.copy(settingsRecentSearchesCsv = "") }

    suspend fun saveLastPlayback(trackId: String, positionMs: Long) {
        val safePos = positionMs.coerceAtLeast(0L)
        context.velvetDataStore.edit { prefs ->
            val prevId = prefs[Keys.LAST_PLAYED_TRACK_ID]
            val prevPos = prefs[Keys.LAST_POSITION_MS] ?: Long.MIN_VALUE
            if (prevId == trackId && prevPos != Long.MIN_VALUE && kotlin.math.abs(prevPos - safePos) < 500L) {
                return@edit
            }
            prefs[Keys.LAST_PLAYED_TRACK_ID] = trackId
            prefs[Keys.LAST_POSITION_MS] = safePos
        }
    }

    suspend fun markSeeded() = update { it.copy(seeded = true) }
    suspend fun markSmartSeeded() = update { it.copy(smartSeeded = true) }

    suspend fun applyBackupSettings(s: UserSettings) = update { cur ->
        s.copy(
            seeded = cur.seeded,
            smartSeeded = cur.smartSeeded,
            lastPlayedTrackId = cur.lastPlayedTrackId ?: s.lastPlayedTrackId,
            lastPositionMs = cur.lastPositionMs
        )
    }
}
