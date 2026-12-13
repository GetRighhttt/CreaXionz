package com.example.drawingapp.view

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import androidx.core.graphics.withScale
import com.example.drawingapp.presentation.CanvasCommand
import com.example.drawingapp.presentation.CanvasStroke

/**
 * Converts touch coordinates to logical units and renders the paths supplied by the editor.
 * The view keeps a path cache so a move only appends new commands.
 *
 * @author Stefan Bayne
 * @since 2022-06-15
 */
class DrawingView(context: Context, attrs: AttributeSet) : View(context, attrs) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }
    private val clearMode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
    private var renderedStrokes = emptyList<RenderedStroke>()
    private var lastStrokes = emptyList<CanvasStroke>()
    private var renderedActive: RenderedStroke? = null
    private var activePointerId = MotionEvent.INVALID_POINTER_ID
    private var zoom = 1f
    private var pinching = false
    private val scaleDetector = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(detector: ScaleGestureDetector): Boolean {
            zoom = (zoom * detector.scaleFactor).coerceIn(1f, 6f)
            onZoomChanged?.invoke(zoom)
            invalidate()
            return true
        }
    })

    internal var onBeginStroke: ((Float, Float) -> Unit)? = null
    internal var onMoveStroke: ((Float, Float) -> Unit)? = null
    internal var onEndStroke: ((Float, Float) -> Unit)? = null
    internal var onCancelStroke: (() -> Unit)? = null
    internal var onZoomChanged: ((Float) -> Unit)? = null

    internal fun setZoomForExport(value: Float): Float {
        val previous = zoom
        zoom = value
        invalidate()
        return previous
    }

    internal fun render(strokes: List<CanvasStroke>, active: CanvasStroke?) {
        if (strokes !== lastStrokes) {
            val existing = renderedStrokes.associateBy(RenderedStroke::id)
            renderedStrokes = strokes.map { stroke ->
                val previous = existing[stroke.id] ?: renderedActive?.takeIf { it.id == stroke.id }
                (previous ?: RenderedStroke(stroke)).apply { append(stroke) }
            }
            lastStrokes = strokes
        }
        renderedActive = active?.let { stroke ->
            val previous = renderedActive?.takeIf { it.id == stroke.id }
            (previous ?: RenderedStroke(stroke)).apply { append(stroke) }
        }
        postInvalidateOnAnimation()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val layer = canvas.saveLayer(0f, 0f, width.toFloat(), height.toFloat(), null)
        val density = resources.displayMetrics.density
        canvas.withScale(density, density) {
            val centerX = width / density / 2f
            val centerY = height / density / 2f
            withScale(zoom, zoom, centerX, centerY) {
                renderedStrokes.forEach { drawStroke(this, it) }
                renderedActive?.let { drawStroke(this, it) }
            }
        }
        canvas.restoreToCount(layer)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val density = resources.displayMetrics.density
        scaleDetector.onTouchEvent(event)
        if (event.actionMasked == MotionEvent.ACTION_POINTER_DOWN) {
            cancelTouch()
            pinching = true
        }
        if (pinching) {
            if (event.actionMasked == MotionEvent.ACTION_UP || event.actionMasked == MotionEvent.ACTION_CANCEL) {
                pinching = false
            }
            return true
        }
        fun canvasX(x: Float) = width / density / 2f + (x / density - width / density / 2f) / zoom
        fun canvasY(y: Float) = height / density / 2f + (y / density - height / density / 2f) / zoom
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent.requestDisallowInterceptTouchEvent(true)
                activePointerId = event.getPointerId(0)
                onBeginStroke?.invoke(canvasX(event.x), canvasY(event.y))
            }
            MotionEvent.ACTION_MOVE -> {
                val index = event.findPointerIndex(activePointerId)
                if (index >= 0) {
                    onMoveStroke?.invoke(canvasX(event.getX(index)), canvasY(event.getY(index)))
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                val index = event.actionIndex
                if (event.getPointerId(index) == activePointerId) {
                    onEndStroke?.invoke(canvasX(event.getX(index)), canvasY(event.getY(index)))
                    releasePointer()
                    performClick()
                }
            }
            MotionEvent.ACTION_CANCEL -> cancelTouch()
        }
        return true
    }

    override fun onDetachedFromWindow() {
        cancelTouch()
        super.onDetachedFromWindow()
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    private fun cancelTouch() {
        if (activePointerId == MotionEvent.INVALID_POINTER_ID) return
        onCancelStroke?.invoke()
        releasePointer()
    }

    private fun releasePointer() {
        activePointerId = MotionEvent.INVALID_POINTER_ID
        parent?.requestDisallowInterceptTouchEvent(false)
    }

    private fun drawStroke(canvas: Canvas, stroke: RenderedStroke) {
        paint.xfermode = if (stroke.isEraser) clearMode else null
        paint.color = stroke.color
        paint.strokeWidth = stroke.width
        val dot = stroke.dot
        if (dot != null) {
            paint.style = Paint.Style.FILL
            canvas.drawCircle(dot.x, dot.y, stroke.width / 2f, paint)
            paint.style = Paint.Style.STROKE
        } else {
            canvas.drawPath(stroke.path, paint)
        }
        paint.xfermode = null
    }

    private class RenderedStroke(stroke: CanvasStroke) {
        val id = stroke.id
        val color = stroke.color
        val isEraser = color ushr 24 == 0
        val width = stroke.width
        val path = Path()
        var dot: CanvasCommand.Move? = null
            private set

        private var firstPoint: CanvasCommand.Move? = null
        private var commandCount = 0

        fun append(stroke: CanvasStroke) {
            for (index in commandCount until stroke.commands.size) {
                when (val command = stroke.commands[index]) {
                    is CanvasCommand.Move -> {
                        firstPoint = command
                        dot = command
                        path.moveTo(command.x, command.y)
                    }
                    is CanvasCommand.Quad -> {
                        dot = null
                        path.quadTo(command.controlX, command.controlY, command.x, command.y)
                    }
                    is CanvasCommand.Line -> {
                        val start = firstPoint
                        dot = start?.takeIf { index == 1 && it.x == command.x && it.y == command.y }
                        path.lineTo(command.x, command.y)
                    }
                }
            }
            commandCount = stroke.commands.size
        }
    }
}
