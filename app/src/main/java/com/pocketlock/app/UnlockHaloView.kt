package com.pocketlock.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import kotlin.math.min

/**
 * Hold-to-unlock feedback: soft halo + round-cap arc + expanding ripples.
 * Designed to sit above the fingertip so the progress stays readable.
 */
class UnlockHaloView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private val density = resources.displayMetrics.density
    private val arcRect = RectF()
    private val leafColor = ContextCompat.getColor(context, R.color.leaf)

    private val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeWidth = 6f * density
        color = 0x55FFFFFF
    }
    private val progressPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeWidth = 8f * density
        color = leafColor
    }
    private val ripplePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.5f * density
    }

    /** 0f..1f */
    var progress: Float = 0f
        set(value) {
            field = value.coerceIn(0f, 1f)
            invalidate()
        }

    override fun onDraw(canvas: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        val maxR = min(cx, cy)
        val arcR = maxR - progressPaint.strokeWidth

        // Soft luminous core — readable even over bright video.
        haloPaint.color = 0x28000000
        canvas.drawCircle(cx, cy, arcR * 0.92f, haloPaint)
        haloPaint.color = 0x33FFFFFF
        canvas.drawCircle(cx, cy, arcR * 0.55f, haloPaint)

        // Brand ripples that bloom with progress.
        drawRipple(canvas, cx, cy, arcR * (0.70f + 0.35f * progress), 0.28f * progress)
        drawRipple(canvas, cx, cy, arcR * (0.85f + 0.45f * progress), 0.18f * progress)

        // Track + progress arc starting at 12 o'clock.
        canvas.drawCircle(cx, cy, arcR, trackPaint)
        if (progress > 0f) {
            arcRect.set(cx - arcR, cy - arcR, cx + arcR, cy + arcR)
            canvas.drawArc(arcRect, -90f, 360f * progress, false, progressPaint)
        }
    }

    private fun drawRipple(canvas: Canvas, cx: Float, cy: Float, radius: Float, alpha: Float) {
        if (alpha <= 0.01f || radius <= 0f) return
        val a = (alpha * 255).toInt().coerceIn(0, 255)
        ripplePaint.color = (leafColor and 0x00FFFFFF) or (a shl 24)
        canvas.drawCircle(cx, cy, radius, ripplePaint)
    }
}
