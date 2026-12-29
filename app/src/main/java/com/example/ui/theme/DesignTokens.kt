package com.example.ui.theme

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.home.HomeWidthBand
import com.example.settings.InterfaceDensity

/**
 * Strict 4dp base spacing scale for Material 3 Expressive layouts.
 */
object VelvetSpacing {
    val none: Dp = 0.dp
    val space1: Dp = 4.dp
    val space2: Dp = 8.dp
    val space3: Dp = 12.dp
    val space4: Dp = 16.dp
    val space5: Dp = 20.dp
    val space6: Dp = 24.dp
    val space7: Dp = 32.dp
    val space8: Dp = 40.dp
    val space9: Dp = 48.dp
    val space10: Dp = 64.dp
}

@Immutable
data class VelvetSpacingTokens(
    val xs: Dp = VelvetSpacing.space1,
    val sm: Dp = VelvetSpacing.space2,
    val md: Dp = VelvetSpacing.space3,
    val lg: Dp = VelvetSpacing.space4,
    val xl: Dp = VelvetSpacing.space5,
    val xxl: Dp = VelvetSpacing.space6,
    val screenHorizontalCompact: Dp = VelvetSpacing.space4,
    val screenHorizontalMedium: Dp = VelvetSpacing.space6,
    val screenHorizontalExpanded: Dp = VelvetSpacing.space6,
    val screenHorizontalLarge: Dp = VelvetSpacing.space7,
    val sectionGap: Dp = VelvetSpacing.space6,
    val cardPadding: Dp = VelvetSpacing.space4,
    val dialogPadding: Dp = VelvetSpacing.space6,
    val sheetHorizontalPadding: Dp = VelvetSpacing.space5,
    val iconToTextGap: Dp = VelvetSpacing.space3,
    val rowIconToTextGap: Dp = VelvetSpacing.space4,
    val listItemVerticalPadding: Dp = VelvetSpacing.space2,
    val touchTargetMin: Dp = VelvetSpacing.space9,
    val hingeSafeGap: Dp = VelvetSpacing.space6
)

fun spacingFor(density: InterfaceDensity): VelvetSpacingTokens {
    return when (density) {
        InterfaceDensity.COMPACT -> VelvetSpacingTokens(
            xs = VelvetSpacing.space1,
            sm = 6.dp,
            md = VelvetSpacing.space2,
            lg = VelvetSpacing.space3,
            xl = VelvetSpacing.space4,
            xxl = VelvetSpacing.space5,
            sectionGap = VelvetSpacing.space4,
            cardPadding = VelvetSpacing.space3,
            dialogPadding = VelvetSpacing.space5,
            sheetHorizontalPadding = VelvetSpacing.space4,
            listItemVerticalPadding = 6.dp
        )
        InterfaceDensity.COMFORTABLE -> VelvetSpacingTokens()
    }
}

val LocalVelvetSpacing = staticCompositionLocalOf { VelvetSpacingTokens() }

/**
 * Standard component dimensions and accessibility targets.
 */
object VelvetDimensions {
    val touchTargetMin: Dp = 48.dp
    val iconSmall: Dp = 18.dp
    val iconCompact: Dp = 20.dp
    val iconDefault: Dp = 24.dp
    val iconProminent: Dp = 28.dp
    val iconHero: Dp = 32.dp
    val listRowOneLine: Dp = 56.dp
    val listRowTwoLine: Dp = 72.dp
    val listRowThreeLine: Dp = 88.dp
    val hairline: Dp = 0.5.dp
    val divider: Dp = 1.dp
}

/**
 * Restrained Material 3 elevation scale — tonal surface hierarchy replaces heavy shadows.
 */
object VelvetElevation {
    val none: Dp = 0.dp
    val low: Dp = 1.dp
    val medium: Dp = 2.dp
    val high: Dp = 3.dp
}

/**
 * Official Material 3 Expressive motion-physics system backed by [MotionScheme.expressive()]
 * (fast/default/slow spatial springs + effects springs) with automatic reduced-motion,
 * eco-mode, and low-end device fallbacks.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Immutable
data class VelvetMotionState(
    val reduceMotion: Boolean = false,
    val disableAnimations: Boolean = false,
    val ecoMode: Boolean = false,
    val isLowEndDevice: Boolean = false,
    val isExtremeLowEnd: Boolean = false
) {
    val isReduced: Boolean get() = reduceMotion || disableAnimations || ecoMode || isLowEndDevice

    private val expressiveScheme: androidx.compose.material3.MotionScheme
        get() = androidx.compose.material3.MotionScheme.expressive()

    fun <T> spatialFast(): FiniteAnimationSpec<T> = when {
        disableAnimations || isExtremeLowEnd -> snap()
        isReduced -> tween(durationMillis = 120)
        else -> expressiveScheme.fastSpatialSpec()
    }

    fun <T> spatialSpring(): FiniteAnimationSpec<T> = when {
        disableAnimations || isExtremeLowEnd -> snap()
        isReduced -> tween(durationMillis = 160)
        else -> expressiveScheme.defaultSpatialSpec()
    }

    fun <T> spatialSlow(): FiniteAnimationSpec<T> = when {
        disableAnimations || isExtremeLowEnd -> snap()
        isReduced -> tween(durationMillis = 200)
        else -> expressiveScheme.slowSpatialSpec()
    }

    fun <T> expressiveSpring(): FiniteAnimationSpec<T> = when {
        disableAnimations || isExtremeLowEnd -> snap()
        isReduced -> tween(durationMillis = 150)
        else -> expressiveScheme.defaultSpatialSpec()
    }

    fun <T> effectsFast(): FiniteAnimationSpec<T> = when {
        disableAnimations || isExtremeLowEnd -> snap()
        isReduced -> tween(durationMillis = 90)
        else -> expressiveScheme.fastEffectsSpec()
    }

    fun <T> effectsDefault(): FiniteAnimationSpec<T> = when {
        disableAnimations || isExtremeLowEnd -> snap()
        isReduced -> tween(durationMillis = 110)
        else -> expressiveScheme.defaultEffectsSpec()
    }

    fun <T> effectsSlow(): FiniteAnimationSpec<T> = when {
        disableAnimations || isExtremeLowEnd -> snap()
        isReduced -> tween(durationMillis = 140)
        else -> expressiveScheme.slowEffectsSpec()
    }

    fun <T> fastTween(durationMs: Int = 180): FiniteAnimationSpec<T> {
        return when {
            disableAnimations || isExtremeLowEnd -> snap()
            isReduced -> tween(durationMillis = (durationMs / 2).coerceAtMost(90))
            else -> expressiveScheme.fastEffectsSpec()
        }
    }

    fun activeMotionScheme(): androidx.compose.material3.MotionScheme = when {
        disableAnimations || isExtremeLowEnd -> object : androidx.compose.material3.MotionScheme {
            override fun <T> defaultSpatialSpec(): FiniteAnimationSpec<T> = snap()
            override fun <T> fastSpatialSpec(): FiniteAnimationSpec<T> = snap()
            override fun <T> slowSpatialSpec(): FiniteAnimationSpec<T> = snap()
            override fun <T> defaultEffectsSpec(): FiniteAnimationSpec<T> = snap()
            override fun <T> fastEffectsSpec(): FiniteAnimationSpec<T> = snap()
            override fun <T> slowEffectsSpec(): FiniteAnimationSpec<T> = snap()
        }
        isReduced -> object : androidx.compose.material3.MotionScheme {
            override fun <T> defaultSpatialSpec(): FiniteAnimationSpec<T> = tween(durationMillis = 160)
            override fun <T> fastSpatialSpec(): FiniteAnimationSpec<T> = tween(durationMillis = 120)
            override fun <T> slowSpatialSpec(): FiniteAnimationSpec<T> = tween(durationMillis = 200)
            override fun <T> defaultEffectsSpec(): FiniteAnimationSpec<T> = tween(durationMillis = 110)
            override fun <T> fastEffectsSpec(): FiniteAnimationSpec<T> = tween(durationMillis = 90)
            override fun <T> slowEffectsSpec(): FiniteAnimationSpec<T> = tween(durationMillis = 140)
        }
        else -> expressiveScheme
    }

    fun colorTransitionDurationMs(): Int = when {
        disableAnimations || isExtremeLowEnd -> 0
        reduceMotion || ecoMode || isLowEndDevice -> 110
        else -> 320
    }
}

val LocalVelvetMotion = staticCompositionLocalOf { VelvetMotionState() }

/**
 * Complete Material 3 Expressive corner-radius scale.
 */
object VelvetShapeScale {
    val none: Dp = 0.dp
    val extraSmall: Dp = 4.dp
    val small: Dp = 8.dp
    val medium: Dp = 12.dp
    val large: Dp = 16.dp
    val largeIncreased: Dp = 20.dp
    val extraLarge: Dp = 28.dp
    val extraLargeIncreased: Dp = 32.dp
    val extraExtraLarge: Dp = 48.dp
}

/**
 * Centralized semantic shape mapping so identical components share identical radii
 * and nested elements step down cleanly inside their parent containers.
 */
object VelvetShapes {
    val none: Shape = RectangleShape
    val pill: Shape = CircleShape
    val badge: Shape = RoundedCornerShape(VelvetShapeScale.small)
    val artworkTiny: Shape = RoundedCornerShape(VelvetShapeScale.small)
    val artworkSmall: Shape = RoundedCornerShape(VelvetShapeScale.medium)
    val squircleArtwork: Shape = RoundedCornerShape(VelvetShapeScale.medium)
    val card: Shape = RoundedCornerShape(VelvetShapeScale.large)
    val cardLarge: Shape = RoundedCornerShape(24.dp)
    val heroArtwork: Shape = RoundedCornerShape(24.dp)
    val heroArtworkLarge: Shape = RoundedCornerShape(VelvetShapeScale.extraLarge)
    val menu: Shape = RoundedCornerShape(VelvetShapeScale.large)
    val chip: Shape = CircleShape
    val searchField: Shape = CircleShape
    val inputField: Shape = RoundedCornerShape(VelvetShapeScale.large)
    val dialog: Shape = RoundedCornerShape(VelvetShapeScale.extraLarge)
    val sheet: Shape = RoundedCornerShape(
        topStart = VelvetShapeScale.extraLarge,
        topEnd = VelvetShapeScale.extraLarge
    )
}

object VelvetWindowMetrics {
    fun maxContentWidth(band: HomeWidthBand): Dp = when (band) {
        HomeWidthBand.COMPACT -> 600.dp
        HomeWidthBand.MEDIUM -> 820.dp
        HomeWidthBand.EXPANDED -> 1080.dp
        HomeWidthBand.LARGE -> 1240.dp
        HomeWidthBand.EXTRA_LARGE -> 1380.dp
    }

    fun horizontalPadding(band: HomeWidthBand, spacing: VelvetSpacingTokens): Dp = when (band) {
        HomeWidthBand.COMPACT -> spacing.screenHorizontalCompact
        HomeWidthBand.MEDIUM -> spacing.screenHorizontalMedium
        HomeWidthBand.EXPANDED -> spacing.screenHorizontalExpanded
        HomeWidthBand.LARGE, HomeWidthBand.EXTRA_LARGE -> spacing.screenHorizontalLarge
    }
}
