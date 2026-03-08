package com.forquilla

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Bundle
import android.os.SystemClock
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.forquilla.audio.ReferenceToneEngine
import com.forquilla.pitch.PitchMath
import com.forquilla.ui.CentsDialView
import com.forquilla.ui.ReferenceToneDialView

class MainActivity : AppCompatActivity() {
    companion object {
        private const val STALE_PITCH_MS = 600L
        private const val MIN_RMS_AMPLITUDE = 600.0
        private const val MIN_CORRELATION_CONFIDENCE = 0.30
        private const val INACTIVE_ALPHA = 0.45f
    }

    private lateinit var noteTextView: TextView
    private lateinit var centsTextView: TextView
    private lateinit var centsDialView: CentsDialView
    private lateinit var referenceToneDialView: ReferenceToneDialView
    private lateinit var logoBadgeImageView: ImageView

    private var audioRecord: AudioRecord? = null
    private var recordingThread: Thread? = null
    private lateinit var referenceToneEngine: ReferenceToneEngine

    private var selectedNoteIndex: Int? = null
    @Volatile
    private var tonePlaying = false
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
        centsDialView = findViewById(R.id.centsDialView)
        referenceToneDialView = findViewById(R.id.referenceToneDialView)
        logoBadgeImageView = findViewById(R.id.logoBadgeImageView)
        referenceToneEngine = ReferenceToneEngine()
        referenceToneDialView.setLabelColor(noteTextView.currentTextColor)
        logoBadgeImageView.setOnClickListener {
            startActivity(Intent(this, AboutActivity::class.java))
        }

        referenceToneDialView.setSelectedNote(selectedNoteIndex)
        referenceToneDialView.setPlayEnabled(false)
        referenceToneDialView.setOnNoteSelectedListener { noteIndex ->
            selectedNoteIndex = noteIndex
            referenceToneEngine.setSelectedNote(noteIndex)
            referenceToneDialView.setPlayEnabled(true)
        }
        referenceToneDialView.setOnPlayPressedListener {
            val noteIndex = selectedNoteIndex ?: return@setOnPlayPressedListener
            tonePlaying = true
            stopListening()
            applyPitchActiveStyle(active = false)
            referenceToneEngine.start(noteIndex)
        }
        referenceToneDialView.setOnPlayReleasedListener {
            referenceToneEngine.stopWithRelease {
                runOnUiThread {
                    tonePlaying = false
                    if (!isFinishing && !isDestroyed) {
                        ensureMicPermissionAndStart()
                    }
                }
            }
        }

        applyPitchActiveStyle(active = false)

        ensureMicPermissionAndStart()
    }

    override fun onDestroy() {
        stopListening()
        referenceToneEngine.release()
        super.onDestroy()
    }

    override fun onResume() {
        super.onResume()
        ensureMicPermissionAndStart()
    }

    override fun onPause() {
        stopListening()
        tonePlaying = false
        referenceToneDialView.setPlayPressed(false)
        referenceToneEngine.stopImmediately()
        super.onPause()
    }

    private fun ensureMicPermissionAndStart() {
        if (tonePlaying) return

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
            while (isRecording) {
                val read = recorder.read(audioBuffer, 0, audioBuffer.size)
                if (read <= 0) continue

                val estimate = estimateFrequencyHz(audioBuffer, read, sampleRate)
                if (estimate.frequencyHz != null) {
                    lastPitchMs = SystemClock.elapsedRealtime()
                    val pitch = PitchMath.frequencyToPitch(estimate.frequencyHz)
                    runOnUiThread {
                        if (tonePlaying) {
                            applyPitchActiveStyle(active = false)
                            return@runOnUiThread
                        }
                        if (!isPitchActive) {
                            applyPitchActiveStyle(active = true)
                        }
                        noteTextView.text = pitch.note
                        centsTextView.text = pitch.centsLabel()
                        centsDialView.setCents(pitch.cents)
                    }
                } else {
                    val now = SystemClock.elapsedRealtime()
                    if (now - lastPitchMs > STALE_PITCH_MS && isPitchActive) {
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
        centsDialView.setActive(active)
    }
}
