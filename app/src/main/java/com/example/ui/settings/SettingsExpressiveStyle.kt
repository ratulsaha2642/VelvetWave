package com.example.ui.settings

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.settings.CardShapeStyle
import com.example.settings.SettingsCategoryId
import com.example.ui.theme.LocalVelvetMotion
import com.example.ui.theme.LocalVelvetSemanticColors
import com.example.ui.theme.LocalVelvetThemeBehavior
import com.example.ui.theme.VelvetShapeScale

/**
 * Position of an item inside an Android 16–17 Material 3 Expressive segmented card group.
 */
enum class SettingsItemPosition {
    ONLY,
    FIRST,
    MIDDLE,
    LAST
}

/**
 * Computes the outer and inner corner radii for expressive grouped settings containers,
 * honoring the user's [CardShapeStyle] preference.
 */
@Composable
fun settingsGroupShape(
    position: SettingsItemPosition = SettingsItemPosition.ONLY,
    style: CardShapeStyle = LocalVelvetThemeBehavior.current.cardShapeStyle
): Shape {
    val outer: Dp = when (style) {
        CardShapeStyle.ROUNDED -> 24.dp
        CardShapeStyle.SOFT -> VelvetShapeScale.large
        CardShapeStyle.SHARP -> VelvetShapeScale.small
    }
    val inner: Dp = when (style) {
        CardShapeStyle.ROUNDED -> 6.dp
        CardShapeStyle.SOFT -> VelvetShapeScale.extraSmall
        CardShapeStyle.SHARP -> 2.dp
    }
    return when (position) {
        SettingsItemPosition.ONLY -> RoundedCornerShape(outer)
        SettingsItemPosition.FIRST -> RoundedCornerShape(
            topStart = outer,
            topEnd = outer,
            bottomStart = inner,
            bottomEnd = inner
        )
        SettingsItemPosition.MIDDLE -> RoundedCornerShape(inner)
        SettingsItemPosition.LAST -> RoundedCornerShape(
            topStart = inner,
            topEnd = inner,
            bottomStart = outer,
            bottomEnd = outer
        )
    }
}

/**
 * Full container corner radius for a standalone expressive section card.
 */
@Composable
fun settingsSectionContainerShape(
    style: CardShapeStyle = LocalVelvetThemeBehavior.current.cardShapeStyle
): RoundedCornerShape = when (style) {
    CardShapeStyle.ROUNDED -> RoundedCornerShape(24.dp)
    CardShapeStyle.SOFT -> RoundedCornerShape(VelvetShapeScale.large)
    CardShapeStyle.SHARP -> RoundedCornerShape(VelvetShapeScale.small)
}

/**
 * Subtle hairline divider color matching native Android 16–17 Settings lists.
 */
@Composable
fun settingsDividerColor(): Color =
    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)

/**
 * Harmonized tonal badge colors for each Settings category, derived from the active
 * Material 3 color scheme so Dynamic Color, Light/Dark, High Contrast, and custom
 * accent palettes stay cohesive.
 */
@Composable
fun categoryBadgeColors(categoryId: SettingsCategoryId): Pair<Color, Color> {
    val scheme = MaterialTheme.colorScheme
    val semantic = LocalVelvetSemanticColors.current
    return when (categoryId) {
        SettingsCategoryId.GENERAL -> scheme.primaryContainer to scheme.onPrimaryContainer
        SettingsCategoryId.PLAYBACK,
        SettingsCategoryId.AUDIO_OUTPUT,
        SettingsCategoryId.EQUALIZER_EFFECTS -> scheme.secondaryContainer to scheme.onSecondaryContainer
        SettingsCategoryId.LIBRARY_SCANNING,
        SettingsCategoryId.METADATA_ARTWORK,
        SettingsCategoryId.LYRICS,
        SettingsCategoryId.PLAYLISTS -> scheme.tertiaryContainer to scheme.onTertiaryContainer
        SettingsCategoryId.APPEARANCE -> scheme.primaryContainer to scheme.onPrimaryContainer
        SettingsCategoryId.CONTROLS_SHORTCUTS -> scheme.secondaryContainer to scheme.onSecondaryContainer
        SettingsCategoryId.NOTIFICATIONS_BACKGROUND -> semantic.warningContainer to semantic.onWarningContainer
        SettingsCategoryId.STORAGE_CACHE -> semantic.infoContainer to semantic.onInfoContainer
        SettingsCategoryId.BACKUP_RESTORE -> semantic.successContainer to semantic.onSuccessContainer
        SettingsCategoryId.PRIVACY_ACCESSIBILITY_ADVANCED -> scheme.surfaceContainerHighest to scheme.onSurface
        SettingsCategoryId.ABOUT_SUPPORT -> scheme.surfaceContainerHighest to scheme.onSurfaceVariant
    }
}

/**
 * Clean native Android 16–17 icon tint: muted neutral when unselected, crisp primary
 * when active/selected, avoiding noisy rainbow icon palettes.
 */
@Composable
fun settingsIconTint(selected: Boolean = false): Color =
    if (selected) MaterialTheme.colorScheme.onPrimaryContainer
    else MaterialTheme.colorScheme.onSurfaceVariant

/**
 * Lightweight Material 3 Expressive vertical scrollbar indicator for [LazyListState].
 * Automatically fades in while scrolling and fades out when settled, with zero nested
 * scroll overhead or touch interception.
 */
fun Modifier.settingsVerticalScrollbar(
    state: LazyListState,
    width: Dp = 3.5.dp,
    endInset: Dp = 4.dp,
    verticalPadding: Dp = 8.dp
): Modifier = composed {
    val motion = LocalVelvetMotion.current
    val thumbColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f)
    val shouldShow = state.isScrollInProgress
    val alpha by animateFloatAsState(
        targetValue = if (shouldShow) 1f else 0f,
        animationSpec = tween(
            durationMillis = when {
                motion.isLowEndDevice || motion.isReduced || motion.disableAnimations -> 0
                shouldShow -> 120
                else -> 420
            }
        ),
        label = "settingsScrollbarAlpha"
    )

    drawWithContent {
        drawContent()
        if (alpha <= 0.01f) return@drawWithContent

        val layoutInfo = state.layoutInfo
        val visibleItems = layoutInfo.visibleItemsInfo
        val totalItems = layoutInfo.totalItemsCount
        if (totalItems == 0 || visibleItems.isEmpty()) return@drawWithContent
        if (visibleItems.size >= totalItems && !state.canScrollBackward && !state.canScrollForward) {
            return@drawWithContent
        }

        val viewportHeight = layoutInfo.viewportSize.height.toFloat()
        val padPx = verticalPadding.toPx()
        val trackHeight = (viewportHeight - padPx * 2f).coerceAtLeast(1f)
        val widthPx = width.toPx()
        val insetPx = endInset.toPx()

        val avgItemSize = visibleItems.sumOf { it.size }.toFloat() / visibleItems.size
        val estimatedTotalHeight = (avgItemSize * totalItems).coerceAtLeast(viewportHeight)
        val estimatedOffset = state.firstVisibleItemIndex * avgItemSize + state.firstVisibleItemScrollOffset

        val thumbHeight = ((viewportHeight / estimatedTotalHeight) * trackHeight)
            .coerceIn(28.dp.toPx(), trackHeight * 0.65f)
        val maxScrollOffset = (estimatedTotalHeight - viewportHeight).coerceAtLeast(1f)
        val fraction = (estimatedOffset / maxScrollOffset).coerceIn(0f, 1f)
        val thumbTop = padPx + fraction * (trackHeight - thumbHeight)

        drawRoundRect(
            color = thumbColor.copy(alpha = thumbColor.alpha * alpha),
            topLeft = Offset(x = size.width - widthPx - insetPx, y = thumbTop),
            size = Size(width = widthPx, height = thumbHeight),
            cornerRadius = CornerRadius(widthPx / 2f, widthPx / 2f)
        )
    }
}
