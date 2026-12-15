package com.example.drawingapp.data

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext

/**
 * Encodes prepared PNGs into private cache files, then copies them to a chosen destination or grants
 * a share URI. Streams close before suspension; canceled preparation removes an unclaimed file.
 * Shared files live for one day so receivers can read after the chooser returns.
 *
 * @author Stefan Bayne
 * @since 2026-12-05
 */
internal class PngDrawingWriter(private val context: Context) {
    private val directory get() = File(context.cacheDir, "shared-drawings")

    suspend fun prepare(bitmap: Bitmap): CachedDrawing? {
        var file: File? = null
        var claimed = false
        try {
            val result = withContext(Dispatchers.IO) {
                val folder = directory
                if (!folder.isDirectory && !folder.mkdirs()) return@withContext null
                val cutoff = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(1)
                folder.listFiles()?.filter { it.lastModified() < cutoff }?.forEach { it.delete() }
                val target = File.createTempFile("CreaXionz-", ".png", folder)
                file = target
                val success = target.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                if (success) CachedDrawing(target.name, "CreaXionz-${System.currentTimeMillis()}.png") else null
            }
            coroutineContext.ensureActive()
            claimed = result != null
            return result
        } catch (_: IOException) { return null }
        catch (_: SecurityException) { return null }
        finally { if (!claimed) withContext(NonCancellable + Dispatchers.IO) { file?.delete() } }
    }

    suspend fun write(drawing: CachedDrawing, destination: Uri): Boolean = withContext(Dispatchers.IO) {
        val source = file(drawing) ?: return@withContext false
        try {
            context.contentResolver.openOutputStream(destination, "wt")?.use { target ->
                source.inputStream().use { input ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    while (true) {
                        coroutineContext.ensureActive()
                        val count = input.read(buffer)
                        if (count < 0) break
                        target.write(buffer, 0, count)
                    }
                }
                true
            } ?: false
        } catch (_: IOException) { false }
        catch (_: SecurityException) { false }
        catch (_: IllegalArgumentException) { false }
    }

    suspend fun shareUri(drawing: CachedDrawing): String? = withContext(Dispatchers.IO) {
        val source = file(drawing)?.takeIf(File::isFile) ?: return@withContext null
        try { FileProvider.getUriForFile(context, "${context.packageName}.drawings", source).toString() }
        catch (_: IllegalArgumentException) { null }
    }

    suspend fun discard(drawing: CachedDrawing) = withContext(Dispatchers.IO) { file(drawing)?.delete(); Unit }

    private fun file(drawing: CachedDrawing): File? {
        // Saved-state references can outlive a process. Never accept a path outside this private cache.
        if (!drawing.token.matches(Regex("CreaXionz-[A-Za-z0-9-]+\\.png"))) return null
        return File(directory, drawing.token)
    }
}
