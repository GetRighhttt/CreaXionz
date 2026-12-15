package com.example.drawingapp.presentation

/**
 * Defines unscaled brush and eraser widths shared by editor actions and their visual size previews.
 * Labels remain Android string-array resources in the same order.
 *
 * @author Stefan Bayne
 * @since 2026-12-14
 */
internal object DrawingToolSizes {
    val brush = listOf(1f, 2f, 4f, 8f, 12f, 20f, 32f, 48f, 64f)
    val eraser = listOf(8f, 16f, 32f, 64f, 96f)
}
