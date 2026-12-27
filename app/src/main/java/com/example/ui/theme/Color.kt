package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import kotlin.math.max
import kotlin.math.min

// Neutral Studio Dark Palette (OLED-friendly, clear elevation steps, zero purple tinting)
val StudioDarkBackground = Color(0xFF0A0A0D)
val StudioDarkSurface = Color(0xFF131318)
val StudioDarkContainer = Color(0xFF1A1A21)
val StudioDarkContainerHigh = Color(0xFF24242D)
val StudioDarkContainerHighest = Color(0xFF2F2F3B)

// Crisp Alabaster Light Palette (clean white cards over soft neutral canvas)
val StudioLightBackground = Color(0xFFF6F6F9)
val StudioLightSurface = Color(0xFFFFFFFF)
val StudioLightContainer = Color(0xFFFFFFFF)
val StudioLightContainerHigh = Color(0xFFEEEEF3)
val StudioLightContainerHighest = Color(0xFFE1E1E9)

// Default Neutral Platinum / Ink Accents (tinted adaptively by active album art or preset)
val AccentDefaultDark = Color(0xFFEAEAF0)
val AccentDefaultLight = Color(0xFF1C1C24)
val SecondaryWarm = Color(0xFFE6B980)

// Format & State Semantic Accents
val LosslessGold = Color(0xFFE5BA73)
val LosslessGoldDark = Color(0xFF8E5E13)
val OfflineMint = Color(0xFF5DD39E)
val OfflineMintDark = Color(0xFF146C43)

val SemanticWarningLight = Color(0xFF8C5300)
val SemanticWarningDark = Color(0xFFF6BD60)
val SemanticInfoLight = Color(0xFF1E5AA8)
val SemanticInfoDark = Color(0xFF8AB4F8)
val SemanticErrorLight = Color(0xFFB3261E)
val SemanticErrorDark = Color(0xFFF28B82)

// Typography & Borders (outline passes WCAG >= 3:1 against highest containers so Switch borders/thumbs stay crisp)
val TextDarkPrimary = Color(0xFFF5F5F7)
val TextDarkSecondary = Color(0xFFA6A6B6)
val BorderDark = Color(0xFF7E7E92)
val DividerDark = Color(0xFF2A2A35)

val TextLightPrimary = Color(0xFF121216)
val TextLightSecondary = Color(0xFF525260)
val BorderLight = Color(0xFF6F6F80)
val DividerLight = Color(0xFFDCDCE4)

// Palette Tokens for Lyric Card Studio & Artwork Fallbacks
val LyricObsidianTop = Color(0xFF141418)
val LyricObsidianBottom = Color(0xFF0A0A0D)
val LyricEditorialTop = Color(0xFF202026)
val LyricEditorialBottom = Color(0xFF131318)
val LyricDarkMutedText = Color(0xFFA6A6B4)
val StudioDeepBackdropDefault = Color(0xFF17171D)

// Extended Material 3 Surface, Inverse, Error, Tertiary & Control Tokens
val DarkPoleInk = Color(0xFF101016)
val LightPoleTint = Color(0xFFF4F4F7)
val DarkPoleTint = Color(0xFF14141A)
val ScrimBlack = Color(0xFF000000)

val TertiaryContainerDark = Color(0xFF2B2212)
val TertiaryContainerLight = Color(0xFFF6E7CE)
val OnTertiaryContainerLight = Color(0xFF4D3104)

val ErrorContainerDark = Color(0xFF4F1815)
val OnErrorDark = Color(0xFF410E0B)
val ErrorContainerLight = Color(0xFFF9DEDC)

val InverseSurfaceDark = Color(0xFFF0F0F5)
val InverseOnSurfaceDark = Color(0xFF16161C)
val InverseSurfaceLight = Color(0xFF1E1E26)
val InverseOnSurfaceLight = Color(0xFFF5F5F8)

val HighContrastDarkSurface = Color(0xFF0B0B0E)
val HighContrastDarkContainerLow = Color(0xFF0D0D12)
val HighContrastDarkTextSecondary = Color(0xFFD8D8E4)
val HighContrastDarkOutline = Color(0xFFB4B4C6)
val HighContrastDarkOutlineVariant = Color(0xFF5A5A6C)
val HighContrastLightTextSecondary = Color(0xFF252530)
val HighContrastLightOutline = Color(0xFF3A3A48)
val HighContrastLightOutlineVariant = Color(0xFF6B6B7B)

val SwitchTrackUncheckedDarkHC = Color(0xFF1F1F28)
val SwitchTrackUncheckedLightHC = Color(0xFFD8D8E4)
val SwitchTrackUncheckedLight = Color(0xFFE4E4EC)
val SwitchThumbUncheckedDarkHC = Color(0xFFE2E2EE)
val SwitchThumbUncheckedDark = Color(0xFFB8B8C8)
val SwitchThumbUncheckedLightHC = Color(0xFF2F2F3B)
val SwitchThumbUncheckedLight = Color(0xFF5A5A6B)
val SwitchBorderUncheckedDarkHC = Color(0xFFC2C2D4)
val SwitchBorderUncheckedDark = Color(0xFF707084)
val SwitchBorderUncheckedLight = Color(0xFF8A8A9C)

// Curated Accent Presets (accessible via Settings -> Appearance)
val VelvetAccentPresets: List<Pair<Long, String>> = listOf(
    Color(0xFFE5BA73).toArgb().toLong() to "Amber",
    Color(0xFF5DD39E).toArgb().toLong() to "Mint",
    Color(0xFF8AB4F8).toArgb().toLong() to "Cobalt",
    Color(0xFFF28B82).toArgb().toLong() to "Coral",
    Color(0xFFC58AF9).toArgb().toLong() to "Iris"
)

@Immutable
data class VelvetSemanticColors(
    val success: Color = OfflineMint,
    val onSuccess: Color = Color(0xFF062115),
    val successContainer: Color = Color(0xFF123828),
    val onSuccessContainer: Color = Color(0xFFB8F5D5),
    val warning: Color = SemanticWarningDark,
    val onWarning: Color = Color(0xFF2A1800),
    val warningContainer: Color = Color(0xFF3A280A),
    val onWarningContainer: Color = Color(0xFFFFDFB0),
    val info: Color = SemanticInfoDark,
    val onInfo: Color = Color(0xFF0B2240),
    val infoContainer: Color = Color(0xFF182C4A),
    val onInfoContainer: Color = Color(0xFFD2E3FC),
    val lossless: Color = LosslessGold,
    val losslessContainer: Color = Color(0xFF2B2212),
    val onLosslessContainer: Color = LosslessGold
)

val LocalVelvetSemanticColors = staticCompositionLocalOf { VelvetSemanticColors() }

fun semanticColorsFor(useDarkTheme: Boolean, highContrast: Boolean): VelvetSemanticColors {
    return if (useDarkTheme) {
        VelvetSemanticColors(
            success = OfflineMint,
            onSuccess = Color(0xFF042114),
            successContainer = if (highContrast) Color(0xFF0C3322) else Color(0xFF133324),
            onSuccessContainer = Color(0xFFBEF5DA),
            warning = SemanticWarningDark,
            onWarning = Color(0xFF2B1800),
            warningContainer = Color(0xFF3A270B),
            onWarningContainer = Color(0xFFFFDFB0),
            info = SemanticInfoDark,
            onInfo = Color(0xFF0A213F),
            infoContainer = Color(0xFF162B47),
            onInfoContainer = Color(0xFFD2E3FC),
            lossless = LosslessGold,
            losslessContainer = Color(0xFF2B2212),
            onLosslessContainer = LosslessGold
        )
    } else {
        VelvetSemanticColors(
            success = OfflineMintDark,
            onSuccess = Color.White,
            successContainer = Color(0xFFD5F5E3),
            onSuccessContainer = Color(0xFF0A3D25),
            warning = SemanticWarningLight,
            onWarning = Color.White,
            warningContainer = Color(0xFFFFE6C2),
            onWarningContainer = Color(0xFF472900),
            info = SemanticInfoLight,
            onInfo = Color.White,
            infoContainer = Color(0xFFDCE9FA),
            onInfoContainer = Color(0xFF0D2E59),
            lossless = LosslessGoldDark,
            losslessContainer = Color(0xFFF6E7CE),
            onLosslessContainer = Color(0xFF4D3104)
        )
    }
}

/**
 * WCAG 2.1 relative contrast ratio between two opaque/composited colors.
 */
fun wcagContrastRatio(foreground: Color, background: Color): Float {
    val l1 = foreground.luminance()
    val l2 = background.luminance()
    val lighter = max(l1, l2)
    val darker = min(l1, l2)
    return (lighter + 0.05f) / (darker + 0.05f)
}

/**
 * Nudges [candidate] toward [targetPole] until it satisfies [minRatio] contrast against [surface].
 */
fun ensureAccessibleContrast(
    candidate: Color,
    surface: Color,
    targetPole: Color,
    minRatio: Float = 4.5f
): Color {
    if (wcagContrastRatio(candidate, surface) >= minRatio) return candidate
    var current = candidate
    for (step in 1..8) {
        current = lerp(candidate, targetPole, step / 8f)
        if (wcagContrastRatio(current, surface) >= minRatio) {
            return current
        }
    }
    return targetPole
}

/**
 * Picks crisp readable foreground (light vs dark) for any container color.
 */
fun bestOnColor(container: Color): Color {
    val darkOn = TextLightPrimary
    val lightOn = Color.White
    return if (wcagContrastRatio(darkOn, container) >= wcagContrastRatio(lightOn, container)) {
        darkOn
    } else {
        lightOn
    }
}

/**
 * Produces a balanced tonal container and high-contrast content pair from an artwork/custom accent.
 */
fun deriveTonalContainerPair(
    accent: Color,
    useDarkTheme: Boolean,
    highContrast: Boolean
): Pair<Color, Color> {
    val baseSurface = if (useDarkTheme) StudioDarkContainer else StudioLightSurface
    val chroma = max(accent.red, max(accent.green, accent.blue)) -
        min(accent.red, min(accent.green, accent.blue))
    val blendFraction = if (useDarkTheme) {
        when {
            chroma < 0.12f -> if (highContrast) 0.08f else 0.11f
            highContrast -> 0.16f
            else -> 0.20f
        }
    } else {
        if (highContrast) 0.16f else 0.22f
    }
    val container = lerp(baseSurface, accent, blendFraction)
    val onContainerTarget = if (useDarkTheme) TextDarkPrimary else TextLightPrimary
    val onContainer = ensureAccessibleContrast(
        candidate = onContainerTarget,
        surface = container,
        targetPole = if (useDarkTheme) Color.White else Color.Black,
        minRatio = if (highContrast) 7.0f else 4.5f
    )
    return container to onContainer
}
