package com.example.drawingapp.data

/**
 * Identifies a prepared PNG in private cache storage without retaining a bitmap or an open stream.
 *
 * @author Stefan Bayne
 * @since 2026-12-14
 */
internal data class CachedDrawing(val token: String, val filename: String)
