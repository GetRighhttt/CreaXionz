package com.example.drawingapp.data

import android.content.Context
import com.example.drawingapp.domain.BrushPaletteRepository

/**
 * Retains the established comma-separated palette format while moving preference access out of the ViewModel.
 *
 * @author Stefan Bayne
 * @since 2026-12-14
 */
internal class SavedBrushPalette(context: Context) : BrushPaletteRepository {
    private val preferences = context.getSharedPreferences("drawing_palette", Context.MODE_PRIVATE)

    override fun load(): List<Int> = preferences.getString("colors", "").orEmpty()
        .split(',').mapNotNull(String::toIntOrNull).distinct()

    override fun save(colors: List<Int>) {
        preferences.edit().putString("colors", colors.joinToString(",")).apply()
    }
}
