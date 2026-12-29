package com.mersad.gold.ui

import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import com.mersad.gold.R
import com.mersad.gold.analyzer.InvoiceAnalyzer
import java.math.BigDecimal

/**
 * شاشة النتيجة: حكم واحد بالكلام، مؤشر على نطاق السوق، تفصيل الفاتورة، والفرق بالجنيه.
 * بتستقبل أرقام المحلل من الـIntent — مفيش حساب جديد هنا، نفس نتيجة analyzeItem.
 */
class VerdictActivity : BaseActivity() {

    private lateinit var body: LinearLayout

    private fun dec(key: String): BigDecimal? =
        intent.getStringExtra(key)?.takeIf { it.isNotBlank() }?.let {
            runCatching { BigDecimal(it) }.getOrNull()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        body = scrollRoot()
        render()
    }

    private fun render() {
        val karat = intent.getStringExtra("karat") ?: "—"
        val kind = intent.getStringExtra("kind") ?: "—"
        val weight = dec("weight")
        val gramPrice = dec("gramPrice")
        val workPerGram = dec("workPerGram")
        val rangeMin = dec("rangeMin")
        val rangeMax = dec("rangeMax")
        val metalValue = dec("metalValue")
        val workTotal = dec("workTotal")
        val total = dec("total")
        val verdict = runCatching {
            InvoiceAnalyzer.RangeVerdict.valueOf(intent.getStringExtra("verdict") ?: "")
        }.getOrNull()

        header(karat, kind)

        // — كارت الحكم —
        val hero = LinearLayout(this)
        hero.orientation = LinearLayout.VERTICAL
        hero.gravity = Gravity.CENTER_HORIZONTAL
        hero.setBackgroundResource(R.drawable.bg_hero)
        hero.setPadding(dp(16), dp(16), dp(16), dp(16))
        val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        lp.topMargin = dp(12)
        body.addView(hero, lp)

        val verdictText = TextView(this)
        verdictText.text = when (verdict) {
            InvoiceAnalyzer.RangeVerdict.ABOVE -> "أعلى من السوق"
            InvoiceAnalyzer.RangeVerdict.BELOW -> "أقل من السوق"
            InvoiceAnalyzer.RangeVerdict.IN_RANGE -> "سعر عادل"
            null -> "مفيش نطاق منشور"
        }
        verdictText.textSize = 28f
        verdictText.setTypeface(null, Typeface.BOLD)
        verdictText.setTextColor(
            when (verdict) {
                InvoiceAnalyzer.RangeVerdict.ABOVE -> col(R.color.state_warn)
                InvoiceAnalyzer.RangeVerdict.BELOW, InvoiceAnalyzer.RangeVerdict.IN_RANGE -> col(R.color.state_ok)
                null -> col(R.color.gold_100)
            }
        )
        verdictText.gravity = Gravity.CENTER
        hero.addView(verdictText)

        val gauge = RangeGauge(this)
        gauge.rangeMin = rangeMin?.toFloat() ?: 0f
        gauge.rangeMax = rangeMax?.toFloat() ?: 0f
        gauge.value = workPerGram?.toFloat() ?: 0f
        val lpGauge = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(150))
        lpGauge.topMargin = dp(10)
        hero.addView(gauge, lpGauge)

        val bigNumber = TextView(this)
        bigNumber.text = (workPerGram?.let { show(it) } ?: "—") + " ج/جم"
        bigNumber.textSize = 24f
        bigNumber.setTypeface(null, Typeface.BOLD)
        bigNumber.setTextColor(col(R.color.gold_100))
        bigNumber.gravity = Gravity.CENTER
        hero.addView(bigNumber)

        val rangeLine = TextView(this)
        rangeLine.text = "نطاق العيار " + karat + " · " + kind + ": " +
            (rangeMin?.let { show(it) } ?: "—") + " إلى " + (rangeMax?.let { show(it) } ?: "—") + " ج/جم"
        rangeLine.textSize = 12f
        rangeLine.setTextColor(col(R.color.text_secondary))
        rangeLine.gravity = Gravity.CENTER
        rangeLine.setPadding(0, dp(6), 0, 0)
        hero.addView(rangeLine)

        // — تفصيل الفاتورة —
        val detail = addCard(body, "تفصيل الفاتورة")
        addRow(detail, "الوزن الصافي", (weight?.let { show(it) } ?: "—") + " جم")
        addRow(detail, "سعر الجرام", (gramPrice?.let { show(it) } ?: "—") + " ج/جم")
        addRow(detail, "قيمة الذهب", (metalValue?.let { show(it) + " ج.م" } ?: "—"))
        val hallmark = dec("hallmark")
        val vat = dec("vat")
        val pct = if (workTotal != null && metalValue != null && metalValue.signum() > 0)
            workTotal.multiply(BigDecimal(100)).divide(metalValue, 1, java.math.RoundingMode.HALF_UP) else null
        addRow(detail, "المصنعية", (workTotal?.let { show(it) + " ج.م" } ?: "—"))
        addRow(detail, "نسبة المصنعية", if (pct != null) "$pct٪" else "—", col(R.color.gold_100))
        if (hallmark != null) addRow(detail, "الدمغة", show(hallmark) + " ج.م")
        if (vat != null) addRow(detail, "الضريبة", show(vat) + " ج.م")
        addDivider(detail)
        addRow(detail, "الإجمالي العادل", (total?.let { show(it) + " ج.م" } ?: "—"), col(R.color.gold_100))

        // — الفرق اللي تفاصل عليه —
        val diff = if (workPerGram != null && weight != null) {
            when (verdict) {
                InvoiceAnalyzer.RangeVerdict.ABOVE -> {
                    val over = workPerGram - (rangeMax ?: workPerGram)
                    weight.multiply(over)
                }
                InvoiceAnalyzer.RangeVerdict.BELOW -> {
                    val under = (rangeMin ?: workPerGram) - workPerGram
                    weight.multiply(under).negate()
                }
                else -> null
            }
        } else null
        if (diff != null && diff.signum() != 0 && workPerGram != null) {
            val man = workPerGram
            val over = diff.signum() > 0
            // الكلام بيقول الفرق بالجنيه وبالاتجاه: زيادة المستخدم دفعها، ولا فرق ناقص.
            val card = addCard(body, if (over) "زيادة على النطاق" else "أقل من النطاق")
            val perGram = if (over) man - (rangeMax ?: man) else (rangeMin ?: man) - man
            val sentence = if (over)
                "المصنعية اللي طالبها أعلى من أعلى حد في النطاق بـ " + show(perGram) +
                    " ج/جم — يعني " + show(diff) + " ج.م زيادة على الفاتورة دي، وتقدر تفاصل عليها."
            else
                "المصنعية اللي طالبها أقل من أقل حد في النطاق بـ " + show(perGram) +
                    " ج/جم — يعني " + show(diff.abs()) + " ج.م أقل، بس راجع إن كان فيه حاجة ناقصة (دمغة أو ضريبة)."
            addParagraph(card, sentence, if (over) col(R.color.state_warn) else col(R.color.state_ok))
        }

        // — أزرار —
        addButton(body, "حلّل فاتورة تانية", primary = true, gradient = true) { finish() }
        addButton(body, "محفظتي") { startActivity(Intent(this, WalletActivity::class.java)) }
        addButton(body, "الأسعار") { startActivity(Intent(this, PricesActivity::class.java)) }

        val note = TextView(this)
        note.text = "الحكم على المصنعية والسعر المنشور، مش على العيار ولا الدمغة. الأرقام من ملف الأسعار الموحّد."
        note.textSize = 10.5f
        note.setTextColor(col(R.color.text_muted))
        note.gravity = Gravity.CENTER
        note.setPadding(dp(6), dp(12), dp(6), 0)
        body.addView(note)
    }

    private fun header(karat: String, kind: String) {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        val back = TextView(this)
        back.text = "→"
        back.textSize = 22f
        back.setTextColor(col(R.color.text_secondary))
        back.setPadding(0, 0, dp(12), 0)
        back.setOnClickListener { finish() }
        row.addView(back)
        val titles = LinearLayout(this)
        titles.orientation = LinearLayout.VERTICAL
        val t = TextView(this)
        t.text = "نتيجة التحليل"
        t.textSize = 18f
        t.setTypeface(null, Typeface.BOLD)
        t.setTextColor(col(R.color.text_primary))
        titles.addView(t)
        val s = TextView(this)
        s.text = "عيار " + karat + " · " + kind
        s.textSize = 11f
        s.setTextColor(col(R.color.text_secondary))
        titles.addView(s)
        row.addView(titles, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        body.addView(row)
    }
}
