package com.example.drawingapp.shared

import kotlin.math.roundToInt

/**
 * An immutable SDR color in extended sRGB, independent of platform graphics objects.
 * RGB components may be outside 0..1; all components must be finite and alpha must be in 0..1.
 * Rendering and export adapters choose their output gamut and conversion policy.
 *
 * @author Stefan Bayne
 * @since 2026-12-14
 */
data class DrawingColor(val red: Float, val green: Float, val blue: Float, val alpha: Float) {
    init {
        require(red.isFinite() && green.isFinite() && blue.isFinite())
        require(alpha.isFinite() && alpha in 0f..1f)
    }

    /** Compatibility output for the existing Android renderer; clips to 8-bit sRGB. */
    fun toArgb(): Int = (channel(alpha) shl 24) or (channel(red) shl 16) or
        (channel(green) shl 8) or channel(blue)

    companion object {
        /** Decodes legacy 8-bit sRGB without changing its alpha or interpretation. */
        fun fromArgb(argb: Int): DrawingColor = DrawingColor(
            ((argb ushr 16) and 255) / 255f,
            ((argb ushr 8) and 255) / 255f,
            (argb and 255) / 255f,
            ((argb ushr 24) and 255) / 255f,
        )

        private fun channel(value: Float): Int = (value.coerceIn(0f, 1f) * 255).roundToInt()
    }
}
