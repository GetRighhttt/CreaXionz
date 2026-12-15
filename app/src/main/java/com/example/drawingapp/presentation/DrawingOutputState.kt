package com.example.drawingapp.presentation

/**
 * Makes the save/share lifecycle explicit. Ready phases require UI acknowledgement; the destination picker is acknowledged before launch.
 * Waiting phases survive view recreation without relaunching the same picker.
 *
 * @author Stefan Bayne
 * @since 2026-12-14
 */
internal sealed interface DrawingOutputState {
    data object Idle : DrawingOutputState
    data class Preparing(val id: Long, val sharing: Boolean) : DrawingOutputState
    data class DestinationReady(val id: Long, val drawing: PreparedDrawing) : DrawingOutputState
    data class AwaitingDestination(val id: Long, val drawing: PreparedDrawing) : DrawingOutputState
    data class Writing(val id: Long) : DrawingOutputState
    data class ShareReady(val id: Long, val uri: String, val drawing: PreparedDrawing) : DrawingOutputState
}
