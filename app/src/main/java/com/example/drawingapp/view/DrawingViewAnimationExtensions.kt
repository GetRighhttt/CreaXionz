package com.example.drawingapp.view

import android.animation.ValueAnimator
import android.view.View
import android.os.Build

/**
 * Owns native fill motion while the canvas is hosted in Compose. The view cancels the animator on
 * replacement or detachment. Disabled system animations settle immediately without a retained photo.
 *
 * @author Stefan Bayne
 * @since 2026-12-14
 */
internal fun View.animateBackgroundFill(onProgress: (Float) -> Unit): ValueAnimator? {
    if (Build.VERSION.SDK_INT >= 26 && !ValueAnimator.areAnimatorsEnabled()) { onProgress(1f); return null }
    return ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 420L
        addUpdateListener { onProgress(it.animatedValue as Float) }
        start()
    }
}
