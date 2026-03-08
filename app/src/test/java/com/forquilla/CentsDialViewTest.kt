package com.forquilla

import com.forquilla.ui.CentsDialView
import org.junit.Assert.assertEquals
import org.junit.Test

class CentsDialViewTest {

    @Test
    fun `maps -50 cents to left edge angle`() {
        assertEquals(210f, CentsDialView.mapCentsToAngle(-50f), 0.001f)
    }

    @Test
    fun `maps 0 cents to center angle`() {
        assertEquals(270f, CentsDialView.mapCentsToAngle(0f), 0.001f)
    }

    @Test
    fun `maps +50 cents to right edge angle`() {
        assertEquals(330f, CentsDialView.mapCentsToAngle(50f), 0.001f)
    }

    @Test
    fun `clamps out of range values`() {
        assertEquals(-50f, CentsDialView.clampCents(-999f), 0.001f)
        assertEquals(50f, CentsDialView.clampCents(999f), 0.001f)
    }
}
