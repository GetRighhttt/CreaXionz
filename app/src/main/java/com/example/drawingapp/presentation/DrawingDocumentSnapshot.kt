package com.example.drawingapp.presentation

import android.graphics.Bitmap

/**
 * Freezes geometry and copies path commands on the UI thread before background rendering starts.
 * The decoded photo is shared read-only; it must never be edited or recycled while the session uses it.
 *
 * @author Stefan Bayne
 * @since 2026-12-14
 */
internal data class DrawingDocumentSnapshot(
    val geometry: DrawingDocumentGeometry,
    val strokes: List<CanvasStroke>,
    val background: Bitmap?,
    val backgroundColor: Int,
) {
    companion object {
        fun capture(geometry: DrawingDocumentGeometry, canvas: DrawingCanvasUiState): DrawingDocumentSnapshot =
            DrawingDocumentSnapshot(
                geometry,
                (canvas.strokes + listOfNotNull(canvas.activeStroke)).map {
                    CanvasStroke(it.id, it.color, it.width, it.commands.toList(), it.isEraser)
                },
                canvas.background,
                canvas.backgroundColor,
            )
    }
}
