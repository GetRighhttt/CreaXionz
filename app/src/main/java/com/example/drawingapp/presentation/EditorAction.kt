package com.example.drawingapp.presentation

/**
 * Defines the editor's ordered inputs. Pointer samples are handled synchronously, not buffered in a
 * coroutine channel; high-frequency viewport transforms remain local to the native drawing view.
 *
 * @author Stefan Bayne
 * @since 2026-12-14
 */
internal sealed interface EditorAction {
    data class ConfigureDocument(val geometry: DrawingDocumentGeometry) : EditorAction
    data class SelectColor(val color: Int) : EditorAction
    data class SaveColor(val color: Int) : EditorAction
    data class RemoveColor(val color: Int) : EditorAction
    data class SelectTool(val tool: DrawingTool) : EditorAction
    data class SelectBrushSize(val index: Int) : EditorAction
    data class SelectEraserSize(val index: Int) : EditorAction
    data class SetBlending(val enabled: Boolean) : EditorAction
    data class SelectPhoto(val source: String) : EditorAction
    data object RemovePhoto : EditorAction
    data class BeginStroke(val x: Float, val y: Float) : EditorAction
    data class MoveStroke(val x: Float, val y: Float) : EditorAction
    data class EndStroke(val x: Float, val y: Float) : EditorAction
    data object CancelStroke : EditorAction
    data class ConfirmFill(val replacingPhoto: Boolean) : EditorAction
    data object CancelFill : EditorAction
    data object RemoveFill : EditorAction
    data object Undo : EditorAction
    data object Redo : EditorAction
    data object ConfirmClear : EditorAction
    data class OpenDialog(val dialog: EditorDialog) : EditorAction
    data object DismissDialog : EditorAction
    data object Save : EditorAction
    data object Share : EditorAction
    data class DestinationPickerLaunched(val id: Long) : EditorAction
    data class DestinationChosen(val id: Long, val destination: String?) : EditorAction
    data class ShareHandled(val id: Long, val succeeded: Boolean) : EditorAction
    data class NoticeHandled(val id: Long) : EditorAction
    data object CancelOutput : EditorAction
}
