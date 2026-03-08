package com.forquilla

import com.forquilla.audio.ReferenceToneEngine
import org.junit.Assert.assertEquals
import org.junit.Test

class ReferenceToneEngineTest {

    @Test
    fun `maps A index to 440hz`() {
        val hz = ReferenceToneEngine.noteIndexToFrequencyHz(9)
        assertEquals(440.0, hz, 0.001)
    }

    @Test
    fun `maps C index to C4 frequency`() {
        val hz = ReferenceToneEngine.noteIndexToFrequencyHz(0)
        assertEquals(261.6256, hz, 0.01)
    }

    @Test
    fun `normalizes note index wrapping`() {
        assertEquals(1, ReferenceToneEngine.normalizeNoteIndex(13))
        assertEquals(11, ReferenceToneEngine.normalizeNoteIndex(-1))
    }
}
