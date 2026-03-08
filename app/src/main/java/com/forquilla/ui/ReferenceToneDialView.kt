package com.forquilla.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

class ReferenceToneDialView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private val density = resources.displayMetrics.density
    private val fontScale = resources.configuration.fontScale

    private var selectedNoteIndex = NO_SELECTION
    private var isPlayPressed = false
    private var wasCenterPressed = false
    private var playEnabled = false

    private var noteSelectedListener: ((Int) -> Unit)? = null
    private var playPressedListener: (() -> Unit)? = null
    private var playReleasedListener: (() -> Unit)? = null

    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 8f
        color = Color.parseColor("#334155")
    }

    private val selectedRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 10f
        color = Color.parseColor("#22C55E")
        strokeCap = Paint.Cap.ROUND
    }

    private val noteTextSelectedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#E2E8F0")
        textSize = 28f * density * fontScale
        textAlign = Paint.Align.CENTER
    }

    private val noteTextUnselectedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#0F172A")
        textSize = 28f * density * fontScale
        textAlign = Paint.Align.CENTER
    }

    private val noteTextSharpPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#F8FAFC")
        textSize = 28f * density * fontScale
        textAlign = Paint.Align.CENTER
    }

    private val noteMarkerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#0F172A")
    }

    private val noteMarkerNaturalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#E2E8F0")
    }

    private val noteMarkerSelectedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#22C55E")
    }

    private val noteMarkerStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f * density
        color = Color.parseColor("#334155")
    }

    private val noteMarkerNaturalStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f * density
        color = Color.parseColor("#64748B")
    }

    private val noteTextBaselineOffset: Float
        get() {
            val fm = noteTextSelectedPaint.fontMetrics
            return -(fm.ascent + fm.descent) / 2f
        }

    private val centerButtonPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#0EA5E9")
    }

    private val centerButtonPressedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#0369A1")
    }

    private val playGlyphPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.WHITE
    }

    fun setSelectedNote(noteIndex: Int?) {
        selectedNoteIndex = if (noteIndex == null) NO_SELECTION else normalizeNoteIndex(noteIndex)
        invalidate()
    }

    fun setLabelColor(color: Int) {
        noteTextSelectedPaint.color = color
        invalidate()
    }

    fun setPlayPressed(pressed: Boolean) {
        isPlayPressed = pressed
        invalidate()
    }

    fun setPlayEnabled(enabled: Boolean) {
        playEnabled = enabled
        invalidate()
    }

    fun setOnNoteSelectedListener(listener: (Int) -> Unit) {
        noteSelectedListener = listener
    }

    fun setOnPlayPressedListener(listener: () -> Unit) {
        playPressedListener = listener
    }

    fun setOnPlayReleasedListener(listener: () -> Unit) {
        playReleasedListener = listener
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val cx = width / 2f
        val cy = height / 2f
        val radius = computeDialRadius(width.toFloat(), height.toFloat())
        val markerRadius = radius * NOTE_MARKER_RING_FACTOR
        val dx = event.x - cx
        val dy = event.y - cy
        val distance = sqrt(dx * dx + dy * dy)
        val centerRadius = radius * 0.45f

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (!playEnabled) return true
                if (distance <= centerRadius) {
                    wasCenterPressed = true
                    isPlayPressed = true
                    playPressedListener?.invoke()
                    invalidate()
                    return true
                }
                return true
            }

            MotionEvent.ACTION_UP -> {
                if (wasCenterPressed) {
                    wasCenterPressed = false
                    isPlayPressed = false
                    playReleasedListener?.invoke()
                    invalidate()
                    return true
                }

                val hit = findHitNoteIndex(cx, cy, markerRadius, event.x, event.y)
                if (hit != null && hit != selectedNoteIndex) {
                    selectedNoteIndex = hit
                    playEnabled = true
                    noteSelectedListener?.invoke(selectedNoteIndex)
                    invalidate()
                }
                return true
            }

            MotionEvent.ACTION_CANCEL -> {
                if (wasCenterPressed) {
                    wasCenterPressed = false
                    isPlayPressed = false
                    playReleasedListener?.invoke()
                    invalidate()
                }
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (width <= 0 || height <= 0) return

        val cx = width / 2f
        val cy = height / 2f
        val radius = computeDialRadius(width.toFloat(), height.toFloat())
        val markerRadius = radius * NOTE_MARKER_RING_FACTOR

        canvas.drawCircle(cx, cy, radius, ringPaint)

        if (selectedNoteIndex != NO_SELECTION) {
            val selectedAngle = noteIndexToAngleDegrees(selectedNoteIndex)
            val start = selectedAngle - 10f
            canvas.drawArc(
                cx - radius,
                cy - radius,
                cx + radius,
                cy + radius,
                start,
                20f,
                false,
                selectedRingPaint
            )
        }

        for (i in NOTE_NAMES.indices) {
            val angle = Math.toRadians(noteIndexToAngleDegrees(i).toDouble())
            val mx = cx + markerRadius * cos(angle).toFloat()
            val my = cy + markerRadius * sin(angle).toFloat()
            val isSelected = selectedNoteIndex != NO_SELECTION && i == selectedNoteIndex
            val isSharp = isSharpNote(i)
            val markerPaint = when {
                isSelected -> noteMarkerSelectedPaint
                isSharp -> noteMarkerPaint
                else -> noteMarkerNaturalPaint
            }
            val markerStroke = if (isSharp || isSelected) noteMarkerStrokePaint else noteMarkerNaturalStrokePaint
            val textPaint = when {
                isSelected -> noteTextSelectedPaint
                isSharp -> noteTextSharpPaint
                else -> noteTextUnselectedPaint
            }
            canvas.drawCircle(
                mx,
                my,
                NOTE_MARKER_RADIUS * density,
                markerPaint
            )
            canvas.drawCircle(mx, my, NOTE_MARKER_RADIUS * density, markerStroke)
            val tx = mx
            val ty = my + noteTextBaselineOffset
            canvas.drawText(NOTE_NAMES[i], tx, ty, textPaint)
        }

        val centerRadius = radius * 0.45f
        val buttonPaint = when {
            !playEnabled -> noteMarkerPaint
            isPlayPressed -> centerButtonPressedPaint
            else -> centerButtonPaint
        }
        canvas.drawCircle(cx, cy, centerRadius, buttonPaint)

        val triangleHalf = centerRadius * 0.28f
        val leftX = cx - triangleHalf * 0.6f
        val rightX = cx + triangleHalf
        val topY = cy - triangleHalf
        val bottomY = cy + triangleHalf
        val path = android.graphics.Path().apply {
            moveTo(leftX, topY)
            lineTo(leftX, bottomY)
            lineTo(rightX, cy)
            close()
        }
        canvas.drawPath(path, playGlyphPaint)
    }

    companion object {
        private val NOTE_NAMES = arrayOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")
        private const val NO_SELECTION = -1

        private const val NOTE_MARKER_RADIUS = 24f
        private const val NOTE_HIT_RADIUS = 42f
        private const val NOTE_MARKER_RING_FACTOR = 1.10f

        fun normalizeNoteIndex(noteIndex: Int): Int {
            val mod = noteIndex % 12
            return if (mod < 0) mod + 12 else mod
        }

        fun noteIndexToAngleDegrees(noteIndex: Int): Float {
            val normalized = normalizeNoteIndex(noteIndex)
            return -90f + normalized * 30f
        }

        fun isSharpNote(noteIndex: Int): Boolean {
            return normalizeNoteIndex(noteIndex) in setOf(1, 3, 6, 8, 10)
        }

        fun angleToNearestNoteIndex(angleDegrees: Float): Int {
            var normalized = angleDegrees
            while (normalized < -90f) normalized += 360f
            while (normalized >= 270f) normalized -= 360f
            val relative = normalized + 90f
            val nearest = (relative / 30f).toInt()
            val remainder = relative % 30f
            val rounded = if (remainder >= 15f) nearest + 1 else nearest
            return normalizeNoteIndex(rounded)
        }
    }

    private fun findHitNoteIndex(cx: Float, cy: Float, markerRadius: Float, touchX: Float, touchY: Float): Int? {
        for (i in NOTE_NAMES.indices) {
            val angle = Math.toRadians(noteIndexToAngleDegrees(i).toDouble())
            val mx = cx + markerRadius * cos(angle).toFloat()
            val my = cy + markerRadius * sin(angle).toFloat()
            val dx = touchX - mx
            val dy = touchY - my
            val distance = sqrt(dx * dx + dy * dy)
            if (distance <= NOTE_HIT_RADIUS * density) {
                return i
            }
        }
        return null
    }

    private fun computeDialRadius(widthPx: Float, heightPx: Float): Float {
        val markerOuter = NOTE_MARKER_RADIUS * density
        val minEdgePadding = 8f * density
        val maxByWidth = ((widthPx / 2f) - markerOuter - minEdgePadding) / NOTE_MARKER_RING_FACTOR
        val maxByHeight = ((heightPx / 2f) - markerOuter - minEdgePadding) / NOTE_MARKER_RING_FACTOR
        return min(maxByWidth, maxByHeight).coerceAtLeast(48f * density)
    }
}
