package com.example.drawingapp.data

import androidx.core.content.FileProvider

/**
 * Grants share targets temporary read access to PNGs in the drawing cache.
 *
 * @author Stefan Bayne
 * @since 2026-12-05
 */
class DrawingShareProvider : FileProvider()
