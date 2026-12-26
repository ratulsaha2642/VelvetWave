package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.settings.FontPreference

@OptIn(ExperimentalTextApi::class)
val OutfitFamily = FontFamily(
    Font(
        resId = R.font.outfit,
        weight = FontWeight.Normal,
        variationSettings = FontVariation.Settings(FontVariation.weight(400))
    ),
    Font(
        resId = R.font.outfit,
        weight = FontWeight.Medium,
        variationSettings = FontVariation.Settings(FontVariation.weight(500))
    ),
    Font(
        resId = R.font.outfit,
        weight = FontWeight.SemiBold,
        variationSettings = FontVariation.Settings(FontVariation.weight(600))
    ),
    Font(
        resId = R.font.outfit,
        weight = FontWeight.Bold,
        variationSettings = FontVariation.Settings(FontVariation.weight(700))
    )
)

@OptIn(ExperimentalTextApi::class)
val PlusJakartaSansFamily = FontFamily(
    Font(
        resId = R.font.plus_jakarta_sans,
        weight = FontWeight.Normal,
        variationSettings = FontVariation.Settings(FontVariation.weight(400))
    ),
    Font(
        resId = R.font.plus_jakarta_sans,
        weight = FontWeight.Medium,
        variationSettings = FontVariation.Settings(FontVariation.weight(500))
    ),
    Font(
        resId = R.font.plus_jakarta_sans,
        weight = FontWeight.SemiBold,
        variationSettings = FontVariation.Settings(FontVariation.weight(600))
    ),
    Font(
        resId = R.font.plus_jakarta_sans,
        weight = FontWeight.Bold,
        variationSettings = FontVariation.Settings(FontVariation.weight(700))
    )
)

@OptIn(ExperimentalTextApi::class)
val RobotoMonoFamily = FontFamily(
    Font(
        resId = R.font.roboto_mono,
        weight = FontWeight.Normal,
        variationSettings = FontVariation.Settings(FontVariation.weight(400))
    ),
    Font(
        resId = R.font.roboto_mono,
        weight = FontWeight.Medium,
        variationSettings = FontVariation.Settings(FontVariation.weight(500))
    ),
    Font(
        resId = R.font.roboto_mono,
        weight = FontWeight.Bold,
        variationSettings = FontVariation.Settings(FontVariation.weight(700))
    )
)

/**
 * Preserves generous font vertical padding & line-height headroom so non-Latin scripts
 * (including Bengali conjuncts and vowel signs) never clip top/bottom accents.
 */
@Suppress("DEPRECATION")
private val unicodeSafePlatformStyle = PlatformTextStyle(includeFontPadding = true)

/**
 * Applies tabular lining figures so timers, durations, percentages, and audio metrics
 * never jitter horizontally when values tick.
 */
fun TextStyle.withTabularNumerals(): TextStyle = copy(fontFeatureSettings = "tnum")

/**
 * Official Material 3 typography scale (Android 16–17 expressive refinement):
 * - Display: 57/64, 45/52, 36/44
 * - Headline: 32/40, 28/36, 24/32
 * - Title: 22/28, 16/24, 14/20
 * - Body: 16/24, 14/20, 12/16
 * - Label: 14/20, 12/16, 11/16
 * Restrained weights avoid heavy visual noise while preserving clear hierarchy.
 */
val VelvetWaveTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = OutfitFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 57.sp,
        lineHeight = 64.sp,
        letterSpacing = (-0.25).sp,
        platformStyle = unicodeSafePlatformStyle
    ),
    displayMedium = TextStyle(
        fontFamily = OutfitFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 45.sp,
        lineHeight = 52.sp,
        platformStyle = unicodeSafePlatformStyle
    ),
    displaySmall = TextStyle(
        fontFamily = OutfitFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 36.sp,
        lineHeight = 44.sp,
        letterSpacing = (-0.25).sp,
        platformStyle = unicodeSafePlatformStyle
    ),
    headlineLarge = TextStyle(
        fontFamily = OutfitFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 32.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.25).sp,
        platformStyle = unicodeSafePlatformStyle
    ),
    headlineMedium = TextStyle(
        fontFamily = OutfitFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 28.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.2).sp,
        platformStyle = unicodeSafePlatformStyle
    ),
    headlineSmall = TextStyle(
        fontFamily = OutfitFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.15).sp,
        platformStyle = unicodeSafePlatformStyle
    ),
    titleLarge = TextStyle(
        fontFamily = OutfitFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.1).sp,
        platformStyle = unicodeSafePlatformStyle
    ),
    titleMedium = TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.1.sp,
        platformStyle = unicodeSafePlatformStyle
    ),
    titleSmall = TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp,
        platformStyle = unicodeSafePlatformStyle
    ),
    bodyLarge = TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.15.sp,
        platformStyle = unicodeSafePlatformStyle
    ),
    bodyMedium = TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.2.sp,
        platformStyle = unicodeSafePlatformStyle
    ),
    bodySmall = TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.3.sp,
        platformStyle = unicodeSafePlatformStyle
    ),
    labelLarge = TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp,
        platformStyle = unicodeSafePlatformStyle
    ),
    labelMedium = TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.3.sp,
        fontFeatureSettings = "tnum",
        platformStyle = unicodeSafePlatformStyle
    ),
    labelSmall = TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.4.sp,
        fontFeatureSettings = "tnum",
        platformStyle = unicodeSafePlatformStyle
    )
)

fun typographyFor(pref: FontPreference): Typography {
    return when (pref) {
        FontPreference.EDITORIAL_SANS -> VelvetWaveTypography
        FontPreference.STUDIO_CLEAN -> VelvetWaveTypography.copy(
            displayLarge = VelvetWaveTypography.displayLarge.copy(fontFamily = PlusJakartaSansFamily),
            displayMedium = VelvetWaveTypography.displayMedium.copy(fontFamily = PlusJakartaSansFamily),
            displaySmall = VelvetWaveTypography.displaySmall.copy(fontFamily = PlusJakartaSansFamily),
            headlineLarge = VelvetWaveTypography.headlineLarge.copy(fontFamily = PlusJakartaSansFamily),
            headlineMedium = VelvetWaveTypography.headlineMedium.copy(fontFamily = PlusJakartaSansFamily),
            headlineSmall = VelvetWaveTypography.headlineSmall.copy(fontFamily = PlusJakartaSansFamily),
            titleLarge = VelvetWaveTypography.titleLarge.copy(fontFamily = PlusJakartaSansFamily)
        )
        FontPreference.TECHNICAL_MONO -> VelvetWaveTypography.copy(
            labelMedium = VelvetWaveTypography.labelMedium.copy(fontFamily = RobotoMonoFamily),
            labelSmall = VelvetWaveTypography.labelSmall.copy(fontFamily = RobotoMonoFamily)
        )
    }
}
