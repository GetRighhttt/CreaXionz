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
    val tool: DrawingTool = DrawingTool.BRUSH,
    val eraserSizeIndex: Int = 2,
    val background: Bitmap? = null,
    val backgroundColor: Int = PAPER_COLOR,
    val fillRevision: Long = 0,
    val fillX: Float = 0f,
    val fillY: Float = 0f,
    val pendingBackgroundFill: BackgroundFillRequest? = null,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val isLoadingPhoto: Boolean = false,
    val isPreparingShare: Boolean = false,
    val isExporting: Boolean = false,
    val isWritingPng: Boolean = false
) {
    val hasDrawing: Boolean get() = strokes.isNotEmpty() || activeStroke != null

    companion object {
        val PAPER_COLOR: Int = 0xFFFFFEF7.toInt()
    }
}

internal enum class DrawingTool { BRUSH, ERASER, FILL }

internal data class BackgroundFillRequest(val x: Float, val y: Float, val color: Int)
