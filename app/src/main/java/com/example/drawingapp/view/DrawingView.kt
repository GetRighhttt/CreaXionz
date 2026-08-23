package com.example.drawingapp.view

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.util.TypedValue
import android.view.MotionEvent
import android.view.View
import androidx.core.graphics.toColorInt
import kotlin.math.abs

class DrawingView(context: Context, attrs: AttributeSet) : View(context, attrs) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }
    private val paths = mutableListOf<Stroke>()
    private val undonePaths = mutableListOf<Stroke>()
    private var activePath: Stroke? = null
    private var brushSize = 0f
    private var brushColor = Color.BLACK
    private var lastX = 0f
    private var lastY = 0f

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        paths.forEach { drawStroke(canvas, it) }
        activePath?.let { drawStroke(canvas, it) }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent.requestDisallowInterceptTouchEvent(true)
                lastX = event.x
                lastY = event.y
                activePath = Stroke(brushColor, brushSize).apply { moveTo(lastX, lastY) }
            }
            MotionEvent.ACTION_MOVE -> {
                val path = activePath ?: return false
                if (abs(event.x - lastX) >= TOUCH_TOLERANCE ||
                    abs(event.y - lastY) >= TOUCH_TOLERANCE
                ) {
                    path.quadTo(lastX, lastY, (event.x + lastX) / 2f, (event.y + lastY) / 2f)
                    lastX = event.x
                    lastY = event.y
                }
            }
            MotionEvent.ACTION_UP -> {
                activePath?.let {
                    it.lineTo(event.x, event.y)
                    paths += it
                    undonePaths.clear()
                }
                activePath = null
                parent.requestDisallowInterceptTouchEvent(false)
                performClick()
            }
            MotionEvent.ACTION_CANCEL -> {
                activePath = null
                parent.requestDisallowInterceptTouchEvent(false)
            }
            else -> return false
        }
        invalidate()
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    fun undo() {
        paths.removeLastOrNull()?.let(undonePaths::add)
        invalidate()
    }

    fun redo() {
        undonePaths.removeLastOrNull()?.let(paths::add)
        invalidate()
    }

    fun clear() {
        paths.clear()
        undonePaths.clear()
        activePath = null
        invalidate()
    }

    fun hasDrawing(): Boolean = paths.isNotEmpty() || activePath != null

    fun setSizeForBrush(sizeInDp: Float) {
        brushSize = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP, sizeInDp, resources.displayMetrics
        )
    }

    fun setColor(colorValue: String) {
        brushColor = colorValue.toColorInt()
    }

    private fun drawStroke(canvas: Canvas, stroke: Stroke) {
        paint.color = stroke.color
        paint.strokeWidth = stroke.width
        canvas.drawPath(stroke, paint)
    }

    private class Stroke(val color: Int, val width: Float) : Path()

    private companion object {
        const val TOUCH_TOLERANCE = 4f
    }
}
