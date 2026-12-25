package com.example.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.res.AssetManager
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Shapes
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.data.model.ThemeMode
import com.example.settings.CardShapeStyle
import com.example.settings.FontPreference
import com.example.settings.InterfaceDensity
import java.util.Locale

data class AlbumAccentPalette(
    val dominant: Color = AccentDefaultDark,
    val vibrant: Color = SecondaryWarm,
    val deepBackdrop: Color = StudioDeepBackdropDefault
)

data class VelvetThemeBehavior(
    val density: InterfaceDensity = InterfaceDensity.COMFORTABLE,
    val cardShapeStyle: CardShapeStyle = CardShapeStyle.ROUNDED,
    val reduceMotion: Boolean = false,
    val disableAnimations: Boolean = false,
    val highContrast: Boolean = false
)

val LocalAlbumPalette = compositionLocalOf { AlbumAccentPalette() }
val LocalVelvetThemeBehavior = compositionLocalOf { VelvetThemeBehavior() }

fun shapesFor(style: CardShapeStyle): Shapes {
    val base = style.cornerDp
    return Shapes(
        extraSmall = RoundedCornerShape((base * 0.45f).dp),
        small = RoundedCornerShape((base * 0.70f).dp),
        medium = RoundedCornerShape(base.dp),
        large = RoundedCornerShape((base + 6).dp),
        extraLarge = RoundedCornerShape((base + 14).dp)
    )
}

@Composable
fun VelvetWaveTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    albumPalette: AlbumAccentPalette = AlbumAccentPalette(),
    artworkPalette: AlbumAccentPalette = albumPalette,
    ecoMode: Boolean = false,
    dynamicColorEnabled: Boolean = false,
    customAccentArgb: Long? = null,
    cardShapeStyle: CardShapeStyle = CardShapeStyle.ROUNDED,
    interfaceDensity: InterfaceDensity = InterfaceDensity.COMFORTABLE,
    fontPreference: FontPreference = FontPreference.EDITORIAL_SANS,
    followSystemFontScale: Boolean = true,
    customTextScale: Float = 1.0f,
    appLanguage: String = "English",
    followSystemLanguage: Boolean = true,
    reduceMotion: Boolean = false,
    disableAnimations: Boolean = false,
    highContrastAppearance: Boolean = false,
    isLowEndDevice: Boolean = false,
    isExtremeLowEnd: Boolean = false,
    content: @Composable () -> Unit
) {
    val useDarkTheme = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val motionState = remember(
        reduceMotion,
        disableAnimations,
        ecoMode,
        isLowEndDevice,
        isExtremeLowEnd
    ) {
        VelvetMotionState(
            reduceMotion = reduceMotion,
            disableAnimations = disableAnimations,
            ecoMode = ecoMode,
            isLowEndDevice = isLowEndDevice,
            isExtremeLowEnd = isExtremeLowEnd
        )
    }
    val animDuration = motionState.colorTransitionDurationMs()

    val rawAccent = if (customAccentArgb != null) Color(customAccentArgb.toInt()) else albumPalette.dominant
    val darkSurfaceRef = if (highContrastAppearance) Color.Black else StudioDarkBackground
    val lightSurfaceRef = if (highContrastAppearance) Color.White else StudioLightBackground
    val minContrastRatio = if (highContrastAppearance) 6.5f else 4.5f

    val safePrimaryTarget = remember(rawAccent, useDarkTheme, highContrastAppearance) {
        if (useDarkTheme) {
            ensureAccessibleContrast(ensureLightContrast(rawAccent), darkSurfaceRef, Color.White, minContrastRatio)
        } else {
            ensureAccessibleContrast(ensureDarkContrast(rawAccent), lightSurfaceRef, Color(0xFF101016), minContrastRatio)
        }
    }

    val safeSecondaryTarget = remember(albumPalette.vibrant, useDarkTheme, highContrastAppearance) {
        if (useDarkTheme) {
            ensureAccessibleContrast(ensureLightContrast(albumPalette.vibrant), darkSurfaceRef, TextDarkPrimary, minContrastRatio)
        } else {
            ensureAccessibleContrast(ensureDarkContrast(albumPalette.vibrant), lightSurfaceRef, TextLightPrimary, minContrastRatio)
        }
    }

    val animatedPrimary = if (animDuration == 0) {
        safePrimaryTarget
    } else {
        animateColorAsState(
            targetValue = safePrimaryTarget,
            animationSpec = tween(durationMillis = animDuration),
            label = "adaptivePrimary"
        ).value
    }
    val animatedSecondary = if (animDuration == 0) {
        safeSecondaryTarget
    } else {
        animateColorAsState(
            targetValue = safeSecondaryTarget,
            animationSpec = tween(durationMillis = animDuration),
            label = "adaptiveSecondary"
        ).value
    }

    val context = LocalContext.current
    val baseConfig = LocalConfiguration.current
    val localizedLocale: Locale? = remember(followSystemLanguage, appLanguage) {
        if (followSystemLanguage) null
        else when {
            appLanguage.contains("Bengali", ignoreCase = true) || appLanguage.contains("বাংলা") -> Locale.forLanguageTag("bn")
            appLanguage.equals("English", ignoreCase = true) -> Locale.ENGLISH
            else -> null
        }
    }
    val localizedContext = remember(context, baseConfig, localizedLocale) {
        if (localizedLocale == null) context
        else {
            val cfg = Configuration(baseConfig).apply { setLocale(localizedLocale) }
            val configContext = context.createConfigurationContext(cfg)
            LocalizedContextWrapper(base = context, configContext = configContext)
        }
    }
    val localizedConfig = localizedContext.resources.configuration
    val layoutDirection = if (localizedConfig.layoutDirection == android.view.View.LAYOUT_DIRECTION_RTL) {
        LayoutDirection.Rtl
    } else {
        LayoutDirection.Ltr
    }

    val baseColorScheme = remember(
        dynamicColorEnabled,
        useDarkTheme,
        animatedPrimary,
        animatedSecondary,
        highContrastAppearance,
        context
    ) {
        val dynamicScheme = if (dynamicColorEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                if (useDarkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            }.getOrNull()
        } else {
            null
        }
        when {
            dynamicScheme != null -> dynamicScheme
            useDarkTheme -> {
                val (primaryContainerColor, onPrimaryContainerColor) = deriveTonalContainerPair(
                    accent = animatedPrimary,
                    useDarkTheme = true,
                    highContrast = highContrastAppearance
                )
                darkColorScheme(
                    primary = animatedPrimary,
                    onPrimary = bestOnColor(animatedPrimary),
                    primaryContainer = primaryContainerColor,
                    onPrimaryContainer = onPrimaryContainerColor,
                    secondary = animatedSecondary,
                    onSecondary = bestOnColor(animatedSecondary),
                    secondaryContainer = StudioDarkContainerHigh,
                    onSecondaryContainer = TextDarkPrimary,
                    tertiary = LosslessGold,
                    onTertiary = bestOnColor(LosslessGold),
                    tertiaryContainer = Color(0xFF2B2212),
                    onTertiaryContainer = LosslessGold,
                    error = SemanticErrorDark,
                    onError = Color(0xFF410E0B),
                    errorContainer = Color(0xFF4F1815),
                    onErrorContainer = Color(0xFFF9DEDC),
                    background = if (highContrastAppearance) Color.Black else StudioDarkBackground,
                    onBackground = if (highContrastAppearance) Color.White else TextDarkPrimary,
                    surface = if (highContrastAppearance) Color(0xFF0B0B0E) else StudioDarkSurface,
                    onSurface = if (highContrastAppearance) Color.White else TextDarkPrimary,
                    surfaceVariant = StudioDarkContainerHigh,
                    onSurfaceVariant = if (highContrastAppearance) Color(0xFFD8D8E4) else TextDarkSecondary,
                    surfaceTint = Color.Transparent,
                    inverseSurface = Color(0xFFF0F0F5),
                    inverseOnSurface = Color(0xFF16161C),
                    inversePrimary = ensureAccessibleContrast(
                        ensureDarkContrast(animatedPrimary),
                        Color(0xFFF0F0F5),
                        Color(0xFF101016),
                        4.5f
                    ),
                    scrim = Color(0xFF000000),
                    surfaceContainerLowest = if (highContrastAppearance) Color.Black else StudioDarkBackground,
                    surfaceContainerLow = if (highContrastAppearance) Color(0xFF0D0D12) else StudioDarkSurface,
                    surfaceContainer = StudioDarkContainer,
                    surfaceContainerHigh = StudioDarkContainerHigh,
                    surfaceContainerHighest = StudioDarkContainerHighest,
                    outline = if (highContrastAppearance) Color(0xFFB4B4C6) else BorderDark,
                    outlineVariant = if (highContrastAppearance) Color(0xFF5A5A6C) else DividerDark
                )
            }
            else -> {
                val (primaryContainerColor, onPrimaryContainerColor) = deriveTonalContainerPair(
                    accent = animatedPrimary,
                    useDarkTheme = false,
                    highContrast = highContrastAppearance
                )
                lightColorScheme(
                    primary = animatedPrimary,
                    onPrimary = bestOnColor(animatedPrimary),
                    primaryContainer = primaryContainerColor,
                    onPrimaryContainer = onPrimaryContainerColor,
                    secondary = animatedSecondary,
                    onSecondary = bestOnColor(animatedSecondary),
                    secondaryContainer = StudioLightContainerHigh,
                    onSecondaryContainer = TextLightPrimary,
                    tertiary = LosslessGoldDark,
                    onTertiary = Color.White,
                    tertiaryContainer = Color(0xFFF6E7CE),
                    onTertiaryContainer = Color(0xFF4D3104),
                    error = SemanticErrorLight,
                    onError = Color.White,
                    errorContainer = Color(0xFFF9DEDC),
                    onErrorContainer = Color(0xFF410E0B),
                    background = if (highContrastAppearance) Color.White else StudioLightBackground,
                    onBackground = if (highContrastAppearance) Color.Black else TextLightPrimary,
                    surface = StudioLightSurface,
                    onSurface = if (highContrastAppearance) Color.Black else TextLightPrimary,
                    surfaceVariant = StudioLightContainerHigh,
                    onSurfaceVariant = if (highContrastAppearance) Color(0xFF252530) else TextLightSecondary,
                    surfaceTint = Color.Transparent,
                    inverseSurface = Color(0xFF1E1E26),
                    inverseOnSurface = Color(0xFFF5F5F8),
                    inversePrimary = ensureAccessibleContrast(
                        ensureLightContrast(animatedPrimary),
                        Color(0xFF1E1E26),
                        Color.White,
                        4.5f
                    ),
                    scrim = Color(0xFF000000),
                    surfaceContainerLowest = Color.White,
                    surfaceContainerLow = Color.White,
                    surfaceContainer = StudioLightContainer,
                    surfaceContainerHigh = StudioLightContainerHigh,
                    surfaceContainerHighest = StudioLightContainerHighest,
                    outline = if (highContrastAppearance) Color(0xFF3A3A48) else BorderLight,
                    outlineVariant = if (highContrastAppearance) Color(0xFF6B6B7B) else DividerLight
                )
            }
        }
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = view.context.findActivity()?.window
            if (window != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    window.isNavigationBarContrastEnforced = false
                }
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !useDarkTheme
                    isAppearanceLightNavigationBars = !useDarkTheme
                }
            }
        }
    }

    val resolvedPalette = remember(artworkPalette.dominant, artworkPalette.vibrant, artworkPalette.deepBackdrop) {
        AlbumAccentPalette(
            dominant = artworkPalette.dominant,
            vibrant = artworkPalette.vibrant,
            deepBackdrop = artworkPalette.deepBackdrop
        )
    }

    val currentDensity = LocalDensity.current
    val resolvedDensity = remember(followSystemFontScale, currentDensity, customTextScale) {
        if (followSystemFontScale) {
            currentDensity
        } else {
            Density(density = currentDensity.density, fontScale = customTextScale.coerceIn(0.85f, 1.35f))
        }
    }

    val themeBehavior = remember(
        interfaceDensity,
        cardShapeStyle,
        motionState.isReduced,
        disableAnimations,
        highContrastAppearance
    ) {
        VelvetThemeBehavior(
            density = interfaceDensity,
            cardShapeStyle = cardShapeStyle,
            reduceMotion = motionState.isReduced,
            disableAnimations = disableAnimations,
            highContrast = highContrastAppearance
        )
    }

    val semanticColors = remember(useDarkTheme, highContrastAppearance) {
        semanticColorsFor(
            useDarkTheme = useDarkTheme,
            highContrast = highContrastAppearance
        )
    }

    val resolvedSpacing = remember(interfaceDensity) { spacingFor(interfaceDensity) }
    val resolvedTypography = remember(fontPreference) { typographyFor(fontPreference) }
    val resolvedShapes = remember(cardShapeStyle) { shapesFor(cardShapeStyle) }

    val activityResultOwner = LocalActivityResultRegistryOwner.current
    val backPressedOwner = LocalOnBackPressedDispatcherOwner.current
    val themeContent: @Composable () -> Unit = {
        MaterialTheme(
            colorScheme = baseColorScheme,
            typography = resolvedTypography,
            shapes = resolvedShapes,
            content = content
        )
    }

    when {
        activityResultOwner != null && backPressedOwner != null -> CompositionLocalProvider(
            LocalContext provides localizedContext,
            LocalConfiguration provides localizedConfig,
            LocalLayoutDirection provides layoutDirection,
            LocalAlbumPalette provides resolvedPalette,
            LocalVelvetThemeBehavior provides themeBehavior,
            LocalVelvetSemanticColors provides semanticColors,
            LocalVelvetSpacing provides resolvedSpacing,
            LocalVelvetMotion provides motionState,
            LocalDensity provides resolvedDensity,
            LocalActivityResultRegistryOwner provides activityResultOwner,
            LocalOnBackPressedDispatcherOwner provides backPressedOwner,
            content = themeContent
        )
        activityResultOwner != null -> CompositionLocalProvider(
            LocalContext provides localizedContext,
            LocalConfiguration provides localizedConfig,
            LocalLayoutDirection provides layoutDirection,
            LocalAlbumPalette provides resolvedPalette,
            LocalVelvetThemeBehavior provides themeBehavior,
            LocalVelvetSemanticColors provides semanticColors,
            LocalVelvetSpacing provides resolvedSpacing,
            LocalVelvetMotion provides motionState,
            LocalDensity provides resolvedDensity,
            LocalActivityResultRegistryOwner provides activityResultOwner,
            content = themeContent
        )
        backPressedOwner != null -> CompositionLocalProvider(
            LocalContext provides localizedContext,
            LocalConfiguration provides localizedConfig,
            LocalLayoutDirection provides layoutDirection,
            LocalAlbumPalette provides resolvedPalette,
            LocalVelvetThemeBehavior provides themeBehavior,
            LocalVelvetSemanticColors provides semanticColors,
            LocalVelvetSpacing provides resolvedSpacing,
            LocalVelvetMotion provides motionState,
            LocalDensity provides resolvedDensity,
            LocalOnBackPressedDispatcherOwner provides backPressedOwner,
            content = themeContent
        )
        else -> CompositionLocalProvider(
            LocalContext provides localizedContext,
            LocalConfiguration provides localizedConfig,
            LocalLayoutDirection provides layoutDirection,
            LocalAlbumPalette provides resolvedPalette,
            LocalVelvetThemeBehavior provides themeBehavior,
            LocalVelvetSemanticColors provides semanticColors,
            LocalVelvetSpacing provides resolvedSpacing,
            LocalVelvetMotion provides motionState,
            LocalDensity provides resolvedDensity,
            content = themeContent
        )
    }
}

/**
 * Scopes artwork-derived accent colors strictly to playback surfaces (e.g. Now Playing)
 * while keeping Home, Library, and Settings color schemes anchored and predictable.
 */
@Composable
fun VelvetWaveArtworkOverlayTheme(
    enabled: Boolean,
    albumPalette: AlbumAccentPalette = LocalAlbumPalette.current,
    customAccentArgb: Long? = null,
    content: @Composable () -> Unit
) {
    val baseScheme = MaterialTheme.colorScheme
    if (!enabled) {
        MaterialTheme(
            colorScheme = baseScheme,
            typography = MaterialTheme.typography,
            shapes = MaterialTheme.shapes,
            content = content
        )
        return
    }

    val useDarkTheme = baseScheme.background.luminance() < 0.5f
    val highContrast = LocalVelvetThemeBehavior.current.highContrast
    val animDuration = LocalVelvetMotion.current.colorTransitionDurationMs()
    val minContrastRatio = if (highContrast) 6.5f else 4.5f

    val hasExtractedArtwork = albumPalette.dominant != AccentDefaultDark ||
        albumPalette.vibrant != SecondaryWarm ||
        albumPalette.deepBackdrop != StudioDeepBackdropDefault

    val rawAccent = when {
        hasExtractedArtwork -> lerp(baseScheme.primary, albumPalette.dominant, 0.72f)
        customAccentArgb != null -> Color(customAccentArgb.toInt())
        else -> baseScheme.primary
    }

    val targetPrimary = if (useDarkTheme) {
        ensureAccessibleContrast(ensureLightContrast(rawAccent), baseScheme.background, Color.White, minContrastRatio)
    } else {
        ensureAccessibleContrast(ensureDarkContrast(rawAccent), baseScheme.background, Color(0xFF101016), minContrastRatio)
    }

    val rawSecondary = if (hasExtractedArtwork) {
        lerp(baseScheme.secondary, albumPalette.vibrant, 0.65f)
    } else {
        baseScheme.secondary
    }
    val targetSecondary = if (useDarkTheme) {
        ensureAccessibleContrast(ensureLightContrast(rawSecondary), baseScheme.background, TextDarkPrimary, minContrastRatio)
    } else {
        ensureAccessibleContrast(ensureDarkContrast(rawSecondary), baseScheme.background, TextLightPrimary, minContrastRatio)
    }

    val animatedPrimary = if (animDuration == 0) {
        targetPrimary
    } else {
        animateColorAsState(
            targetValue = targetPrimary,
            animationSpec = tween(durationMillis = animDuration),
            label = "npArtworkPrimary"
        ).value
    }
    val animatedSecondary = if (animDuration == 0) {
        targetSecondary
    } else {
        animateColorAsState(
            targetValue = targetSecondary,
            animationSpec = tween(durationMillis = animDuration),
            label = "npArtworkSecondary"
        ).value
    }
    val (primaryContainerColor, onPrimaryContainerColor) = deriveTonalContainerPair(
        accent = animatedPrimary,
        useDarkTheme = useDarkTheme,
        highContrast = highContrast
    )
    val surfaceTintFraction = if (useDarkTheme) 0.16f else 0.08f
    val targetSurfaceContainer = if (hasExtractedArtwork) {
        lerp(baseScheme.surfaceContainer, albumPalette.deepBackdrop, surfaceTintFraction)
    } else {
        baseScheme.surfaceContainer
    }
    val tintedSurfaceContainer = if (animDuration == 0) {
        targetSurfaceContainer
    } else {
        animateColorAsState(
            targetValue = targetSurfaceContainer,
            animationSpec = tween(durationMillis = animDuration),
            label = "npSurfaceContainer"
        ).value
    }

    val overlayScheme = baseScheme.copy(
        primary = animatedPrimary,
        onPrimary = bestOnColor(animatedPrimary),
        primaryContainer = primaryContainerColor,
        onPrimaryContainer = onPrimaryContainerColor,
        secondary = animatedSecondary,
        onSecondary = bestOnColor(animatedSecondary),
        surfaceContainer = tintedSurfaceContainer
    )

    MaterialTheme(
        colorScheme = overlayScheme,
        typography = MaterialTheme.typography,
        shapes = MaterialTheme.shapes,
        content = content
    )
}

private class LocalizedContextWrapper(
    base: Context,
    private val configContext: Context
) : ContextWrapper(base) {
    override fun getResources(): Resources = configContext.resources
    override fun getAssets(): AssetManager = configContext.assets
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * High-contrast, consistent Switch colors tailored for both Light and Dark modes,
 * High Contrast mode, and Dynamic Color without invisible unchecked thumbs or borders.
 */
@Composable
fun velvetSwitchColors(): SwitchColors {
    val scheme = MaterialTheme.colorScheme
    val isDark = scheme.background.luminance() < 0.5f
    val highContrast = LocalVelvetThemeBehavior.current.highContrast
    val uncheckedTrack = if (isDark) {
        if (highContrast) Color(0xFF1F1F28) else scheme.surfaceContainerHighest
    } else {
        if (highContrast) Color(0xFFD8D8E4) else Color(0xFFE4E4EC)
    }
    val uncheckedThumb = if (isDark) {
        if (highContrast) Color(0xFFE2E2EE) else Color(0xFFB8B8C8)
    } else {
        if (highContrast) Color(0xFF2F2F3B) else Color(0xFF5A5A6B)
    }
    val uncheckedBorder = if (isDark) {
        if (highContrast) Color(0xFFC2C2D4) else Color(0xFF707084)
    } else {
        if (highContrast) Color(0xFF3A3A48) else Color(0xFF8A8A9C)
    }
    return SwitchDefaults.colors(
        checkedThumbColor = scheme.onPrimary,
        checkedTrackColor = scheme.primary,
        checkedBorderColor = Color.Transparent,
        uncheckedThumbColor = uncheckedThumb,
        uncheckedTrackColor = uncheckedTrack,
        uncheckedBorderColor = uncheckedBorder,
        disabledCheckedThumbColor = scheme.surface.copy(alpha = 0.72f),
        disabledCheckedTrackColor = scheme.onSurface.copy(alpha = 0.18f),
        disabledCheckedBorderColor = Color.Transparent,
        disabledUncheckedThumbColor = scheme.onSurface.copy(alpha = 0.34f),
        disabledUncheckedTrackColor = scheme.onSurface.copy(alpha = 0.08f),
        disabledUncheckedBorderColor = scheme.onSurface.copy(alpha = 0.22f)
    )
}

/**
 * Consistent Material 3 Expressive slider styling across Settings, Equalizer,
 * Audio tuning sheets, and playback controls.
 */
@Composable
fun velvetSliderColors(): SliderColors {
    val scheme = MaterialTheme.colorScheme
    return SliderDefaults.colors(
        thumbColor = scheme.primary,
        activeTrackColor = scheme.primary,
        inactiveTrackColor = scheme.surfaceContainerHighest,
        activeTickColor = scheme.onPrimary.copy(alpha = 0.55f),
        inactiveTickColor = scheme.onSurfaceVariant.copy(alpha = 0.45f),
        disabledThumbColor = scheme.onSurface.copy(alpha = 0.38f),
        disabledActiveTrackColor = scheme.onSurface.copy(alpha = 0.24f),
        disabledInactiveTrackColor = scheme.onSurface.copy(alpha = 0.12f)
    )
}

/**
 * Borderless tonal pill search field colors matching Android 16–17 Settings
 * across Home, Library, and Settings search bars.
 */
@Composable
fun velvetSearchFieldColors(): TextFieldColors {
    val scheme = MaterialTheme.colorScheme
    return OutlinedTextFieldDefaults.colors(
        focusedContainerColor = scheme.surfaceContainerHigh,
        unfocusedContainerColor = scheme.surfaceContainerHigh,
        disabledContainerColor = scheme.surfaceContainerHigh.copy(alpha = 0.6f),
        focusedBorderColor = Color.Transparent,
        unfocusedBorderColor = Color.Transparent,
        disabledBorderColor = Color.Transparent,
        focusedTextColor = scheme.onSurface,
        unfocusedTextColor = scheme.onSurface,
        cursorColor = scheme.primary,
        focusedLeadingIconColor = scheme.onSurfaceVariant,
        unfocusedLeadingIconColor = scheme.onSurfaceVariant,
        focusedTrailingIconColor = scheme.onSurfaceVariant,
        unfocusedTrailingIconColor = scheme.onSurfaceVariant,
        focusedPlaceholderColor = scheme.onSurfaceVariant,
        unfocusedPlaceholderColor = scheme.onSurfaceVariant
    )
}

/**
 * Consistent Material 3 Expressive outlined text field colors for dialogs and forms.
 */
@Composable
fun velvetTextFieldColors(): TextFieldColors {
    val scheme = MaterialTheme.colorScheme
    return OutlinedTextFieldDefaults.colors(
        focusedBorderColor = scheme.primary,
        unfocusedBorderColor = scheme.outlineVariant,
        focusedLabelColor = scheme.primary,
        unfocusedLabelColor = scheme.onSurfaceVariant,
        cursorColor = scheme.primary,
        focusedTextColor = scheme.onSurface,
        unfocusedTextColor = scheme.onSurface,
        focusedContainerColor = scheme.surfaceContainerLow,
        unfocusedContainerColor = scheme.surfaceContainerLow
    )
}

private fun ensureLightContrast(color: Color): Color {
    return if (color.luminance() < 0.42f) {
        lerp(color, Color(0xFFF4F4F7), 0.48f)
    } else {
        color
    }
}

private fun ensureDarkContrast(color: Color): Color {
    return if (color.luminance() > 0.38f) {
        lerp(color, Color(0xFF14141A), 0.56f)
    } else {
        color
    }
}
