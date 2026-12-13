package com.example.drawingapp.view

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import kotlin.math.hypot
import kotlin.math.max

/**
 * Reveals a new canvas color from the tap point, below the photo and drawing layers.
 *
 * @author Stefan Bayne
 * @since 2026-12-13
 */
class BackgroundFillView(context: Context, attrs: AttributeSet) : View(context, attrs) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val revealPath = Path()
    private var currentColor = Color.rgb(255, 254, 247)
    private var previousColor = currentColor
    private var previousPhoto: Bitmap? = null
    private var revision = 0L
    private var initialized = false
    private var originX = 0f
    private var originY = 0f
    private var progress = 1f
    private var zoom = 1f
    private var animator: ValueAnimator? = null

    fun setZoom(value: Float) {
        zoom = value
        invalidate()
    }

    fun render(color: Int, fillRevision: Long, x: Float, y: Float, replacedPhoto: Bitmap?, animated: Boolean) {
        if (!initialized) {
            currentColor = color
            revision = fillRevision
            initialized = true
            invalidate()
        } else if (fillRevision != revision) {
            animator?.cancel()
            previousColor = currentColor
            previousPhoto = replacedPhoto
            currentColor = color
            originX = x * resources.displayMetrics.density
            originY = y * resources.displayMetrics.density
            revision = fillRevision
            progress = if (animated) 0f else 1f
            if (animated) {
                animator = ValueAnimator.ofFloat(0f, 1f).apply {
                    duration = 420L
                    addUpdateListener {
                        progress = it.animatedValue as Float
                        if (progress >= 1f) previousPhoto = null
                        invalidate()
                    }
                    start()
                }
            }
            invalidate()
        } else if (currentColor != color) {
            currentColor = color
            invalidate()
        }
    }

    fun finishFill() {
        animator?.cancel()
        animator = null
        previousPhoto = null
        progress = 1f
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (progress >= 1f) {
            canvas.drawColor(currentColor)
            return
        }
        canvas.drawColor(previousColor)
        previousPhoto?.let { drawPhoto(canvas, it) }
        val centerX = width / 2f + (originX - width / 2f) * zoom
        val centerY = height / 2f + (originY - height / 2f) * zoom
        val radius = hypot(max(centerX, width - centerX), max(centerY, height - centerY)) * progress
        revealPath.reset()
        revealPath.addCircle(centerX, centerY, radius, Path.Direction.CW)
        canvas.save()
        canvas.clipPath(revealPath)
        canvas.drawColor(currentColor)
        canvas.restore()
    }

    private fun drawPhoto(canvas: Canvas, photo: Bitmap) {
        val scale = minOf(width.toFloat() / photo.width, height.toFloat() / photo.height) * zoom
        val photoWidth = photo.width * scale
        val photoHeight = photo.height * scale
        canvas.drawBitmap(photo, null, RectF(
            (width - photoWidth) / 2f,
            (height - photoHeight) / 2f,
            (width + photoWidth) / 2f,
            (height + photoHeight) / 2f
        ), paint)
    }

    override fun onDetachedFromWindow() {
        animator?.cancel()
        animator = null
        super.onDetachedFromWindow()
    }
}
