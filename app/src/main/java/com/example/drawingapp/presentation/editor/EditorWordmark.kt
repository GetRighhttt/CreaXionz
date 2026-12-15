package com.example.drawingapp.presentation.editor

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.drawingapp.R

/**
 * Displays the first-session wordmark above the canvas, then lands it at the measured header title.
 * Large text that cannot fit skips the entrance. Lifecycle and layout interruption settle immediately.
 *
 * @author Stefan Bayne
 * @since 2026-12-14
 */
@Composable
internal fun EditorWordmark(target: Rect, rootSize: IntSize, finish: () -> Unit) {
    val progress = remember { Animatable(0f) }
    val reveal = remember { Animatable(0f) }
    val rattle = remember { Animatable(0f) }
    var textSize by remember { mutableStateOf(IntSize.Zero) }
    val density = LocalDensity.current.density
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_STOP) finish() }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(rootSize, textSize, target) {
        if (textSize.width == 0 || rootSize.width == 0) return@LaunchedEffect
        if (textSize.width * 1.8f > rootSize.width) { finish(); return@LaunchedEffect }
        progress.runWordmarkEntrance(reveal, rattle)
        finish()
    }
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = 1f - reveal.value }.background(colorResource(R.color.canvas_surround)))
    Text(stringResource(R.string.app_name), fontSize = 20.sp, fontWeight = FontWeight.Medium,
        color = colorResource(R.color.ink), modifier = Modifier.onSizeChanged { textSize = it }.graphicsLayer {
            val start = Offset((rootSize.width - textSize.width) / 2f, (rootSize.height - textSize.height) / 2f)
            translationX = start.x + (target.left - start.x) * progress.value + rattle.value * density
            translationY = start.y + (target.top - start.y) * progress.value
            scaleX = 1.8f - 0.8f * progress.value
            scaleY = scaleX
        })
}

internal object EditorEntranceSession {
    private var presented = false
    fun claim(): Boolean {
        if (presented) return false
        presented = true
        return true
    }
}
