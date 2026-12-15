package com.example.drawingapp.presentation

import androidx.lifecycle.SavedStateHandle
import com.example.drawingapp.R
import com.example.drawingapp.domain.BrushPaletteRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

/**
 * Exercises editor transitions through real shared strokes and injected IO services. Tests cover
 * canceled input, stable export snapshots, acknowledged external results and late async completions.
 * No Android renderer or physical gesture coverage is implied by these host tests.
 *
 * @author Stefan Bayne
 * @since 2026-12-14
 */
@OptIn(ExperimentalCoroutinesApi::class)
class DrawingViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val palette = TestPalette()
    private val output = TestOutput()
    private var saved = SavedStateHandle()
    private fun model(photos: DrawingPhotoLoader = DrawingPhotoLoader { null }) = DrawingViewModel(palette, photos, output, saved)
    private val geometry = DrawingDocumentGeometry(200f, 300f, 3f)
    @Before fun setUp() { Dispatchers.setMain(dispatcher) }
    @After fun tearDown() { Dispatchers.resetMain() }

    @Test fun documentKeepsItsInitialBoundsAndResolution() {
        val vm = model()
        vm.onAction(EditorAction.ConfigureDocument(DrawingDocumentGeometry(Float.NaN, 100f, 2f)))
        assertNull(vm.uiState.value.document)
        vm.onAction(EditorAction.ConfigureDocument(geometry))
        vm.onAction(EditorAction.ConfigureDocument(DrawingDocumentGeometry(800f, 900f, 1f)))
        assertEquals(geometry, vm.uiState.value.document)
    }

    @Test fun fillWaitsForValidatedTapAndCancellationCannotCommitIt() {
        val vm = configured()
        vm.onAction(EditorAction.SelectTool(DrawingTool.FILL))
        vm.onAction(EditorAction.SelectColor(0xFF20CC40.toInt()))
        vm.onAction(EditorAction.BeginStroke(40f, 50f))
        assertEquals(0L, vm.uiState.value.canvas.fillRevision)
        vm.onAction(EditorAction.CancelStroke)
        vm.onAction(EditorAction.EndStroke(40f, 50f))
        assertEquals(0L, vm.uiState.value.canvas.fillRevision)
        vm.onAction(EditorAction.BeginStroke(40f, 50f))
        vm.onAction(EditorAction.EndStroke(40f, 50f))
        assertEquals(1L, vm.uiState.value.canvas.fillRevision)
        assertEquals(0xFF20CC40.toInt(), vm.uiState.value.canvas.backgroundColor)
        assertFalse(vm.uiState.value.canUndo)
    }

    @Test fun switchingToolsCancelsProvisionalMarksAndFill() {
        val vm = configured()
        vm.onAction(EditorAction.BeginStroke(20f, 30f))
        vm.onAction(EditorAction.MoveStroke(80f, 90f))
        vm.onAction(EditorAction.SelectTool(DrawingTool.FILL))
        vm.onAction(EditorAction.EndStroke(80f, 90f))
        assertFalse(vm.uiState.value.canvas.hasDrawing)
        vm.onAction(EditorAction.BeginStroke(20f, 30f))
        vm.onAction(EditorAction.SelectTool(DrawingTool.BRUSH))
        vm.onAction(EditorAction.EndStroke(20f, 30f))
        assertEquals(0L, vm.uiState.value.canvas.fillRevision)
    }

    @Test fun transparentBrushAndEraserRetainDistinctIntentThroughHistory() {
        val vm = configured()
        vm.onAction(EditorAction.SelectColor(0x00112233))
        stroke(vm)
        assertFalse(vm.uiState.value.canvas.strokes.single().isEraser)
        vm.onAction(EditorAction.SelectTool(DrawingTool.ERASER))
        stroke(vm)
        assertTrue(vm.uiState.value.canvas.strokes.last().isEraser)
        vm.onAction(EditorAction.Undo)
        vm.onAction(EditorAction.Redo)
        assertTrue(vm.uiState.value.canvas.strokes.last().isEraser)
        assertEquals(0x00112233, vm.uiState.value.canvas.strokes.first().color)
    }

    @Test fun savedPaletteIsDistinctAndReloadedWithoutActivityContext() {
        val vm = model()
        vm.onAction(EditorAction.SaveColor(123))
        vm.onAction(EditorAction.SaveColor(123))
        assertEquals(listOf(123), model().uiState.value.savedColors)
        vm.onAction(EditorAction.RemoveColor(123))
        assertTrue(model().uiState.value.savedColors.isEmpty())
    }

    @Test fun exportCopiesActiveCommandsBeforeLaterInputAndClear() = runTest(dispatcher) {
        val vm = configured()
        vm.onAction(EditorAction.BeginStroke(10f, 10f))
        vm.onAction(EditorAction.MoveStroke(40f, 40f))
        vm.onAction(EditorAction.Save)
        vm.onAction(EditorAction.MoveStroke(80f, 90f))
        vm.onAction(EditorAction.EndStroke(100f, 110f))
        vm.onAction(EditorAction.ConfirmClear)
        advanceUntilIdle()
        assertEquals(2, output.snapshots.single().strokes.single().commands.size)
        assertEquals(geometry, output.snapshots.single().geometry)
        assertTrue(vm.uiState.value.output is DrawingOutputState.DestinationReady)
    }

    @Test fun duplicateSaveAndShareCannotStartParallelPreparation() = runTest(dispatcher) {
        val vm = configured()
        vm.onAction(EditorAction.Save)
        vm.onAction(EditorAction.Share)
        vm.onAction(EditorAction.Save)
        advanceUntilIdle()
        assertEquals(1, output.snapshots.size)
        val ready = vm.uiState.value.output as DrawingOutputState.DestinationReady
        vm.onAction(EditorAction.DestinationPickerLaunched(ready.id))
        vm.onAction(EditorAction.Save)
        assertTrue(vm.uiState.value.output is DrawingOutputState.AwaitingDestination)
    }

    @Test fun awaitingPickerRestoresWithoutRelaunchAndWritesOnlyMatchingResult() = runTest(dispatcher) {
        val vm = configured()
        vm.onAction(EditorAction.Save)
        advanceUntilIdle()
        val ready = vm.uiState.value.output as DrawingOutputState.DestinationReady
        vm.onAction(EditorAction.DestinationPickerLaunched(ready.id))
        saved = SavedStateHandle(mapOf("pending_png" to saved.get<ArrayList<String>>("pending_png")))
        val restored = model()
        assertTrue(restored.uiState.value.output is DrawingOutputState.AwaitingDestination)
        restored.onAction(EditorAction.DestinationChosen(ready.id + 1, "content://wrong"))
        assertTrue(output.writes.isEmpty())
        restored.onAction(EditorAction.DestinationChosen(ready.id, "content://chosen"))
        advanceUntilIdle()
        assertEquals(listOf("content://chosen"), output.writes)
        assertEquals(listOf(output.prepared), output.discarded)
        assertEquals(DrawingOutputState.Idle, restored.uiState.value.output)
        assertEquals(R.string.drawing_saved, restored.uiState.value.notice?.message)
        assertNull(saved.get<ArrayList<String>>("pending_png"))
    }

    @Test fun cancelingPickerDiscardsPreparedPngWithoutSuccessNotice() = runTest(dispatcher) {
        val vm = configured()
        vm.onAction(EditorAction.Save)
        advanceUntilIdle()
        val ready = vm.uiState.value.output as DrawingOutputState.DestinationReady
        vm.onAction(EditorAction.DestinationPickerLaunched(ready.id))
        vm.onAction(EditorAction.DestinationChosen(ready.id, null))
        advanceUntilIdle()
        assertEquals(listOf(output.prepared), output.discarded)
        assertEquals(DrawingOutputState.Idle, vm.uiState.value.output)
        assertNull(vm.uiState.value.notice)
    }

    @Test fun failuresRemainInStateUntilCorrectNoticeAcknowledgement() = runTest(dispatcher) {
        output.failPreparation = true
        val vm = configured()
        vm.onAction(EditorAction.Share)
        advanceUntilIdle()
        val notice = vm.uiState.value.notice!!
        assertEquals(R.string.drawing_share_failed, notice.message)
        assertEquals(DrawingOutputState.Idle, vm.uiState.value.output)
        vm.onAction(EditorAction.NoticeHandled(notice.id + 1))
        assertEquals(notice, vm.uiState.value.notice)
        vm.onAction(EditorAction.NoticeHandled(notice.id))
        assertNull(vm.uiState.value.notice)
    }

    @Test fun writeFailureClosesLifecycleAndDiscardsTemporaryPng() = runTest(dispatcher) {
        output.writeSucceeded = false
        val vm = configured()
        vm.onAction(EditorAction.Save)
        advanceUntilIdle()
        val ready = vm.uiState.value.output as DrawingOutputState.DestinationReady
        vm.onAction(EditorAction.DestinationPickerLaunched(ready.id))
        vm.onAction(EditorAction.DestinationChosen(ready.id, "content://unwritable"))
        advanceUntilIdle()
        assertEquals(R.string.drawing_save_failed, vm.uiState.value.notice?.message)
        assertEquals(DrawingOutputState.Idle, vm.uiState.value.output)
        assertEquals(listOf(output.prepared), output.discarded)
    }

    @Test fun shareAcknowledgementReleasesUiButRetainsFileForReceiver() = runTest(dispatcher) {
        val vm = configured()
        vm.onAction(EditorAction.Share)
        advanceUntilIdle()
        val share = vm.uiState.value.output as DrawingOutputState.ShareReady
        vm.onAction(EditorAction.ShareHandled(share.id, true))
        assertEquals(DrawingOutputState.Idle, vm.uiState.value.output)
        assertTrue(output.discarded.isEmpty())
    }

    @Test fun failedShareLaunchDiscardsFileAndReportsFailure() = runTest(dispatcher) {
        val vm = configured()
        vm.onAction(EditorAction.Share)
        advanceUntilIdle()
        val share = vm.uiState.value.output as DrawingOutputState.ShareReady
        vm.onAction(EditorAction.ShareHandled(share.id, false))
        advanceUntilIdle()
        assertEquals(listOf(output.prepared), output.discarded)
        assertEquals(R.string.drawing_share_failed, vm.uiState.value.notice?.message)
    }

    @Test fun canceledPreparationCannotPublishLateResultAndDiscardsFile() = runTest(dispatcher) {
        val gate = CompletableDeferred<Unit>()
        output.gate = gate
        val vm = configured()
        vm.onAction(EditorAction.Save)
        runCurrent()
        vm.onAction(EditorAction.CancelOutput)
        gate.complete(Unit)
        advanceUntilIdle()
        assertEquals(DrawingOutputState.Idle, vm.uiState.value.output)
        assertNull(vm.uiState.value.notice)
        assertEquals(listOf(output.prepared), output.discarded)
    }

    @Test fun obsoletePhotoCompletionCannotStopNewerRequestOrPostFailure() = runTest(dispatcher) {
        val first = CompletableDeferred<Unit>()
        val second = CompletableDeferred<Unit>()
        val vm = model(DrawingPhotoLoader { source ->
            withContext(NonCancellable) { if (source == "first") first.await() else second.await() }
            null
        })
        vm.onAction(EditorAction.SelectPhoto("first"))
        runCurrent()
        vm.onAction(EditorAction.SelectPhoto("second"))
        runCurrent()
        first.complete(Unit)
        runCurrent()
        assertTrue(vm.uiState.value.isLoadingPhoto)
        assertNull(vm.uiState.value.notice)
        second.complete(Unit)
        advanceUntilIdle()
        assertFalse(vm.uiState.value.isLoadingPhoto)
        assertEquals(R.string.photo_load_failed, vm.uiState.value.notice?.message)
    }

    private fun configured() = model().also { it.onAction(EditorAction.ConfigureDocument(geometry)) }
    private fun stroke(vm: DrawingViewModel) {
        vm.onAction(EditorAction.BeginStroke(20f, 30f))
        vm.onAction(EditorAction.MoveStroke(60f, 70f))
        vm.onAction(EditorAction.EndStroke(90f, 100f))
    }

    private class TestPalette : BrushPaletteRepository {
        private var colors = emptyList<Int>()
        override fun load() = colors
        override fun save(colors: List<Int>) { this.colors = colors }
    }
    private class TestOutput : DrawingOutputService {
        val prepared = PreparedDrawing("CreaXionz-test.png", "test.png")
        val snapshots = mutableListOf<DrawingDocumentSnapshot>()
        val writes = mutableListOf<String>()
        val discarded = mutableListOf<PreparedDrawing>()
        var failPreparation = false
        var writeSucceeded = true
        var gate: CompletableDeferred<Unit>? = null
        override suspend fun prepare(snapshot: DrawingDocumentSnapshot): PreparedDrawing? {
            snapshots += snapshot
            gate?.let { withContext(NonCancellable) { it.await() } }
            return if (failPreparation) null else prepared
        }
        override suspend fun write(prepared: PreparedDrawing, destination: String): Boolean {
            writes += destination
            return writeSucceeded
        }
        override suspend fun shareUri(prepared: PreparedDrawing) = "content://shared/test.png"
        override suspend fun discard(prepared: PreparedDrawing) { discarded += prepared }
    }
}
