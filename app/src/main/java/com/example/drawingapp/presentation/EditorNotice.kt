package com.example.drawingapp.presentation

/**
 * Retains a result until the renderer acknowledges it; a stopped collector cannot silently lose it.
 *
 * @author Stefan Bayne
 * @since 2026-12-14
 */
internal data class EditorNotice(val id: Long, val message: Int)
