package com.example.settings

import com.example.data.model.LibrarySortOption
import com.example.data.model.ThemeMode
import com.example.home.HomeQuickActionId
import com.example.home.HomeSectionId
import kotlinx.serialization.Serializable

/**
 * Application-defined adaptive layout width bands matching the Settings specification.
 * Note: Compact (<600dp), Medium (600..840dp), and Expanded (>=840dp) align with standard
 * Android window-size classes; Large (1200..1600dp) and ExtraLarge (>=1600dp) are additional
 * application layout bands for desktop-class Android, Chromebooks, and external displays.
 */
enum class SettingsWidthBand(val label: String) {
    COMPACT("Compact (<600dp)"),
    MEDIUM("Medium (600–839dp)"),
    EXPANDED("Expanded (840–1199dp)"),
    LARGE("Large (1200–1599dp)"),
    EXTRA_LARGE("Extra Large (≥1600dp)");

    companion object {
        fun fromWidthDp(widthDp: Int): SettingsWidthBand = when {
            widthDp < 600 -> COMPACT
            widthDp < 840 -> MEDIUM
            widthDp < 1200 -> EXPANDED
            widthDp < 1600 -> LARGE
            else -> EXTRA_LARGE
        }
    }
}

enum class SettingsCategoryId(
    val title: String,
    val description: String,
    val groupName: String
) {
    GENERAL("General", "Language, startup screen, and playback resume", "Application"),
    PLAYBACK("Playback", "Transitions, speed, queue, and audio focus", "Playback"),
    AUDIO_OUTPUT("Audio & Output", "Connected devices, gain, and audio details", "Playback"),
    EQUALIZER_EFFECTS("Equalizer & Effects", "5-band EQ, presets, bass, spatializer, and devices", "Playback"),
    LIBRARY_SCANNING("Library & Scanning", "Music folders, exclusions, and scan history", "Music Library"),
    METADATA_ARTWORK("Metadata & Artwork", "Tags, cover art quality, and naming patterns", "Music Library"),
    LYRICS("Lyrics", "Lyrics loading, text size, and sync offset", "Music Library"),
    PLAYLISTS("Playlists", "Export format, sorting, and smart playlists", "Music Library"),
    APPEARANCE("Appearance", "Theme, colors, layout density, and fonts", "Personalization & Controls"),
    CONTROLS_SHORTCUTS("Controls & Shortcuts", "Haptics, gestures, headsets, and keyboard", "Personalization & Controls"),
    NOTIFICATIONS_BACKGROUND("Notifications & Background", "Lock screen controls and background playback", "Personalization & Controls"),
    STORAGE_CACHE("Storage & Cache", "Storage breakdown, cache cleanup, and library index", "Data & Application"),
    BACKUP_RESTORE("Backup & Restore", "Export and restore playlists, settings, and library data", "Data & Application"),
    PRIVACY_ACCESSIBILITY_ADVANCED("Privacy, Accessibility & Advanced", "Privacy, accessibility, and diagnostics", "Data & Application"),
    ABOUT_SUPPORT("About & Support", "App version, licenses, and hardware support", "Data & Application")
}

@Serializable
enum class AppStartBehavior(val label: String) {
    HOME("Home"),
    LAST_VISITED("Last visited screen"),
    NOW_PLAYING("Now Playing"),
    LAST_PLAYED_PLAYLIST("Last played track")
}

@Serializable
enum class PlaylistStartBehavior(val label: String) {
    SELECTED_TRACK("Start from selected track"),
    FIRST_TRACK("Start from first track"),
    ASK_EACH_TIME("Ask each time")
}

@Serializable
enum class ReplayGainMode(val label: String) {
    OFF("Off"),
    TRACK("Track gain"),
    ALBUM("Album gain")
}

@Serializable
enum class AudioFocusBehavior(val label: String) {
    FOLLOW_SYSTEM("Follow Android audio focus"),
    PAUSE("Pause"),
    DUCK("Lower volume when requested")
}

@Serializable
enum class NavigationLayoutPref(val label: String) {
    AUTOMATIC("Automatic (Adaptive)"),
    COMPACT_BAR("Compact Bar when narrow"),
    RAIL_OR_SIDEBAR("Prefer Rail / Sidebar on wide")
}

@Serializable
enum class InterfaceDensity(val label: String) {
    COMFORTABLE("Comfortable"),
    COMPACT("Compact")
}

@Serializable
enum class CardShapeStyle(val label: String, val cornerDp: Int) {
    ROUNDED("Rounded", 16),
    SOFT("Soft", 10),
    SHARP("Crisp", 4)
}

@Serializable
enum class LibraryViewStyle(val label: String) {
    LIST("List"),
    GRID("Grid"),
    FOLDER("Folder view")
}

@Serializable
enum class FontPreference(val label: String) {
    EDITORIAL_SANS("Outfit + Jakarta Sans"),
    STUDIO_CLEAN("Clean Sans"),
    TECHNICAL_MONO("Mono Accents")
}

@Serializable
enum class LyricsTextAlignment(val label: String) {
    START("Start"),
    CENTER("Center")
}

@Serializable
enum class PlaylistExportFormat(val label: String, val extension: String) {
    M3U("M3U", "m3u"),
    M3U8("M3U8 (UTF-8)", "m3u8"),
    PLS("PLS", "pls"),
    XSPF("XSPF (XML)", "xspf")
}

@Serializable
enum class DuplicateImportHandling(val label: String) {
    KEEP("Keep duplicates"),
    SKIP("Skip duplicates"),
    ASK("Ask each time")
}

@Serializable
enum class ArtworkFitPreference(val label: String) {
    CROP("Fill & Crop"),
    FIT("Fit Inside")
}

@Serializable
enum class ThumbnailQuality(val label: String) {
    STANDARD("Balanced (512px)"),
    HIGH("Hi-Res (1024px)")
}

@Serializable
enum class DebugLogLevel(val label: String) {
    OFF("Off"),
    ERRORS("Errors only"),
    VERBOSE("Diagnostics")
}

@Serializable
enum class RestoreStrategy(val label: String, val description: String) {
    MERGE("Merge with current data", "Adds missing items and keeps existing tracks/playlists."),
    REPLACE("Replace selected categories", "Overwrites selected sections after preserving a rollback snapshot.")
}

@Serializable
data class KeyboardShortcutMap(
    val playPause: String = "Space",
    val nextTrack: String = "Ctrl+Right",
    val previousTrack: String = "Ctrl+Left",
    val search: String = "Ctrl+F",
    val openEqualizer: String = "Ctrl+E",
    val openLyrics: String = "Ctrl+L",
    val openSettings: String = "Ctrl+,"
) {
    fun allBindings(): List<Pair<String, String>> = listOf(
        "Play or pause" to playPause,
        "Next track" to nextTrack,
        "Previous track" to previousTrack,
        "Search library" to search,
        "Open equalizer" to openEqualizer,
        "Open lyrics" to openLyrics,
        "Open settings" to openSettings
    )

    fun conflicts(): List<String> {
        val active = allBindings().filter { it.second.isNotBlank() }
        return active.groupBy { it.second.lowercase() }
            .filter { it.value.size > 1 }
            .map { (key, pairs) -> "$key assigned to: ${pairs.joinToString { it.first }}" }
    }
}

@Serializable
data class DeviceAudioProfile(
    val routeKey: String,
    val routeLabel: String,
    val eqPresetId: String = "preset_velvet_warmth",
    val preampDb: Float = 0f,
    val bassBoostStrength: Int = 200,
    val customBandLevelsCsv: String = "",
    val virtualizerStrength: Int = 140,
    val isSpecificDevice: Boolean = false
)

@Serializable
data class UserSettings(
    val schemaVersion: Int = 2,

    // General
    val appLanguage: String = "English",
    val followSystemLanguage: Boolean = true,
    val startBehavior: AppStartBehavior = AppStartBehavior.HOME,
    val rememberLastScreen: Boolean = true,
    val lastVisitedRoute: String = "discover",
    val keepScreenOnWhilePlaying: Boolean = false,
    val confirmBeforeExit: Boolean = false,

    // Playback & Audio Modes
    val autoplaySelectedSong: Boolean = true,
    val autoplayNextTrack: Boolean = true,
    val rememberPlaybackPosition: Boolean = true,
    val resumeAfterRestart: Boolean = true,
    val restorePreviousQueue: Boolean = true,
    val playlistStartBehavior: PlaylistStartBehavior = PlaylistStartBehavior.SELECTED_TRACK,
    val confirmClearQueue: Boolean = true,
    val preventAccidentalChanges: Boolean = false,
    val defaultShuffleOn: Boolean = false,
    val defaultRepeatModeName: String = "OFF",
    val shuffleAlbumsOnly: Boolean = false,
    val gaplessPlayback: Boolean = true,
    val crossfadeEnabled: Boolean = false,
    val crossfadeSeconds: Int = 0,
    val fadeInEnabled: Boolean = false,
    val fadeOutEnabled: Boolean = false,
    val fadeDurationSeconds: Int = 2,
    val playbackSpeed: Float = 1.0f,
    val playbackPitch: Float = 1.0f,
    val preservePitch: Boolean = true,
    val skipSilenceEnabled: Boolean = false,
    val replayGainMode: ReplayGainMode = ReplayGainMode.TRACK,
    val loudnessNormalization: Boolean = false,
    val sleepTimerFadeOutSeconds: Int = 15,
    val volumeLevel: Float = 1.0f,
    val isMuted: Boolean = false,
    val pauseOnHeadphoneDisconnect: Boolean = true,
    val pauseOnBluetoothDisconnect: Boolean = true,
    val resumeOnHeadphoneReconnect: Boolean = false,
    val pauseDuringPhoneCall: Boolean = true,
    val resumeAfterPhoneCall: Boolean = true,
    val audioFocusDucking: Boolean = true,
    val otherAppAudioBehavior: AudioFocusBehavior = AudioFocusBehavior.FOLLOW_SYSTEM,

    // Audio Output & Equalizer
    val rememberPreferredOutput: Boolean = true,
    val outputGainDb: Float = 0f,
    val softClippingProtection: Boolean = true,
    val autoSwitchDeviceProfiles: Boolean = true,
    val deviceProfiles: List<DeviceAudioProfile> = defaultDeviceProfiles(),
    val eqEnabled: Boolean = true,
    val activeEqPresetId: String = "preset_velvet_warmth",
    val customBandLevelsCsv: String = "280,150,-40,120,220",
    val eqFine10BandMode: Boolean = false,
    val eqTenBandLevelsCsv: String = "0,0,0,0,0,0,0,0,0,0",
    val eqParametricQ: Float = 1.0f,
    val bassBoostStrength: Int = 200,
    val virtualizerStrength: Int = 140,
    val preampDb: Float = 0f,
    val loudnessGainMb: Int = 0,

    // Library & Scanning
    val includeSubfolders: Boolean = true,
    val savedFolderUrisCsv: String = "",
    val excludedFoldersCsv: String = "",
    val excludedExtensionsCsv: String = "",
    val automaticScanning: Boolean = true,
    val scanAtStartup: Boolean = true,
    val backgroundScanning: Boolean = true,
    val incrementalScanning: Boolean = true,
    val scanHiddenFolders: Boolean = false,
    val skipUnsupportedFiles: Boolean = true,
    val duplicateDetection: Boolean = true,
    val missingFileDetection: Boolean = true,

    // Metadata & Artwork
    val readEmbeddedTags: Boolean = true,
    val preserveExistingTags: Boolean = true,
    val autoGroupArtistAlbum: Boolean = true,
    val filenameTemplate: String = "{TrackNumber} - {Title}",
    val fileOrganizationTemplate: String = "Music/{Artist}/{Album} ({Year})/{TrackNumber} - {Title}.{Extension}",
    val extractEmbeddedArtwork: Boolean = true,
    val artworkThumbnailQuality: ThumbnailQuality = ThumbnailQuality.STANDARD,
    val artworkFitPreference: ArtworkFitPreference = ArtworkFitPreference.CROP,
    val onlineArtworkLookup: Boolean = false,

    // Lyrics
    val useEmbeddedLyrics: Boolean = true,
    val loadExternalLrcFiles: Boolean = true,
    val loadPlainTextLyrics: Boolean = true,
    val searchMusicFolderForLyrics: Boolean = true,
    val customLyricsFolderUri: String = "",
    val autoShowLyrics: Boolean = false,
    val highlightCurrentLyric: Boolean = true,
    val synchronizedScrolling: Boolean = true,
    val lyricFontSizeSp: Int = 22,
    val lyricsAlignment: LyricsTextAlignment = LyricsTextAlignment.START,
    val lyricsLineSpacingDp: Int = 10,
    val lyricOffsetMs: Long = 0L,
    val onlineLyricsEnabled: Boolean = true,
    val lyricsAutoFetchOnPlay: Boolean = true,
    val lyricsWordByWordEnabled: Boolean = true,
    val lyricsShowTranslation: Boolean = true,
    val lyricsPlainModeDefault: Boolean = false,
    val disabledLyricsProviderIdsCsv: String = "",

    // Playlists
    val defaultPlaylistSort: LibrarySortOption = LibrarySortOption.ADDED_DESC,
    val autosavePlaylistChanges: Boolean = true,
    val smartPlaylistAutoUpdate: Boolean = true,
    val confirmPlaylistDeletion: Boolean = true,
    val playlistExportFormat: PlaylistExportFormat = PlaylistExportFormat.M3U8,
    val duplicateImportHandling: DuplicateImportHandling = DuplicateImportHandling.SKIP,

    // Appearance & Accessibility
    val themeMode: ThemeMode = ThemeMode.DARK,
    val dynamicColorEnabled: Boolean = false,
    val customAccentArgb: Long? = null,
    val navigationLayoutPref: NavigationLayoutPref = NavigationLayoutPref.AUTOMATIC,
    val interfaceDensity: InterfaceDensity = InterfaceDensity.COMFORTABLE,
    val cardShapeStyle: CardShapeStyle = CardShapeStyle.ROUNDED,
    val libraryViewStyle: LibraryViewStyle = LibraryViewStyle.LIST,
    val albumArtworkSizeDp: Int = 52,
    val showMetadataLabels: Boolean = true,
    val showPlaybackBar: Boolean = true,
    val visualizerEnabled: Boolean = true,
    val artworkDerivedBackground: Boolean = true,
    val fullscreenArtworkEnabled: Boolean = true,
    val followSystemFontScale: Boolean = true,
    val customTextScale: Float = 1.0f,
    val fontPreference: FontPreference = FontPreference.EDITORIAL_SANS,
    val reduceMotion: Boolean = false,
    val disableAnimations: Boolean = false,
    val highContrastAppearance: Boolean = false,
    val ecoHiFiMode: Boolean = false,
    val showEcoBadgeInPlayer: Boolean = false,
    val widgetDynamicColors: Boolean = true,
    val showAlphabetIndexRail: Boolean = true,
    val libraryQuickAlphaSort: Boolean = true,

    // Controls & Shortcuts
    val hapticsEnabled: Boolean = true,
    val hapticIntensity: Float = 0.85f,
    val swipeTrackNavigation: Boolean = true,
    val miniPlayerSwipeSkip: Boolean = true,
    val swipePlayerDismiss: Boolean = true,
    val doubleTapPlayPause: Boolean = true,
    val bluetoothMediaButtons: Boolean = true,
    val wiredHeadsetControls: Boolean = true,
    val keyboardShortcutsEnabled: Boolean = true,
    val shortcuts: KeyboardShortcutMap = KeyboardShortcutMap(),
    val mouseDoubleClickPlay: Boolean = true,
    val showHoverInfo: Boolean = true,

    // Notifications & Background
    val notificationAlbumArtwork: Boolean = true,
    val notificationTrackInfo: Boolean = true,
    val continuePlayingMinimized: Boolean = true,
    val restoreAfterProcessRecreation: Boolean = true,
    val stopWhenQueueEnds: Boolean = false,

    // Storage & Cache
    val cacheSizeLimitMb: Int = 250,
    val autoCacheCleanup: Boolean = true,

    // Privacy & Diagnostics
    val offlineFirstMode: Boolean = true,
    val shareDiagnostics: Boolean = false,
    val shareCrashReports: Boolean = false,
    val usageAnalytics: Boolean = false,
    val statsTrackingEnabled: Boolean = true,
    val debugLogLevel: DebugLogLevel = DebugLogLevel.ERRORS,

    // App Updates (opt-in GitHub Releases check)
    val updateRepository: String = "",
    val lastUpdateCheckMs: Long = 0L,

    // Home Dashboard Customization & Discovery Exclusions
    val homeSectionOrder: List<HomeSectionId> = HomeSectionId.entries,
    val hiddenHomeSections: List<HomeSectionId> = HomeSectionId.defaultHiddenSections(),
    val homeSectionsInitialized: Boolean = true,
    val homeCompactDensity: Boolean = false,
    val homeShowInsights: Boolean = true,
    val homeQuickActionsOrder: List<HomeQuickActionId> = HomeQuickActionId.entries,
    val disabledRecommendationTypes: List<String> = emptyList(),
    val dismissedRecommendationIds: List<String> = emptyList(),
    val excludedTrackIds: List<String> = emptyList(),
    val excludedArtists: List<String> = emptyList(),
    val excludedAlbums: List<String> = emptyList(),
    val excludedGenres: List<String> = emptyList(),
    val completedAlbumKeys: List<String> = emptyList(),

    // Internal persisted state
    val sortOption: LibrarySortOption = LibrarySortOption.ADDED_DESC,
    val sortAscending: Boolean = false,
    val lastLibraryCategoryName: String = "TRACKS",
    val songsLayoutModeName: String = "LIST",
    val albumsLayoutModeName: String = "GRID",
    val albumSortOptionName: String = "TITLE_ASC",
    val albumSortAscending: Boolean = true,
    val artistSortOptionName: String = "NAME_ASC",
    val artistSortAscending: Boolean = true,
    val playlistSortOptionName: String = "CREATED_DESC",
    val playlistSortAscending: Boolean = false,
    val genreSortOptionName: String = "TRACK_COUNT_DESC",
    val genreSortAscending: Boolean = false,
    val folderSortOptionName: String = "NAME_ASC",
    val folderSortAscending: Boolean = true,
    val recentSearchesCsv: String = "",
    val settingsRecentSearchesCsv: String = "",
    val lastPlayedTrackId: String? = null,
    val lastPositionMs: Long = 0L,
    val seeded: Boolean = false,
    val smartSeeded: Boolean = false
) {
    fun excludedFolders(): List<String> =
        excludedFoldersCsv.split("|").map { it.trim() }.filter { it.isNotEmpty() }

    fun excludedExtensions(): List<String> =
        excludedExtensionsCsv.split("|").map { it.trim().lowercase() }.filter { it.isNotEmpty() }

    fun savedFolderUris(): List<String> =
        savedFolderUrisCsv.split("|").map { it.trim() }.filter { it.isNotEmpty() }

    fun recentSearches(): List<String> =
        recentSearchesCsv.split("|").map { it.trim() }.filter { it.isNotEmpty() }

    fun settingsRecentSearches(): List<String> =
        settingsRecentSearchesCsv.split("|").map { it.trim() }.filter { it.isNotEmpty() }

    fun disabledLyricsProviderIds(): Set<String> =
        disabledLyricsProviderIdsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()

    fun sanitized(): UserSettings = copy(
        schemaVersion = 2,
        crossfadeSeconds = crossfadeSeconds.coerceIn(0, 12),
        fadeDurationSeconds = fadeDurationSeconds.coerceIn(1, 8),
        sleepTimerFadeOutSeconds = sleepTimerFadeOutSeconds.coerceIn(0, 60),
        playbackSpeed = playbackSpeed.coerceIn(0.5f, 2.0f),
        playbackPitch = playbackPitch.coerceIn(0.5f, 2.0f),
        volumeLevel = volumeLevel.coerceIn(0f, 1f),
        hapticIntensity = hapticIntensity.coerceIn(0.2f, 1.0f),
        lyricFontSizeSp = lyricFontSizeSp.coerceIn(16, 34),
        lyricsLineSpacingDp = lyricsLineSpacingDp.coerceIn(4, 24),
        lyricOffsetMs = lyricOffsetMs.coerceIn(-15_000L, 15_000L),
        customTextScale = customTextScale.coerceIn(0.85f, 1.35f),
        albumArtworkSizeDp = albumArtworkSizeDp.coerceIn(40, 88),
        bassBoostStrength = bassBoostStrength.coerceIn(0, 1000),
        virtualizerStrength = virtualizerStrength.coerceIn(0, 1000),
        preampDb = preampDb.coerceIn(-6f, 6f),
        eqParametricQ = eqParametricQ.coerceIn(0.5f, 4.0f),
        loudnessGainMb = loudnessGainMb.coerceIn(0, 1000),
        outputGainDb = outputGainDb.coerceIn(-6f, 6f),
        cacheSizeLimitMb = cacheSizeLimitMb.coerceIn(50, 2048),
        // Enforce local-first privacy guarantees on invalid/corrupted flags
        offlineFirstMode = true
    )

    companion object {
        fun defaultDeviceProfiles(): List<DeviceAudioProfile> = listOf(
            DeviceAudioProfile("SPEAKER", "Device Speaker", "preset_velvet_warmth", 0f, 200),
            DeviceAudioProfile("WIRED", "Wired Headphones", "preset_flat", 0f, 100),
            DeviceAudioProfile("BLUETOOTH", "Bluetooth Audio", "preset_acoustic", 0f, 220),
            DeviceAudioProfile("USB_DAC", "USB DAC / Line Out", "preset_flat", 0f, 0)
        )
    }
}

@Serializable
data class SettingsExportBundle(
    val format: String = "velvetwave_settings_v2",
    val schemaVersion: Int = 2,
    val exportedAtMs: Long = System.currentTimeMillis(),
    val appVersion: String = "1.0",
    val checksum: String = "",
    val settings: UserSettings = UserSettings(),
    val preservedUnknownKeys: Map<String, String> = emptyMap()
)

@Serializable
data class ScanHistoryRecord(
    val timestampMs: Long,
    val indexedCount: Int,
    val skippedCount: Int,
    val sourceLabel: String,
    val note: String = ""
)

data class StorageUsageBreakdown(
    val indexedSourceBytes: Long = 0L,
    val databaseBytes: Long = 0L,
    val artworkCacheBytes: Long = 0L,
    val lyricsCacheBytes: Long = 0L,
    val tempCacheBytes: Long = 0L,
    val logBytes: Long = 0L
) {
    val totalAppManagedBytes: Long
        get() = databaseBytes + artworkCacheBytes + lyricsCacheBytes + tempCacheBytes + logBytes
}

enum class SettingControlKind {
    SWITCH,
    DROPDOWN,
    SLIDER,
    SEGMENTED,
    ACTION,
    SUBPAGE,
    STATUS,
    COLOR_PICKER,
    SHORTCUT_EDITOR,
    PREVIEW
}

data class SettingSearchEntry(
    val id: String,
    val categoryId: SettingsCategoryId,
    val subsection: String,
    val title: String,
    val description: String,
    val aliases: List<String> = emptyList(),
    val controlKind: SettingControlKind = SettingControlKind.SWITCH,
    val unit: String = "",
    val implemented: Boolean = true
)

object SettingsRegistry {

    val navigationGroups: List<Pair<String, List<SettingsCategoryId>>> = listOf(
        "Application" to listOf(SettingsCategoryId.GENERAL),
        "Playback" to listOf(
            SettingsCategoryId.PLAYBACK,
            SettingsCategoryId.AUDIO_OUTPUT,
            SettingsCategoryId.EQUALIZER_EFFECTS
        ),
        "Music Library" to listOf(
            SettingsCategoryId.LIBRARY_SCANNING,
            SettingsCategoryId.METADATA_ARTWORK,
            SettingsCategoryId.LYRICS,
            SettingsCategoryId.PLAYLISTS
        ),
        "Personalization & Controls" to listOf(
            SettingsCategoryId.APPEARANCE,
            SettingsCategoryId.CONTROLS_SHORTCUTS,
            SettingsCategoryId.NOTIFICATIONS_BACKGROUND
        ),
        "Data & Application" to listOf(
            SettingsCategoryId.STORAGE_CACHE,
            SettingsCategoryId.BACKUP_RESTORE,
            SettingsCategoryId.PRIVACY_ACCESSIBILITY_ADVANCED,
            SettingsCategoryId.ABOUT_SUPPORT
        )
    )

    val allEntries: List<SettingSearchEntry> = listOf(
        // General
        SettingSearchEntry("app_language", SettingsCategoryId.GENERAL, "Language and startup", "Application language", "Select interface language", listOf("locale", "english")),
        SettingSearchEntry("follow_system_language", SettingsCategoryId.GENERAL, "Language and startup", "Follow system language", "Use Android system language when supported", listOf("locale", "system")),
        SettingSearchEntry("start_behavior", SettingsCategoryId.GENERAL, "Language and startup", "Start behavior", "Choose first screen when VelvetWave opens", listOf("startup", "launch", "home")),
        SettingSearchEntry("remember_last_screen", SettingsCategoryId.GENERAL, "Language and startup", "Remember last screen", "Restore last visited tab on next launch", listOf("restore", "tab")),
        SettingSearchEntry("restore_last_playback", SettingsCategoryId.GENERAL, "Session behavior", "Restore last playback", "Restore previous playback position across restarts", listOf("resume", "session")),
        SettingSearchEntry("keep_screen_on", SettingsCategoryId.GENERAL, "Session behavior", "Keep screen on", "Keep display awake while actively playing music", listOf("wake", "screen", "display")),
        SettingSearchEntry("reset_settings_section", SettingsCategoryId.GENERAL, "Session behavior", "Reset settings", "Safely reset preferences without removing songs", listOf("defaults", "restore")),

        // Playback
        SettingSearchEntry("autoplay_next_track", SettingsCategoryId.PLAYBACK, "General playback", "Automatically play next track", "Keep playing through the Up Next queue", listOf("queue", "continuous")),
        SettingSearchEntry("confirm_clear_queue", SettingsCategoryId.PLAYBACK, "General playback", "Confirm before clearing queue", "Ask before clearing the Up Next queue", listOf("queue", "safety")),
        SettingSearchEntry("gapless_playback", SettingsCategoryId.PLAYBACK, "Transitions and advanced playback", "Gapless playback", "Remove gaps between consecutive tracks", listOf("gapless", "album")),
        SettingSearchEntry("crossfade_enabled", SettingsCategoryId.PLAYBACK, "Transitions and advanced playback", "Crossfade", "Blend track endings and starts smoothly", listOf("crossfade", "fade", "blend", "transition")),
        SettingSearchEntry("crossfade_duration", SettingsCategoryId.PLAYBACK, "Transitions and advanced playback", "Crossfade duration", "Set blend duration in seconds", listOf("crossfade", "seconds"), SettingControlKind.SLIDER, "s"),
        SettingSearchEntry("fade_in_enabled", SettingsCategoryId.PLAYBACK, "Transitions and advanced playback", "Fade-in & Fade-out", "Gradually raise and lower volume between tracks", listOf("fade", "smooth")),
        SettingSearchEntry("playback_speed", SettingsCategoryId.PLAYBACK, "Transitions and advanced playback", "Default playback speed", "Set speed multiplier (0.5x – 2.0x)", listOf("speed", "tempo", "pitch"), SettingControlKind.SLIDER, "x"),
        SettingSearchEntry("preserve_pitch", SettingsCategoryId.PLAYBACK, "Transitions and advanced playback", "Preserve pitch", "Keep vocal pitch steady when speed changes", listOf("pitch", "time stretch")),
        SettingSearchEntry("silence_skipping", SettingsCategoryId.PLAYBACK, "Transitions and advanced playback", "Silence skipping", "Trim quiet pauses automatically", listOf("silence", "skip", "gap")),
        SettingSearchEntry("volume_normalization", SettingsCategoryId.PLAYBACK, "Transitions and advanced playback", "Volume normalization", "Balance volume across songs", listOf("replaygain", "loudness", "leveling")),
        SettingSearchEntry("sleep_timer_fade_out", SettingsCategoryId.PLAYBACK, "Transitions and advanced playback", "Sleep timer fade-out", "Gradually fade volume before the sleep timer pauses playback", listOf("sleep", "fade", "timer", "bedtime"), SettingControlKind.SLIDER, "s"),
        SettingSearchEntry("pause_on_headphone_disconnect", SettingsCategoryId.PLAYBACK, "Audio interruptions and headphones", "Pause when headphones disconnect", "Auto-pause when wired or Bluetooth audio disconnects", listOf("headphone", "headset", "noisy", "unplug")),
        SettingSearchEntry("resume_on_headphone_reconnect", SettingsCategoryId.PLAYBACK, "Audio interruptions and headphones", "Resume when headphones reconnect", "Off by default to prevent surprise playback", listOf("headphone", "reconnect")),
        SettingSearchEntry("other_app_audio_behavior", SettingsCategoryId.PLAYBACK, "Audio interruptions and headphones", "Audio focus & interruptions", "Pause or lower volume for calls and other apps", listOf("call", "focus", "duck", "interrupt")),

        // Audio & Output
        SettingSearchEntry("current_output_device", SettingsCategoryId.AUDIO_OUTPUT, "Audio device", "Current audio output device", "Active speaker, wired, Bluetooth, or USB DAC route", listOf("headphone", "dac", "bluetooth", "speaker", "output"), SettingControlKind.STATUS),
        SettingSearchEntry("usb_dac_output_support", SettingsCategoryId.AUDIO_OUTPUT, "Audio device", "USB DAC & Bluetooth status", "Detected sample rates and connected outputs", listOf("usb", "dac", "bluetooth", "hi-res"), SettingControlKind.STATUS),
        SettingSearchEntry("high_resolution_audio_status", SettingsCategoryId.AUDIO_OUTPUT, "Audio quality and output mode", "High-resolution audio status", "Source format details and device output info", listOf("bit-perfect", "exclusive", "sample rate", "hires"), SettingControlKind.STATUS),
        SettingSearchEntry("eco_hifi_mode", SettingsCategoryId.AUDIO_OUTPUT, "Audio quality and output mode", "Eco Battery Mode", "Optional mode to bypass effects and reduce animations to save battery", listOf("battery", "offload", "eco")),
        SettingSearchEntry("show_eco_badge_in_player", SettingsCategoryId.AUDIO_OUTPUT, "Audio quality and output mode", "Show Eco indicator in player", "Display a single subtle Eco pill when Eco Battery Mode is enabled", listOf("eco", "badge", "indicator", "now playing")),
        SettingSearchEntry("output_gain", SettingsCategoryId.AUDIO_OUTPUT, "Sound behavior", "Preamp & Clipping Protection", "Adjust output headroom with clipping limits", listOf("gain", "preamp", "clipping", "balance"), SettingControlKind.SLIDER, "dB"),
        SettingSearchEntry("replaygain_library_scan", SettingsCategoryId.AUDIO_OUTPUT, "Sound behavior", "Scan ReplayGain tags", "Read loudness tags from local FLAC, MP3, and Ogg files", listOf("replaygain", "scan", "loudness", "r128", "tags"), SettingControlKind.ACTION),
        SettingSearchEntry("audio_diagnostics_page", SettingsCategoryId.AUDIO_OUTPUT, "Audio details", "Audio Details", "Codec, sample rate, bit depth, channels, and output", listOf("diagnostics", "signal", "codec"), SettingControlKind.SUBPAGE),

        // Equalizer & Effects
        SettingSearchEntry("equalizer_enabled", SettingsCategoryId.EQUALIZER_EFFECTS, "Equalizer", "Enable equalizer", "Turn on the equalizer", listOf("eq", "equalizer", "bands")),
        SettingSearchEntry("equalizer_preset", SettingsCategoryId.EQUALIZER_EFFECTS, "Equalizer", "Equalizer & Presets", "Open 5-band or 10-band parametric EQ, presets, bass boost, and spatializer", listOf("eq", "preset", "10-band", "parametric", "q", "rock", "jazz", "flat")),
        SettingSearchEntry("device_specific_audio_profiles", SettingsCategoryId.EQUALIZER_EFFECTS, "Device profiles", "Audio profiles by output device", "Assign separate presets for Speaker, Wired, Bluetooth, and USB DAC", listOf("headphone", "profile", "bluetooth", "dac", "speaker")),

        // Library & Scanning
        SettingSearchEntry("add_music_folder", SettingsCategoryId.LIBRARY_SCANNING, "Music folders", "Add or manage music folders", "Choose folders from device or SD storage", listOf("folder", "directory", "saf", "scan")),
        SettingSearchEntry("excluded_folders", SettingsCategoryId.LIBRARY_SCANNING, "Music folders", "Excluded folders & file types", "Exclude directories or file extensions from scans", listOf("exclude", "ignore", "extension")),
        SettingSearchEntry("manual_rescan", SettingsCategoryId.LIBRARY_SCANNING, "Scanning behavior", "Rescan library & scan options", "Scan device music, hidden folders, and duplicates", listOf("rescan", "index", "duplicates", "missing")),
        SettingSearchEntry("scan_history", SettingsCategoryId.LIBRARY_SCANNING, "Scan controls and history", "Scan status & history", "View recent scan counts, skipped files, and times", listOf("scan", "history", "log")),

        // Metadata & Artwork
        SettingSearchEntry("read_embedded_tags", SettingsCategoryId.METADATA_ARTWORK, "Metadata behavior", "Tag reading & artwork priority", "Read embedded song tags and album covers", listOf("tags", "id3", "metadata", "cover", "artwork")),
        SettingSearchEntry("artwork_display_preference", SettingsCategoryId.METADATA_ARTWORK, "Artwork", "Artwork quality & fit mode", "Cover thumbnail quality and framing", listOf("artwork", "cover", "thumbnail", "online")),
        SettingSearchEntry("file_organization_template", SettingsCategoryId.METADATA_ARTWORK, "File organization", "Filename & folder template preview", "Preview organized filenames without altering files", listOf("rename", "template", "organize")),

        // Lyrics
        SettingSearchEntry("embedded_lyrics", SettingsCategoryId.LYRICS, "Lyrics sources", "Local LRC & embedded lyrics", "Load .lrc files and embedded lyrics", listOf("lrc", "lyrics", "folder")),
        SettingSearchEntry("online_lyrics_enabled", SettingsCategoryId.LYRICS, "Online providers", "Online lyrics providers", "Search LRCLIB and Lyrics.ovh with offline caching", listOf("online", "lrclib", "provider", "fetch", "cache")),
        SettingSearchEntry("lyrics_font_size", SettingsCategoryId.LYRICS, "Lyrics display", "Lyrics typography & alignment", "Adjust lyric text size, spacing, and alignment", listOf("lyrics", "font", "alignment", "scroll")),
        SettingSearchEntry("global_lyrics_offset", SettingsCategoryId.LYRICS, "Synchronization", "Global synchronization offset", "Shift synced lyric timing earlier or later", listOf("sync", "offset", "delay", "timing"), SettingControlKind.SLIDER, "ms"),

        // Playlists
        SettingSearchEntry("playlist_export_format", SettingsCategoryId.PLAYLISTS, "Import and export", "Default export format", "Choose M3U, M3U8, PLS, or XSPF for exports", listOf("m3u", "pls", "xspf", "playlist", "export")),
        SettingSearchEntry("confirm_playlist_deletion", SettingsCategoryId.PLAYLISTS, "Playlist behavior", "Confirm before deleting playlists", "Ask before removing playlists; keeps audio files intact", listOf("playlist", "delete", "smart")),

        // Appearance
        SettingSearchEntry("theme_mode", SettingsCategoryId.APPEARANCE, "Theme and colors", "Theme", "Choose Light, Dark, or Follow system theme", listOf("dark", "light", "theme", "night")),
        SettingSearchEntry("dynamic_color", SettingsCategoryId.APPEARANCE, "Theme and colors", "Dynamic color & custom accent", "Use Android wallpaper colors or pick an accent", listOf("dark", "color", "accent", "material you")),
        SettingSearchEntry("interface_density", SettingsCategoryId.APPEARANCE, "Interface layout", "Density, shape & visualizer", "Adjust spacing, card corners, and spectrum bar", listOf("density", "compact", "visualizer", "shape")),
        SettingSearchEntry("widget_dynamic_colors", SettingsCategoryId.APPEARANCE, "Theme and colors", "Widget dynamic music colors", "Match the home-screen widget palette to the playing track's cover art", listOf("widget", "palette", "color", "home screen")),
        SettingSearchEntry("show_alphabet_index_rail", SettingsCategoryId.APPEARANCE, "Interface layout", "Alphabetical A–Z index rail", "Show the fast-scroll A–Z rail when browsing songs, albums, and artists", listOf("alphabet", "a-z", "index", "rail", "library", "scroll")),
        SettingSearchEntry("library_quick_alpha_sort", SettingsCategoryId.APPEARANCE, "Interface layout", "Quick A–Z sort chip in Library", "Show a one-tap A–Z sort toggle inside the Library header", listOf("alphabet", "sort", "a-z", "library")),
        SettingSearchEntry("reduce_motion", SettingsCategoryId.APPEARANCE, "Typography and motion", "Text scaling, fonts & reduced motion", "Adjust text size, fonts, high contrast, and motion", listOf("font", "motion", "animation", "contrast", "dark")),
        SettingSearchEntry("appearance_live_preview", SettingsCategoryId.APPEARANCE, "Live preview", "Appearance preview", "Preview font style, colors, and card shape", listOf("preview", "dark", "theme"), SettingControlKind.PREVIEW),

        // Controls & Shortcuts
        SettingSearchEntry("haptics_enabled", SettingsCategoryId.CONTROLS_SHORTCUTS, "Touch gestures", "Haptics & gestures", "Vibration intensity, artwork swipes, and double-tap", listOf("haptic", "vibrate", "gesture", "swipe")),
        SettingSearchEntry("mini_player_swipe_skip", SettingsCategoryId.CONTROLS_SHORTCUTS, "Touch gestures", "Swipe mini-player to skip tracks", "Swipe the bottom player bar left or right to change songs", listOf("swipe", "mini", "skip", "gesture")),
        SettingSearchEntry("bluetooth_media_buttons", SettingsCategoryId.CONTROLS_SHORTCUTS, "Headphones and hardware controls", "Headphone & media buttons", "Respond to Bluetooth and wired headset controls", listOf("headphone", "bluetooth", "headset")),
        SettingSearchEntry("keyboard_shortcut_editor", SettingsCategoryId.CONTROLS_SHORTCUTS, "Keyboard shortcuts", "Customize keyboard shortcuts", "Edit Play/Pause, Next, Previous, Search, Lyrics, EQ, Settings bindings", listOf("keyboard", "shortcut", "hotkey", "space", "ctrl"), SettingControlKind.SHORTCUT_EDITOR),

        // Notifications & Background
        SettingSearchEntry("notification_permission_status", SettingsCategoryId.NOTIFICATIONS_BACKGROUND, "Lock screen and system integration", "Notification permission & controls", "Notification permission, artwork, and lock screen", listOf("notification", "permission", "lock screen", "media session")),
        SettingSearchEntry("continue_playing_minimized", SettingsCategoryId.NOTIFICATIONS_BACKGROUND, "Background behavior", "Background service & queue end", "Keep playing in background and stop when queue ends", listOf("background", "service", "screen off")),

        // Storage & Cache
        SettingSearchEntry("total_app_storage", SettingsCategoryId.STORAGE_CACHE, "Storage overview", "Storage usage breakdown", "Database, artwork cache, temp cache, and music size", listOf("storage", "disk", "size", "space"), SettingControlKind.STATUS),
        SettingSearchEntry("clear_artwork_cache", SettingsCategoryId.STORAGE_CACHE, "Cache management", "Clear cache & cache limit", "Clear artwork and temp cache without touching music files", listOf("cache", "clear", "cleanup")),
        SettingSearchEntry("rebuild_library_database", SettingsCategoryId.STORAGE_CACHE, "Library data management", "Rebuild index & clear records", "Rescan sources or clear history safely", listOf("rebuild", "reindex", "clear library", "history")),

        // Backup & Restore
        SettingSearchEntry("complete_app_backup", SettingsCategoryId.BACKUP_RESTORE, "Backup contents", "Full Backup & Export", "Export settings, playlists, favorites, and EQ presets", listOf("backup", "export", "json")),
        SettingSearchEntry("restore_from_backup", SettingsCategoryId.BACKUP_RESTORE, "Restore", "Restore Backup", "Inspect a backup file before merging or replacing", listOf("restore", "import", "preview")),

        // Privacy, Accessibility & Advanced
        SettingSearchEntry("offline_first_mode", SettingsCategoryId.PRIVACY_ACCESSIBILITY_ADVANCED, "Privacy", "On-device privacy", "Music and stats stay on this device; clear search or play history", listOf("privacy", "offline", "telemetry", "policy")),
        SettingSearchEntry("talkback_support", SettingsCategoryId.PRIVACY_ACCESSIBILITY_ADVANCED, "Accessibility", "TalkBack, font scale & contrast", "Accessibility status and text size settings", listOf("talkback", "accessibility", "a11y", "screen reader", "contrast")),
        SettingSearchEntry("audio_engine_information", SettingsCategoryId.PRIVACY_ACCESSIBILITY_ADVANCED, "Advanced and diagnostics", "Diagnostics, logging & reset", "Playback info, log level, and report export", listOf("diagnostics", "debug", "log", "engine", "database")),

        // About & Support
        SettingSearchEntry("app_version", SettingsCategoryId.ABOUT_SUPPORT, "Application information", "Version, Release Notes & Licenses", "App version, open-source licenses, and feature support", listOf("version", "about", "license", "matrix", "help")),
        SettingSearchEntry("check_for_updates", SettingsCategoryId.ABOUT_SUPPORT, "App updates", "Check for Updates", "Check for the latest version of VelvetWave", listOf("update", "updates", "upgrade", "version", "release", "download")),
        SettingSearchEntry("reset_all_settings", SettingsCategoryId.ABOUT_SUPPORT, "Application maintenance", "Reset all settings & Android settings", "Restore defaults or open system app details", listOf("reset", "system settings", "maintenance"))
    )

    private val whitespaceRegex = Regex("\\s+")

    fun search(query: String): List<SettingSearchEntry> {
        val clean = query.trim().lowercase()
        if (clean.isEmpty()) return emptyList()
        val tokens = clean.split(whitespaceRegex).filter { it.isNotEmpty() }
        return allEntries.mapNotNull { entry ->
            val titleMatch = entry.title.lowercase()
            val catMatch = entry.categoryId.title.lowercase()
            val descMatch = entry.description.lowercase()
            val aliasText = entry.aliases.joinToString(" ").lowercase()
            val combined = "$titleMatch $catMatch $descMatch $aliasText"
            if (tokens.all { combined.contains(it) }) {
                val score = when {
                    titleMatch.startsWith(clean) -> 100
                    titleMatch.contains(clean) -> 80
                    aliasText.contains(clean) -> 60
                    catMatch.contains(clean) -> 40
                    else -> 20
                }
                entry to score
            } else null
        }.sortedByDescending { it.second }.map { it.first }
    }
}
