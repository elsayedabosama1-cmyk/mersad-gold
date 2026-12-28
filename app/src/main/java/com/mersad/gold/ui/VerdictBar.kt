package com.mersad.gold.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.View
import androidx.core.content.ContextCompat
import com.mersad.gold.R

/**
 * شريط نطاق المصنعية: المسار الرمادي = محور السعر، القطاع الأخضر = النطاق العادل،
 * والمؤشر = مصنعيتك. بيرسم بالبكسل عشان مايتأثرش بأي RTL في التخطيط.
 */
class VerdictBar(context: Context) : View(context) {

    var rangeMin: Float = 0f
    var rangeMax: Float = 0f
    var value: Float = 0f

    private val density = resources.displayMetrics.density
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.border_hair_strong)
        strokeWidth = 8f * density
        strokeCap = Paint.Cap.ROUND
        style = Paint.Style.STROKE
    }
    private val rangePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.state_ok)
        strokeWidth = 8f * density
        strokeCap = Paint.Cap.ROUND
        style = Paint.Style.STROKE
    }
    private val markerFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.gold_200)
        style = Paint.Style.FILL
    }
    private val markerRing = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.bg_base)
        strokeWidth = 3f * density
        style = Paint.Style.STROKE
    }

    private fun axisMax(): Float {
        val top = maxOf(rangeMax, value, 1f)
        return top * 1.15f
    }

    private fun xFor(v: Float, left: Float, right: Float): Float {
        val a = axisMax()
        val t = (v / a).coerceIn(0f, 1f)
        return left + (right - left) * t
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val pad = 6f * density
        val left = pad + 4f * density
        val right = width - pad - 4f * density
        val mid = height / 2f
        if (right <= left) return
        canvas.drawLine(left, mid, right, mid, trackPaint)
        if (rangeMax > rangeMin) {
            val a = xFor(rangeMin, left, right)
            val b = xFor(rangeMax, left, right)
            canvas.drawLine(a, mid, b, mid, rangePaint)
        }
        val mx = xFor(value, left, right)
        canvas.drawCircle(mx, mid, 7f * density, markerFill)
        canvas.drawCircle(mx, mid, 7f * density, markerRing)
    }
}

/**
 * عدّاد النتيجة: قوس نصف دايرة، القطاع الأخضر فيه هو النطاق العادل،
 * والمؤشر الذهبي هو مكان مصنعيتك.
 */
class RangeGauge(context: Context) : View(context) {

    var rangeMin: Float = 0f
    var rangeMax: Float = 0f
    var value: Float = 0f

    private val density = resources.displayMetrics.density
    private val arcTrack = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.border_hair_strong)
        strokeWidth = 14f * density
        strokeCap = Paint.Cap.ROUND
        style = Paint.Style.STROKE
    }
    private val arcRange = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.state_ok)
        strokeWidth = 14f * density
        strokeCap = Paint.Cap.ROUND
        style = Paint.Style.STROKE
    }
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.gold_100)
        style = Paint.Style.FILL
    }
    private val dotRing = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.bg_base)
        strokeWidth = 4f * density
        style = Paint.Style.STROKE
    }

    private fun axisMax(): Float = maxOf(rangeMax, value, 1f) * 1.2f

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val stroke = 14f * density
        val pad = stroke + 6f * density
        val radius = minOf((width - pad * 2f) / 2f, height - pad * 2f)
        if (radius <= 0f) return
        val cx = width / 2f
        val cy = pad + radius
        val rect = RectF(cx - radius, cy - radius, cx + radius, cy + radius)
        canvas.drawArc(rect, 180f, 180f, false, arcTrack)
        val a = axisMax()
        val startFrac = (rangeMin / a).coerceIn(0f, 1f)
        val endFrac = (rangeMax / a).coerceIn(0f, 1f)
        if (rangeMax > rangeMin) {
            canvas.drawArc(rect, 180f + 180f * startFrac, 180f * (endFrac - startFrac), false, arcRange)
        }
        val vFrac = (value / a).coerceIn(0f, 1f)
        val angle = Math.toRadians((180f + 180f * vFrac).toDouble())
        val px = cx + radius * Math.cos(angle).toFloat()
        val py = cy + radius * Math.sin(angle).toFloat()
        canvas.drawCircle(px, py, 9f * density, dot)
        canvas.drawCircle(px, py, 9f * density, dotRing)
    }
}
