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

    private val state = MutableStateFlow(DrawingUiState())
    val uiState = state.asStateFlow()
    val editorMessages = messages.receiveAsFlow()
    val drawingShares = shareFiles.receiveAsFlow()

    fun selectColor(color: Int) {
        state.update { it.copy(brushColor = color) }
    }

    fun selectBrushSize(index: Int) {
        state.update { it.copy(brushSizeIndex = index) }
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
        engine.beginStroke(x, y, current.brushColor, widthForBrush(current.brushSizeIndex))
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
        val brushSizes = floatArrayOf(4f, 8f, 12f, 20f, 32f)
    }
}
