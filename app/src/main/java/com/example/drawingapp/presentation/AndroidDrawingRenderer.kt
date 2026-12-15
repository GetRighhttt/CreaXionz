package com.example.drawingapp.presentation

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Path
import kotlin.math.min

/**
 * Draws document units onto an already transformed canvas. Each UI/export owner gets its own renderer
 * and incremental path cache. Erasing clears only the stroke layer, revealing the paper/photo below.
 * Photos fit completely within the fixed document; viewport zoom never changes export geometry.
 *
 * @author Stefan Bayne
 * @since 2026-12-14
 */
internal class AndroidDrawingRenderer {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }
    private val photoPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val clearMode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
    private var renderedStrokes = emptyList<RenderedStroke>()
    private var lastStrokes = emptyList<CanvasStroke>()
    private var renderedActive: RenderedStroke? = null

    fun draw(canvas: Canvas, document: DrawingDocumentGeometry, state: DrawingCanvasUiState) {
        val save = canvas.save()
        canvas.clipRect(0f, 0f, document.width, document.height)
        drawBackground(canvas, document, state.backgroundColor, state.background)
        drawStrokes(canvas, document, state.strokes, state.activeStroke)
        canvas.restoreToCount(save)
    }

    fun drawBackground(canvas: Canvas, document: DrawingDocumentGeometry, color: Int, photo: Bitmap?) {
        canvas.drawColor(color)
        if (photo == null) return
        val scale = min(document.width / photo.width, document.height / photo.height)
        val width = photo.width * scale
        val height = photo.height * scale
        canvas.drawBitmap(photo, null, RectF((document.width - width) / 2, (document.height - height) / 2,
            (document.width + width) / 2, (document.height + height) / 2), photoPaint)
    }

    fun drawStrokes(canvas: Canvas, document: DrawingDocumentGeometry, strokes: List<CanvasStroke>, active: CanvasStroke?) {
        updatePaths(strokes, active)
        val layer = canvas.saveLayer(0f, 0f, document.width, document.height, null)
        renderedStrokes.forEach { drawStroke(canvas, it) }
        renderedActive?.let { drawStroke(canvas, it) }
        canvas.restoreToCount(layer)
    }

    private fun updatePaths(strokes: List<CanvasStroke>, active: CanvasStroke?) {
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
        } else canvas.drawPath(stroke.path, paint)
        paint.xfermode = null
    }

    private class RenderedStroke(stroke: CanvasStroke) {
        val id = stroke.id
        val color = stroke.color
        val isEraser = stroke.isEraser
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
