package com.forquilla.pitch

import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.roundToInt

data class PitchResult(
    val note: String,
    val cents: Int
) {
    fun centsLabel(): String = when {
        cents > 0 -> "$cents cents sharp"
        cents < 0 -> "${abs(cents)} cents flat"
        else -> "In tune"
    }
}

object PitchMath {
    private const val A4_FREQUENCY = 440.0
    private const val LN_2 = 0.6931471805599453
    private val NOTE_NAMES = arrayOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")

    fun frequencyToPitch(frequencyHz: Double): PitchResult {
        val midi = 69.0 + 12.0 * ln(frequencyHz / A4_FREQUENCY) / LN_2
        val nearestMidi = midi.roundToInt()
        val noteName = NOTE_NAMES[((nearestMidi % 12) + 12) % 12]
        val cents = ((midi - nearestMidi) * 100.0).roundToInt()
        return PitchResult(note = noteName, cents = cents)
    }
}
