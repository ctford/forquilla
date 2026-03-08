package com.forquilla

import com.forquilla.ui.ReferenceToneDialView
import org.junit.Assert.assertEquals
import org.junit.Test

class ReferenceToneDialViewTest {

    @Test
    fun `maps note indexes to expected angles`() {
        assertEquals(-90f, ReferenceToneDialView.noteIndexToAngleDegrees(0), 0.001f)
        assertEquals(0f, ReferenceToneDialView.noteIndexToAngleDegrees(3), 0.001f)
        assertEquals(90f, ReferenceToneDialView.noteIndexToAngleDegrees(6), 0.001f)
        assertEquals(180f, ReferenceToneDialView.noteIndexToAngleDegrees(9), 0.001f)
    }

    @Test
    fun `maps angles back to nearest note index`() {
        assertEquals(0, ReferenceToneDialView.angleToNearestNoteIndex(-90f))
        assertEquals(3, ReferenceToneDialView.angleToNearestNoteIndex(0f))
        assertEquals(9, ReferenceToneDialView.angleToNearestNoteIndex(180f))
        assertEquals(11, ReferenceToneDialView.angleToNearestNoteIndex(-121f))
    }

    @Test
    fun `normalizes wrapped note index`() {
        assertEquals(1, ReferenceToneDialView.normalizeNoteIndex(13))
        assertEquals(11, ReferenceToneDialView.normalizeNoteIndex(-1))
    }
}
