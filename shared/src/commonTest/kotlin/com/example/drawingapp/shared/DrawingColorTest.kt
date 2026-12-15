package com.example.drawingapp.shared

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Checks full color history, explicit erasing, and compatibility with existing sRGB callers.
 *
 * @author Stefan Bayne
 * @since 2026-12-14
 */
class DrawingColorTest {
    @Test
    fun retainsExtendedColorAndEraserIntentAcrossUndoRedo() {
        val engine = DrawingEngine()
        val color = DrawingColor(-0.5116421f, 1.0182717f, -0.31062406f, 0.5f)
        engine.beginStroke(1f, 2f, color, 12f, false)
        engine.endStroke(3f, 4f)
        engine.undo()
        engine.redo()
        assertEquals(color, engine.strokes.single().color)
        assertFalse(engine.strokes.single().isEraser)
        engine.beginStroke(1f, 2f, color, 12f, true)
        engine.endStroke(3f, 4f)
        assertTrue(engine.strokes.last().isEraser)
        assertEquals(color, engine.strokes.last().color)
    }

    @Test
    fun transparentPaintIsNotAnEraserInTheNewApi() {
        val engine = DrawingEngine()
        engine.beginStroke(1f, 2f, DrawingColor(1f, 0f, 0f, 0f), 12f, false)
        assertFalse(engine.activeStroke!!.isEraser)
    }

    @Test
    fun preservesLegacyIntegersIncludingAlpha() {
        for (argb in listOf(0, 0x002563EB, 0xFF2563EB.toInt(), 0x802563EB.toInt(), 0xFFFFFFFF.toInt())) {
            assertEquals(argb, DrawingColor.fromArgb(argb).toArgb())
            val engine = DrawingEngine()
            engine.beginStroke(1f, 2f, argb, 12f)
            assertEquals(argb, engine.activeStroke!!.colorArgb)
        }
    }

    @Test
    fun rejectsNonFiniteColorsAndInvalidAlpha() {
        assertFailsWith<IllegalArgumentException> { DrawingColor(Float.NaN, 0f, 0f, 1f) }
        assertFailsWith<IllegalArgumentException> { DrawingColor(0f, Float.POSITIVE_INFINITY, 0f, 1f) }
        assertFailsWith<IllegalArgumentException> { DrawingColor(0f, 0f, 0f, -0.1f) }
        assertFailsWith<IllegalArgumentException> { DrawingColor(0f, 0f, 0f, 1.1f) }
    }
}
