package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.LyricLineEntity
import com.example.data.local.TrackEntity
import com.example.domain.PlaylistCodec
import com.example.ui.components.AlbumArtwork
import com.example.ui.components.VelvetBottomSheetHeader
import com.example.ui.theme.LocalVelvetSemanticColors
import com.example.ui.theme.LocalVelvetSpacing
import com.example.ui.theme.VelvetShapes
import com.example.ui.theme.velvetSwitchColors
import com.example.ui.theme.velvetTextFieldColors

@Composable
fun TrackTagEditorSheet(
    track: TrackEntity,
    onDismiss: () -> Unit,
    onSave: (TrackEntity, Uri?) -> Unit,
    onRemoveFromLibrary: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var title by remember(track.id) { mutableStateOf(track.title) }
    var artist by remember(track.id) { mutableStateOf(track.artist) }
    var album by remember(track.id) { mutableStateOf(track.album) }
    var albumArtist by remember(track.id) { mutableStateOf(track.albumArtist) }
    var genre by remember(track.id) { mutableStateOf(track.genre) }
    var composer by remember(track.id) { mutableStateOf(track.composer) }
    var yearStr by remember(track.id) { mutableStateOf(if (track.releaseYear > 0) track.releaseYear.toString() else "") }
    var trackNumStr by remember(track.id) { mutableStateOf(if (track.trackNumber > 0) track.trackNumber.toString() else "") }
    var discNumStr by remember(track.id) { mutableStateOf(track.discNumber.toString()) }
    var bpmStr by remember(track.id) { mutableStateOf(track.bpm.toString()) }
    var comment by remember(track.id) { mutableStateOf(track.comment) }
    var rating by remember(track.id) { mutableIntStateOf(track.rating) }
    var pendingArtworkUri by remember(track.id) { mutableStateOf<Uri?>(null) }
    var clearArtwork by remember(track.id) { mutableStateOf(false) }
    var artworkPickerError by remember(track.id) { mutableStateOf<String?>(null) }
    var showRemoveConfirm by remember { mutableStateOf(false) }

    val artworkPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                pendingArtworkUri = uri
                clearArtwork = false
            }
        }
    )

    val spacing = LocalVelvetSpacing.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 640.dp)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = spacing.xl)
            .padding(bottom = spacing.lg),
        verticalArrangement = Arrangement.spacedBy(spacing.sm)
    ) {
        VelvetBottomSheetHeader(
            title = "Edit Song Info",
            onClose = onDismiss,
            trailingActions = {
                IconButton(
                    onClick = {
                        title = track.title
                        artist = track.artist
                        album = track.album
                        albumArtist = track.albumArtist
                        genre = track.genre
                        composer = track.composer
                        yearStr = if (track.releaseYear > 0) track.releaseYear.toString() else ""
                        trackNumStr = if (track.trackNumber > 0) track.trackNumber.toString() else ""
                        discNumStr = track.discNumber.toString()
                        bpmStr = track.bpm.toString()
                        comment = track.comment
                        rating = track.rating
                        pendingArtworkUri = null
                        clearArtwork = false
                    },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Filled.Restore, contentDescription = "Undo tag edits")
                }
            }
        )

        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(spacing.sm)
        ) {

        // Artwork + Rating row
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.md),
            modifier = Modifier.fillMaxWidth()
        ) {
            AlbumArtwork(
                artworkKey = when {
                    clearArtwork -> ""
                    pendingArtworkUri != null -> pendingArtworkUri.toString()
                    else -> track.artworkKey
                },
                contentDescription = track.title,
                modifier = Modifier.size(64.dp),
                shape = MaterialTheme.shapes.medium
            )
            val semantic = LocalVelvetSemanticColors.current
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    OutlinedButton(
                        onClick = {
                            artworkPickerError = null
                            runCatching {
                                artworkPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }.onFailure {
                                artworkPickerError = "No photo picker available on this device"
                            }
                        },
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("tag_pick_artwork_button")
                    ) {
                        Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(spacing.xs))
                        Text("Cover")
                    }
                    if (track.artworkKey.isNotBlank() || pendingArtworkUri != null) {
                        TextButton(
                            onClick = {
                                clearArtwork = true
                                pendingArtworkUri = null
                                artworkPickerError = null
                            },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) { Text("Clear") }
                    }
                }
                artworkPickerError?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    (1..5).forEach { star ->
                        IconButton(
                            onClick = { rating = if (rating == star) 0 else star },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = if (star <= rating) Icons.Filled.Star else Icons.Filled.StarBorder,
                                contentDescription = "Rate $star stars",
                                tint = if (star <= rating) semantic.lossless else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        }

        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Title") },
            singleLine = true,
            shape = VelvetShapes.inputField,
            colors = velvetTextFieldColors(),
            modifier = Modifier.fillMaxWidth().testTag("tag_title_input")
        )
        OutlinedTextField(
            value = artist,
            onValueChange = { artist = it },
            label = { Text("Artist") },
            singleLine = true,
            shape = VelvetShapes.inputField,
            colors = velvetTextFieldColors(),
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = album,
                onValueChange = { album = it },
                label = { Text("Album") },
                singleLine = true,
                shape = VelvetShapes.inputField,
                colors = velvetTextFieldColors(),
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = albumArtist,
                onValueChange = { albumArtist = it },
                label = { Text("Album Artist") },
                singleLine = true,
                shape = VelvetShapes.inputField,
                colors = velvetTextFieldColors(),
                modifier = Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = genre,
                onValueChange = { genre = it },
                label = { Text("Genre") },
                singleLine = true,
                shape = VelvetShapes.inputField,
                colors = velvetTextFieldColors(),
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = composer,
                onValueChange = { composer = it },
                label = { Text("Composer") },
                singleLine = true,
                shape = VelvetShapes.inputField,
                colors = velvetTextFieldColors(),
                modifier = Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = yearStr,
                onValueChange = { yearStr = it.filter(Char::isDigit).take(4) },
                label = { Text("Year") },
                singleLine = true,
                shape = VelvetShapes.inputField,
                colors = velvetTextFieldColors(),
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = trackNumStr,
                onValueChange = { trackNumStr = it.filter(Char::isDigit).take(3) },
                label = { Text("Track #") },
                singleLine = true,
                shape = VelvetShapes.inputField,
                colors = velvetTextFieldColors(),
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = discNumStr,
                onValueChange = { discNumStr = it.filter(Char::isDigit).take(2) },
                label = { Text("Disc") },
                singleLine = true,
                shape = VelvetShapes.inputField,
                colors = velvetTextFieldColors(),
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = bpmStr,
                onValueChange = { bpmStr = it.filter(Char::isDigit).take(3) },
                label = { Text("BPM") },
                singleLine = true,
                shape = VelvetShapes.inputField,
                colors = velvetTextFieldColors(),
                modifier = Modifier.weight(1f)
            )
        }
        OutlinedTextField(
            value = comment,
            onValueChange = { comment = it },
            label = { Text("Notes / Comment") },
            maxLines = 2,
            shape = VelvetShapes.inputField,
            colors = velvetTextFieldColors(),
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            text = "Location: ${track.folderPath.ifBlank { "Device Storage" }}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(spacing.md), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = { showRemoveConfirm = true },
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.weight(1f).minimumInteractiveComponentSize()
            ) {
                Icon(Icons.Filled.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Remove")
            }
            Button(
                onClick = {
                    val updated = track.copy(
                        title = title.trim().ifBlank { track.title },
                        artist = artist.trim().ifBlank { "Unknown Artist" },
                        album = album.trim().ifBlank { "Unknown Album" },
                        albumArtist = albumArtist.trim(),
                        genre = genre.trim().ifBlank { "Local" },
                        composer = composer.trim(),
                        releaseYear = yearStr.toIntOrNull() ?: 0,
                        trackNumber = trackNumStr.toIntOrNull() ?: 0,
                        discNumber = (discNumStr.toIntOrNull() ?: 1).coerceAtLeast(1),
                        bpm = (bpmStr.toIntOrNull() ?: track.bpm).coerceIn(30, 300),
                        comment = comment.trim(),
                        rating = rating,
                        artworkKey = if (clearArtwork) "" else track.artworkKey
                    )
                    onSave(updated, pendingArtworkUri)
                },
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("tag_save_button")
            ) {
                Text("Save Tags")
            }
        }
    }

    if (showRemoveConfirm) {
        AlertDialog(
            onDismissRequest = { showRemoveConfirm = false },
            shape = VelvetShapes.dialog,
            title = { Text("Remove from Library?") },
            text = { Text("Removes \"${track.title}\" from VelvetWave's database without deleting the audio file on your device.") },
            confirmButton = {
                Button(onClick = {
                    showRemoveConfirm = false
                    onRemoveFromLibrary(track.id)
                }) { Text("Remove") }
            },
            dismissButton = {
                TextButton(onClick = { showRemoveConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun EditLyricsDialog(
    trackTitle: String,
    existingLines: List<LyricLineEntity>,
    onDismiss: () -> Unit,
    onSaveRawText: (String) -> Unit
) {
    val initialText = remember(existingLines) {
        if (existingLines.isEmpty()) "" else PlaylistCodec.exportLrc(existingLines)
    }
    var rawText by remember(initialText) { mutableStateOf(initialText) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = VelvetShapes.dialog,
        title = { Text("Edit Lyrics • $trackTitle") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Paste [mm:ss.xx] LRC lines or plain text (auto-timed evenly across the track).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = rawText,
                    onValueChange = { rawText = it },
                    minLines = 6,
                    maxLines = 12,
                    shape = VelvetShapes.inputField,
                    colors = velvetTextFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("lyrics_editor_input")
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                onSaveRawText(rawText)
                onDismiss()
            }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun SmartPlaylistBuilderDialog(
    onDismiss: () -> Unit,
    onCreate: (name: String, ruleType: String, ruleValue: String, losslessOnly: Boolean, minRating: Int, limitCount: Int) -> Unit
) {
    val ruleOptions = listOf(
        "MOST_PLAYED" to "Most Played",
        "RECENTLY_ADDED" to "Recently Added",
        "NEVER_PLAYED" to "Never Played",
        "MIN_RATING" to "High Rated",
        "ARTIST_MATCH" to "By Artist",
        "GENRE_MATCH" to "By Genre",
        "YEAR_MATCH" to "By Year",
        "SHORT_TRACKS" to "Short (<3m)",
        "LONG_TRACKS" to "Long (>5m)"
    )

    var name by remember { mutableStateOf("") }
    var ruleType by remember { mutableStateOf("GENRE_MATCH") }
    var ruleValue by remember { mutableStateOf("") }
    var losslessOnly by remember { mutableStateOf(false) }
    var minRating by remember { mutableIntStateOf(0) }
    var limitCount by remember { mutableIntStateOf(50) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = VelvetShapes.dialog,
        title = { Text("New Smart Playlist") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Smart Playlist Name") },
                    singleLine = true,
                    shape = VelvetShapes.inputField,
                    colors = velvetTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(ruleOptions.size) { idx ->
                        val (code, label) = ruleOptions[idx]
                        FilterChip(
                            selected = ruleType == code,
                            onClick = { ruleType = code },
                            shape = VelvetShapes.chip,
                            label = { Text(label) }
                        )
                    }
                }
                if (ruleType in setOf("ARTIST_MATCH", "GENRE_MATCH", "YEAR_MATCH")) {
                    OutlinedTextField(
                        value = ruleValue,
                        onValueChange = { ruleValue = it },
                        label = {
                            Text(
                                when (ruleType) {
                                    "ARTIST_MATCH" -> "Artist contains"
                                    "YEAR_MATCH" -> "Release Year (e.g. 2024)"
                                    else -> "Genre contains"
                                }
                            )
                        },
                        singleLine = true,
                        shape = VelvetShapes.inputField,
                        colors = velvetTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Lossless Formats Only", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = losslessOnly,
                        onCheckedChange = { losslessOnly = it },
                        colors = velvetSwitchColors()
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Limit: $limitCount tracks", style = MaterialTheme.typography.bodyMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(25, 50, 100).forEach { cap ->
                            FilterChip(
                                selected = limitCount == cap,
                                onClick = { limitCount = cap },
                                shape = VelvetShapes.chip,
                                label = { Text("$cap") }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onCreate(name, ruleType, ruleValue, losslessOnly, minRating, limitCount)
                    onDismiss()
                },
                enabled = name.isNotBlank()
            ) { Text("Create") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
