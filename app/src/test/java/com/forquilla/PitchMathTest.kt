package com.forquilla

import com.forquilla.pitch.PitchMath
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.pow

class PitchMathTest {

    @Test
    fun `maps A4 440hz to A in tune`() {
        val result = PitchMath.frequencyToPitch(440.0)
        assertEquals("A", result.note)
        assertEquals(0, result.cents)
        assertEquals("In tune", result.centsLabel())
    }

    @Test
    fun `maps exact C5 frequency to C in tune`() {
        val frequency = frequencyFromMidi(72.0)
        val result = PitchMath.frequencyToPitch(frequency)
        assertEquals("C", result.note)
        assertEquals(0, result.cents)
    }

    @Test
    fun `maps positive cents to sharp label`() {
        val frequency = frequencyFromMidi(69.23)
        val result = PitchMath.frequencyToPitch(frequency)
        assertEquals("A", result.note)
        assertEquals(23, result.cents)
        assertEquals("23 cents sharp", result.centsLabel())
    }

    @Test
    fun `maps negative cents to flat label`() {
        val frequency = frequencyFromMidi(69.0 - 0.19)
        val result = PitchMath.frequencyToPitch(frequency)
        assertEquals("A", result.note)
        assertEquals(-19, result.cents)
        assertEquals("19 cents flat", result.centsLabel())
    }

    private fun frequencyFromMidi(midi: Double): Double {
        return 440.0 * 2.0.pow((midi - 69.0) / 12.0)
    }
}
