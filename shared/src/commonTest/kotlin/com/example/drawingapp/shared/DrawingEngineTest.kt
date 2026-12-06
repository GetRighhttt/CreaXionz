package com.example.drawingapp.shared

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Checks path generation and the history rules used by both drawing screens.
 *
 * @author Stefan Bayne
 * @since 2026-12-05
 */
class DrawingEngineTest {
    private val engine = DrawingEngine()

    @Test
    fun smoothsAcceptedMovesAndDrawsThroughTheReleasePoint() {
        engine.beginStroke(10f, 20f, COLOR, WIDTH)
        engine.moveStroke(13f, 23f)
        val active = assertNotNull(engine.activeStroke)
        assertEquals(listOf(DrawingPathCommand(DrawingPathCommandKind.MOVE, 10f, 20f)), active.commands)

        engine.moveStroke(13f, 24f)
        engine.moveStroke(19f, 25f)
        engine.endStroke(20f, 26f)

        val stroke = engine.strokes.single()
        assertEquals(COLOR, stroke.colorArgb)
        assertEquals(WIDTH, stroke.width)
        assertEquals(
            listOf(
                DrawingPathCommand(DrawingPathCommandKind.MOVE, 10f, 20f),
                DrawingPathCommand(DrawingPathCommandKind.QUAD, 11.5f, 22f, 10f, 20f),
                DrawingPathCommand(DrawingPathCommandKind.QUAD, 16f, 24.5f, 13f, 24f),
                DrawingPathCommand(DrawingPathCommandKind.LINE, 20f, 26f),
            ),
            stroke.commands,
        )
        assertNull(engine.activeStroke)
    }

    @Test
    fun tapCommitsAStrokeWithMatchingEndpoints() {
        drawTap(5f)

        assertEquals(
            listOf(
                DrawingPathCommand(DrawingPathCommandKind.MOVE, 5f, 10f),
                DrawingPathCommand(DrawingPathCommandKind.LINE, 5f, 10f),
            ),
            engine.strokes.single().commands,
        )
        assertTrue(engine.canUndo)
    }

    @Test
    fun restoresUndoneStrokesInTheirOriginalOrder() {
        drawTap(5f)
        drawTap(8f)

        engine.undo()
        engine.undo()
        engine.undo()
        assertFalse(engine.canUndo)
        assertTrue(engine.canRedo)

        engine.redo()
        engine.redo()
        engine.redo()
        assertEquals(listOf(5f, 8f), engine.strokes.map { it.commands.first().x })
        assertFalse(engine.canRedo)
    }

    @Test
    fun cancellationKeepsRedoUntilANewStrokeCommits() {
        drawTap(5f)
        engine.undo()

        engine.beginStroke(8f, 10f, COLOR, WIDTH)
        engine.moveStroke(18f, 12f)
        engine.cancelStroke()
        engine.endStroke(20f, 12f)
        assertNull(engine.activeStroke)
        assertFalse(engine.canUndo)
        assertTrue(engine.canRedo)

        drawTap(12f)
        assertFalse(engine.canRedo)
        assertEquals(12f, engine.strokes.single().commands.first().x)
    }

    @Test
    fun clearDropsTheActiveStrokeAndBothHistoryLists() {
        drawTap(5f)
        drawTap(8f)
        engine.undo()
        engine.beginStroke(12f, 10f, COLOR, WIDTH)

        engine.clear()
        engine.endStroke(12f, 10f)
        engine.redo()

        assertTrue(engine.strokes.isEmpty())
        assertNull(engine.activeStroke)
        assertFalse(engine.canUndo)
        assertFalse(engine.canRedo)
    }

    private fun drawTap(x: Float) {
        engine.beginStroke(x, 10f, COLOR, WIDTH)
        engine.endStroke(x, 10f)
    }

    private companion object {
        val COLOR = 0xFF2563EB.toInt()
        const val WIDTH = 12f
    }
}
