package com.example.drawingapp.view

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.view.MotionEvent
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
    private var renderedStrokes = emptyList<RenderedStroke>()
    private var lastStrokes = emptyList<CanvasStroke>()
    private var renderedActive: RenderedStroke? = null
    private var activePointerId = MotionEvent.INVALID_POINTER_ID

    internal var onBeginStroke: ((Float, Float) -> Unit)? = null
    internal var onMoveStroke: ((Float, Float) -> Unit)? = null
    internal var onEndStroke: ((Float, Float) -> Unit)? = null
    internal var onCancelStroke: (() -> Unit)? = null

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
        val density = resources.displayMetrics.density
        canvas.withScale(density, density) {
            renderedStrokes.forEach { drawStroke(this, it) }
            renderedActive?.let { drawStroke(this, it) }
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val density = resources.displayMetrics.density
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent.requestDisallowInterceptTouchEvent(true)
                activePointerId = event.getPointerId(0)
                onBeginStroke?.invoke(event.x / density, event.y / density)
            }
            MotionEvent.ACTION_MOVE -> {
                val index = event.findPointerIndex(activePointerId)
                if (index >= 0) {
                    onMoveStroke?.invoke(event.getX(index) / density, event.getY(index) / density)
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                val index = event.actionIndex
                if (event.getPointerId(index) == activePointerId) {
                    onEndStroke?.invoke(event.getX(index) / density, event.getY(index) / density)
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
    }

    private class RenderedStroke(stroke: CanvasStroke) {
        val id = stroke.id
        val color = stroke.color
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
