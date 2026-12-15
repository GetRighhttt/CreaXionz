package com.example.drawingapp.presentation

/**
 * The single feature state rendered by Compose controls and the native canvas. Output phases and
 * acknowledged notices replace independent busy flags and lossy result channels.
 *
 * @author Stefan Bayne
 * @since 2026-12-05
 */
internal data class DrawingUiState(
    val canvas: DrawingCanvasUiState = DrawingCanvasUiState(),
    val document: DrawingDocumentGeometry? = null,
    val brushColor: Int = 0xFF111827.toInt(),
    val savedColors: List<Int> = emptyList(),
    val blendColors: Boolean = false,
    val brushSizeIndex: Int = 4,
    val tool: DrawingTool = DrawingTool.BRUSH,
    val eraserSizeIndex: Int = 2,
    val pendingBackgroundFill: BackgroundFillRequest? = null,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val isLoadingPhoto: Boolean = false,
    val output: DrawingOutputState = DrawingOutputState.Idle,
    val dialog: EditorDialog? = null,
    val notice: EditorNotice? = null,
) {
    val canOutput: Boolean get() = document != null && output == DrawingOutputState.Idle
}
