package com.mersad.gold.ui

import com.mersad.gold.R

import android.os.Bundle
import android.view.Gravity
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.mersad.gold.prices.Endpoints
import com.mersad.gold.prices.PricesRepository
import com.mersad.gold.prices.PricesResult
import com.mersad.gold.prices.Quote
import com.mersad.gold.prices.Snapshot

/**
 * شاشة الأسعار — من ملف الأسعار الموحّد gold.json بس، مفيش قراءة مباشرة من أي مصدر تاني.
 * بتعرض العيارات المدعومة بس (٢٤ · ٢١ · ١٨) والقطع (جنيه · نصف · ربع).
 * لو الملف قال confirmed=false، سبب عدم التأكيد بيتعرض بالحرف زي ما هو.
 * لو آخر تحديث أقدم من ١٢ ساعة، الشاشة بتقول إن الأرقام مش سعر اللحظة.
 */
class PricesActivity : BaseActivity() {

    private lateinit var body: LinearLayout
    private var loading = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        body = scrollRoot()
        addTitle(body, "أسعار الذهب في مصر")
        load()
    }

    private fun load() {
        if (loading) return
        loading = true
        val cached = PricesRepository(this).cached()
        body.removeAllViews()
        addTitle(body, "أسعار الذهب في مصر")
        if (cached != null) {
            render(PricesResult(cached, emptyList(), emptyList(), null, fromCache = true), partial = true)
        }
        val hint = TextView(this)
        hint.text = if (cached == null) "بنحمّل الأسعار…" else "بنحدّث الأسعار…"
        hint.textSize = 13f
        hint.setTextColor(col(R.color.gold_dark))
        body.addView(hint)

        Thread {
            val result = PricesRepository(this).load()
            runOnUiThread {
                loading = false
                body.removeAllViews()
                addTitle(body, "أسعار الذهب في مصر")
                render(result, partial = false)
            }
        }.start()
    }

    private fun render(result: PricesResult, partial: Boolean) {
        val snap = result.snapshot
        if (snap == null) {
            val c = addCard(body, "الأسعار مش متاحة دلوقتي")
            addParagraph(c, "السبب: " + (result.error ?: "المصدر مش رادّ"))
            addParagraph(c, "مفيش رقم بديل بيتعرض ومفيش رقم محسوب. لما الملف يرجع، الأسعار هتظهر لوحدها.")
            addButton(body, "تحديث") { load() }
            return
        }

        goldSection(snap)
        statusLine(snap, result)

        // أقدم من ١٢ ساعة = مش سعر اللحظة
        if (snap.isStale) {
            val w = addCard(body, "الأرقام مش سعر اللحظة")
            addParagraph(w, "آخر تحديث في الملف: " + (com.mersad.gold.util.DateText.any(snap.updatedAt).ifBlank { "غير معروف" }) +
                " — أقدم من ١٢ ساعة. اللي تحت هو آخر أرقام منشورة، مش سعر دلوقتي.", col(R.color.danger))
        }
        // confirmed=false: السبب زي ما الملف كتبه بالحرف
        if (!snap.confirmed) {
            val u = addCard(body, "الأرقام غير مؤكدة من مصدرين")
            addParagraph(u, snap.unconfirmedReason ?: "الملف بيقول إن الأرقام مش مؤكدة، ومكتبش السبب.", col(R.color.warn_text))
        }
        if (partial) {
            addParagraph(body, "دي آخر قراءة محفوظة على الجهاز، وبنحدّثها دلوقتي.", col(R.color.warn_text))
        }
        if (result.error != null) {
            addParagraph(body, result.error, col(R.color.warn_text))
        }

        addParagraph(body, "سعر الجرام بالجنيه المصري — بيع / شراء. اللي الملف مش ناشره بيتعرض «—».")
        addParagraph(body, "الأسعار استرشادية ومش نصيحة مالية، ومبتشملش المصنعية.")
        addButton(body, "تحديث") { load() }
        footer(snap)
    }

    /** حالة الأسعار بس — مفيش اسم مصدر ولا لوجو في أعلى الشاشة. */
    private fun statusLine(snap: Snapshot, result: PricesResult) {
        val c = addCard(body)
        val upd = TextView(this)
        upd.text = "آخر تحديث " + (com.mersad.gold.util.DateText.any(snap.updatedAt).ifBlank { "غير مذكور" })
        upd.textSize = 13f
        upd.setTextColor(col(R.color.text_secondary))
        c.addView(upd)

        // الإسناد مع الأرقام: مين أكّد السعر.
        val attr = TextView(this)
        attr.text = snap.attributionLine
        attr.textSize = 12f
        attr.setTextColor(if (snap.confirmed) col(R.color.success) else col(R.color.warn_text))
        c.addView(attr)

        val flag = TextView(this)
        if (!snap.confirmed) {
            flag.text = "غير مؤكد — الأرقام مش من مصدرين"
            flag.setTextColor(col(R.color.warn_text))
        } else {
            flag.text = "مؤكد من مصدرين"
            flag.setTextColor(col(R.color.success))
        }
        flag.textSize = 13f
        c.addView(flag)

        if (result.fromCache) {
            addParagraph(c, "الأسعار دي محفوظة على الجهاز من آخر قراءة ناجحة.", col(R.color.warn_text))
        }
    }

    /** الفوتر: اسم المصدر ولينكه، صغير وتحت خالص — للمصداقية مش للدعاية. */
    private fun footer(snap: Snapshot) {
        addDivider(body)
        val tv = TextView(this)
        tv.text = "المصدر: " + snap.sourceLabel
        tv.textSize = 11f
        tv.setTextColor(col(R.color.text_hint))
        body.addView(tv)

        val link = TextView(this)
        link.text = "افتح ملف الأسعار"
        link.textSize = 11f
        link.setTextColor(col(R.color.text_hint))
        link.setPadding(0, dp(4), 0, 0)
        link.setOnClickListener { openUrl(Endpoints.GOLD_JSON) }
        body.addView(link)
    }

    /** «بيع / شراء» — واللي الملف مش ناشره يبقى «—». */
    private fun quote(q: Quote?): String {
        if (q == null) return "—"
        val sell = q.sell?.let { show(it) } ?: "—"
        val buy = q.buy?.let { show(it) } ?: "—"
        return sell + " / " + buy
    }

    /** كروت العيارات زي التصميم: أيقونة ذهب + العيار + السعر + «جنيه». */
    private fun goldSection(snap: Snapshot) {
        addSection(body, "أسعار العيارات")
        // قرار المالك: ٢٤ · ٢١ · ١٨ بس.
        val cards = listOf(
            Triple("18", "عيار ١٨", R.drawable.ic_karat_coin),
            Triple("21", "عيار ٢١", R.drawable.ic_karat_ring),
            Triple("24", "عيار ٢٤", R.drawable.ic_karat_bar)
        )
        cards.forEach { (key, label, icon) -> karatCard(snap, key, label, icon) }

        val c = addCard(body, "القطع والأونصة")
        val pieces = listOf("pound" to "جنيه ذهب", "half" to "نصف جنيه", "quarter" to "ربع جنيه")
        pieces.forEach { (k, label) ->
            val q = snap.gold[k] ?: snap.gold[k + "_pound"] ?: snap.gold[k + "Pound"]
            addRowSub(c, label, "للقطعة", quote(q))
        }
        val ounce = snap.gold["ounce"]?.usdPerOunce
        if (ounce != null) {
            addDivider(c)
            addRow(c, "الأونصة عالميًا (دولار)", "$" + show(ounce))
            addParagraph(c, "ده سعر عالمي بالدولار — مش سعر الجرام في مصر، ومش داخل في أي حساب فوق.")
        }
        addParagraph(c, "اللي الملف مش ناشره بيتعرض «—». مفيش رقم محسوب ولا مقدّر بدل المنشور.")
    }

    private fun karatCard(snap: Snapshot, key: String, label: String, icon: Int) {
        val card = LinearLayout(this)
        card.orientation = LinearLayout.HORIZONTAL
        card.gravity = Gravity.CENTER_VERTICAL
        card.setBackgroundResource(R.drawable.bg_card)
        card.setPadding(dp(16), dp(14), dp(16), dp(14))

        val texts = LinearLayout(this)
        texts.orientation = LinearLayout.VERTICAL
        val name = TextView(this)
        name.text = label
        name.textSize = 13f
        name.setTextColor(col(R.color.accent_light))
        texts.addView(name)
        val value = TextView(this)
        val quoteText = snap.gold[key]?.sell?.let { show(it) } ?: "—"
        value.text = quoteText
        value.textSize = 26f
        value.setTypeface(null, android.graphics.Typeface.BOLD)
        value.setTextColor(col(R.color.text_primary))
        texts.addView(value)
        val unit = TextView(this)
        val buy = snap.gold[key]?.buy?.let { show(it) }
        unit.text = if (buy != null) "جنيه · شراء $buy" else "جنيه"
        unit.textSize = 11f
        unit.setTextColor(col(R.color.text_secondary))
        texts.addView(unit)
        card.addView(texts, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        val img = ImageView(this)
        img.setImageResource(icon)
        img.contentDescription = label
        card.addView(img, LinearLayout.LayoutParams(dp(46), dp(46)))

        val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        lp.topMargin = dp(8)
        body.addView(card, lp)
    }
}
