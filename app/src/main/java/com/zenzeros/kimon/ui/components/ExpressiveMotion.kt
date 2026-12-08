@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.zenzeros.kimon.ui.components

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.FiniteAnimationSpec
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

fun expressiveForwardNavTransition(
    spatialSpec: FiniteAnimationSpec<IntOffset>,
    scaleSpec: FiniteAnimationSpec<Float>,
    effectsSpec: FiniteAnimationSpec<Float>
): ContentTransform {
    return (slideInHorizontally(animationSpec = spatialSpec) { it / 5 } +
        fadeIn(animationSpec = effectsSpec) +
        scaleIn(animationSpec = scaleSpec, initialScale = 0.96f)) togetherWith
        (slideOutHorizontally(animationSpec = spatialSpec) { -it / 8 } +
            fadeOut(animationSpec = effectsSpec))
}

fun expressivePopNavTransition(
    spatialSpec: FiniteAnimationSpec<IntOffset>,
    scaleSpec: FiniteAnimationSpec<Float>,
    effectsSpec: FiniteAnimationSpec<Float>
): ContentTransform {
    return (slideInHorizontally(animationSpec = spatialSpec) { -it / 8 } +
        fadeIn(animationSpec = effectsSpec)) togetherWith
        (slideOutHorizontally(animationSpec = spatialSpec) { it / 5 } +
            fadeOut(animationSpec = effectsSpec) +
            scaleOut(animationSpec = scaleSpec, targetScale = 0.96f))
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
    val scale = 1f - (0.05f * pageOffset)
    scaleX = scale
    scaleY = scale
    alpha = 1f - (0.32f * pageOffset)
}
