package com.example.drawingapp.shared

/**
 * One command in a canvas path. The endpoint is in canvas dp or points.
 * A quadratic curve also uses the control point. A tap has matching move and line endpoints.
 *
 * @author Stefan Bayne
 * @since 2026-12-05
 */
data class DrawingPathCommand(
    val kind: DrawingPathCommandKind,
    val x: Float,
    val y: Float,
    val controlX: Float = 0f,
    val controlY: Float = 0f,
)
