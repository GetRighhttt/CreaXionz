package com.example.drawingapp.data

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Writes the captured canvas to a chosen destination or a temporary share file.
 *
 * @author Stefan Bayne
 * @since 2026-12-05
 */
internal class PngDrawingWriter(private val context: Context) {
    suspend fun write(destination: Uri, bitmap: Bitmap): Boolean = withContext(Dispatchers.IO) {
        try {
            context.contentResolver.openOutputStream(destination, "wt")?.use { stream ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
            } ?: false
        } catch (_: IOException) {
            false
        } catch (_: SecurityException) {
            false
        } catch (_: IllegalArgumentException) {
            false
        }
    }

    suspend fun writeForSharing(bitmap: Bitmap): Uri? = withContext(Dispatchers.IO) {
        val directory = File(context.cacheDir, "shared-drawings")
        val cutoff = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(1)
        directory.listFiles()?.filter { it.lastModified() < cutoff }?.forEach { it.delete() }
        directory.mkdirs()
        val file = try {
            File.createTempFile("CreaXionz-", ".png", directory)
        } catch (_: IOException) {
            return@withContext null
        }
        var shareUri: Uri? = null
        try {
            val written = file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            if (written) {
                shareUri = FileProvider.getUriForFile(context, "${context.packageName}.drawings", file)
            }
        } catch (_: IOException) {
            // The cache may be full or unavailable.
        } finally {
            if (shareUri == null) file.delete()
        }
        shareUri
    }
}
