package com.shardy.voice.floating

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import kotlin.math.max

class FloatingWaveformView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private val barCount = 14
    private val amps = FloatArray(barCount) { 0.14f }
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w > 0) {
            paint.shader = LinearGradient(
                0f, 0f, w.toFloat(), 0f,
                intArrayOf(
                    Color.parseColor("#00E5C4"),
                    Color.parseColor("#22D3EE"),
                    Color.parseColor("#8B5CF6")
                ),
                null,
                Shader.TileMode.CLAMP
            )
        }
    }

    fun push(amp: Float) {
        val c = amp.coerceIn(0.08f, 1.0f)
        for (i in 0 until barCount - 1) amps[i] = amps[i + 1]
        amps[barCount - 1] = c
        postInvalidateOnAnimation()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val step = w / barCount
        val bw = max(4f, step * 0.54f)
        val r = bw / 2f
        val cy = h / 2f
        for (i in 0 until barCount) {
            val bh = max(bw, h * 0.88f * amps[i])
            val l = i * step + (step - bw) / 2f
            rect.set(l, cy - bh / 2f, l + bw, cy + bh / 2f)
            canvas.drawRoundRect(rect, r, r, paint)
        }
    }
}
