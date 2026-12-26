package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.ui.theme.LocalVelvetMotion
import com.example.ui.theme.LocalVelvetThemeBehavior
import com.example.ui.theme.ensureAccessibleContrast
import kotlinx.coroutines.isActive

/**
 * Semantic tonal colors for the cassette-inspired music player widget.
 * Preserves the soft lavender & purple identity by default while adapting cleanly
 * to Dark Mode, High Contrast Mode, and Material You Dynamic Color schemes.
 */
@Immutable
data class CassetteWidgetColors(
    val containerSurface: Color,
    val containerBorder: Color,
    val waveTopRight: Color,
    val waveBottomLeftPrimary: Color,
    val waveBottomLeftSecondary: Color,
    val titleInk: Color,
    val subtitleInk: Color,
    val timestampInk: Color,
    val primary: Color,
    val onPrimary: Color,
    val controlSurface: Color,
    val controlContent: Color,
    val controlActiveSurface: Color,
    val controlActiveContent: Color,
    val favoriteInactive: Color,
    val favoriteActive: Color,
    val sliderActive: Color,
    val sliderInactive: Color,
    val windowRim: Color,
    val windowRimBorder: Color,
    val windowCavity: Color,
    val windowCenterGlow: Color,
    val tapeSpoolOuter: Color,
    val tapeSpoolInner: Color,
    val reelHub: Color,
    val reelCutout: Color,
    val isDark: Boolean
)

// Signature soft lavender / purple palette tokens anchored to the reference design
private val LavenderLightSurface = Color(0xFFF4F0FC)
private val LavenderLightWaveTop = Color(0xFFE3D5FB)
private val LavenderLightWaveBottomA = Color(0xFFC5AEF8)
private val LavenderLightWaveBottomB = Color(0xFFD6C4FA)
private val LavenderLightPrimary = Color(0xFF6B47D6)
private val LavenderLightControlBg = Color(0xFFEAE3F8)
private val LavenderLightControlActiveBg = Color(0xFFDDD1F8)
private val LavenderLightControlInk = Color(0xFF231B38)
private val LavenderLightTitle = Color(0xFF1E192B)
private val LavenderLightSubtitle = Color(0xFF5A536D)
private val LavenderLightWindowRim = Color(0xFFFCFAFF)
private val LavenderLightWindowBorder = Color(0xFFDCD1F2)
private val LavenderLightCavity = Color(0xFF241B38)
private val LavenderLightCenterGlow = Color(0xFF8C70DE)
private val LavenderLightSpoolOuter = Color(0xFF3E305E)
private val LavenderLightSpoolInner = Color(0xFF574482)
private val LavenderLightReelHub = Color(0xFFECE6FA)
private val LavenderLightReelCutout = Color(0xFF221936)
private val LavenderLightSliderTrack = Color(0xFFDAD1EC)

private val LavenderDarkSurface = Color(0xFF1C1728)
private val LavenderDarkWaveTop = Color(0xFF2A2140)
private val LavenderDarkWaveBottomA = Color(0xFF3E2F66)
private val LavenderDarkWaveBottomB = Color(0xFF2E2449)
private val LavenderDarkPrimary = Color(0xFFB9A0FF)
private val LavenderDarkOnPrimary = Color(0xFF220E5B)
private val LavenderDarkControlBg = Color(0xFF29223B)
private val LavenderDarkControlActiveBg = Color(0xFF3C3060)
private val LavenderDarkControlInk = Color(0xFFECE7F7)
private val LavenderDarkTitle = Color(0xFFF3EFFB)
private val LavenderDarkSubtitle = Color(0xFFB6AEC9)
private val LavenderDarkWindowRim = Color(0xFF342B4B)
private val LavenderDarkWindowBorder = Color(0xFF473D64)
private val LavenderDarkCavity = Color(0xFF110D1B)
private val LavenderDarkCenterGlow = Color(0xFF6B50B4)
private val LavenderDarkSpoolOuter = Color(0xFF2B2046)
private val LavenderDarkSpoolInner = Color(0xFF44356B)
private val LavenderDarkReelHub = Color(0xFFE5DDF6)
private val LavenderDarkReelCutout = Color(0xFF161124)
private val LavenderDarkSliderTrack = Color(0xFF3A3250)

@Composable
fun rememberCassetteWidgetColors(
    useDynamicPalette: Boolean = false
): CassetteWidgetColors {
    val scheme = MaterialTheme.colorScheme
    val highContrast = LocalVelvetThemeBehavior.current.highContrast
    val isDark = scheme.background.luminance() < 0.5f

    return remember(scheme, isDark, highContrast, useDynamicPalette) {
        if (useDynamicPalette) {
            val baseSurface = if (isDark) {
                lerp(scheme.surfaceContainer, scheme.primary, 0.08f)
            } else {
                lerp(scheme.surfaceContainerLowest, scheme.primaryContainer, 0.24f)
            }
            val minContrast = if (highContrast) 7.0f else 4.5f
            val titleInk = ensureAccessibleContrast(
                scheme.onSurface,
                baseSurface,
                if (isDark) Color.White else Color.Black,
                minContrast
            )
            val subtitleInk = ensureAccessibleContrast(
                scheme.onSurfaceVariant,
                baseSurface,
                if (isDark) Color.White else Color.Black,
                if (highContrast) 5.5f else 4.5f
            )
            val cavity = if (isDark) {
                lerp(Color(0xFF0E0D14), scheme.primary, 0.14f)
            } else {
                lerp(Color(0xFF1D1B26), scheme.primary, 0.20f)
            }
            val rim = if (isDark) {
                lerp(scheme.surfaceContainerHigh, scheme.primary, 0.14f)
            } else {
                lerp(Color.White, scheme.primaryContainer, 0.18f)
            }
            CassetteWidgetColors(
                containerSurface = baseSurface,
                containerBorder = scheme.outlineVariant.copy(alpha = if (highContrast) 0.72f else 0.34f),
                waveTopRight = scheme.primaryContainer.copy(alpha = if (isDark) 0.38f else 0.58f),
                waveBottomLeftPrimary = scheme.primary.copy(alpha = if (isDark) 0.24f else 0.26f),
                waveBottomLeftSecondary = scheme.primaryContainer.copy(alpha = if (isDark) 0.34f else 0.48f),
                titleInk = titleInk,
                subtitleInk = subtitleInk,
                timestampInk = subtitleInk,
                primary = scheme.primary,
                onPrimary = scheme.onPrimary,
                controlSurface = lerp(baseSurface, scheme.surfaceContainerHighest, if (isDark) 0.65f else 0.55f),
                controlContent = titleInk,
                controlActiveSurface = scheme.primaryContainer,
                controlActiveContent = scheme.onPrimaryContainer,
                favoriteInactive = subtitleInk,
                favoriteActive = scheme.primary,
                sliderActive = scheme.primary,
                sliderInactive = scheme.surfaceContainerHighest,
                windowRim = rim,
                windowRimBorder = scheme.outlineVariant.copy(alpha = if (highContrast) 0.75f else 0.42f),
                windowCavity = cavity,
                windowCenterGlow = lerp(cavity, scheme.primary, 0.56f),
                tapeSpoolOuter = lerp(cavity, scheme.primary, 0.22f),
                tapeSpoolInner = lerp(cavity, scheme.primary, 0.36f),
                reelHub = lerp(Color.White, scheme.primaryContainer, 0.28f),
                reelCutout = cavity,
                isDark = isDark
            )
        } else if (isDark) {
            val minContrast = if (highContrast) 7.0f else 4.5f
            val titleInk = ensureAccessibleContrast(LavenderDarkTitle, LavenderDarkSurface, Color.White, minContrast)
            val subtitleInk = ensureAccessibleContrast(LavenderDarkSubtitle, LavenderDarkSurface, Color.White, if (highContrast) 5.5f else 4.5f)
            CassetteWidgetColors(
                containerSurface = LavenderDarkSurface,
                containerBorder = LavenderDarkWindowBorder.copy(alpha = if (highContrast) 0.85f else 0.48f),
                waveTopRight = LavenderDarkWaveTop,
                waveBottomLeftPrimary = LavenderDarkWaveBottomA.copy(alpha = 0.70f),
                waveBottomLeftSecondary = LavenderDarkWaveBottomB.copy(alpha = 0.80f),
                titleInk = titleInk,
                subtitleInk = subtitleInk,
                timestampInk = subtitleInk,
                primary = LavenderDarkPrimary,
                onPrimary = LavenderDarkOnPrimary,
                controlSurface = LavenderDarkControlBg,
                controlContent = LavenderDarkControlInk,
                controlActiveSurface = LavenderDarkControlActiveBg,
                controlActiveContent = LavenderDarkPrimary,
                favoriteInactive = subtitleInk,
                favoriteActive = LavenderDarkPrimary,
                sliderActive = LavenderDarkPrimary,
                sliderInactive = LavenderDarkSliderTrack,
                windowRim = LavenderDarkWindowRim,
                windowRimBorder = LavenderDarkWindowBorder,
                windowCavity = LavenderDarkCavity,
                windowCenterGlow = LavenderDarkCenterGlow,
                tapeSpoolOuter = LavenderDarkSpoolOuter,
                tapeSpoolInner = LavenderDarkSpoolInner,
                reelHub = LavenderDarkReelHub,
                reelCutout = LavenderDarkReelCutout,
                isDark = true
            )
        } else {
            val minContrast = if (highContrast) 7.0f else 4.5f
            val titleInk = ensureAccessibleContrast(LavenderLightTitle, LavenderLightSurface, Color.Black, minContrast)
            val subtitleInk = ensureAccessibleContrast(LavenderLightSubtitle, LavenderLightSurface, Color.Black, if (highContrast) 5.5f else 4.5f)
            CassetteWidgetColors(
                containerSurface = LavenderLightSurface,
                containerBorder = LavenderLightWindowBorder.copy(alpha = if (highContrast) 0.85f else 0.55f),
                waveTopRight = LavenderLightWaveTop.copy(alpha = 0.72f),
                waveBottomLeftPrimary = LavenderLightWaveBottomA.copy(alpha = 0.62f),
                waveBottomLeftSecondary = LavenderLightWaveBottomB.copy(alpha = 0.58f),
                titleInk = titleInk,
                subtitleInk = subtitleInk,
                timestampInk = subtitleInk,
                primary = LavenderLightPrimary,
                onPrimary = Color.White,
                controlSurface = LavenderLightControlBg,
                controlContent = LavenderLightControlInk,
                controlActiveSurface = LavenderLightControlActiveBg,
                controlActiveContent = LavenderLightPrimary,
                favoriteInactive = subtitleInk,
                favoriteActive = LavenderLightPrimary,
                sliderActive = LavenderLightPrimary,
                sliderInactive = LavenderLightSliderTrack,
                windowRim = LavenderLightWindowRim,
                windowRimBorder = LavenderLightWindowBorder,
                windowCavity = LavenderLightCavity,
                windowCenterGlow = LavenderLightCenterGlow,
                tapeSpoolOuter = LavenderLightSpoolOuter,
                tapeSpoolInner = LavenderLightSpoolInner,
                reelHub = LavenderLightReelHub,
                reelCutout = LavenderLightReelCutout,
                isDark = false
            )
        }
    }
}

/**
 * Draws flat, minimal lavender tonal corner accents behind the cassette widget content,
 * matching the reference layout without heavy gradients or photorealistic textures.
 */
internal fun Modifier.cassetteTonalWaves(colors: CassetteWidgetColors): Modifier = drawWithCache {
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) {
        return@drawWithCache onDrawBehind {}
    }

    // Top-right soft organic sweep
    val topRightPath = Path().apply {
        moveTo(w * 0.66f, 0f)
        cubicTo(
            w * 0.69f, h * 0.24f,
            w * 0.87f, h * 0.20f,
            w, h * 0.42f
        )
        lineTo(w, 0f)
        close()
    }

    // Bottom-left layered organic wave
    val bottomLeftBack = Path().apply {
        moveTo(0f, h * 0.66f)
        cubicTo(
            w * 0.14f, h * 0.72f,
            w * 0.17f, h * 0.90f,
            w * 0.30f, h
        )
        lineTo(0f, h)
        close()
    }

    val bottomLeftFront = Path().apply {
        moveTo(0f, h * 0.76f)
        cubicTo(
            w * 0.08f, h * 0.78f,
            w * 0.13f, h * 0.92f,
            w * 0.20f, h
        )
        lineTo(0f, h)
        close()
    }

    onDrawBehind {
        drawPath(topRightPath, color = colors.waveTopRight)
        drawPath(bottomLeftBack, color = colors.waveBottomLeftSecondary)
        drawPath(bottomLeftFront, color = colors.waveBottomLeftPrimary)
    }
}

/**
 * Minimal, Material-friendly cassette tape window with two synchronized rotating reels
 * and progress-linked tape spool geometry. Pauses automatically when playback stops,
 * when reduced-motion/eco mode is active, or when the lifecycle drops below STARTED.
 */
@Composable
fun CassetteWindowVisual(
    isPlaying: Boolean,
    progressFraction: Float,
    colors: CassetteWidgetColors,
    modifier: Modifier = Modifier
) {
    val motion = LocalVelvetMotion.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var isLifecycleActive by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, _ ->
            isLifecycleActive = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val shouldAnimate = isPlaying &&
        isLifecycleActive &&
        !motion.isReduced &&
        !motion.disableAnimations &&
        !motion.ecoMode &&
        !motion.isLowEndDevice &&
        !motion.isExtremeLowEnd

    val rotationState = remember { mutableFloatStateOf(0f) }

    LaunchedEffect(shouldAnimate) {
        if (!shouldAnimate) return@LaunchedEffect
        var lastFrameNanos = withFrameNanos { it }
        while (isActive) {
            withFrameNanos { frameNanos ->
                val deltaSec = ((frameNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                lastFrameNanos = frameNanos
                rotationState.floatValue = (rotationState.floatValue + deltaSec * REEL_DEG_PER_SECOND) % 360f
            }
        }
    }

    val clampedProgress = progressFraction.coerceIn(0f, 1f)
    val windowCd = stringResource(R.string.cassette_cd_window)
    val outerShape = remember { RoundedCornerShape(percent = 50) }

    Box(
        modifier = modifier
            .clip(outerShape)
            .background(colors.windowRim)
            .border(width = 1.dp, color = colors.windowRimBorder, shape = outerShape)
            .padding(5.dp)
            .semantics { contentDescription = windowCd }
    ) {
        // Hardware-clipped inner cavity — eliminates per-frame Path + clipPath allocations
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .clip(outerShape)
                .background(colors.windowCavity)
        ) {
            val w = maxWidth
            val h = maxHeight
            if (w <= 0.dp || h <= 0.dp) return@BoxWithConstraints

            val hubInset = (h * 0.50f).coerceAtMost(w * 0.28f)
            val hubOuterRadius = h * 0.345f
            val reelDiameter = hubOuterRadius * 2f

            // Static cavity gradients & progress-linked spool rings (redraws only on progress/color/size change)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val cw = size.width
                        val ch = size.height
                        if (cw <= 0f || ch <= 0f) {
                            return@drawWithCache onDrawBehind {}
                        }
                        val centerGlowBrush = Brush.horizontalGradient(
                            0.0f to colors.windowCavity,
                            0.28f to colors.windowCavity,
                            0.50f to colors.windowCenterGlow.copy(alpha = 0.88f),
                            0.72f to colors.windowCavity,
                            1.0f to colors.windowCavity
                        )
                        val verticalDepthBrush = Brush.verticalGradient(
                            0.0f to colors.windowCavity.copy(alpha = 0.42f),
                            0.24f to Color.Transparent,
                            0.76f to Color.Transparent,
                            1.0f to colors.windowCavity.copy(alpha = 0.46f)
                        )
                        val insetPx = (ch * 0.50f).coerceAtMost(cw * 0.28f)
                        val leftCenter = Offset(x = insetPx, y = ch / 2f)
                        val rightCenter = Offset(x = cw - insetPx, y = ch / 2f)
                        val innerRadiusPx = ch * 0.345f
                        val maxSpoolExtra = ch * 0.48f

                        onDrawBehind {
                            // Soft horizontal center tape glow echoing the reference window bridge
                            drawRect(brush = centerGlowBrush)

                            // Progress-linked tape spool thickness (left empties, right fills)
                            val leftSpoolOuter = innerRadiusPx + maxSpoolExtra * (0.28f + 0.62f * (1f - clampedProgress))
                            val rightSpoolOuter = innerRadiusPx + maxSpoolExtra * (0.28f + 0.62f * clampedProgress)

                            drawTapeSpoolRings(
                                center = leftCenter,
                                outerRadius = leftSpoolOuter,
                                innerRadius = innerRadiusPx,
                                colors = colors
                            )
                            drawTapeSpoolRings(
                                center = rightCenter,
                                outerRadius = rightSpoolOuter,
                                innerRadius = innerRadiusPx,
                                colors = colors
                            )

                            // Subtle center bridge darkening top/bottom edge for depth without 3D effects
                            drawRect(brush = verticalDepthBrush)
                        }
                    }
            )

            // Two crisp 6-tooth cassette reels rotated purely on GPU via graphicsLayer
            CassetteReelLayer(
                rotationState = rotationState,
                colors = colors,
                modifier = Modifier
                    .offset(x = hubInset - hubOuterRadius, y = h / 2f - hubOuterRadius)
                    .size(reelDiameter)
            )
            CassetteReelLayer(
                rotationState = rotationState,
                colors = colors,
                modifier = Modifier
                    .offset(x = w - hubInset - hubOuterRadius, y = h / 2f - hubOuterRadius)
                    .size(reelDiameter)
            )
        }
    }
}

@Composable
private fun CassetteReelLayer(
    rotationState: State<Float>,
    colors: CassetteWidgetColors,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier.graphicsLayer {
            rotationZ = rotationState.value
        }
    ) {
        val outerRadius = size.minDimension / 2f
        if (outerRadius <= 0f) return@Canvas
        drawCassetteReel(
            center = Offset(size.width / 2f, size.height / 2f),
            outerRadius = outerRadius,
            rotationDeg = 0f,
            colors = colors
        )
    }
}

private fun DrawScope.drawTapeSpoolRings(
    center: Offset,
    outerRadius: Float,
    innerRadius: Float,
    colors: CassetteWidgetColors
) {
    val midRadius = innerRadius + (outerRadius - innerRadius) * 0.60f
    val softRadius = outerRadius * 1.18f

    drawCircle(
        color = colors.tapeSpoolInner.copy(alpha = 0.34f),
        radius = softRadius,
        center = center
    )
    drawCircle(
        color = colors.tapeSpoolOuter.copy(alpha = 0.85f),
        radius = outerRadius,
        center = center
    )
    drawCircle(
        color = colors.windowCavity.copy(alpha = 0.90f),
        radius = midRadius,
        center = center
    )
    drawCircle(
        color = colors.tapeSpoolOuter.copy(alpha = 0.45f),
        radius = outerRadius,
        center = center,
        style = Stroke(width = 1.dp.toPx())
    )
}

private fun DrawScope.drawCassetteReel(
    center: Offset,
    outerRadius: Float,
    rotationDeg: Float,
    colors: CassetteWidgetColors
) {
    val ringThickness = outerRadius * 0.28f
    val innerHoleRadius = outerRadius - ringThickness

    // Outer white/lavender hub disc
    drawCircle(
        color = colors.reelHub,
        radius = outerRadius,
        center = center
    )

    // Deep inner hub hole
    drawCircle(
        color = colors.reelCutout,
        radius = innerHoleRadius,
        center = center
    )

    // Subtle crisp inner highlight ring
    drawCircle(
        color = colors.windowCavity.copy(alpha = 0.14f),
        radius = outerRadius,
        center = center,
        style = Stroke(width = 1.dp.toPx())
    )

    // Six inward-pointing minimal gear teeth (matches reference silhouette)
    val toothWidth = outerRadius * 0.22f
    val toothHeight = outerRadius * 0.26f
    val toothRadius = innerHoleRadius - toothHeight * 0.28f
    val corner = CornerRadius(toothWidth * 0.28f, toothWidth * 0.28f)

    for (i in 0 until 6) {
        rotate(degrees = rotationDeg + i * 60f, pivot = center) {
            drawRoundRect(
                color = colors.reelHub,
                topLeft = Offset(
                    x = center.x - toothWidth / 2f,
                    y = center.y - toothRadius - toothHeight / 2f
                ),
                size = Size(toothWidth, toothHeight),
                cornerRadius = corner
            )
        }
    }
}

/**
 * Formats playback timestamps with zero-padded minutes (e.g. "01:24", "03:37", "1:02:05")
 * matching the reference layout; pair with tabular numerals to prevent horizontal jitter.
 */
fun formatCassetteTime(ms: Long): String {
    val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(java.util.Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(java.util.Locale.US, "%02d:%02d", minutes, seconds)
    }
}

private const val REEL_DEG_PER_SECOND = 32f
