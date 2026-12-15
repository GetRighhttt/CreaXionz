package com.example.drawingapp.presentation

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.drawingapp.data.PngDrawingWriter
import com.example.drawingapp.domain.BrushPaletteRepository
import com.example.drawingapp.view.DrawingView
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Device checks for the actual native input adapter and Android bitmap/export services. They must run
 * on Android; assembling this test APK does not establish pixel, touch or end-to-end editor behavior.
 *
 * @author Stefan Bayne
 * @since 2026-12-14
 */
@RunWith(AndroidJUnit4::class)
class DrawingEditorIntegrationTest {
    @Test fun twoFingerSequenceCannotFillWhenFingersLiftUnevenly() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val vm = DrawingViewModel(object : BrushPaletteRepository {
                override fun load() = emptyList<Int>()
                override fun save(colors: List<Int>) = Unit
            }, DrawingPhotoLoader { null }, unusedOutput(), SavedStateHandle())
            vm.onAction(EditorAction.ConfigureDocument(DrawingDocumentGeometry(64f, 64f, 2f)))
            vm.onAction(EditorAction.SelectTool(DrawingTool.FILL))
            vm.onAction(EditorAction.SelectColor(Color.RED))
            val view = DrawingView(ApplicationProvider.getApplicationContext())
            view.onAction = {
                vm.onAction(it)
                val state = vm.uiState.value
                view.render(state.canvas, state.document, state.tool)
            }
            view.render(vm.uiState.value.canvas, vm.uiState.value.document, DrawingTool.FILL)
            view.layout(0, 0, 400, 400)
            val down = SystemClock.uptimeMillis()
            fun send(action: Int, count: Int, tick: Long) {
                val properties = Array(count) { index -> MotionEvent.PointerProperties().apply { id = index; toolType = MotionEvent.TOOL_TYPE_FINGER } }
                val positions = Array(count) { index -> MotionEvent.PointerCoords().apply { x = 100f + index * 80; y = 100f; pressure = 1f; size = 1f } }
                val event = MotionEvent.obtain(down, down + tick, action, count, properties, positions,
                    0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0)
                try { view.onTouchEvent(event) } finally { event.recycle() }
            }
            send(MotionEvent.ACTION_DOWN, 1, 0)
            send(MotionEvent.ACTION_POINTER_DOWN or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT), 2, 20)
            send(MotionEvent.ACTION_MOVE, 2, 40)
            send(MotionEvent.ACTION_POINTER_UP or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT), 2, 60)
            send(MotionEvent.ACTION_MOVE, 1, 80)
            send(MotionEvent.ACTION_UP, 1, 100)
            assertEquals(0L, vm.uiState.value.canvas.fillRevision)
            assertFalse(vm.uiState.value.canUndo)
            send(MotionEvent.ACTION_DOWN, 1, 200)
            send(MotionEvent.ACTION_UP, 1, 240)
            assertEquals(Color.RED, vm.uiState.value.canvas.backgroundColor)
        }
    }

    @Test fun exportFitsWholePhotoAndEraserRevealsFillAtFixedResolution() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val service = AndroidDrawingExportService(PngDrawingWriter(context))
        val photo = Bitmap.createBitmap(32, 16, Bitmap.Config.ARGB_8888)
        photo.eraseColor(Color.GREEN)
        for (y in 8 until 16) for (x in 0 until 32) photo.setPixel(x, y, Color.BLUE)
        val geometry = DrawingDocumentGeometry(64f, 64f, 2f)
        val photoSnapshot = DrawingDocumentSnapshot(geometry, emptyList(), photo, Color.YELLOW)
        var prepared = service.prepare(photoSnapshot)!!
        try {
            val bitmap = decode(context, service.shareUri(prepared)!!)
            try {
                assertEquals(128, bitmap.width)
                assertEquals(128, bitmap.height)
                assertEquals(Color.YELLOW, bitmap.getPixel(64, 8))
                assertEquals(Color.GREEN, bitmap.getPixel(64, 40))
                assertEquals(Color.BLUE, bitmap.getPixel(64, 88))
            } finally { bitmap.recycle() }
        } finally { service.discard(prepared); photo.recycle() }

        val line = listOf(CanvasCommand.Move(0f, 32f), CanvasCommand.Line(64f, 32f))
        val strokes = listOf(CanvasStroke(1, Color.RED, 12f, line, false), CanvasStroke(2, Color.BLACK, 6f, line, true))
        prepared = service.prepare(DrawingDocumentSnapshot(geometry, strokes, null, Color.YELLOW))!!
        try {
            val bitmap = decode(context, service.shareUri(prepared)!!)
            try {
                assertEquals(Color.YELLOW, bitmap.getPixel(64, 64))
                assertEquals(Color.RED, bitmap.getPixel(64, 55))
                assertEquals(Color.YELLOW, bitmap.getPixel(64, 12))
            } finally { bitmap.recycle() }
        } finally { service.discard(prepared) }
    }

    private fun decode(context: Context, uri: String): Bitmap = context.contentResolver.openInputStream(Uri.parse(uri))!!.use {
        BitmapFactory.decodeStream(it)!!
    }

    private fun unusedOutput() = object : DrawingOutputService {
        override suspend fun prepare(snapshot: DrawingDocumentSnapshot): PreparedDrawing? = error("No export in this input test")
        override suspend fun write(prepared: PreparedDrawing, destination: String) = false
        override suspend fun shareUri(prepared: PreparedDrawing): String? = null
        override suspend fun discard(prepared: PreparedDrawing) = Unit
    }
}
