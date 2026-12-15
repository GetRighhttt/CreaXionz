package com.example.drawingapp.domain

/**
 * Persists the editor's current sRGB swatches independently of Android UI and preference APIs.
 *
 * @author Stefan Bayne
 * @since 2026-12-14
 */
internal interface BrushPaletteRepository {
    fun load(): List<Int>
    fun save(colors: List<Int>)
}
