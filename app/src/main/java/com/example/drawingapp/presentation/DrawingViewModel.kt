package com.example.drawingapp.presentation

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.drawingapp.R
import com.example.drawingapp.domain.BrushPaletteRepository
import com.example.drawingapp.shared.DrawingColor
import com.example.drawingapp.shared.DrawingEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext

/**
 * Owns ordered editor actions, the shared drawing engine, and cancellable photo/output requests.
 * Compose renders this state; the native view owns zoom and resolves pointers into document units.
 * Only the small pending PNG reference survives process recreation, not the in-memory drawing.
 *
 * @author Stefan Bayne
 * @since 2026-12-05
 */
internal class DrawingViewModel(
    private val palette: BrushPaletteRepository,
    private val photos: DrawingPhotoLoader,
    private val output: DrawingOutputService,
    private val savedState: SavedStateHandle,
) : ViewModel() {
    private val engine = DrawingEngine()
    private val mapper = CanvasUiMapper()
    private var photoJob: Job? = null
    private var outputJob: Job? = null
    private var photoGeneration = 0L
    private var nextId = savedState.get<ArrayList<String>>(PENDING_OUTPUT)?.firstOrNull()?.toLongOrNull() ?: 0L
    private var fillCandidate: BackgroundFillRequest? = null
    private val state = MutableStateFlow(DrawingUiState(savedColors = palette.load(), output = restoredOutput()))
    val uiState = state.asStateFlow()

    /** Main-thread entry point. Pointer samples execute immediately, preserving their original order. */
    fun onAction(action: EditorAction) {
        when (action) {
            is EditorAction.ConfigureDocument -> if (state.value.document == null && action.geometry.isValid) {
                state.update { it.copy(document = action.geometry) }
            }
            is EditorAction.SelectColor -> selectColor(action.color)
            is EditorAction.SaveColor -> {
                selectColor(action.color)
                state.update { it.copy(savedColors = (it.savedColors + action.color).distinct(), dialog = null) }
                palette.save(state.value.savedColors)
            }
            is EditorAction.RemoveColor -> {
                state.update { it.copy(savedColors = it.savedColors - action.color, dialog = null) }
                palette.save(state.value.savedColors)
            }
            is EditorAction.SelectTool -> { cancelStroke(); state.update { it.copy(tool = action.tool) } }
            is EditorAction.SelectBrushSize -> if (action.index in DrawingToolSizes.brush.indices) {
                cancelStroke()
                state.update { it.copy(brushSizeIndex = action.index, tool = DrawingTool.BRUSH, dialog = null) }
            }
            is EditorAction.SelectEraserSize -> if (action.index in DrawingToolSizes.eraser.indices) {
                cancelStroke()
                state.update { it.copy(eraserSizeIndex = action.index, tool = DrawingTool.ERASER, dialog = null) }
            }
            is EditorAction.SetBlending -> state.update { it.copy(blendColors = action.enabled) }
            is EditorAction.SelectPhoto -> selectPhoto(action.source)
            EditorAction.RemovePhoto -> {
                photoGeneration++
                photoJob?.cancel()
                state.update { it.copy(canvas = it.canvas.copy(background = null), isLoadingPhoto = false, pendingBackgroundFill = null) }
            }
            is EditorAction.BeginStroke -> beginStroke(action.x, action.y)
            is EditorAction.MoveStroke -> if (action.x.isFinite() && action.y.isFinite()) {
                val count = engine.activeStroke?.commands?.size
                engine.moveStroke(action.x, action.y)
                if (count != engine.activeStroke?.commands?.size) publishCanvas()
            }
            is EditorAction.EndStroke -> endStroke(action.x, action.y)
            EditorAction.CancelStroke -> cancelStroke()
            is EditorAction.ConfirmFill -> state.value.pendingBackgroundFill?.let { applyFill(it, action.replacingPhoto) }
            EditorAction.CancelFill -> state.update { it.copy(pendingBackgroundFill = null) }
            EditorAction.RemoveFill -> state.update {
                it.copy(canvas = it.canvas.copy(backgroundColor = DrawingCanvasUiState.PAPER_COLOR, fillRevision = it.canvas.fillRevision + 1))
            }
            EditorAction.Undo -> { cancelStroke(); engine.undo(); publishCanvas() }
            EditorAction.Redo -> { cancelStroke(); engine.redo(); publishCanvas() }
            EditorAction.ConfirmClear -> {
                fillCandidate = null
                engine.clear()
                publishCanvas()
                state.update { it.copy(dialog = null, pendingBackgroundFill = null) }
            }
            is EditorAction.OpenDialog -> { cancelStroke(); state.update { it.copy(dialog = action.dialog) } }
            EditorAction.DismissDialog -> state.update { it.copy(dialog = null) }
            EditorAction.Save -> prepareOutput(sharing = false)
            EditorAction.Share -> prepareOutput(sharing = true)
            is EditorAction.DestinationPickerLaunched -> acknowledgePicker(action.id)
            is EditorAction.DestinationChosen -> writeOutput(action.id, action.destination)
            is EditorAction.ShareHandled -> acknowledgeShare(action)
            is EditorAction.NoticeHandled -> if (state.value.notice?.id == action.id) state.update { it.copy(notice = null) }
            EditorAction.CancelOutput -> cancelOutput()
        }
    }

    private fun selectColor(color: Int) {
        state.update { it.copy(brushColor = color, tool = if (it.tool == DrawingTool.ERASER) DrawingTool.BRUSH else it.tool) }
    }

    private fun selectPhoto(source: String) {
        photoJob?.cancel()
        val generation = ++photoGeneration
        state.update { it.copy(isLoadingPhoto = true, pendingBackgroundFill = null) }
        photoJob = viewModelScope.launch {
            val photo = try { photos.read(source) }
            catch (cancellation: CancellationException) { throw cancellation }
            catch (_: Exception) { null }
            coroutineContext.ensureActive()
            if (generation != photoGeneration) return@launch
            state.update { it.copy(canvas = it.canvas.copy(background = photo ?: it.canvas.background), isLoadingPhoto = false) }
            if (photo == null) notice(R.string.photo_load_failed)
        }
    }

    private fun beginStroke(x: Float, y: Float) {
        cancelStroke()
        val current = state.value
        val document = current.document ?: return
        if (!x.isFinite() || !y.isFinite() || x !in 0f..document.width || y !in 0f..document.height) return
        if (current.tool == DrawingTool.FILL) {
            // A second pointer or canceled tap can still abort this fill before pointer-up.
            fillCandidate = BackgroundFillRequest(x, y, current.brushColor)
            return
        }
        val erasing = current.tool == DrawingTool.ERASER
        val color = if (!erasing && current.blendColors) current.brushColor and 0xFFFFFF or 0x80000000.toInt() else current.brushColor
        val width = if (erasing) DrawingToolSizes.eraser[current.eraserSizeIndex] else DrawingToolSizes.brush[current.brushSizeIndex]
        engine.beginStroke(x, y, DrawingColor.fromArgb(color), width, erasing)
        publishCanvas()
    }

    private fun endStroke(x: Float, y: Float) {
        if (!x.isFinite() || !y.isFinite()) { cancelStroke(); return }
        val fill = fillCandidate
        fillCandidate = null
        if (fill != null) {
            if (state.value.canvas.background == null) applyFill(fill, replacingPhoto = false)
            else state.update { it.copy(pendingBackgroundFill = fill) }
        } else {
            engine.endStroke(x, y)
            publishCanvas()
        }
    }

    private fun cancelStroke() {
        fillCandidate = null
        engine.cancelStroke()
        if (state.value.canvas.activeStroke != null) publishCanvas()
    }

    private fun applyFill(fill: BackgroundFillRequest, replacingPhoto: Boolean) {
        if (replacingPhoto) { photoGeneration++; photoJob?.cancel() }
        state.update {
            it.copy(
                canvas = it.canvas.copy(background = if (replacingPhoto) null else it.canvas.background,
                    backgroundColor = fill.color, fillRevision = it.canvas.fillRevision + 1, fillX = fill.x, fillY = fill.y),
                pendingBackgroundFill = null,
                isLoadingPhoto = if (replacingPhoto) false else it.isLoadingPhoto,
            )
        }
    }

    private fun publishCanvas() {
        val strokes = mapper.committed(engine.strokes)
        val active = engine.activeStroke?.let(mapper::stroke)
        state.update { it.copy(canvas = it.canvas.copy(strokes = strokes, activeStroke = active), canUndo = engine.canUndo, canRedo = engine.canRedo) }
    }

    private fun prepareOutput(sharing: Boolean) {
        val current = state.value
        if (!current.canOutput) return
        val snapshot = DrawingDocumentSnapshot.capture(current.document ?: return, current.canvas)
        val id = ++nextId
        state.update { it.copy(output = DrawingOutputState.Preparing(id, sharing)) }
        outputJob = viewModelScope.launch {
            var unclaimed: PreparedDrawing? = null
            try {
                val prepared = output.prepare(snapshot)
                unclaimed = prepared
                coroutineContext.ensureActive()
                if (prepared == null) { failOutput(sharing); return@launch }
                if (sharing) {
                    val uri = output.shareUri(prepared)
                    if (uri == null) { failOutput(true); return@launch }
                    // Recipients may read after the chooser closes. The cache expires later, not on acknowledgement.
                    state.update { it.copy(output = DrawingOutputState.ShareReady(id, uri, prepared)) }
                } else {
                    savePending(id, prepared, launched = false)
                    state.update { it.copy(output = DrawingOutputState.DestinationReady(id, prepared)) }
                }
                unclaimed = null
            } catch (cancellation: CancellationException) { throw cancellation }
            catch (_: Exception) { failOutput(sharing) }
            finally { unclaimed?.let { withContext(NonCancellable) { output.discard(it) } } }
        }
    }

    private fun acknowledgePicker(id: Long) {
        val ready = state.value.output as? DrawingOutputState.DestinationReady ?: return
        if (ready.id != id) return
        savePending(id, ready.drawing, launched = true)
        state.update { it.copy(output = DrawingOutputState.AwaitingDestination(id, ready.drawing)) }
    }

    private fun writeOutput(id: Long, destination: String?) {
        val waiting = state.value.output as? DrawingOutputState.AwaitingDestination ?: return
        if (waiting.id != id) return
        savedState.remove<ArrayList<String>>(PENDING_OUTPUT)
        if (destination == null) { cancelOutput(); return }
        state.update { it.copy(output = DrawingOutputState.Writing(id)) }
        outputJob = viewModelScope.launch {
            try {
                val success = output.write(waiting.drawing, destination)
                state.update { it.copy(output = DrawingOutputState.Idle) }
                notice(if (success) R.string.drawing_saved else R.string.drawing_save_failed)
            } catch (cancellation: CancellationException) { throw cancellation }
            catch (_: Exception) { failOutput(false) }
            finally { withContext(NonCancellable) { output.discard(waiting.drawing) } }
        }
    }

    private fun acknowledgeShare(action: EditorAction.ShareHandled) {
        val ready = state.value.output as? DrawingOutputState.ShareReady ?: return
        if (ready.id != action.id) return
        state.update { it.copy(output = DrawingOutputState.Idle) }
        if (!action.succeeded) {
            viewModelScope.launch { output.discard(ready.drawing) }
            notice(R.string.drawing_share_failed)
        }
    }

    private fun cancelOutput() {
        val current = state.value.output
        outputJob?.cancel()
        savedState.remove<ArrayList<String>>(PENDING_OUTPUT)
        state.update { it.copy(output = DrawingOutputState.Idle) }
        val prepared = when (current) {
            is DrawingOutputState.DestinationReady -> current.drawing
            is DrawingOutputState.AwaitingDestination -> current.drawing
            is DrawingOutputState.ShareReady -> current.drawing
            else -> null
        }
        if (prepared != null) viewModelScope.launch { output.discard(prepared) }
    }

    private fun failOutput(sharing: Boolean) {
        state.update { it.copy(output = DrawingOutputState.Idle) }
        notice(if (sharing) R.string.drawing_share_failed else R.string.drawing_save_failed)
    }

    private fun notice(message: Int) = state.update { it.copy(notice = EditorNotice(++nextId, message)) }

    private fun savePending(id: Long, prepared: PreparedDrawing, launched: Boolean) {
        savedState[PENDING_OUTPUT] = arrayListOf(id.toString(), prepared.token, prepared.filename, launched.toString())
    }

    private fun restoredOutput(): DrawingOutputState {
        val record = savedState.get<ArrayList<String>>(PENDING_OUTPUT) ?: return DrawingOutputState.Idle
        val id = record.firstOrNull()?.toLongOrNull() ?: return DrawingOutputState.Idle
        if (record.size != 4) return DrawingOutputState.Idle
        val prepared = PreparedDrawing(record[1], record[2])
        return if (record[3] == "true") DrawingOutputState.AwaitingDestination(id, prepared)
        else DrawingOutputState.DestinationReady(id, prepared)
    }

    private companion object {
        private const val PENDING_OUTPUT = "pending_png"
    }
}
