package com.forquilla

import android.Manifest
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Bundle
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.forquilla.pitch.PitchMath

class MainActivity : AppCompatActivity() {

    private lateinit var noteTextView: TextView
    private lateinit var centsTextView: TextView

    private var audioRecord: AudioRecord? = null
    private var recordingThread: Thread? = null
    @Volatile
    private var isRecording = false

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
            while (isRecording) {
                val read = recorder.read(audioBuffer, 0, audioBuffer.size)
                if (read <= 0) continue

                val frequency = estimateFrequencyHz(audioBuffer, read, sampleRate)
                if (frequency != null) {
                    val pitch = PitchMath.frequencyToPitch(frequency)
                    runOnUiThread {
                        noteTextView.text = pitch.note
                        centsTextView.text = pitch.centsLabel()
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
    ): Double? {
        if (length < 1024) return null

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
        if (energy < 1e10) return null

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

        if (bestLag <= 0) return null

        val normalized = bestCorr / energy
        if (normalized < 0.15) return null

        return sampleRate.toDouble() / bestLag.toDouble()
    }
}
