package com.mersad.gold.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.mersad.gold.R
import java.math.BigDecimal

/**
 * رسم اتجاه السعر من النقط المسجّلة فعلًا (PriceHistory) — مفيش أي نقطة مُختلقة.
 * لو أقل من نقطتين، بيكتب إن الرسم محتاج قراءتين.
 */
class TrendChart @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private var prices: List<BigDecimal> = emptyList()

    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(2.5f)
        color = ContextCompat.getColor(context, R.color.accent_light)
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = ContextCompat.getColor(context, R.color.accent_light)
    }
    private val empty = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.text_muted)
        textSize = dp(12f)
        textAlign = Paint.Align.CENTER
    }

    private fun dp(v: Float) = v * resources.displayMetrics.density

    fun setPoints(values: List<BigDecimal>) {
        prices = values
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        if (prices.size < 2) {
            canvas.drawText("اتجاه السعر: محتاج قراءتين على الأقل", w / 2f, h / 2f, empty)
            return
        }

        val pad = dp(10f)
        val min = prices.minOf { it.toDouble() }
        val max = prices.maxOf { it.toDouble() }
        val span = (max - min).takeIf { it > 0.0 } ?: 1.0

        val pts = prices.mapIndexed { i, value ->
            val x = pad + (w - 2 * pad) * i / (prices.size - 1).toFloat()
            val y = (h - pad) - ((value.toDouble() - min) / span * (h - 2 * pad)).toFloat()
            x to y
        }

        val path = Path()
        val area = Path()
        pts.forEachIndexed { i, (x, y) ->
            if (i == 0) {
                path.moveTo(x, y)
                area.moveTo(x, h)
                area.lineTo(x, y)
            } else {
                path.lineTo(x, y)
                area.lineTo(x, y)
            }
        }
        area.lineTo(pts.last().first, h)
        area.close()

        fill.shader = LinearGradient(
            0f, 0f, 0f, h,
            intArrayOf(withAlpha(ContextCompat.getColor(context, R.color.accent_light), 90), Color.TRANSPARENT),
            null,
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(area, fill)
        canvas.drawPath(path, line)

        pts.forEach { (x, y) -> canvas.drawCircle(x, y, dp(3f), dot) }
    }

    private fun withAlpha(color: Int, alpha: Int): Int =
        Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color))
}
