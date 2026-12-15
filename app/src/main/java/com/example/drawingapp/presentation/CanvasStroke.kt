package com.example.drawingapp.presentation

/**
 * A stroke in logical units ready for the Android canvas. The ID lets the renderer
 * reuse its path as new commands arrive, including when the stroke is committed.
 *
 * @author Stefan Bayne
 * @since 2026-12-05
 */
internal class CanvasStroke(
    val id: Long,
    val color: Int,
    val width: Float,
    val commands: List<CanvasCommand>,
    val isEraser: Boolean,
)
