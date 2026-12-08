@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.zenzeros.kimon.ui.components

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.pager.PagerState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntOffset
import kotlin.math.absoluteValue

/**
 * Material 3 Fade-Through transition for top-level navigation destinations
 * (e.g., Focus / Analyze / Plan, Sleep / Steps, and workspace switching).
 * Outgoing content clears quickly before incoming content scales gently into focus.
 */
fun expressiveTopLevelTransition(): ContentTransform {
    val enterScaleSpec = spring<Float>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow
    )
    return (fadeIn(
        animationSpec = tween(
            durationMillis = 210,
            delayMillis = 55,
            easing = LinearOutSlowInEasing
        )
    ) + scaleIn(
        animationSpec = enterScaleSpec,
        initialScale = 0.96f
    )) togetherWith (fadeOut(
        animationSpec = tween(
            durationMillis = 90,
            easing = FastOutLinearInEasing
        )
    ) + scaleOut(
        animationSpec = tween(
            durationMillis = 90,
            easing = FastOutLinearInEasing
        ),
        targetScale = 0.985f
    ))
}

/**
 * Android 16 / Material 3 Shared-Axis X forward navigation transition.
 * Critically damped (zero bounce overshoot) so edges never separate.
 */
fun expressiveForwardNavTransition(
    spatialSpec: FiniteAnimationSpec<IntOffset> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow
    ),
    @Suppress("UNUSED_PARAMETER") scaleSpec: FiniteAnimationSpec<Float>? = null,
    @Suppress("UNUSED_PARAMETER") effectsSpec: FiniteAnimationSpec<Float>? = null
): ContentTransform {
    return (slideInHorizontally(animationSpec = spatialSpec) { it / 5 } +
        fadeIn(
            animationSpec = tween(
                durationMillis = 210,
                delayMillis = 45,
                easing = LinearOutSlowInEasing
            )
        )) togetherWith (slideOutHorizontally(animationSpec = spatialSpec) { -it / 10 } +
        fadeOut(
            animationSpec = tween(
                durationMillis = 110,
                easing = FastOutLinearInEasing
            )
        ))
}

/**
 * Android 16 / Material 3 Shared-Axis X back/pop navigation transition.
 */
fun expressivePopNavTransition(
    spatialSpec: FiniteAnimationSpec<IntOffset> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow
    ),
    @Suppress("UNUSED_PARAMETER") scaleSpec: FiniteAnimationSpec<Float>? = null,
    @Suppress("UNUSED_PARAMETER") effectsSpec: FiniteAnimationSpec<Float>? = null
): ContentTransform {
    return (slideInHorizontally(animationSpec = spatialSpec) { -it / 10 } +
        fadeIn(
            animationSpec = tween(
                durationMillis = 200,
                delayMillis = 40,
                easing = LinearOutSlowInEasing
            )
        )) togetherWith (slideOutHorizontally(animationSpec = spatialSpec) { it / 5 } +
        fadeOut(
            animationSpec = tween(
                durationMillis = 120,
                easing = FastOutLinearInEasing
            )
        ))
}

fun expressiveDirectionalTextTransition(
    forward: Boolean,
    spatialSpec: FiniteAnimationSpec<IntOffset>,
    scaleSpec: FiniteAnimationSpec<Float>,
    effectsSpec: FiniteAnimationSpec<Float>
): ContentTransform {
    val enterOffset: (Int) -> Int = { if (forward) it / 4 else -it / 4 }
    val exitOffset: (Int) -> Int = { if (forward) -it / 4 else it / 4 }
    return (slideInHorizontally(animationSpec = spatialSpec, initialOffsetX = enterOffset) +
        fadeIn(animationSpec = effectsSpec) +
        scaleIn(animationSpec = scaleSpec, initialScale = 0.95f)) togetherWith
        (slideOutHorizontally(animationSpec = spatialSpec, targetOffsetX = exitOffset) +
            fadeOut(animationSpec = effectsSpec) +
            scaleOut(animationSpec = scaleSpec, targetScale = 0.95f))
}

fun Modifier.expressivePagerPageDepth(
    pagerState: PagerState,
    page: Int
): Modifier = graphicsLayer {
    val pageOffset = pagerState.getOffsetDistanceInPages(page).absoluteValue.coerceIn(0f, 1f)
    val scale = 1f - (0.025f * pageOffset)
    scaleX = scale
    scaleY = scale
    alpha = 1f - (0.14f * pageOffset)
}
