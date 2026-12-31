package com.mersad.gold.ui

import com.mersad.gold.R

import android.os.Bundle
import android.text.InputType
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.ArrayAdapter
import com.mersad.gold.prices.PriceStore
import java.math.BigDecimal
import java.math.RoundingMode

/** حاسبة المصنعية: وزن + عيار + مصنعية/جم + رسوم − خصم. كل الأرقام من سعر المصدر المنشور. */
class CalculatorActivity : BaseActivity() {

    private lateinit var body: LinearLayout
    private val karats = listOf("عيار ٢٤" to 24, "عيار ٢١" to 21, "عيار ١٨" to 18)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        body = scrollRoot()
        addTitle(body, "حاسبة الذهب")
        val snap = PriceStore(this).load()
        priceFreshness(body, snap?.fetchedAt)

        val c = addCard(body, "وزن × عيار + مصنعية ورسوم")

        // اختيار العيار شرائح زي التصميم — بدل قائمة منسدلة.
        var selectedKarat = 21
        val chipRow = LinearLayout(this)
        chipRow.orientation = LinearLayout.HORIZONTAL
        val chips = mutableListOf<Button>()
        karats.forEachIndexed { index, (label, karat) ->
            val chip = Button(this)
            chip.text = label
            styleChoice(chip, karat == selectedKarat)
            chip.setOnClickListener {
                selectedKarat = karat
                chips.forEachIndexed { i, b -> styleChoice(b, karats[i].second == karat) }
            }
            chips.add(chip)
            val lp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            if (index > 0) lp.marginStart = dp(8)
            chipRow.addView(chip, lp)
        }
        c.addView(chipRow)

        val weight = field(c, "الوزن بالجرام")
        val wm = field(c, "المصنعية للجرام (جنيه)")
        val fees = field(c, "رسوم أو ضرائب إضافية (جنيه)")
        val discount = field(c, "خصم (جنيه)")
        val out = LinearLayout(this)
        out.orientation = LinearLayout.VERTICAL
        c.addView(out)

        val calcBtn = addButton(c, "احسب التكلفة", primary = true) {
            out.removeAllViews()
            val g = weight.text.toString().toBigDecimalOrNull()
            val karat = selectedKarat
            val price = snap?.gold(karat.toString())
            if (g == null || g.signum() <= 0) {
                addParagraph(out, "اكتب وزن صحيح بالجرام.", col(R.color.danger)); return@addButton
            }
            if (price == null) {
                addParagraph(out, "السعر مش متاح دلوقتي لعيار $karat — مفيش حساب برقم تقديري.", col(R.color.danger))
                addParagraph(out, "افتح شاشة الأسعار عشان السعر يتسجل، وبعدها الحاسبة تشتغل.")
                return@addButton
            }
            val goldValue = g.multiply(price).setScale(2, RoundingMode.HALF_UP)
            val wmVal = (wm.text.toString().toBigDecimalOrNull() ?: BigDecimal.ZERO).multiply(g).setScale(2, RoundingMode.HALF_UP)
            val feesVal = fees.text.toString().toBigDecimalOrNull() ?: BigDecimal.ZERO
            val discVal = discount.text.toString().toBigDecimalOrNull() ?: BigDecimal.ZERO
            val total = goldValue.add(wmVal).add(feesVal).subtract(discVal).setScale(2, RoundingMode.HALF_UP)
            val perGram = total.divide(g, 2, RoundingMode.HALF_UP)
            resultCard(out, total)
            addRow(out, "قيمة الذهب", money(goldValue))
            addRow(out, "المصنعية", money(wmVal))
            addRow(out, "رسوم/ضرائب", money(feesVal))
            if (discVal.signum() > 0) addRow(out, "خصم", money(discVal))
            addRow(out, "الإجمالي", money(total))
            addRow(out, "تكلفة الجرام النهائية", money(perGram))
            addParagraph(out, "سعر الجرام المستخدم: " + money(price) + " (عيار $karat) — من آخر قراءة منشورة، مش سعر اللحظة.")
        }

        calcBtn.backgroundTintList = androidx.core.content.ContextCompat.getColorStateList(this, R.color.accent)
        calcBtn.setTextColor(col(R.color.on_accent))

        if (snap == null) {
            addParagraph(body, "السعر مش متاح دلوقتي: مفيش سعر محفوظ من ملف الأسعار الموحّد على الجهاز. افتح شاشة أسعار الذهب مرة، وبعدها الحاسبة تشتغل.", col(R.color.danger))
        }
    }

    /** كارت النتيجة زي التصميم: رقم كبير بالذهبي وتحته «جنيه». */
    private fun resultCard(parent: LinearLayout, total: BigDecimal) {
        val card = LinearLayout(this)
        card.orientation = LinearLayout.VERTICAL
        card.gravity = android.view.Gravity.CENTER
        card.setBackgroundResource(R.drawable.bg_card)
        card.setPadding(dp(16), dp(16), dp(16), dp(16))

        val cap = android.widget.TextView(this)
        cap.text = "النتيجة التقريبية"
        cap.textSize = 13f
        cap.setTextColor(col(R.color.text_secondary))
        card.addView(cap)

        val value = android.widget.TextView(this)
        value.text = show(total)
        value.textSize = 34f
        value.setTypeface(null, android.graphics.Typeface.BOLD)
        value.setTextColor(col(R.color.gold_text))
        card.addView(value)

        val unit = android.widget.TextView(this)
        unit.text = "جنيه"
        unit.textSize = 12f
        unit.setTextColor(col(R.color.text_secondary))
        card.addView(unit)

        val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        lp.topMargin = dp(10)
        lp.bottomMargin = dp(10)
        parent.addView(card, lp)
    }

    private fun field(parent: LinearLayout, hint: String): EditText {
        val e = EditText(this)
        e.hint = hint
        e.inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        parent.addView(e)
        return e
    }
}
