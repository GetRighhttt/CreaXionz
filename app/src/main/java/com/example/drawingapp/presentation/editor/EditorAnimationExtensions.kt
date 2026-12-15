package com.example.drawingapp.presentation.editor

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Easing
import kotlin.math.cos
import kotlin.math.PI
import androidx.compose.animation.core.tween
import androidx.compose.ui.MotionDurationScale
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.coroutines.coroutineContext

/**
 * Defines editor-only controls and wordmark motion. The screen owns triggers and cancels this sequence
 * on touch, resize, stop, or disposal. Manual holds honor the system duration scale, including zero.
 *
 * @author Stefan Bayne
 * @since 2026-12-14
 */
internal fun editorToolsEnter(fromTop: Boolean): EnterTransition =
    fadeIn(tween(220)) + slideInVertically(tween(220)) { if (fromTop) -it / 4 else it / 4 }

internal fun editorToolsExit(toTop: Boolean): ExitTransition =
    fadeOut(tween(220)) + slideOutVertically(tween(220)) { if (toTop) -it / 4 else it / 4 }

internal suspend fun Animatable<Float, AnimationVector1D>.runWordmarkEntrance(
    reveal: Animatable<Float, AnimationVector1D>,
    rattle: Animatable<Float, AnimationVector1D>,
) {
    val durationScale = coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f
    if (durationScale <= 0f) { snapTo(1f); reveal.snapTo(1f); return }
    delay((480 * durationScale).toLong())
    coroutineScope {
        launch { animateTo(1f, tween(420, easing = Easing { 1f - (1f - it) * (1f - it) })) }
        launch {
            delay((170 * durationScale).toLong())
            reveal.animateTo(1f, tween(150, easing = LinearEasing))
        }
    }
    for ((offset, duration) in listOf(10f to 35, -8f to 50, 4f to 55, 0f to 70)) {
        rattle.animateTo(offset, tween(duration, easing = Easing { ((cos((it + 1) * PI) + 1) / 2).toFloat() }))
    }
}

/** Delays the busy indicator to avoid flashing for short operations; cancellation follows composition. */
@Composable
internal fun rememberEditorBusyIndicator(busy: Boolean): State<Boolean> = produceState(false, busy) {
    value = false
    if (busy) {
        delay(200)
        value = true
    }
}

@Composable
internal fun animateEditorBrushScale(width: Float): State<Float> = animateFloatAsState(
    (4f + width * 0.35f) / 16f, animationSpec = tween(180), label = "Brush preview",
)
