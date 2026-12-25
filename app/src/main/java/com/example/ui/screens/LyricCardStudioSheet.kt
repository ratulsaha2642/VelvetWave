package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.IosShare
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.LyricCardStyle
import com.example.ui.LyricCardDraft
import com.example.ui.components.AlbumArtwork
import com.example.ui.components.LosslessSpecText
import com.example.ui.components.VelvetBottomSheetHeader
import com.example.ui.theme.LocalAlbumPalette
import com.example.ui.theme.LocalVelvetSpacing
import com.example.ui.theme.LyricDarkMutedText
import com.example.ui.theme.LyricEditorialBottom
import com.example.ui.theme.LyricEditorialTop
import com.example.ui.theme.LyricObsidianBottom
import com.example.ui.theme.LyricObsidianTop
import com.example.ui.theme.TextDarkPrimary
import com.example.ui.theme.VelvetShapes
import com.example.ui.theme.velvetTextFieldColors

@Composable
fun LyricCardStudioSheet(
    draft: LyricCardDraft,
    onUpdateDraft: ((LyricCardDraft) -> LyricCardDraft) -> Unit,
    onDismiss: () -> Unit,
    onSharePng: (LyricCardDraft) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAlbumPalette.current
    val auraBackdrop = draft.backdropArgb?.let { Color(it) } ?: palette.deepBackdrop
    val previewBrush = when (draft.style) {
        LyricCardStyle.OBSIDIAN_VINYL -> Brush.linearGradient(listOf(LyricObsidianTop, LyricObsidianBottom))
        LyricCardStyle.ALBUM_AURA -> Brush.linearGradient(listOf(auraBackdrop, LyricObsidianBottom))
        LyricCardStyle.EDITORIAL_MONO -> Brush.verticalGradient(listOf(LyricEditorialTop, LyricEditorialBottom))
    }

    val spacing = LocalVelvetSpacing.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 640.dp)
            .verticalScroll(rememberScrollState())
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = spacing.xl)
            .padding(bottom = spacing.xl)
    ) {
        VelvetBottomSheetHeader(
            title = "Share Lyric Card",
            onClose = onDismiss
        )

        Spacer(Modifier.height(spacing.md))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.large)
                .background(previewBrush)
                .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large)
                .padding(18.dp)
        ) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AlbumArtwork(
                        artworkKey = draft.track.artworkKey,
                        contentDescription = draft.track.title,
                        modifier = Modifier.size(56.dp),
                        shape = MaterialTheme.shapes.small
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = draft.track.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = TextDarkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = draft.track.artist,
                            style = MaterialTheme.typography.bodySmall,
                            color = LyricDarkMutedText
                        )
                        LosslessSpecText(
                            text = draft.track.formatSummary,
                            isLossless = draft.track.isLossless
                        )
                    }
                }

                Spacer(Modifier.height(18.dp))
                Text(
                    text = draft.excerpt.ifBlank { draft.track.title },
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextDarkPrimary
                )
                if (draft.note.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = draft.note.trim(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = LyricDarkMutedText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Spacer(Modifier.height(spacing.md))

        Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
            LyricCardStyle.entries.forEach { style ->
                FilterChip(
                    selected = draft.style == style,
                    onClick = { onUpdateDraft { it.copy(style = style) } },
                    shape = VelvetShapes.chip,
                    label = { Text(style.label, maxLines = 1) }
                )
            }
        }

        Spacer(Modifier.height(spacing.sm))

        OutlinedTextField(
            value = draft.excerpt,
            onValueChange = { txt -> onUpdateDraft { it.copy(excerpt = txt) } },
            label = { Text("Lyric Excerpt") },
            minLines = 2,
            maxLines = 4,
            shape = VelvetShapes.inputField,
            colors = velvetTextFieldColors(),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("studio_excerpt_input")
        )

        Spacer(Modifier.height(spacing.sm))

        OutlinedTextField(
            value = draft.note,
            onValueChange = { txt -> onUpdateDraft { it.copy(note = txt) } },
            label = { Text("Note (Optional)") },
            singleLine = true,
            shape = VelvetShapes.inputField,
            colors = velvetTextFieldColors(),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("studio_note_input")
        )

        Spacer(Modifier.height(spacing.lg))

        Button(
            onClick = { onSharePng(draft) },
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("studio_share_png_button")
        ) {
            Icon(Icons.Filled.IosShare, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(spacing.sm))
            Text(stringResource(R.string.social_share_card))
        }
    }
}
