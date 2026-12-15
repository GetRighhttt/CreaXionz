package com.example.drawingapp.presentation

import android.graphics.Bitmap

/**
 * Injects native photo loading into the feature without giving the ViewModel a Context or resolver.
 *
 * @author Stefan Bayne
 * @since 2026-12-14
 */
internal fun interface DrawingPhotoLoader {
    suspend fun read(source: String): Bitmap?
}
