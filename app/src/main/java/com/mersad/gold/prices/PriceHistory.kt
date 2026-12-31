package com.mersad.gold.prices

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.math.BigDecimal

/**
 * سجل أسعار محلي صغير: بنسجّل نقطة عند كل تحميل ناجح من الملف المنشور.
 * الرسم البياني بيرسم من النقط الحقيقية دي بس — مفيش أي رقم مُقدَّر أو مُولَّد.
 */
class PriceHistory(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences("mersad_price_history", Context.MODE_PRIVATE)

    data class Point(val at: Long, val price21: BigDecimal?, val price24: BigDecimal?)

    fun points(): List<Point> {
        val raw = prefs.getString(KEY, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                Point(
                    at = o.optLong("t", 0L),
                    price21 = o.optString("p21", "").toBigDecimalOrNull(),
                    price24 = o.optString("p24", "").toBigDecimalOrNull()
                )
            }
        }.getOrDefault(emptyList())
    }

    /** بيضيف نقطة لو الرقم اتغير أو عدّى ساعة على آخر نقطة — عشان السجل مايتضخمش. */
    fun record(snapshot: Snapshot) {
        val p21 = snapshot.gold["21"]?.sell
        val p24 = snapshot.gold["24"]?.sell
        if (p21 == null && p24 == null) return
        val list = points().toMutableList()
        val last = list.lastOrNull()
        val now = System.currentTimeMillis()
        val changed = last == null || last.price21 != p21 || last.price24 != p24
        val old = last == null || now - last.at > 3600_000L
        if (!changed && !old) return
        list.add(Point(now, p21, p24))
        while (list.size > MAX) list.removeAt(0)
        val arr = JSONArray()
        list.forEach { p ->
            arr.put(
                JSONObject().apply {
                    put("t", p.at)
                    p.price21?.let { put("p21", it.toPlainString()) }
                    p.price24?.let { put("p24", it.toPlainString()) }
                }
            )
        }
        prefs.edit().putString(KEY, arr.toString()).apply()
    }

    /** التغير بين آخر نقطتين حقيقيتين — لو مفيش نقطتين، مفيش رقم. */
    fun change(karat: Int): BigDecimal? {
        val list = points()
        if (list.size < 2) return null
        val prev = list[list.size - 2]
        val last = list.last()
        val a = if (karat == 24) prev.price24 else prev.price21
        val b = if (karat == 24) last.price24 else last.price21
        if (a == null || b == null) return null
        return b - a
    }

    private companion object {
        const val KEY = "points"
        const val MAX = 40
    }
}
