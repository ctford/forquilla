package com.forquilla.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.sin

class ReferenceToneEngine {

    @Volatile
    private var running = true
    @Volatile
    private var gateOn = false
    @Volatile
    private var selectedNoteIndex = NOTE_A_INDEX
    @Volatile
    private var onReleaseComplete: (() -> Unit)? = null

    private val sampleRate = AudioTrack.getNativeOutputSampleRate(AudioManager.STREAM_MUSIC)
    private val minBufferBytes = AudioTrack.getMinBufferSize(
        sampleRate,
        AudioFormat.CHANNEL_OUT_MONO,
        AudioFormat.ENCODING_PCM_16BIT
    ).coerceAtLeast(sampleRate / 5)

    private val audioTrack: AudioTrack = AudioTrack(
        AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build(),
        AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(sampleRate)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build(),
        minBufferBytes,
        AudioTrack.MODE_STREAM,
        AudioManager.AUDIO_SESSION_ID_GENERATE
    )

    private val playbackThread = Thread {
        val bufferFrames = 512
        val pcmBuffer = ShortArray(bufferFrames)

        val attackSamples = (sampleRate * ATTACK_SECONDS).toInt().coerceAtLeast(1)
        val releaseSamples = (sampleRate * RELEASE_SECONDS).toInt().coerceAtLeast(1)
        val attackStep = 1.0 / attackSamples
        val releaseStep = 1.0 / releaseSamples

        var gain = 0.0
        var phaseMain = 0.0
        var phaseLow = 0.0
        var phaseHigh = 0.0

        audioTrack.play()
        while (running) {
            if (!gateOn && gain <= 0.0001) {
                Thread.sleep(12)
                continue
            }

            val mainFreq = noteIndexToFrequencyHz(selectedNoteIndex)
            val lowFreq = mainFreq / 2.0
            val highFreq = mainFreq * 2.0

            val phaseStepMain = TWO_PI * mainFreq / sampleRate
            val phaseStepLow = TWO_PI * lowFreq / sampleRate
            val phaseStepHigh = TWO_PI * highFreq / sampleRate

            val releaseCallback = onReleaseComplete

            for (i in pcmBuffer.indices) {
                gain = if (gateOn) {
                    (gain + attackStep).coerceAtMost(1.0)
                } else {
                    (gain - releaseStep).coerceAtLeast(0.0)
                }

                val sample =
                    sin(phaseMain) * MAIN_GAIN +
                        sin(phaseLow) * SIDE_OCTAVE_GAIN +
                        sin(phaseHigh) * SIDE_OCTAVE_GAIN

                val mixed = sample * gain * MASTER_GAIN
                pcmBuffer[i] = (mixed * Short.MAX_VALUE).toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                    .toShort()

                phaseMain += phaseStepMain
                phaseLow += phaseStepLow
                phaseHigh += phaseStepHigh
                if (phaseMain >= TWO_PI) phaseMain -= TWO_PI
                if (phaseLow >= TWO_PI) phaseLow -= TWO_PI
                if (phaseHigh >= TWO_PI) phaseHigh -= TWO_PI
            }

            audioTrack.write(pcmBuffer, 0, pcmBuffer.size)

            if (!gateOn && gain <= 0.0001 && releaseCallback != null) {
                onReleaseComplete = null
                releaseCallback.invoke()
            }
        }

        audioTrack.stop()
    }.apply {
        name = "ReferenceToneEngineThread"
        start()
    }

    fun start(noteIndex: Int) {
        selectedNoteIndex = normalizeNoteIndex(noteIndex)
        onReleaseComplete = null
        gateOn = true
    }

    fun setSelectedNote(noteIndex: Int) {
        selectedNoteIndex = normalizeNoteIndex(noteIndex)
    }

    fun stopWithRelease(onStopped: () -> Unit) {
        onReleaseComplete = onStopped
        gateOn = false
    }

    fun stopImmediately() {
        onReleaseComplete = null
        gateOn = false
    }

    fun release() {
        onReleaseComplete = null
        gateOn = false
        running = false
        playbackThread.join(400)
        audioTrack.release()
    }

    companion object {
        private const val TWO_PI = PI * 2.0
        private const val ATTACK_SECONDS = 0.040
        private const val RELEASE_SECONDS = 0.450
        private const val MAIN_GAIN = 1.0
        private const val SIDE_OCTAVE_GAIN = 0.25
        private const val MASTER_GAIN = 0.35
        private const val NOTE_A_INDEX = 9

        fun normalizeNoteIndex(noteIndex: Int): Int {
            val mod = noteIndex % 12
            return if (mod < 0) mod + 12 else mod
        }

        fun noteIndexToFrequencyHz(noteIndex: Int): Double {
            val normalized = normalizeNoteIndex(noteIndex)
            val midi = 60 + normalized // C4..B4
            return 440.0 * Math.pow(2.0, (midi - 69) / 12.0)
        }
    }
}
