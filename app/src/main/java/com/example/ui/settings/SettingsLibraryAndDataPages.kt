package com.example.ui.settings

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.core.net.toUri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.SettingsApplications
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.local.TrackEntity
import com.example.data.model.FolderSummary
import com.example.data.model.LibrarySortOption
import com.example.settings.ArtworkFitPreference
import com.example.settings.DebugLogLevel
import com.example.settings.DuplicateImportHandling
import com.example.settings.LyricsTextAlignment
import com.example.settings.PlaylistExportFormat
import com.example.settings.ScanHistoryRecord
import com.example.settings.SettingsCategoryId
import com.example.settings.StorageAndDiagnosticsManager
import com.example.settings.StorageUsageBreakdown
import com.example.settings.ThumbnailQuality
import com.example.settings.UserSettings
import com.example.ui.theme.VelvetShapes
import com.example.ui.theme.velvetTextFieldColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun LibraryScanningCategoryPage(
    settings: UserSettings,
    folders: List<FolderSummary>,
    scanHistory: List<ScanHistoryRecord>,
    hasAudioPermission: Boolean,
    highlightedSettingId: String?,
    onUpdate: ((UserSettings) -> UserSettings) -> Unit,
    onRequestPermission: () -> Unit,
    onAddSafFolder: () -> Unit,
    onRemoveSavedFolder: (String) -> Unit,
    onRescanAll: () -> Unit,
    onToggleExcludedFolder: (String) -> Unit,
    onRequestResetSection: (SettingsCategoryId) -> Unit
) {
    var showExcludedDialog by remember { mutableStateOf(false) }
    var showExtDialog by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(18.dp), modifier = Modifier.fillMaxWidth()) {
        SettingsSectionCard(
            title = "Music Folders & Sources",
            density = settings.interfaceDensity,
            onResetSection = { onRequestResetSection(SettingsCategoryId.LIBRARY_SCANNING) }
        ) {
            val hasSavedFolders = settings.savedFolderUris().isNotEmpty()
            val savedCount = settings.savedFolderUris().size
            SettingsStatusRow(
                settingId = "audio_perm_status",
                title = "Audio access",
                subtitle = when {
                    hasAudioPermission -> "Device music access granted"
                    hasSavedFolders -> "$savedCount ${if (savedCount == 1) "folder" else "folders"} added"
                    else -> "Pick a music folder or allow device audio access"
                },
                statusLabel = when {
                    hasAudioPermission -> "Granted"
                    hasSavedFolders -> "Folder Access"
                    else -> "Limited"
                },
                isPositive = hasAudioPermission || hasSavedFolders,
                isWarning = !hasAudioPermission && !hasSavedFolders
            )
            SettingsActionRow(
                settingId = "add_music_folder",
                title = "Add Music Folder",
                subtitle = "Grant persistent access to a device or SD folder",
                icon = Icons.Filled.CreateNewFolder,
                badge = "$savedCount saved",
                onClick = onAddSafFolder,
                highlightedSettingId = highlightedSettingId
            )
            settings.savedFolderUris().forEach { uriStr ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp)
                ) {
                    Text(
                        text = uriStr.toUri().lastPathSegment ?: uriStr,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { onRemoveSavedFolder(uriStr) }) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Remove folder")
                    }
                }
            }
            SettingsActionRow(
                settingId = "manual_rescan",
                title = when {
                    hasAudioPermission -> "Rescan Device & Saved Folders"
                    hasSavedFolders -> "Rescan Saved Folders"
                    else -> "Grant Permission & Scan Device"
                },
                subtitle = "Check device storage and saved folders for new music",
                icon = Icons.Filled.Refresh,
                onClick = { if (hasAudioPermission || hasSavedFolders) onRescanAll() else onRequestPermission() },
                highlightedSettingId = highlightedSettingId
            )
        }

        SettingsSectionCard(title = "Scanning Rules & Exclusions", density = settings.interfaceDensity) {
            SettingsSwitchRow(
                settingId = "scan_at_startup",
                title = "Scan at startup",
                subtitle = "Check for new songs when opening the app",
                checked = settings.scanAtStartup,
                onCheckedChange = { v -> onUpdate { it.copy(scanAtStartup = v) } },
                highlightedSettingId = highlightedSettingId
            )
            SettingsSwitchRow(
                settingId = "include_subfolders",
                title = "Include subfolders",
                subtitle = "Scan folders inside selected directories",
                checked = settings.includeSubfolders,
                onCheckedChange = { v -> onUpdate { it.copy(includeSubfolders = v) } },
                highlightedSettingId = highlightedSettingId
            )
            SettingsSwitchRow(
                settingId = "scan_hidden_folders",
                title = "Scan hidden folders",
                subtitle = "Include folders starting with '.'",
                checked = settings.scanHiddenFolders,
                onCheckedChange = { v -> onUpdate { it.copy(scanHiddenFolders = v) } },
                highlightedSettingId = highlightedSettingId
            )
            SettingsSwitchRow(
                settingId = "duplicate_detection",
                title = "Duplicate song detection",
                subtitle = "Show potential duplicates in Library Insights",
                checked = settings.duplicateDetection,
                onCheckedChange = { v -> onUpdate { it.copy(duplicateDetection = v) } },
                highlightedSettingId = highlightedSettingId
            )
            val excludedCount = settings.excludedFolders().size
            SettingsActionRow(
                settingId = "excluded_folders",
                title = "Excluded folders",
                subtitle = "$excludedCount ${if (excludedCount == 1) "folder" else "folders"} skipped during scans",
                onClick = { showExcludedDialog = true },
                highlightedSettingId = highlightedSettingId
            )
            SettingsActionRow(
                settingId = "excluded_extensions",
                title = "Excluded file extensions",
                subtitle = settings.excludedExtensions().joinToString(", ").ifBlank { "None excluded" },
                onClick = { showExtDialog = true },
                highlightedSettingId = highlightedSettingId
            )
        }

        SettingsSectionCard(title = "Recent Scan History", density = settings.interfaceDensity) {
            if (scanHistory.isEmpty()) {
                Text(
                    text = "No scan history recorded yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                )
            } else {
                val fmt = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }
                scanHistory.take(5).forEach { rec ->
                    SettingsStatusRow(
                        settingId = "scan_history",
                        title = "${rec.sourceLabel} • ${rec.indexedCount} tracks",
                        subtitle = "${fmt.format(Date(rec.timestampMs))} • ${rec.note}",
                        statusLabel = "${rec.indexedCount}",
                        highlightedSettingId = highlightedSettingId
                    )
                }
            }
        }
    }

    if (showExcludedDialog) {
        val excluded = settings.excludedFolders()
        val allFolders = (folders.map { it.path } + excluded).distinct()
        AlertDialog(
            onDismissRequest = { showExcludedDialog = false },
            shape = VelvetShapes.dialog,
            title = { Text("Excluded Folders") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (allFolders.isEmpty()) {
                        Text("No folders indexed yet.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        allFolders.take(12).forEach { path ->
                            val isEx = excluded.contains(path)
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                Text(path, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                IconButton(onClick = { onToggleExcludedFolder(path) }) {
                                    Icon(if (isEx) Icons.Filled.Restore else Icons.Filled.DeleteOutline, contentDescription = "Toggle exclusion")
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showExcludedDialog = false }) { Text("Done") } }
        )
    }

    if (showExtDialog) {
        var csv by remember { mutableStateOf(settings.excludedExtensionsCsv) }
        AlertDialog(
            onDismissRequest = { showExtDialog = false },
            shape = VelvetShapes.dialog,
            title = { Text("Excluded Extensions") },
            text = {
                OutlinedTextField(
                    value = csv,
                    onValueChange = { csv = it },
                    label = { Text("Pipe-separated (e.g. wma|amr|mid)") },
                    singleLine = true,
                    shape = VelvetShapes.inputField,
                    colors = velvetTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    onUpdate { it.copy(excludedExtensionsCsv = csv) }
                    showExtDialog = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showExtDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun MetadataArtworkCategoryPage(
    settings: UserSettings,
    sampleTrack: TrackEntity?,
    highlightedSettingId: String?,
    onUpdate: ((UserSettings) -> UserSettings) -> Unit,
    onRequestResetSection: (SettingsCategoryId) -> Unit
) {
    var showTemplateDialog by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(18.dp), modifier = Modifier.fillMaxWidth()) {
        SettingsSectionCard(
            title = "Metadata & Artwork Policy",
            density = settings.interfaceDensity,
            onResetSection = { onRequestResetSection(SettingsCategoryId.METADATA_ARTWORK) }
        ) {
            SettingsSwitchRow(
                settingId = "read_embedded_tags",
                title = "Read embedded ID3 / FLAC tags",
                subtitle = "Extract title, artist, album, composer, year & specs on import",
                checked = settings.readEmbeddedTags,
                onCheckedChange = { v -> onUpdate { it.copy(readEmbeddedTags = v) } },
                highlightedSettingId = highlightedSettingId
            )
            SettingsSwitchRow(
                settingId = "preserve_existing_tags",
                title = "Preserve in-app edited tags on rescan",
                subtitle = "Keep custom Tag Editor edits when MediaStore rescans",
                checked = settings.preserveExistingTags,
                onCheckedChange = { v -> onUpdate { it.copy(preserveExistingTags = v) } },
                highlightedSettingId = highlightedSettingId
            )
            SettingsDropdownRow(
                settingId = "artwork_display_preference",
                title = "Thumbnail resolution",
                subtitle = "Size cached for album artwork thumbnails",
                selectedLabel = settings.artworkThumbnailQuality.label,
                options = ThumbnailQuality.entries.map { it to it.label },
                onSelect = { q -> onUpdate { it.copy(artworkThumbnailQuality = q) } },
                highlightedSettingId = highlightedSettingId
            )
            SettingsSegmentedRow(
                settingId = "artwork_fit_pref",
                title = "Artwork framing",
                subtitle = "Fill square bounds or fit aspect ratio",
                options = ArtworkFitPreference.entries.map { it to it.label },
                selected = settings.artworkFitPreference,
                onSelect = { f -> onUpdate { it.copy(artworkFitPreference = f) } },
                highlightedSettingId = highlightedSettingId
            )
            SettingsStatusRow(
                settingId = "online_artwork_policy",
                title = "Online artwork & metadata lookup",
                subtitle = "Disabled in strictly offline-first mode; only local embedded/folder art is read.",
                statusLabel = "Offline Only",
                isPositive = false,
                highlightedSettingId = highlightedSettingId
            )
        }

        SettingsSectionCard(title = "File Organization Template Preview", density = settings.interfaceDensity) {
            val preview = remember(settings.fileOrganizationTemplate, sampleTrack) {
                StorageAndDiagnosticsManager.formatFilenamePreview(settings.fileOrganizationTemplate, sampleTrack)
            }
            SettingsActionRow(
                settingId = "file_organization_template",
                title = "Edit naming pattern",
                subtitle = "Pattern: ${settings.fileOrganizationTemplate}\nPreview: $preview",
                onClick = { showTemplateDialog = true },
                highlightedSettingId = highlightedSettingId
            )
        }
    }

    if (showTemplateDialog) {
        var draft by remember { mutableStateOf(settings.fileOrganizationTemplate) }
        AlertDialog(
            onDismissRequest = { showTemplateDialog = false },
            shape = VelvetShapes.dialog,
            title = { Text("Organization Template") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        label = { Text("Template ({Artist}, {Album}, {Year}, {TrackNumber}, {Title}, {Extension})") },
                        shape = VelvetShapes.inputField,
                        colors = velvetTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        "Preview: ${StorageAndDiagnosticsManager.formatFilenamePreview(draft, sampleTrack)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdate { it.copy(fileOrganizationTemplate = draft) }
                    showTemplateDialog = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showTemplateDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun LyricsCategoryPage(
    settings: UserSettings,
    highlightedSettingId: String?,
    lyricsProviders: List<com.example.lyrics.LyricsProviderDescriptor> = emptyList(),
    lyricsCacheBytes: Long = 0L,
    onClearLyricsCache: () -> Unit = {},
    onUpdate: ((UserSettings) -> UserSettings) -> Unit,
    onRequestResetSection: (SettingsCategoryId) -> Unit
) {
    val disabledIds = remember(settings.disabledLyricsProviderIdsCsv) {
        settings.disabledLyricsProviderIds()
    }
    Column(verticalArrangement = Arrangement.spacedBy(18.dp), modifier = Modifier.fillMaxWidth()) {
        SettingsSectionCard(
            title = "Local Lyrics Sources",
            density = settings.interfaceDensity,
            onResetSection = { onRequestResetSection(SettingsCategoryId.LYRICS) }
        ) {
            SettingsSwitchRow(
                settingId = "embedded_lyrics",
                title = "Load local .lrc & embedded lyrics",
                subtitle = "Read ID3/FLAC/MP4 embedded tags and companion .lrc files",
                checked = settings.loadExternalLrcFiles,
                onCheckedChange = { v -> onUpdate { it.copy(loadExternalLrcFiles = v, useEmbeddedLyrics = v) } },
                highlightedSettingId = highlightedSettingId
            )
            SettingsSwitchRow(
                settingId = "plain_text_lyrics",
                title = "Distribute plain-text lyrics evenly",
                subtitle = "Load companion .txt lyrics and pace untimed lines across track duration",
                checked = settings.loadPlainTextLyrics,
                onCheckedChange = { v -> onUpdate { it.copy(loadPlainTextLyrics = v) } },
                highlightedSettingId = highlightedSettingId
            )
        }

        SettingsSectionCard(
            title = "Online Lyrics Providers & Cache",
            density = settings.interfaceDensity
        ) {
            SettingsSwitchRow(
                settingId = "online_lyrics_enabled",
                title = "Enable online lyrics lookup",
                subtitle = "Fetch missing lyrics from public APIs and cache them for offline use",
                checked = settings.onlineLyricsEnabled,
                onCheckedChange = { v -> onUpdate { it.copy(onlineLyricsEnabled = v) } },
                highlightedSettingId = highlightedSettingId
            )
            SettingsSwitchRow(
                settingId = "lyrics_auto_fetch",
                title = "Auto-discover lyrics on playback",
                subtitle = "Check cache, embedded tags, local files, and enabled providers automatically",
                checked = settings.lyricsAutoFetchOnPlay,
                enabled = settings.onlineLyricsEnabled || settings.loadExternalLrcFiles || settings.useEmbeddedLyrics,
                onCheckedChange = { v -> onUpdate { it.copy(lyricsAutoFetchOnPlay = v) } },
                highlightedSettingId = highlightedSettingId
            )
            lyricsProviders.forEach { provider ->
                val enabled = provider.id !in disabledIds
                SettingsSwitchRow(
                    settingId = "lyrics_provider_${provider.id}",
                    title = provider.displayName,
                    subtitle = "${provider.description} • ${if (provider.supportsSync) "Synced & Plain" else "Plain text"}",
                    checked = enabled,
                    enabled = settings.onlineLyricsEnabled,
                    onCheckedChange = { checked ->
                        val next = disabledIds.toMutableSet()
                        if (checked) next.remove(provider.id) else next.add(provider.id)
                        onUpdate { it.copy(disabledLyricsProviderIdsCsv = next.sorted().joinToString(",")) }
                    },
                    highlightedSettingId = highlightedSettingId
                )
            }
            val cacheKb = lyricsCacheBytes / 1024L
            val cacheLabel = if (cacheKb >= 1024L) {
                String.format(Locale.getDefault(), "%.1f MB", lyricsCacheBytes / 1_048_576.0)
            } else {
                "$cacheKb KB"
            }
            SettingsActionRow(
                settingId = "clear_lyrics_cache",
                title = "Clear cached online lyrics",
                subtitle = "Manual and imported lyrics are kept intact",
                badge = cacheLabel,
                onClick = onClearLyricsCache,
                highlightedSettingId = highlightedSettingId
            )
        }

        SettingsSectionCard(title = "Typography, Alignment & Sync", density = settings.interfaceDensity) {
            SettingsSwitchRow(
                settingId = "highlight_current_lyric",
                title = "Highlight active lyric line",
                subtitle = "Scale and emphasize the currently sung line",
                checked = settings.highlightCurrentLyric,
                onCheckedChange = { v -> onUpdate { it.copy(highlightCurrentLyric = v) } },
                highlightedSettingId = highlightedSettingId
            )
            SettingsSwitchRow(
                settingId = "word_by_word_lyrics",
                title = "Word-by-word sync",
                subtitle = "Highlight individual words when Enhanced LRC timing is available",
                checked = settings.lyricsWordByWordEnabled,
                onCheckedChange = { v -> onUpdate { it.copy(lyricsWordByWordEnabled = v) } },
                highlightedSettingId = highlightedSettingId
            )
            SettingsSwitchRow(
                settingId = "show_lyrics_translation",
                title = "Show translations by default",
                subtitle = "Display bilingual lyric lines when provided",
                checked = settings.lyricsShowTranslation,
                onCheckedChange = { v -> onUpdate { it.copy(lyricsShowTranslation = v) } },
                highlightedSettingId = highlightedSettingId
            )
            SettingsSwitchRow(
                settingId = "lyrics_plain_mode_default",
                title = "Default to plain reading mode",
                subtitle = "Show lyrics without auto-scrolling until switched to Synced",
                checked = settings.lyricsPlainModeDefault,
                onCheckedChange = { v -> onUpdate { it.copy(lyricsPlainModeDefault = v) } },
                highlightedSettingId = highlightedSettingId
            )
            SettingsSwitchRow(
                settingId = "synchronized_scrolling",
                title = "Synchronized auto-scroll",
                subtitle = "Keep active lyric centered as playback advances",
                checked = settings.synchronizedScrolling,
                onCheckedChange = { v -> onUpdate { it.copy(synchronizedScrolling = v) } },
                highlightedSettingId = highlightedSettingId
            )
            SettingsSegmentedRow(
                settingId = "lyrics_alignment",
                title = "Text alignment",
                subtitle = "Start-aligned or centered lyric stage",
                options = LyricsTextAlignment.entries.map { it to it.label },
                selected = settings.lyricsAlignment,
                onSelect = { a -> onUpdate { it.copy(lyricsAlignment = a) } },
                highlightedSettingId = highlightedSettingId
            )
            SettingsSliderRow(
                settingId = "lyrics_font_size",
                title = "Lyrics font size",
                subtitle = "Size in sp on Now Playing Lyrics pane",
                value = settings.lyricFontSizeSp.toFloat(),
                valueRange = 16f..34f,
                valueLabel = "${settings.lyricFontSizeSp} sp",
                onValueChange = { v -> onUpdate { it.copy(lyricFontSizeSp = v.roundToInt()) } },
                highlightedSettingId = highlightedSettingId
            )
            SettingsSliderRow(
                settingId = "lyrics_line_spacing",
                title = "Line spacing",
                subtitle = "Vertical gap between lyric lines",
                value = settings.lyricsLineSpacingDp.toFloat(),
                valueRange = 4f..24f,
                valueLabel = "${settings.lyricsLineSpacingDp} dp",
                onValueChange = { v -> onUpdate { it.copy(lyricsLineSpacingDp = v.roundToInt()) } },
                highlightedSettingId = highlightedSettingId
            )
            SettingsSliderRow(
                settingId = "global_lyrics_offset",
                title = "Global synchronization offset",
                subtitle = "Shift lyric timing earlier (-) or later (+)",
                value = settings.lyricOffsetMs.toFloat(),
                valueRange = -5000f..5000f,
                valueLabel = String.format(Locale.getDefault(), "%+.1fs", settings.lyricOffsetMs / 1000f),
                onValueChange = { v -> onUpdate { it.copy(lyricOffsetMs = (v / 100f).roundToInt() * 100L) } },
                highlightedSettingId = highlightedSettingId
            )
        }
    }
}

@Composable
fun PlaylistsCategoryPage(
    settings: UserSettings,
    highlightedSettingId: String?,
    onUpdate: ((UserSettings) -> UserSettings) -> Unit,
    onRequestResetSection: (SettingsCategoryId) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(18.dp), modifier = Modifier.fillMaxWidth()) {
        SettingsSectionCard(
            title = "Import, Export & Smart Rules",
            density = settings.interfaceDensity,
            onResetSection = { onRequestResetSection(SettingsCategoryId.PLAYLISTS) }
        ) {
            SettingsDropdownRow(
                settingId = "default_playlist_sort",
                title = "Default library & playlist sort",
                subtitle = "Initial sort criterion",
                selectedLabel = settings.defaultPlaylistSort.label,
                options = LibrarySortOption.entries.map { it to it.label },
                onSelect = { opt -> onUpdate { it.copy(defaultPlaylistSort = opt) } },
                highlightedSettingId = highlightedSettingId
            )
            SettingsDropdownRow(
                settingId = "playlist_export_format",
                title = "Default export format",
                subtitle = "Preferred playlist format for exports",
                selectedLabel = settings.playlistExportFormat.label,
                options = PlaylistExportFormat.entries.map { it to it.label },
                onSelect = { fmt -> onUpdate { it.copy(playlistExportFormat = fmt) } },
                highlightedSettingId = highlightedSettingId
            )
            SettingsDropdownRow(
                settingId = "duplicate_import_handling",
                title = "Duplicate track handling on import",
                subtitle = "How duplicate entries inside imported playlists are resolved",
                selectedLabel = settings.duplicateImportHandling.label,
                options = DuplicateImportHandling.entries.map { it to it.label },
                onSelect = { d -> onUpdate { it.copy(duplicateImportHandling = d) } },
                highlightedSettingId = highlightedSettingId
            )
            SettingsSwitchRow(
                settingId = "smart_playlist_auto_update",
                title = "Auto-update smart playlists",
                subtitle = "Re-evaluate dynamic smart rules whenever library metadata changes",
                checked = settings.smartPlaylistAutoUpdate,
                onCheckedChange = { v -> onUpdate { it.copy(smartPlaylistAutoUpdate = v) } },
                highlightedSettingId = highlightedSettingId
            )
            SettingsSwitchRow(
                settingId = "confirm_playlist_deletion",
                title = "Confirm before deleting playlists",
                subtitle = "Deleting a playlist never deletes underlying audio files",
                checked = settings.confirmPlaylistDeletion,
                onCheckedChange = { v -> onUpdate { it.copy(confirmPlaylistDeletion = v) } },
                highlightedSettingId = highlightedSettingId
            )
        }
    }
}

@Composable
fun StorageCacheCategoryPage(
    settings: UserSettings,
    storage: StorageUsageBreakdown,
    highlightedSettingId: String?,
    onUpdate: ((UserSettings) -> UserSettings) -> Unit,
    onClearArtworkCache: () -> Unit,
    onClearTempCache: () -> Unit,
    onRebuildLibrary: () -> Unit,
    onClearLibraryRecords: () -> Unit,
    onClearHistory: () -> Unit,
    onRequestResetSection: (SettingsCategoryId) -> Unit
) {
    var confirmClearRecords by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(18.dp), modifier = Modifier.fillMaxWidth()) {
        SettingsSectionCard(
            title = "Measured Storage Breakdown",
            subtitle = "Real filesystem usage; original audio files are never touched by cache cleanup.",
            density = settings.interfaceDensity,
            onResetSection = { onRequestResetSection(SettingsCategoryId.STORAGE_CACHE) }
        ) {
            SettingsStatusRow(
                settingId = "total_app_storage",
                title = "App-managed storage total",
                subtitle = "DB ${StorageAndDiagnosticsManager.formatMb(storage.databaseBytes)} • Artworks ${StorageAndDiagnosticsManager.formatMb(storage.artworkCacheBytes)} • Temp ${StorageAndDiagnosticsManager.formatMb(storage.tempCacheBytes)}",
                statusLabel = StorageAndDiagnosticsManager.formatMb(storage.totalAppManagedBytes),
                highlightedSettingId = highlightedSettingId
            )
            SettingsStatusRow(
                settingId = "indexed_audio_size",
                title = "Indexed source audio footprint",
                subtitle = "Stored on user device storage (read-only)",
                statusLabel = StorageAndDiagnosticsManager.formatMb(storage.indexedSourceBytes),
                isPositive = false
            )
            SettingsSliderRow(
                settingId = "cache_size_limit",
                title = "Cache budget limit",
                subtitle = "Target ceiling for thumbnail & temp caches",
                value = settings.cacheSizeLimitMb.toFloat(),
                valueRange = 50f..2048f,
                valueLabel = "${settings.cacheSizeLimitMb} MB",
                onValueChange = { mb -> onUpdate { it.copy(cacheSizeLimitMb = (mb / 25f).roundToInt() * 25) } },
                highlightedSettingId = highlightedSettingId
            )
        }

        SettingsSectionCard(title = "Cache & Library Index Maintenance", density = settings.interfaceDensity) {
            SettingsActionRow(
                settingId = "clear_artwork_cache",
                title = "Clear artwork thumbnail cache",
                subtitle = "Deletes cached JPEG thumbnails (${StorageAndDiagnosticsManager.formatMb(storage.artworkCacheBytes)}); re-extracted on scan",
                icon = Icons.Filled.CleaningServices,
                onClick = onClearArtworkCache,
                highlightedSettingId = highlightedSettingId
            )
            SettingsActionRow(
                settingId = "clear_temp_cache",
                title = "Clear temporary & Coil cache",
                subtitle = "Frees ${StorageAndDiagnosticsManager.formatMb(storage.tempCacheBytes)} of transient files",
                icon = Icons.Filled.CleaningServices,
                onClick = onClearTempCache,
                highlightedSettingId = highlightedSettingId
            )
            SettingsActionRow(
                settingId = "rebuild_library_database",
                title = "Rebuild library index",
                subtitle = "Re-scans device audio & saved SAF folders non-destructively",
                icon = Icons.Filled.Refresh,
                onClick = onRebuildLibrary,
                highlightedSettingId = highlightedSettingId
            )
            SettingsActionRow(
                settingId = "clear_listening_history",
                title = "Clear listening history & play counts",
                subtitle = "Resets analytics events while preserving songs and playlists",
                icon = Icons.Filled.DeleteOutline,
                destructive = true,
                onClick = onClearHistory
            )
            SettingsActionRow(
                settingId = "clear_library_records",
                title = "Clear indexed library database",
                subtitle = "Removes database index entries only (original audio files remain intact)",
                icon = Icons.Filled.DeleteForever,
                destructive = true,
                onClick = { confirmClearRecords = true }
            )
        }
    }

    if (confirmClearRecords) {
        SettingsResetConfirmDialog(
            title = "Clear Library Index?",
            body = "This removes track & lyric records from VelvetWave's local database. Your actual audio files on device storage will NOT be deleted.",
            confirmLabel = "Clear Index",
            destructive = true,
            onDismiss = { confirmClearRecords = false },
            onConfirm = {
                confirmClearRecords = false
                onClearLibraryRecords()
            }
        )
    }
}

@Composable
fun BackupRestoreCategoryPage(
    settings: UserSettings,
    highlightedSettingId: String?,
    onExportFullBackup: () -> Unit,
    onPreviewRestoreBackup: () -> Unit,
    onExportSettingsOnly: () -> Unit,
    onPreviewImportSettings: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(18.dp), modifier = Modifier.fillMaxWidth()) {
        SettingsSectionCard(
            title = "Full Library & App Backup",
            subtitle = "Exports settings, indexed catalog metadata, lyrics, playlists, smart rules & EQ presets to a local JSON file.",
            density = settings.interfaceDensity
        ) {
            SettingsActionRow(
                settingId = "complete_app_backup",
                title = "Export Complete Local Backup (.json)",
                subtitle = "Save playlists, smart rules, favorites, ratings, EQ presets & preferences",
                icon = Icons.Filled.Backup,
                onClick = onExportFullBackup,
                highlightedSettingId = highlightedSettingId
            )
            SettingsActionRow(
                settingId = "restore_from_backup",
                title = "Preview & Restore Backup (.json)",
                subtitle = "Inspect item counts and choose Merge or Replace before applying",
                icon = Icons.Filled.Restore,
                onClick = onPreviewRestoreBackup,
                highlightedSettingId = highlightedSettingId
            )
        }

        SettingsSectionCard(
            title = "Settings-Only JSON Profile",
            subtitle = "Versioned settings export with SHA-256 checksum & forward-compatible unknown key preservation.",
            density = settings.interfaceDensity
        ) {
            SettingsActionRow(
                settingId = "export_settings_json",
                title = "Export Settings JSON",
                subtitle = "Save portable preferences & custom EQ device profiles",
                icon = Icons.Filled.FileUpload,
                onClick = onExportSettingsOnly,
                highlightedSettingId = highlightedSettingId
            )
            SettingsActionRow(
                settingId = "import_settings_json",
                title = "Preview & Import Settings JSON",
                subtitle = "Validate format & checksum before applying",
                icon = Icons.Filled.FileDownload,
                onClick = onPreviewImportSettings,
                highlightedSettingId = highlightedSettingId
            )
        }
    }
}

@Composable
fun PrivacyAccessibilityAdvancedCategoryPage(
    settings: UserSettings,
    highlightedSettingId: String?,
    onUpdate: ((UserSettings) -> UserSettings) -> Unit,
    onClearRecentSearches: () -> Unit,
    onClearHistory: () -> Unit,
    onExportDiagnostics: () -> Unit,
    onOpenDiagnosticsDialog: () -> Unit,
    onNavigateCategory: (SettingsCategoryId) -> Unit,
    onRequestResetSection: (SettingsCategoryId) -> Unit
) {
    val context = LocalContext.current
    val config = LocalConfiguration.current
    val am = remember { context.getSystemService(AccessibilityManager::class.java) }
    val talkBackOn = am?.isEnabled == true && am.isTouchExplorationEnabled

    Column(verticalArrangement = Arrangement.spacedBy(18.dp), modifier = Modifier.fillMaxWidth()) {
        SettingsSectionCard(
            title = "Privacy",
            density = settings.interfaceDensity,
            onResetSection = { onRequestResetSection(SettingsCategoryId.PRIVACY_ACCESSIBILITY_ADVANCED) }
        ) {
            SettingsStatusRow(
                settingId = "offline_first_mode",
                title = "On-device library",
                subtitle = "All music, playlists, and listening history stay on this device.",
                statusLabel = "On-Device",
                isPositive = true,
                highlightedSettingId = highlightedSettingId
            )
            SettingsSwitchRow(
                settingId = "stats_tracking_enabled",
                title = "Track listening history",
                subtitle = "Record plays and skips locally for mixes and stats",
                checked = settings.statsTrackingEnabled,
                onCheckedChange = { v -> onUpdate { it.copy(statsTrackingEnabled = v) } }
            )
            val recentSearchCount = settings.recentSearches().size
            SettingsActionRow(
                settingId = "clear_search_history",
                title = "Clear library search history",
                subtitle = "$recentSearchCount ${if (recentSearchCount == 1) "search saved" else "searches saved"}",
                onClick = onClearRecentSearches
            )
            SettingsActionRow(
                settingId = "clear_privacy_history",
                title = "Clear play counts & history",
                subtitle = "Reset locally recorded play history",
                destructive = true,
                onClick = onClearHistory
            )
        }

        SettingsSectionCard(title = "Accessibility", density = settings.interfaceDensity) {
            SettingsStatusRow(
                settingId = "talkback_support",
                title = "TalkBack & Touch Exploration",
                subtitle = "Large touch targets and labels enabled across controls",
                statusLabel = if (talkBackOn) "Active" else "Standby",
                isPositive = talkBackOn,
                highlightedSettingId = highlightedSettingId
            )
            SettingsStatusRow(
                settingId = "system_font_scale_status",
                title = "Active font scale",
                subtitle = "System scale ${String.format(Locale.getDefault(), "%.2fx", config.fontScale)} • ${if (settings.followSystemFontScale) "Following OS" else "Custom ${String.format(Locale.getDefault(), "%.2fx", settings.customTextScale)}"}",
                statusLabel = "${(config.fontScale * 100).roundToInt()}%"
            )
            SettingsActionRow(
                settingId = "jump_to_appearance_a11y",
                title = "High Contrast, Motion & Text Scale",
                subtitle = "Open Appearance settings",
                onClick = { onNavigateCategory(SettingsCategoryId.APPEARANCE) }
            )
        }

        SettingsSectionCard(title = "Diagnostics", density = settings.interfaceDensity) {
            SettingsStatusRow(
                settingId = "audio_engine_information",
                title = "Playback & Library Engine",
                subtitle = "Playback engine healthy",
                statusLabel = "Ready",
                highlightedSettingId = highlightedSettingId
            )
            SettingsDropdownRow(
                settingId = "debug_log_level",
                title = "Diagnostic log level",
                subtitle = "Keep recent scan and playback events in memory",
                selectedLabel = settings.debugLogLevel.label,
                options = DebugLogLevel.entries.map { it to it.label },
                onSelect = { lvl -> onUpdate { it.copy(debugLogLevel = lvl) } }
            )
            SettingsActionRow(
                settingId = "open_audio_diagnostics",
                title = "Audio Details",
                subtitle = "View active output, sample rates, and equalizer status",
                onClick = onOpenDiagnosticsDialog
            )
            SettingsActionRow(
                settingId = "export_diagnostic_report",
                title = "Export Diagnostic Report (.txt)",
                subtitle = "Save device audio info and recent logs to a text file",
                icon = Icons.Filled.FileDownload,
                onClick = onExportDiagnostics
            )
        }
    }
}

@Composable
fun AboutSupportCategoryPage(
    settings: UserSettings,
    highlightedSettingId: String?,
    onUpdate: ((UserSettings) -> UserSettings) -> Unit,
    onOpenLicenses: () -> Unit,
    onOpenCapabilityMatrix: () -> Unit,
    onOpenStats: () -> Unit,
    onRequestResetAll: () -> Unit
) {
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(18.dp), modifier = Modifier.fillMaxWidth()) {
        AppUpdateSection(
            settings = settings,
            highlightedSettingId = highlightedSettingId,
            onUpdate = onUpdate
        )

        SettingsSectionCard(title = "About VelvetWave", density = settings.interfaceDensity) {
            SettingsStatusRow(
                settingId = "app_version",
                title = "VelvetWave",
                subtitle = "Version ${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE}) • Local Music Player",
                statusLabel = "v${BuildConfig.VERSION_NAME}",
                highlightedSettingId = highlightedSettingId
            )
            SettingsActionRow(
                settingId = "open_library_insights",
                title = "Library Insights",
                subtitle = "Play counts, lossless files, duplicates, and listening time",
                icon = Icons.Filled.Info,
                onClick = onOpenStats
            )
            SettingsActionRow(
                settingId = "capability_matrix",
                title = "Feature Support",
                subtitle = "Check hardware audio and system support",
                icon = Icons.AutoMirrored.Filled.HelpOutline,
                onClick = onOpenCapabilityMatrix
            )
            SettingsActionRow(
                settingId = "open_source_licenses",
                title = "Open-Source Licenses",
                subtitle = "Libraries and bundled fonts",
                onClick = onOpenLicenses
            )
        }

        SettingsSectionCard(title = "Application Maintenance", density = settings.interfaceDensity) {
            SettingsActionRow(
                settingId = "open_android_app_info",
                title = "Open Android App Details",
                subtitle = "Manage system permissions & storage in Android Settings",
                icon = Icons.Filled.SettingsApplications,
                onClick = {
                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.fromParts("package", context.packageName, null)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    runCatching { context.startActivity(intent) }
                }
            )
            SettingsActionRow(
                settingId = "reset_all_settings",
                title = "Reset all settings to defaults",
                subtitle = "Restores default preferences without deleting songs, playlists, or play history",
                icon = Icons.Filled.RestartAlt,
                destructive = true,
                onClick = onRequestResetAll,
                highlightedSettingId = highlightedSettingId
            )
        }
    }
}
