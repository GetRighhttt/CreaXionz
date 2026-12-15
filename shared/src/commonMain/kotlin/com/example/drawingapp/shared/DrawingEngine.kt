package com.example.drawingapp.shared

import kotlin.math.abs

/**
 * Owns the current stroke and the undo and redo history for one canvas.
 * Call its methods on the UI thread with coordinates and widths in unscaled document dp or points.
 * Platform viewports resolve zoom and pan before calling this engine. Navigation must not create
 * strokes or mutate history; cancel an active stroke when its pointer sequence becomes navigation.
 *
 * @author Stefan Bayne
 * @since 2026-12-05
 */
class DrawingEngine {
    var strokes: List<DrawingStroke> = emptyList()
        private set

    var activeStroke: DrawingStroke? = null
        private set

    private val undoneStrokes = mutableListOf<DrawingStroke>()
    private var lastX = 0f
    private var lastY = 0f

    val canUndo: Boolean get() = strokes.isNotEmpty()
    val canRedo: Boolean get() = undoneStrokes.isNotEmpty()

    fun beginStroke(x: Float, y: Float, colorArgb: Int, width: Float) {
        beginStroke(x, y, DrawingColor.fromArgb(colorArgb), width, colorArgb ushr 24 == 0)
    }

    /** Captures the full color and eraser intent at pointer-down, retaining both through undo/redo. */
    fun beginStroke(x: Float, y: Float, color: DrawingColor, width: Float, isEraser: Boolean) {
        lastX = x
        lastY = y
        activeStroke = DrawingStroke(color, isEraser, width, x, y)
    }

    fun moveStroke(x: Float, y: Float) {
        val stroke = activeStroke ?: return
        if (abs(x - lastX) < TOUCH_TOLERANCE && abs(y - lastY) < TOUCH_TOLERANCE) return

        // Use the last accepted touch as the control point and draw to the midpoint.
        stroke.append(
            DrawingPathCommand(
                kind = DrawingPathCommandKind.QUAD,
                x = (x + lastX) / 2f,
                y = (y + lastY) / 2f,
                controlX = lastX,
                controlY = lastY,
            )
        )
        lastX = x
        lastY = y
    }

    fun endStroke(x: Float, y: Float) {
        val stroke = activeStroke ?: return
        stroke.append(DrawingPathCommand(DrawingPathCommandKind.LINE, x, y))
        strokes = strokes + stroke
        activeStroke = null
        undoneStrokes.clear()
    }

    fun cancelStroke() {
        activeStroke = null
    }

    fun undo() {
        val stroke = strokes.lastOrNull() ?: return
        undoneStrokes.add(stroke)
        strokes = strokes.dropLast(1)
    }

    fun redo() {
        val stroke = undoneStrokes.removeLastOrNull() ?: return
        strokes = strokes + stroke
    }

    fun clear() {
        strokes = emptyList()
        undoneStrokes.clear()
        cancelStroke()
    }

    private companion object {
        const val TOUCH_TOLERANCE = 4f
    }
}
