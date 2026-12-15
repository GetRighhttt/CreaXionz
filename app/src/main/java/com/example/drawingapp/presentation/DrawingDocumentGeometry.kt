package com.example.drawingapp.presentation

/**
 * Fixes a session's unscaled dp coordinates and export pixels-per-dp at its first valid layout.
 * Later screen sizes and renderer zoom do not change the document or its output resolution.
 *
 * @author Stefan Bayne
 * @since 2026-12-14
 */
internal data class DrawingDocumentGeometry(val width: Float, val height: Float, val pixelsPerUnit: Float) {
    val isValid: Boolean get() = width.isFinite() && height.isFinite() && pixelsPerUnit.isFinite() &&
        width > 0f && height > 0f && pixelsPerUnit > 0f
}
