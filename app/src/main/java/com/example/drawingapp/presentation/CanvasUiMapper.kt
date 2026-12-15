package com.example.drawingapp.presentation

import com.example.drawingapp.shared.DrawingPathCommandKind
import com.example.drawingapp.shared.DrawingStroke
import java.util.WeakHashMap

/**
 * Maps shared strokes to the Android canvas model. Commands are mapped on demand
 * so drawing a long stroke only converts the newly added points.
 *
 * @author Stefan Bayne
 * @since 2026-12-05
 */
internal class CanvasUiMapper {
    private val strokeIds = WeakHashMap<DrawingStroke, Long>()
    private var nextStrokeId = 0L
    private var committedSource: List<DrawingStroke> = emptyList()
    private var committedStrokes: List<CanvasStroke> = emptyList()

    fun committed(strokes: List<DrawingStroke>): List<CanvasStroke> {
        if (strokes !== committedSource) {
            committedSource = strokes
            committedStrokes = strokes.map(::stroke)
        }
        return committedStrokes
    }

    fun stroke(stroke: DrawingStroke): CanvasStroke {
        val path = stroke.commands
        val commands = object : AbstractList<CanvasCommand>() {
            override val size = path.size

            override fun get(index: Int): CanvasCommand {
                if (index !in indices) throw IndexOutOfBoundsException(index.toString())
                val command = path[index]
                return when (command.kind) {
                    DrawingPathCommandKind.MOVE -> CanvasCommand.Move(command.x, command.y)
                    DrawingPathCommandKind.QUAD ->
                        CanvasCommand.Quad(command.controlX, command.controlY, command.x, command.y)
                    DrawingPathCommandKind.LINE -> CanvasCommand.Line(command.x, command.y)
                }
            }
        }
        return CanvasStroke(
            strokeIds.getOrPut(stroke) { nextStrokeId++ },
            stroke.colorArgb,
            stroke.width,
            commands,
            stroke.isEraser,
        )
    }
}
