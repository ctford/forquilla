package com.forquilla.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

class CentsDialView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private var targetCents = 0f
    private var displayedCents = 0f
    private var isActive = false

    private val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 12f
        strokeCap = Paint.Cap.ROUND
    }

    private val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 4f
        color = Color.parseColor("#B0BEC5")
    }

    private val needlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 8f
        color = Color.parseColor("#263238")
        strokeCap = Paint.Cap.ROUND
    }

    private val hubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#263238")
    }

    fun setCents(rawCents: Int) {
        targetCents = clampCents(rawCents.toFloat())
        invalidate()
    }

    fun setActive(active: Boolean) {
        isActive = active
        alpha = if (active) 1f else 0.45f
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (width <= 0 || height <= 0) return

        val diff = targetCents - displayedCents
        if (abs(diff) > 0.1f) {
            displayedCents += diff * NEEDLE_SMOOTHING
            postInvalidateOnAnimation()
        } else {
            displayedCents = targetCents
        }

        val cx = width / 2f
        val cy = height * 0.9f
        val radius = min(width * 0.42f, height * 0.72f)

        val arcRectLeft = cx - radius
        val arcRectTop = cy - radius
        val arcRectRight = cx + radius
        val arcRectBottom = cy + radius

        // Flat side
        arcPaint.color = Color.parseColor("#1E88E5")
        canvas.drawArc(arcRectLeft, arcRectTop, arcRectRight, arcRectBottom, START_ANGLE, 54f, false, arcPaint)
        // In-tune center
        arcPaint.color = Color.parseColor("#43A047")
        canvas.drawArc(arcRectLeft, arcRectTop, arcRectRight, arcRectBottom, 264f, 12f, false, arcPaint)
        // Sharp side
        arcPaint.color = Color.parseColor("#F4511E")
        canvas.drawArc(arcRectLeft, arcRectTop, arcRectRight, arcRectBottom, 276f, 54f, false, arcPaint)

        for (mark in listOf(-50f, -25f, 0f, 25f, 50f)) {
            val angle = Math.toRadians(mapCentsToAngle(mark).toDouble())
            val x1 = cx + (radius - 16f) * cos(angle).toFloat()
            val y1 = cy + (radius - 16f) * sin(angle).toFloat()
            val x2 = cx + (radius + 2f) * cos(angle).toFloat()
            val y2 = cy + (radius + 2f) * sin(angle).toFloat()
            canvas.drawLine(x1, y1, x2, y2, tickPaint)
        }

        val needleAngle = Math.toRadians(mapCentsToAngle(displayedCents).toDouble())
        val needleLength = radius - 28f
        val nx = cx + needleLength * cos(needleAngle).toFloat()
        val ny = cy + needleLength * sin(needleAngle).toFloat()
        canvas.drawLine(cx, cy, nx, ny, needlePaint)
        canvas.drawCircle(cx, cy, 11f, hubPaint)
    }

    companion object {
        private const val START_ANGLE = 210f
        private const val END_ANGLE = 330f
        private const val MIN_CENTS = -50f
        private const val MAX_CENTS = 50f
        private const val NEEDLE_SMOOTHING = 0.22f

        fun clampCents(rawCents: Float): Float {
            return rawCents.coerceIn(MIN_CENTS, MAX_CENTS)
        }

        fun mapCentsToAngle(cents: Float): Float {
            val clamped = clampCents(cents)
            val normalized = (clamped - MIN_CENTS) / (MAX_CENTS - MIN_CENTS)
            return START_ANGLE + normalized * (END_ANGLE - START_ANGLE)
        }
    }
}
