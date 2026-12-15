package com.example.drawingapp.shared

/**
 * A brush style and the path it draws. The engine appends commands to the active
 * stroke as the pointer moves. The commands of a committed stroke stay fixed.
 *
 * @author Stefan Bayne
 * @since 2026-12-05
 */
class DrawingStroke internal constructor(
    val color: DrawingColor,
    val isEraser: Boolean,
    val width: Float,
    startX: Float,
    startY: Float,
) {
    /** Legacy renderer adapter. Eraser intent remains explicit in the shared model. */
    val colorArgb: Int get() = if (isEraser) color.toArgb() and 0xFFFFFF else color.toArgb()

    private val pathCommands = mutableListOf(
        DrawingPathCommand(DrawingPathCommandKind.MOVE, startX, startY)
    )

    val commands: List<DrawingPathCommand> = object : AbstractList<DrawingPathCommand>() {
        override val size: Int get() = pathCommands.size

        override fun get(index: Int): DrawingPathCommand = pathCommands[index]
    }

    internal fun append(command: DrawingPathCommand) {
        pathCommands.add(command)
    }
}
