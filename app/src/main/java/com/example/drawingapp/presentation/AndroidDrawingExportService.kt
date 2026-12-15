package com.example.drawingapp.presentation

import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import com.example.drawingapp.data.CachedDrawing
import com.example.drawingapp.data.PngDrawingWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext
import kotlin.math.roundToInt

/**
 * Renders an immutable document snapshot independently of live view size, zoom, or animation.
 * Each export owns its renderer and software sRGB bitmap; only that temporary bitmap is recycled.
 * The photo stays read-only and belongs to the drawing session. Android wide-gamut output is deferred.
 *
 * @author Stefan Bayne
 * @since 2026-12-14
 */
internal class AndroidDrawingExportService(private val writer: PngDrawingWriter) : DrawingOutputService {
    override suspend fun prepare(snapshot: DrawingDocumentSnapshot): PreparedDrawing? {
        val geometry = snapshot.geometry
        if (!geometry.isValid) return null
        val width = geometry.width.toDouble() * geometry.pixelsPerUnit
        val height = geometry.height.toDouble() * geometry.pixelsPerUnit
        if (width < 1 || height < 1 || width > 8192 || height > 8192 || width * height > 16_000_000) return null
        var cached: CachedDrawing? = null
        var claimed = false
        try {
            withContext(Dispatchers.Default) {
                coroutineContext.ensureActive()
                val bitmap = Bitmap.createBitmap(width.roundToInt(), height.roundToInt(), Bitmap.Config.ARGB_8888)
                try {
                    val canvas = Canvas(bitmap)
                    canvas.scale(bitmap.width / geometry.width, bitmap.height / geometry.height)
                    AndroidDrawingRenderer().draw(canvas, geometry, DrawingCanvasUiState(
                        strokes = snapshot.strokes, background = snapshot.background, backgroundColor = snapshot.backgroundColor,
                    ))
                    coroutineContext.ensureActive()
                    cached = writer.prepare(bitmap)
                } finally { bitmap.recycle() }
            }
            coroutineContext.ensureActive()
            val prepared = cached?.let { PreparedDrawing(it.token, it.filename) }
            claimed = prepared != null
            return prepared
        } finally {
            if (!claimed) cached?.let { withContext(NonCancellable) { writer.discard(it) } }
        }
    }

    override suspend fun write(prepared: PreparedDrawing, destination: String): Boolean =
        writer.write(CachedDrawing(prepared.token, prepared.filename), Uri.parse(destination))

    override suspend fun shareUri(prepared: PreparedDrawing): String? = writer.shareUri(CachedDrawing(prepared.token, prepared.filename))

    override suspend fun discard(prepared: PreparedDrawing) = writer.discard(CachedDrawing(prepared.token, prepared.filename))
}
