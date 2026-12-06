package com.example.drawingapp.view

import android.animation.AnimatorSet
import android.animation.Keyframe
import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.animation.ValueAnimator
import android.graphics.Rect
import android.view.View
import android.view.ViewGroup
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import android.widget.TextView
import androidx.core.animation.doOnEnd
import androidx.core.view.children

/**
 * Centers the editor title for the branded splash, then moves it into the header.
 * A touch or window resize settles the title immediately.
 *
 * @author Stefan Bayne
 * @since 2026-12-05
 */
internal class WordmarkEntrance(
    private val root: ViewGroup,
    private val header: ViewGroup,
    private val title: TextView,
    private val backdrop: View,
) {
    private var animation: AnimatorSet? = null
    private var restoreTitle: (() -> Unit)? = null
    private var dismissed = false
    private val onResize = View.OnLayoutChangeListener { _, l, t, r, b, oldL, oldT, oldR, oldB ->
        if (l != oldL || t != oldT || r != oldR || b != oldB) finish()
    }

    fun prepare(): Boolean {
        if (dismissed) return false
        val text = title.layout ?: return false
        if (text.lineCount != 1 || text.getEllipsisCount(0) != 0) return false
        val glyphWidth = text.getLineRight(0) - text.getLineLeft(0)
        val contentWidth = root.width - root.paddingLeft - root.paddingRight
        if (glyphWidth * START_SCALE > contentWidth) return false

        val density = root.resources.displayMetrics.density
        val bounds = Rect(0, 0, title.width, title.height)
        root.offsetDescendantRectToMyCoords(title, bounds)
        val originalPivotX = title.pivotX
        val originalPivotY = title.pivotY
        val originalHeaderZ = header.translationZ
        val controls = header.children.filter { it !== title }.associateWith { it.alpha }
        title.pivotX = title.totalPaddingLeft + (text.getLineLeft(0) + text.getLineRight(0)) / 2f
        title.pivotY = title.totalPaddingTop + (text.getLineTop(0) + text.getLineBottom(0)) / 2f
        val dx = root.paddingLeft + contentWidth / 2f - (bounds.left + title.pivotX)
        val dy = (root.height + root.paddingTop - root.paddingBottom) / 2f - (bounds.top + title.pivotY)
        header.translationZ = 4f * density
        title.translationX = dx
        title.translationY = dy
        title.scaleX = START_SCALE
        title.scaleY = START_SCALE

        // Keep the toolbar ink readable while the wordmark crosses the paper.
        backdrop.alpha = 1f
        backdrop.visibility = View.VISIBLE
        controls.keys.forEach { it.alpha = 0f }

        val glide = ObjectAnimator.ofPropertyValuesHolder(
            title,
            PropertyValuesHolder.ofFloat(View.TRANSLATION_X, dx, 0f),
            PropertyValuesHolder.ofFloat(View.TRANSLATION_Y, dy, 0f),
            PropertyValuesHolder.ofFloat(View.SCALE_X, START_SCALE, 1f),
            PropertyValuesHolder.ofFloat(View.SCALE_Y, START_SCALE, 1f),
        ).apply {
            duration = 420
            interpolator = DecelerateInterpolator()
        }
        val reveal = ValueAnimator.ofFloat(0f, 1f).apply {
            startDelay = 170
            duration = 150
            interpolator = LinearInterpolator()
            addUpdateListener { animator ->
                val progress = animator.animatedValue as Float
                backdrop.alpha = 1f - progress
                controls.forEach { (view, alpha) -> view.alpha = alpha * progress }
            }
        }
        val rattle = ObjectAnimator.ofPropertyValuesHolder(
            title,
            PropertyValuesHolder.ofKeyframe(
                View.TRANSLATION_X,
                Keyframe.ofFloat(0f, 0f),
                rattlePoint(35, 10f * density),
                rattlePoint(85, -8f * density),
                rattlePoint(140, 4f * density),
                rattlePoint(LANDING_DURATION_MS, 0f),
            ),
        ).apply {
            duration = LANDING_DURATION_MS.toLong()
            interpolator = LinearInterpolator()
        }
        root.addOnLayoutChangeListener(onResize)
        title.addOnLayoutChangeListener(onResize)
        restoreTitle = {
            backdrop.visibility = View.INVISIBLE
            controls.forEach { (view, alpha) -> view.alpha = alpha }
            root.removeOnLayoutChangeListener(onResize)
            title.removeOnLayoutChangeListener(onResize)
            title.translationX = 0f
            title.translationY = 0f
            title.scaleX = 1f
            title.scaleY = 1f
            title.pivotX = originalPivotX
            title.pivotY = originalPivotY
            header.translationZ = originalHeaderZ
            restoreTitle = null
            animation = null
        }
        animation = AnimatorSet().apply {
            startDelay = CENTERED_HOLD_MS
            playSequentially(AnimatorSet().apply { playTogether(glide, reveal) }, rattle)
            doOnEnd { restoreTitle?.invoke() }
        }
        return true
    }

    fun start() {
        animation?.takeUnless { it.isStarted }?.start()
    }

    fun finish() {
        dismissed = true
        animation?.cancel()
        restoreTitle?.invoke()
    }

    private fun rattlePoint(timeMs: Int, offset: Float) = Keyframe.ofFloat(timeMs.toFloat() / LANDING_DURATION_MS, offset).apply {
        interpolator = AccelerateDecelerateInterpolator()
    }

    companion object {
        private const val START_SCALE = 1.8f
        private const val CENTERED_HOLD_MS = 480L
        private const val LANDING_DURATION_MS = 210
        private var editorPresented = false

        fun claimFirstEditor(): Boolean {
            if (editorPresented) return false
            editorPresented = true
            return true
        }
    }
}
