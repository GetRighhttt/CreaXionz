package com.example.drawingapp.presentation

/**
 * The path operations accepted by the Android canvas renderer.
 *
 * @author Stefan Bayne
 * @since 2026-12-05
 */
internal sealed interface CanvasCommand {
    data class Move(val x: Float, val y: Float) : CanvasCommand
    data class Line(val x: Float, val y: Float) : CanvasCommand
    data class Quad(val controlX: Float, val controlY: Float, val x: Float, val y: Float) : CanvasCommand
}
