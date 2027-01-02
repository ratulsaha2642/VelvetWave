package com.example.ui.library

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalVelvetMotion
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Pure Compose, zero-overhead alphabet index builder.
 * Groups leading digits/symbols under "#", ASCII letters under A-Z,
 * and preserves non-Latin first characters (e.g. Bengali) under their own bucket.
 */
fun sectionBucketFor(raw: String): String {
    val trimmed = raw.trimStart()
    if (trimmed.isEmpty()) return "#"
    val ch = trimmed[0]
    return when {
        ch.isDigit() -> "#"
        ch in 'a'..'z' -> ch.uppercaseChar().toString()
        ch in 'A'..'Z' -> ch.toString()
        ch.isLetter() -> ch.toString()
        else -> "#"
    }
}

data class AlphabetIndexData(
    val sections: List<String>,
    val sectionToItemIndex: Map<String, Int>,
    val itemIndexOffset: Int = 0
)

fun buildAlphabetIndex(
    labels: List<String>,
    itemIndexOffset: Int = 0
): AlphabetIndexData {
    if (labels.isEmpty()) return AlphabetIndexData(emptyList(), emptyMap(), itemIndexOffset)
    val map = LinkedHashMap<String, Int>(28)
    for (i in labels.indices) {
        val bucket = sectionBucketFor(labels[i])
        if (bucket !in map) {
            map[bucket] = i + itemIndexOffset
        }
    }
    return AlphabetIndexData(
        sections = map.keys.toList(),
        sectionToItemIndex = map,
        itemIndexOffset = itemIndexOffset
    )
}

fun buildAlphabetGridRowIndex(
    labels: List<String>,
    columnCount: Int,
    itemIndexOffset: Int = 0
): AlphabetIndexData {
    if (labels.isEmpty()) return AlphabetIndexData(emptyList(), emptyMap(), itemIndexOffset)
    val safeCols = columnCount.coerceAtLeast(1)
    val map = LinkedHashMap<String, Int>(28)
    for (i in labels.indices) {
        val bucket = sectionBucketFor(labels[i])
        if (bucket !in map) {
            map[bucket] = (i / safeCols) + itemIndexOffset
        }
    }
    return AlphabetIndexData(
        sections = map.keys.toList(),
        sectionToItemIndex = map,
        itemIndexOffset = itemIndexOffset
    )
}

@Composable
fun AlphabetFastScroller(
    indexData: AlphabetIndexData,
    listState: LazyListState,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val currentVisibleIndex by remember(listState, indexData) {
        derivedStateOf { listState.firstVisibleItemIndex }
    }
    AlphabetFastScrollerContent(
        indexData = indexData,
        currentVisibleIndex = currentVisibleIndex,
        onJumpToIndex = { target ->
            scope.launch { listState.scrollToItem(target) }
        },
        modifier = modifier
    )
}

@Composable
fun AlphabetFastScroller(
    indexData: AlphabetIndexData,
    gridState: LazyGridState,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val currentVisibleIndex by remember(gridState, indexData) {
        derivedStateOf { gridState.firstVisibleItemIndex }
    }
    AlphabetFastScrollerContent(
        indexData = indexData,
        currentVisibleIndex = currentVisibleIndex,
        onJumpToIndex = { target ->
            scope.launch { gridState.scrollToItem(target) }
        },
        modifier = modifier
    )
}

@Composable
private fun AlphabetFastScrollerContent(
    indexData: AlphabetIndexData,
    currentVisibleIndex: Int,
    onJumpToIndex: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val sections = indexData.sections
    if (sections.size < 2) return

    val motion = LocalVelvetMotion.current
    val haptics = LocalHapticFeedback.current
    var trackHeightPx by remember { mutableFloatStateOf(1f) }
    var isScrubbing by remember { mutableStateOf(false) }
    var activeLetter by remember { mutableStateOf<String?>(null) }

    val highlightedSection = remember(currentVisibleIndex, indexData, activeLetter, isScrubbing) {
        if (isScrubbing && activeLetter != null) return@remember activeLetter
        var match: String? = sections.firstOrNull()
        for ((letter, startIdx) in indexData.sectionToItemIndex) {
            if (startIdx <= currentVisibleIndex) match = letter else break
        }
        match
    }

    fun selectAtY(yPx: Float) {
        val clamped = yPx.coerceIn(0f, trackHeightPx.coerceAtLeast(1f))
        val fraction = clamped / trackHeightPx.coerceAtLeast(1f)
        val bucketIdx = (fraction * sections.lastIndex).roundToInt().coerceIn(0, sections.lastIndex)
        val letter = sections[bucketIdx]
        if (letter != activeLetter) {
            activeLetter = letter
            if (!motion.isLowEndDevice) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            val targetIdx = indexData.sectionToItemIndex[letter] ?: return
            onJumpToIndex(targetIdx)
        }
    }

    val displayedSections = remember(sections) {
        if (sections.size <= 20) sections
        else {
            // Keep rail visually uncrowded on compact screens while preserving full scrub precision.
            val step = (sections.size - 1).toFloat() / 17f
            buildList {
                for (i in 0..17) {
                    val item = sections[(i * step).roundToInt().coerceIn(0, sections.lastIndex)]
                    if (lastOrNull() != item) add(item)
                }
            }
        }
    }

    Box(modifier = modifier.fillMaxHeight()) {
        // Floating letter indicator pill shown while dragging or tapping the rail
        val showBubble = isScrubbing && activeLetter != null
        val bubbleContent: @Composable () -> Unit = {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shadowElevation = if (motion.isLowEndDevice) 0.dp else 2.dp,
                modifier = Modifier
                    .padding(end = 40.dp)
                    .size(48.dp)
                    .testTag("fast_scroller_bubble")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = activeLetter.orEmpty(),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        if (motion.isReduced || motion.isLowEndDevice) {
            if (showBubble) {
                Box(modifier = Modifier.align(Alignment.CenterEnd)) {
                    bubbleContent()
                }
            }
        } else {
            AnimatedVisibility(
                visible = showBubble,
                enter = fadeIn(motion.fastTween(100)),
                exit = fadeOut(motion.fastTween(160)),
                modifier = Modifier.align(Alignment.CenterEnd)
            ) {
                bubbleContent()
            }
        }

        val colorScheme = MaterialTheme.colorScheme
        val labelSmall = MaterialTheme.typography.labelSmall
        val railColor = remember(isScrubbing, colorScheme.surfaceContainerHighest, colorScheme.surfaceContainerLow) {
            if (isScrubbing) colorScheme.surfaceContainerHighest.copy(alpha = 0.85f)
            else colorScheme.surfaceContainerLow.copy(alpha = 0.55f)
        }
        val activeTextStyle = remember(labelSmall) {
            labelSmall.copy(
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold,
                lineHeight = 11.sp
            )
        }
        val inactiveTextStyle = remember(labelSmall) {
            labelSmall.copy(
                fontSize = 9.sp,
                fontWeight = FontWeight.Medium,
                lineHeight = 11.sp
            )
        }
        val activeLetterColor = colorScheme.primary
        val inactiveLetterColor = remember(colorScheme.onSurfaceVariant) {
            colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
        }

        // Compact, responsive touch rail
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .width(28.dp)
                .padding(vertical = 8.dp)
                .clip(CircleShape)
                .background(railColor)
                .onSizeChanged { trackHeightPx = it.height.toFloat().coerceAtLeast(1f) }
                .pointerInput(sections, indexData) {
                    detectTapGestures { offset ->
                        isScrubbing = true
                        activeLetter = null
                        selectAtY(offset.y)
                        isScrubbing = false
                    }
                }
                .pointerInput(sections, indexData) {
                    detectVerticalDragGestures(
                        onDragStart = { offset ->
                            isScrubbing = true
                            activeLetter = null
                            selectAtY(offset.y)
                        },
                        onDragEnd = {
                            isScrubbing = false
                            activeLetter = null
                        },
                        onDragCancel = {
                            isScrubbing = false
                            activeLetter = null
                        },
                        onVerticalDrag = { change, _ ->
                            change.consume()
                            selectAtY(change.position.y)
                        }
                    )
                }
                .semantics {
                    contentDescription = "Alphabet fast scroller, ${activeLetter ?: highlightedSection ?: ""}"
                }
                .testTag("alphabet_fast_scroller")
        ) {
            Column(
                verticalArrangement = Arrangement.SpaceEvenly,
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxHeight()
                    .padding(vertical = 4.dp)
            ) {
                displayedSections.forEach { letter ->
                    val isActive = letter == highlightedSection
                    Text(
                        text = letter,
                        style = if (isActive) activeTextStyle else inactiveTextStyle,
                        color = if (isActive) activeLetterColor else inactiveLetterColor,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
