package com.example.ui.theme

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.home.HomeWidthBand
import com.example.settings.InterfaceDensity

@Immutable
data class VelvetSpacingTokens(
    val xs: Dp = 4.dp,
    val sm: Dp = 8.dp,
    val md: Dp = 12.dp,
    val lg: Dp = 16.dp,
    val xl: Dp = 20.dp,
    val xxl: Dp = 28.dp,
    val screenHorizontalCompact: Dp = 16.dp,
    val screenHorizontalExpanded: Dp = 24.dp,
    val sectionGap: Dp = 20.dp,
    val cardPadding: Dp = 16.dp,
    val listItemVerticalPadding: Dp = 8.dp,
    val touchTargetMin: Dp = 48.dp,
    val hingeSafeGap: Dp = 24.dp
)

fun spacingFor(density: InterfaceDensity): VelvetSpacingTokens {
    return when (density) {
        InterfaceDensity.COMPACT -> VelvetSpacingTokens(
            xs = 3.dp,
            sm = 6.dp,
            md = 10.dp,
            lg = 14.dp,
            xl = 18.dp,
            xxl = 24.dp,
            sectionGap = 14.dp,
            cardPadding = 12.dp,
            listItemVerticalPadding = 6.dp
        )
        InterfaceDensity.COMFORTABLE -> VelvetSpacingTokens()
    }
}

val LocalVelvetSpacing = staticCompositionLocalOf { VelvetSpacingTokens() }

@Immutable
data class VelvetMotionState(
    val reduceMotion: Boolean = false,
    val disableAnimations: Boolean = false,
    val ecoMode: Boolean = false,
    val isLowEndDevice: Boolean = false,
    val isExtremeLowEnd: Boolean = false
) {
    val isReduced: Boolean get() = reduceMotion || disableAnimations || ecoMode || isLowEndDevice

    fun <T> spatialSpring(): FiniteAnimationSpec<T> {
        return when {
            disableAnimations || isExtremeLowEnd -> snap()
            isReduced -> tween(durationMillis = 120)
            else -> spring(
                dampingRatio = 0.84f,
                stiffness = Spring.StiffnessMediumLow
            )
        }
    }

    fun <T> expressiveSpring(): FiniteAnimationSpec<T> {
        return when {
            disableAnimations || isExtremeLowEnd -> snap()
            isReduced -> tween(durationMillis = 110)
            else -> spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessMedium
            )
        }
    }

    fun <T> fastTween(durationMs: Int = 180): FiniteAnimationSpec<T> {
        return when {
            disableAnimations || isExtremeLowEnd -> snap()
            isReduced -> tween(durationMillis = (durationMs / 2).coerceAtMost(90))
            else -> tween(durationMillis = durationMs)
        }
    }

    fun colorTransitionDurationMs(): Int = when {
        disableAnimations || isExtremeLowEnd -> 0
        reduceMotion || ecoMode || isLowEndDevice -> 110
        else -> 320
    }
}

val LocalVelvetMotion = staticCompositionLocalOf { VelvetMotionState() }

object VelvetShapes {
    val pill: Shape = CircleShape
    val squircleArtwork: Shape = RoundedCornerShape(14.dp)
    val heroArtwork: Shape = RoundedCornerShape(24.dp)
    val chip: Shape = RoundedCornerShape(50)
    val searchField: Shape = CircleShape
    val inputField: Shape = RoundedCornerShape(16.dp)
    val dialog: Shape = RoundedCornerShape(28.dp)
    val sheet: Shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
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
        HomeWidthBand.MEDIUM -> spacing.xl
        else -> spacing.screenHorizontalExpanded
    }
}
