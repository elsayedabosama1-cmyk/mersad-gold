package com.mersad.gold.alerts

import android.content.Context
import com.mersad.gold.prices.Snapshot
import org.json.JSONArray
import org.json.JSONObject
import java.math.BigDecimal
import java.util.UUID

/**
 * تنبيهات أسعار محفوظة على الجهاز: العيار + الشرط (فوق/تحت) + السعر المستهدف.
 * لما السعر المنشور يعدّي الرقم، بنبعت إشعار محلي مرة واحدة ونعلّم التنبيه «متفعّل».
 */
data class PriceAlert(
    val id: String,
    val karat: Int,
    val above: Boolean,
    val target: BigDecimal,
    val createdAt: Long,
    val triggeredAt: Long? = null
) {
    fun describe(): String = if (above) "إذا وصل عيار $karat إلى ${target.stripTrailingZeros().toPlainString()} جنيه أو أكتر"
    else "إذا انخفض عيار $karat إلى ${target.stripTrailingZeros().toPlainString()} جنيه أو أقل"

    fun statusLabel(): String = if (triggeredAt != null) "متفعّل" else "جديد"
}

class AlertStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences("price_alerts", Context.MODE_PRIVATE)

    fun all(): List<PriceAlert> {
        val raw = prefs.getString(KEY, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                PriceAlert(
                    id = o.optString("id", UUID.randomUUID().toString()),
                    karat = o.optInt("karat", 21),
                    above = o.optBoolean("above", true),
                    target = BigDecimal(o.optString("target", "0")),
                    createdAt = o.optLong("createdAt", 0L),
                    triggeredAt = if (o.has("triggeredAt")) o.optLong("triggeredAt") else null
                )
            }
        }.getOrDefault(emptyList())
    }

    fun save(list: List<PriceAlert>) {
        val arr = JSONArray()
        list.forEach { a ->
            arr.put(
                JSONObject().apply {
                    put("id", a.id)
                    put("karat", a.karat)
                    put("above", a.above)
                    put("target", a.target.toPlainString())
                    put("createdAt", a.createdAt)
                    a.triggeredAt?.let { put("triggeredAt", it) }
                }
            )
        }
        prefs.edit().putString(KEY, arr.toString()).apply()
    }

    fun add(alert: PriceAlert) = save(all() + alert)

    fun remove(id: String) = save(all().filterNot { it.id == id })

    fun reset(id: String) = save(all().map { if (it.id == id) it.copy(triggeredAt = null) else it })

    /**
     * يقارن التنبيهات بسعر العيار المنشور، ويرجّع اللي لسه ما اتنبهش وعدّى الرقم.
     * مفيش تخمين: لو العيار مش موجود في الملف، التنبيه مايتفعّلش.
     */
    fun dueAlerts(snapshot: Snapshot?): List<PriceAlert> {
        val snap = snapshot ?: return emptyList()
        return all().filter { it.triggeredAt == null }.filter { alert ->
            val price: BigDecimal? = snap.gold[alert.karat.toString()]?.sell
            if (price == null) false
            else if (alert.above) price >= alert.target else price <= alert.target
        }
    }

    fun markTriggered(ids: Collection<String>, at: Long = System.currentTimeMillis()) {
        if (ids.isEmpty()) return
        save(all().map { if (it.id in ids) it.copy(triggeredAt = at) else it })
    }

    private companion object {
        const val KEY = "list"
    }
}
