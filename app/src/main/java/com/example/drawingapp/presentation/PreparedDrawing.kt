package com.example.drawingapp.presentation

/**
 * Identifies an already rendered private PNG, small enough to restore while a system picker is open.
 * The token is owned and validated by the output service; it is not a public filesystem path.
 *
 * @author Stefan Bayne
 * @since 2026-12-14
 */
internal data class PreparedDrawing(val token: String, val filename: String)
