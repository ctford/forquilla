package com.forquilla

import android.Manifest
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.forquilla.pitch.PitchMath

class MainActivity : AppCompatActivity() {
    companion object {
        private const val TAG = "ForquillaPitch"
        private const val STALE_PITCH_MS = 600L
        private const val MIN_RMS_AMPLITUDE = 600.0
        private const val MIN_CORRELATION_CONFIDENCE = 0.30
        private const val INACTIVE_ALPHA = 0.45f
    }

    private lateinit var noteTextView: TextView
    private lateinit var centsTextView: TextView

    private var audioRecord: AudioRecord? = null
    private var recordingThread: Thread? = null
    @Volatile
    private var isRecording = false
    @Volatile
    private var isPitchActive = false

    private val requestPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                startListening()
            } else {
                centsTextView.text = getString(R.string.mic_permission_denied)
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        noteTextView = findViewById(R.id.noteTextView)
        centsTextView = findViewById(R.id.centsTextView)
        applyPitchActiveStyle(active = false)

        ensureMicPermissionAndStart()
    }

    override fun onDestroy() {
        stopListening()
        super.onDestroy()
    }

    override fun onResume() {
        super.onResume()
        ensureMicPermissionAndStart()
    }

    override fun onPause() {
        stopListening()
        super.onPause()
    }

    private fun ensureMicPermissionAndStart() {
        when {
            ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED -> {
                startListening()
            }

            else -> requestPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    private fun startListening() {
        if (isRecording) return

        val sampleRate = 44100
        val minBuffer = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBuffer <= 0) return

        val bufferSize = minBuffer * 2
        val recorder = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            bufferSize
        )
        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            return
        }
        audioRecord = recorder

        runCatching { recorder.startRecording() }.onFailure {
            recorder.release()
            audioRecord = null
            return
        }
        isRecording = true

        recordingThread = Thread {
            val audioBuffer = ShortArray(bufferSize)
            var lastPitchMs = SystemClock.elapsedRealtime()
            var sampleCounter = 0
            while (isRecording) {
                val read = recorder.read(audioBuffer, 0, audioBuffer.size)
                if (read <= 0) continue

                val estimate = estimateFrequencyHz(audioBuffer, read, sampleRate)
                sampleCounter++
                if (sampleCounter % 15 == 0) {
                    Log.d(
                        TAG,
                        "analyze rms=${"%.1f".format(estimate.rms)} conf=${"%.3f".format(estimate.confidence)} " +
                            "freq=${estimate.frequencyHz?.let { "%.2f".format(it) } ?: "null"} reason=${estimate.reason}"
                    )
                }

                if (estimate.frequencyHz != null) {
                    lastPitchMs = SystemClock.elapsedRealtime()
                    val pitch = PitchMath.frequencyToPitch(estimate.frequencyHz)
                    if (sampleCounter % 10 == 0) {
                        Log.d(
                            TAG,
                            "pitch note=${pitch.note} cents=${pitch.cents} freq=${"%.2f".format(estimate.frequencyHz)}"
                        )
                    }
                    runOnUiThread {
                        if (!isPitchActive) {
                            applyPitchActiveStyle(active = true)
                        }
                        noteTextView.text = pitch.note
                        centsTextView.text = pitch.centsLabel()
                    }
                } else {
                    val now = SystemClock.elapsedRealtime()
                    if (now - lastPitchMs > STALE_PITCH_MS && isPitchActive) {
                        Log.d(TAG, "pitch inactive (stale)")
                        runOnUiThread {
                            applyPitchActiveStyle(active = false)
                        }
                    }
                }
            }
        }.apply {
            name = "PitchCaptureThread"
            start()
        }
    }

    private fun stopListening() {
        isRecording = false
        recordingThread?.join(200)
        recordingThread = null

        audioRecord?.runCatching {
            stop()
            release()
        }
        audioRecord = null
    }

    private fun estimateFrequencyHz(
        samples: ShortArray,
        length: Int,
        sampleRate: Int
    ): EstimateResult {
        if (length < 1024) {
            return EstimateResult(frequencyHz = null, rms = 0.0, confidence = 0.0, reason = "too_short")
        }

        val minFrequency = 70.0
        val maxFrequency = 1000.0
        val minLag = (sampleRate / maxFrequency).toInt()
        val maxLag = (sampleRate / minFrequency).toInt().coerceAtMost(length - 1)

        var mean = 0.0
        for (i in 0 until length) {
            mean += samples[i].toDouble()
        }
        mean /= length

        val centered = DoubleArray(length)
        var energy = 0.0
        for (i in 0 until length) {
            val value = samples[i] - mean
            centered[i] = value
            energy += value * value
        }
        val rms = kotlin.math.sqrt(energy / length)
        if (rms < MIN_RMS_AMPLITUDE) {
            return EstimateResult(frequencyHz = null, rms = rms, confidence = 0.0, reason = "low_rms")
        }

        var bestLag = -1
        var bestCorr = Double.NEGATIVE_INFINITY

        for (lag in minLag..maxLag) {
            var corr = 0.0
            var i = 0
            while (i + lag < length) {
                corr += centered[i] * centered[i + lag]
                i++
            }
            if (corr > bestCorr) {
                bestCorr = corr
                bestLag = lag
            }
        }

        if (bestLag <= 0) {
            return EstimateResult(frequencyHz = null, rms = rms, confidence = 0.0, reason = "no_lag")
        }

        val normalized = bestCorr / energy
        if (normalized < MIN_CORRELATION_CONFIDENCE) {
            return EstimateResult(frequencyHz = null, rms = rms, confidence = normalized, reason = "low_conf")
        }

        return EstimateResult(
            frequencyHz = sampleRate.toDouble() / bestLag.toDouble(),
            rms = rms,
            confidence = normalized,
            reason = "ok"
        )
    }

    private data class EstimateResult(
        val frequencyHz: Double?,
        val rms: Double,
        val confidence: Double,
        val reason: String
    )

    private fun applyPitchActiveStyle(active: Boolean) {
        isPitchActive = active
        val alpha = if (active) 1.0f else INACTIVE_ALPHA
        noteTextView.alpha = alpha
        centsTextView.alpha = alpha
    }
}
