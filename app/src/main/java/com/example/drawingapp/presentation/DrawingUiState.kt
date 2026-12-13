package com.example.drawingapp.presentation

import android.graphics.Bitmap

/**
 * The editor state rendered by the Android canvas and controls.
 *
 * @author Stefan Bayne
 * @since 2026-12-05
 */
internal data class DrawingUiState(
    val strokes: List<CanvasStroke> = emptyList(),
    val activeStroke: CanvasStroke? = null,
    val brushColor: Int = 0xFF111827.toInt(),
    val savedColors: List<Int> = emptyList(),
    val blendColors: Boolean = false,
    val brushSizeIndex: Int = 4,
    val isErasing: Boolean = false,
    val eraserSizeIndex: Int = 2,
    val background: Bitmap? = null,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val isLoadingPhoto: Boolean = false,
    val isPreparingShare: Boolean = false,
    val isExporting: Boolean = false,
    val isWritingPng: Boolean = false
) {
    val hasDrawing: Boolean get() = strokes.isNotEmpty() || activeStroke != null
}
