package com.example.drawingapp.presentation

/**
 * Keeps one editor dialog in screen state while draft slider values and page position stay in Compose.
 *
 * @author Stefan Bayne
 * @since 2026-12-14
 */
internal sealed interface EditorDialog {
    data object BrushSize : EditorDialog
    data object EraserSize : EditorDialog
    data object ColorPicker : EditorDialog
    data object Guide : EditorDialog
    data object Clear : EditorDialog
    data class RemoveColor(val color: Int) : EditorDialog
}
