package com.example.drawingapp.presentation

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.drawingapp.R
import com.example.drawingapp.data.BackgroundPhotoReader
import com.example.drawingapp.data.PngDrawingWriter
import com.example.drawingapp.shared.DrawingEngine
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Owns the drawing session, selected photo, and PNG export snapshot.
 *
 * @author Stefan Bayne
 * @since 2026-12-05
 */
internal class DrawingViewModel(application: Application) : AndroidViewModel(application) {
    private val engine = DrawingEngine()
    private val canvasMapper = CanvasUiMapper()
    private val photoReader = BackgroundPhotoReader(application.contentResolver)
    private val writer = PngDrawingWriter(application)
    private var pendingExport: Bitmap? = null
    private var photoJob: Job? = null
    private val messages = Channel<Int>(Channel.BUFFERED)
    private val shareFiles = Channel<Uri>(Channel.BUFFERED)

    private val preferences = application.getSharedPreferences("drawing_palette", 0)
    private val state = MutableStateFlow(DrawingUiState(
        savedColors = preferences.getString("colors", "").orEmpty().split(',')
            .mapNotNull { it.toIntOrNull() }
    ))
    val uiState = state.asStateFlow()
    val editorMessages = messages.receiveAsFlow()
    val drawingShares = shareFiles.receiveAsFlow()

    fun selectColor(color: Int) {
        state.update { it.copy(brushColor = color, tool = if (it.tool == DrawingTool.ERASER) DrawingTool.BRUSH else it.tool) }
    }

    fun saveColor(color: Int) {
        state.update { current ->
            val tool = if (current.tool == DrawingTool.ERASER) DrawingTool.BRUSH else current.tool
            if (color in current.savedColors) current.copy(brushColor = color, tool = tool)
            else current.copy(brushColor = color, savedColors = current.savedColors + color, tool = tool)
        }
        persistColors()
    }

    fun removeColor(color: Int) {
        state.update { current ->
            current.copy(
                savedColors = current.savedColors - color,
                brushColor = if (current.brushColor == color) 0xFF111827.toInt() else current.brushColor
            )
        }
        persistColors()
    }

    fun setBlendColors(enabled: Boolean) {
        state.update { it.copy(blendColors = enabled) }
    }

    private fun persistColors() {
        preferences.edit().putString("colors", state.value.savedColors.joinToString(",")).apply()
    }

    fun selectBrushSize(index: Int) {
        state.update { it.copy(brushSizeIndex = index, tool = DrawingTool.BRUSH) }
    }

    fun setErasing(enabled: Boolean) {
        state.update {
            when {
                enabled -> it.copy(tool = DrawingTool.ERASER)
                it.tool == DrawingTool.ERASER -> it.copy(tool = DrawingTool.BRUSH)
                else -> it
            }
        }
    }

    fun setFilling(enabled: Boolean) {
        state.update {
            when {
                enabled -> it.copy(tool = DrawingTool.FILL)
                it.tool == DrawingTool.FILL -> it.copy(tool = DrawingTool.BRUSH)
                else -> it
            }
        }
    }

    fun selectEraserSize(index: Int) {
        state.update { it.copy(eraserSizeIndex = index, tool = DrawingTool.ERASER) }
    }

    fun selectBackground(uri: Uri) {
        photoJob?.cancel()
        state.update { it.copy(isLoadingPhoto = true) }
        photoJob = viewModelScope.launch {
            val photo = photoReader.read(uri)
            state.update { it.copy(background = photo ?: it.background, isLoadingPhoto = false) }
            if (photo == null) messages.send(R.string.photo_load_failed)
        }
    }

    fun removeBackground() {
        photoJob?.cancel()
        photoJob = null
        state.update { it.copy(background = null, isLoadingPhoto = false) }
    }

    fun beginStroke(x: Float, y: Float) {
        val current = state.value
        if (current.tool == DrawingTool.FILL) {
            val fill = BackgroundFillRequest(x, y, current.brushColor)
            if (current.background == null) applyBackgroundFill(fill, replacingPhoto = false)
            else state.update { it.copy(pendingBackgroundFill = fill) }
            return
        }
        val color = if (current.tool == DrawingTool.ERASER) 0 else if (current.blendColors) current.brushColor and 0x00FFFFFF or 0x80000000.toInt()
            else current.brushColor
        val width = if (current.tool == DrawingTool.ERASER) eraserSizes[current.eraserSizeIndex]
            else widthForBrush(current.brushSizeIndex)
        engine.beginStroke(x, y, color, width)
        publishCanvas()
    }

    fun moveStroke(x: Float, y: Float) {
        val previousCount = engine.activeStroke?.commands?.size
        engine.moveStroke(x, y)
        if (engine.activeStroke?.commands?.size != previousCount) publishCanvas()
    }

    fun endStroke(x: Float, y: Float) {
        engine.endStroke(x, y)
        publishCanvas()
    }

    fun cancelStroke() {
        engine.cancelStroke()
        publishCanvas()
    }

    fun completeBackgroundFill(replacingPhoto: Boolean) {
        val fill = state.value.pendingBackgroundFill ?: return
        applyBackgroundFill(fill, replacingPhoto)
    }

    fun cancelBackgroundFill() {
        state.update { it.copy(pendingBackgroundFill = null) }
    }

    fun removeBackgroundFill() {
        state.update {
            if (it.backgroundColor == DrawingUiState.PAPER_COLOR) it
            else it.copy(
                backgroundColor = DrawingUiState.PAPER_COLOR,
                fillRevision = it.fillRevision + 1
            )
        }
    }

    private fun applyBackgroundFill(fill: BackgroundFillRequest, replacingPhoto: Boolean) {
        state.update {
            it.copy(
                background = if (replacingPhoto) null else it.background,
                backgroundColor = fill.color,
                fillRevision = it.fillRevision + 1,
                fillX = fill.x,
                fillY = fill.y,
                pendingBackgroundFill = null
            )
        }
    }

    fun undo() {
        engine.undo()
        publishCanvas()
    }

    fun redo() {
        engine.redo()
        publishCanvas()
    }

    fun clear() {
        engine.clear()
        publishCanvas()
    }

    fun prepareShare(bitmap: Bitmap) {
        if (state.value.isPreparingShare || state.value.isExporting) return
        state.update { it.copy(isPreparingShare = true) }
        viewModelScope.launch {
            val uri = writer.writeForSharing(bitmap)
            state.update { it.copy(isPreparingShare = false) }
            if (uri != null) shareFiles.send(uri) else messages.send(R.string.drawing_share_failed)
        }
    }

    fun prepareExport(bitmap: Bitmap): String? {
        if (state.value.isExporting || state.value.isPreparingShare) return null
        pendingExport = bitmap
        state.update { it.copy(isExporting = true) }
        return "CreaXionz-${System.currentTimeMillis()}.png"
    }

    fun finishExport(destination: Uri?) {
        val bitmap = pendingExport ?: return
        pendingExport = null
        if (destination == null) {
            state.update { it.copy(isExporting = false) }
            return
        }
        state.update { it.copy(isWritingPng = true) }
        viewModelScope.launch {
            val saved = writer.write(destination, bitmap)
            state.update { it.copy(isExporting = false, isWritingPng = false) }
            messages.send(if (saved) R.string.drawing_saved else R.string.drawing_save_failed)
        }
    }

    private fun publishCanvas() {
        val strokes = canvasMapper.committed(engine.strokes)
        val active = engine.activeStroke?.let(canvasMapper::stroke)
        state.update {
            it.copy(
                strokes = strokes,
                activeStroke = active,
                canUndo = engine.canUndo,
                canRedo = engine.canRedo
            )
        }
    }

    fun widthForBrush(index: Int): Float = brushSizes[index]

    private companion object {
        val brushSizes = floatArrayOf(1f, 2f, 4f, 8f, 12f, 20f, 32f, 48f, 64f)
        val eraserSizes = floatArrayOf(8f, 16f, 32f, 64f, 96f)
    }
}
