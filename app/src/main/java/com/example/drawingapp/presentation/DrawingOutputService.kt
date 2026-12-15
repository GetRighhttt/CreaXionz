package com.example.drawingapp.presentation

/**
 * Separates document rendering and file IO from editor state transitions. Preparation owns its temporary
 * file until it returns; callers discard uncommitted/cancelled outputs and retain acknowledged share files.
 *
 * @author Stefan Bayne
 * @since 2026-12-14
 */
internal interface DrawingOutputService {
    suspend fun prepare(snapshot: DrawingDocumentSnapshot): PreparedDrawing?
    suspend fun write(prepared: PreparedDrawing, destination: String): Boolean
    suspend fun shareUri(prepared: PreparedDrawing): String?
    suspend fun discard(prepared: PreparedDrawing)
}
