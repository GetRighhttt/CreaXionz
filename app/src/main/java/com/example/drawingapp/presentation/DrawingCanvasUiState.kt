package com.example.drawingapp.presentation

import android.graphics.Bitmap

/**
 * Supplies the native canvas without making every pointer sample rebuild the Compose controls.
 * Background bitmaps are read-only. Path lists are append-only render inputs, not Compose immutable values.
 *
 * @author Stefan Bayne
 * @since 2026-12-14
 */
internal data class DrawingCanvasUiState(
    val strokes: List<CanvasStroke> = emptyList(),
    val activeStroke: CanvasStroke? = null,
    val background: Bitmap? = null,
    val backgroundColor: Int = PAPER_COLOR,
    val fillRevision: Long = 0,
    val fillX: Float = 0f,
    val fillY: Float = 0f,
) {
    val hasDrawing: Boolean get() = strokes.isNotEmpty() || activeStroke != null

    companion object {
        val PAPER_COLOR = 0xFFFFFEF7.toInt()
    }
}
