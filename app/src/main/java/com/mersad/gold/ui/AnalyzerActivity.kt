package com.mersad.gold.ui

import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.mersad.gold.R
import com.mersad.gold.analyzer.InvoiceAnalyzer
import com.mersad.gold.prices.PriceStore
import com.mersad.gold.prices.PricesRepository
import com.mersad.gold.prices.Snapshot
import com.mersad.gold.util.DateText
import java.math.BigDecimal

/**
 * الشاشة الأولى في 3.6.0: المحلل نفسه.
 *
 * الترتيب اتقلب: قبل كده التطبيق كان بيفتح على الأسعار وفيه زرار «حلّل فاتورتك»؛
 * دلوقتي بيفتح على ورقة التحليل، وسعر الجرام بيتعبّى لوحده من ملف الأسعار،
 * فالمستخدم بيكتب الوزن والمصنعية بس، والحكم بيظهر وهو بيكتب.
 */
class AnalyzerActivity : BaseActivity() {

    private lateinit var body: LinearLayout
    private var snap: Snapshot? = null
    // 18 هو العيار الوحيد اللي عنده نطاق سوق منشور في التطبيق (karat18-range.json)،
    // فالشاشة بتفتح عليه عشان الحكم يبقى حقيقي من أول نظرة.
    private var karat = 18
    private var kind: InvoiceAnalyzer.Kind = InvoiceAnalyzer.Kind.WORKED
    private var kindName = "مشغول"

    private lateinit var karatRow: LinearLayout
    private lateinit var kindRow: LinearLayout
    private lateinit var weightField: EditText
    private lateinit var workField: EditText
    private lateinit var priceValue: TextView
    private lateinit var verdictCard: LinearLayout
    private lateinit var verdictTitle: TextView
    private lateinit var verdictDetail: TextView
    private lateinit var verdictBar: VerdictBar

    private val karats = listOf(24, 21, 18)
    private val kinds = listOf(
        Triple("مشغول", "خاتم · سلسلة · مشغول", InvoiceAnalyzer.Kind.WORKED),
        Triple("سبيكة", "سبائك الذهب", InvoiceAnalyzer.Kind.BAR),
        Triple("جنيه", "جنيه ذهب", InvoiceAnalyzer.Kind.COIN)
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        body = scrollRoot()
        snap = runCatching { PriceStore(this).load() }.getOrNull()
        render()
        refreshPrices()
    }

    override fun onResume() {
        super.onResume()
        recompute()
    }

    // ————— الهيدر —————

    private fun header() {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        val right = LinearLayout(this)
        right.orientation = LinearLayout.HORIZONTAL
        right.gravity = Gravity.CENTER_VERTICAL
        val logo = ImageView(this)
        logo.setImageResource(R.drawable.ic_eye_gold)
        logo.contentDescription = "مرصد الذهب"
        val lpLogo = LinearLayout.LayoutParams(dp(34), dp(34))
        lpLogo.marginEnd = dp(9)
        right.addView(logo, lpLogo)
        val titles = LinearLayout(this)
        titles.orientation = LinearLayout.VERTICAL
        val name = TextView(this)
        name.text = "مرصد الذهب"
        name.textSize = 16f
        name.setTypeface(null, Typeface.BOLD)
        name.setTextColor(col(R.color.text_primary))
        titles.addView(name)
        val tag = TextView(this)
        tag.text = "محلل مصنعيات الذهب"
        tag.textSize = 11f
        tag.setTextColor(col(R.color.text_secondary))
        titles.addView(tag)
        right.addView(titles)
        row.addView(right, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        val chip = TextView(this)
        val s = snap
        chip.text = if (s == null) "بيحدّث…" else "الأسعار " + DateText.time(s.updatedAt)
        chip.textSize = 10.5f
        chip.setTextColor(if (s?.isStale == true) col(R.color.danger) else col(R.color.text_secondary))
        chip.setBackgroundResource(R.drawable.bg_card)
        chip.setPadding(dp(9), dp(5), dp(9), dp(5))
        row.addView(chip)
        body.addView(row)
    }

    private fun headline() {
        val title = TextView(this)
        title.text = "فاتورتك عادلة؟"
        title.textSize = 30f
        title.setTypeface(null, Typeface.BOLD)
        title.setTextColor(col(R.color.gold_100))
        title.gravity = Gravity.CENTER
        val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        lp.topMargin = dp(16)
        body.addView(title, lp)

        val sub = TextView(this)
        sub.text = "اكتب الوزن والمصنعية اللي التاجر طالبها، والتطبيق يقولك نطاق السوق العادل في ثانية."
        sub.textSize = 12.5f
        sub.setTextColor(col(R.color.text_secondary))
        sub.gravity = Gravity.CENTER
        sub.setLineSpacing(0f, 1.6f)
        sub.setPadding(dp(8), dp(6), dp(8), dp(4))
        body.addView(sub)
    }

    // ————— الورقة —————

    private fun sheet() {
        val card = addCard(body)

        val karatLabel = TextView(this)
        karatLabel.text = "العيار"
        karatLabel.textSize = 11f
        karatLabel.setTextColor(col(R.color.text_secondary))
        card.addView(karatLabel)

        karatRow = LinearLayout(this)
        karatRow.orientation = LinearLayout.HORIZONTAL
        card.addView(karatRow)
        paintKarats()

        val kindLabel = TextView(this)
        kindLabel.text = "نوع القطعة"
        kindLabel.textSize = 11f
        kindLabel.setTextColor(col(R.color.text_secondary))
        kindLabel.setPadding(0, dp(12), 0, 0)
        card.addView(kindLabel)

        kindRow = LinearLayout(this)
        kindRow.orientation = LinearLayout.HORIZONTAL
        card.addView(kindRow)
        paintKinds()

        weightField = numberField("الوزن الصافي بالجرام")
        card.addView(labeled("الوزن الصافي", weightField))

        val priceBlock = LinearLayout(this)
        priceBlock.orientation = LinearLayout.HORIZONTAL
        priceBlock.gravity = Gravity.CENTER_VERTICAL
        val priceLabels = LinearLayout(this)
        priceLabels.orientation = LinearLayout.VERTICAL
        val pl = TextView(this)
        pl.text = "سعر الجرام"
        pl.textSize = 11f
        pl.setTextColor(col(R.color.text_secondary))
        priceLabels.addView(pl)
        priceValue = TextView(this)
        priceValue.text = "—"
        priceValue.textSize = 22f
        priceValue.setTypeface(null, Typeface.BOLD)
        priceValue.setTextColor(col(R.color.gold_100))
        priceLabels.addView(priceValue)
        priceBlock.addView(priceLabels, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        val auto = TextView(this)
        auto.text = "تلقائي"
        auto.textSize = 10.5f
        auto.setTextColor(col(R.color.text_secondary))
        auto.setBackgroundResource(R.drawable.bg_chip_price)
        auto.setPadding(dp(9), dp(4), dp(9), dp(4))
        priceBlock.addView(auto)
        val lpPrice = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        lpPrice.topMargin = dp(12)
        card.addView(priceBlock, lpPrice)

        workField = numberField("المصنعية بالجنيه للجرام")
        card.addView(labeled("المصنعية المطلوبة (ج/جم)", workField))
    }

    private fun paintKarats() {
        karatRow.removeAllViews()
        karats.forEachIndexed { i, k ->
            val b = Button(this)
            b.text = k.toString()
            b.textSize = 15f
            b.isAllCaps = false
            styleChoice(b, k == karat)
            b.setOnClickListener { karat = k; paintKarats(); refreshPriceLine(); recompute() }
            val lp = LinearLayout.LayoutParams(0, dp(46), 1f)
            if (i > 0) lp.marginStart = dp(7)
            karatRow.addView(b, lp)
        }
    }

    private fun paintKinds() {
        kindRow.removeAllViews()
        kinds.forEachIndexed { i, (label, _, k) ->
            val b = Button(this)
            b.text = label
            b.textSize = 14f
            b.isAllCaps = false
            styleChoice(b, k == kind)
            b.setOnClickListener {
                kind = k
                kindName = label
                paintKinds()
                recompute()
            }
            val lp = LinearLayout.LayoutParams(0, dp(46), 1f)
            if (i > 0) lp.marginStart = dp(7)
            kindRow.addView(b, lp)
        }
    }

    private fun numberField(hintText: String): EditText {
        val e = EditText(this)
        e.hint = hintText
        e.inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        e.textSize = 20f
        e.setTextColor(col(R.color.text_primary))
        e.setHintTextColor(col(R.color.text_tertiary))
        e.setBackgroundResource(R.drawable.bg_card)
        e.setPadding(dp(12), dp(12), dp(12), dp(12))
        e.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) { recompute() }
        })
        return e
    }

    private fun labeled(label: String, view: android.view.View): LinearLayout {
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        val t = TextView(this)
        t.text = label
        t.textSize = 11f
        t.setTextColor(col(R.color.text_secondary))
        t.setPadding(0, dp(12), 0, dp(5))
        box.addView(t)
        box.addView(view, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(56)))
        return box
    }

    // ————— الحكم الفوري —————

    private fun verdictCard() {
        verdictCard = LinearLayout(this)
        verdictCard.orientation = LinearLayout.VERTICAL
        verdictCard.setBackgroundResource(R.drawable.bg_hero)
        verdictCard.setPadding(dp(16), dp(14), dp(16), dp(14))
        val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        lp.topMargin = dp(14)
        body.addView(verdictCard, lp)

        val head = TextView(this)
        head.text = "حكم فوري"
        head.textSize = 11f
        head.setTextColor(col(R.color.text_secondary))
        verdictCard.addView(head)

        verdictTitle = TextView(this)
        verdictTitle.text = "اكتب الوزن والمصنعية"
        verdictTitle.textSize = 20f
        verdictTitle.setTypeface(null, Typeface.BOLD)
        verdictTitle.setTextColor(col(R.color.gold_100))
        verdictTitle.setPadding(0, dp(4), 0, dp(2))
        verdictCard.addView(verdictTitle)

        verdictBar = VerdictBar(this)
        val lpBar = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(34))
        lpBar.topMargin = dp(10)
        verdictCard.addView(verdictBar, lpBar)

        verdictDetail = TextView(this)
        verdictDetail.text = "نطاق السوق العادل بيتحدد من العيار ونوع القطعة."
        verdictDetail.textSize = 11.5f
        verdictDetail.setTextColor(col(R.color.text_tertiary))
        verdictDetail.setLineSpacing(0f, 1.5f)
        verdictDetail.setPadding(0, dp(8), 0, 0)
        verdictCard.addView(verdictDetail)
    }

    private fun parseNum(s: String): BigDecimal? =
        runCatching { com.mersad.gold.ocr.ArabicNumbers.value(s) }.getOrNull()

    private fun computeResult(): InvoiceAnalyzer.ItemResult? {
        val gram = snap?.gold(karat.toString()) ?: return null
        val w = parseNum(weightField.text.toString()) ?: return null
        val man = parseNum(workField.text.toString()) ?: return null
        if (w <= BigDecimal.ZERO || man < BigDecimal.ZERO) return null
        val item = InvoiceAnalyzer.ItemInput(
            name = kindName,
            kind = kind,
            karat = karat,
            grossGrams = w,
            gramPrice = gram,
            workmanshipPerGram = man
        )
        return runCatching { InvoiceAnalyzer.analyzeItem(this, item, InvoiceAnalyzer.Mode.BUY) }.getOrNull()
    }

    private fun refreshPriceLine() {
        val gram = snap?.gold(karat.toString())
        priceValue.text = if (gram == null) "—" else show(gram) + " ج/جم"
    }

    private fun recompute() {
        if (!::verdictTitle.isInitialized) return
        refreshPriceLine()
        val man = parseNum(workField.text.toString())
        val r = computeResult()
        if (r == null || man == null) {
            verdictTitle.text = "اكتب الوزن والمصنعية"
            verdictTitle.setTextColor(col(R.color.gold_100))
            verdictBar.rangeMin = 0f
            verdictBar.rangeMax = 0f
            verdictBar.value = 0f
            verdictBar.invalidate()
            verdictDetail.text = "نطاق السوق العادل بيتحدد من العيار ونوع القطعة."
            return
        }
        val min = r.rangeMin
        val max = r.rangeMax
        verdictBar.rangeMin = min?.toFloat() ?: 0f
        verdictBar.rangeMax = max?.toFloat() ?: 0f
        verdictBar.value = man.toFloat()
        verdictBar.invalidate()

        val v = r.rangeVerdict
        when (v) {
            InvoiceAnalyzer.RangeVerdict.ABOVE -> {
                verdictTitle.setTextColor(col(R.color.state_warn))
                verdictTitle.text = "أعلى من النطاق بـ " + show(man - (max ?: man)) + " ج/جم"
            }
            InvoiceAnalyzer.RangeVerdict.BELOW -> {
                verdictTitle.setTextColor(col(R.color.state_ok))
                verdictTitle.text = "أقل من النطاق بـ " + show((min ?: man) - man) + " ج/جم"
            }
            InvoiceAnalyzer.RangeVerdict.IN_RANGE -> {
                verdictTitle.setTextColor(col(R.color.state_ok))
                verdictTitle.text = "داخل النطاق العادل"
            }
            null -> {
                verdictTitle.setTextColor(col(R.color.gold_100))
                verdictTitle.text = "مفيش نطاق منشور للعيار ده"
            }
        }
        verdictDetail.text = "نطاق العيار " + karat + " · " + kindName + ": " +
            (min?.let { show(it) } ?: "—") + " إلى " + (max?.let { show(it) } ?: "—") + " ج/جم"
    }

    // ————— الأزرار —————

    private fun actions() {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(54))
        lp.topMargin = dp(14)
        body.addView(row, lp)

        val judge = Button(this)
        judge.text = "احكم على المصنعية"
        judge.textSize = 16f
        judge.isAllCaps = false
        judge.setTextColor(col(R.color.on_gold))
        judge.setBackgroundResource(R.drawable.bg_button_gold_ripple)
        judge.setOnClickListener { openVerdict() }
        row.addView(judge, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f))

        val cam = Button(this)
        cam.text = "صوّر"
        cam.textSize = 14f
        cam.isAllCaps = false
        cam.setTextColor(col(R.color.gold_100))
        cam.setBackgroundResource(R.drawable.bg_button_outline)
        cam.setOnClickListener { startActivity(Intent(this, CaptureActivity::class.java)) }
        val lpCam = LinearLayout.LayoutParams(dp(92), LinearLayout.LayoutParams.MATCH_PARENT)
        lpCam.marginStart = dp(9)
        row.addView(cam, lpCam)

        val note = TextView(this)
        note.text = "الحكم على المصنعية والسعر، مش على العيار والدمغة. الصورة والتحليل على جهازك."
        note.textSize = 10.5f
        note.setTextColor(col(R.color.text_muted))
        note.gravity = Gravity.CENTER
        note.setPadding(dp(6), dp(9), dp(6), 0)
        body.addView(note)
    }

    private fun lastAnalysis() {
        val record = runCatching {
            com.mersad.gold.data.InvoiceAnalysisRepository(com.mersad.gold.data.AppDatabase.get(this))
                .list(1).firstOrNull()
        }.getOrNull() ?: return
        val card = addCard(body, "آخر تحليل")
        val total = record.total
        addRow(card, "الإجمالي", if (total.isNullOrBlank()) "—" else show(BigDecimal(total)) + " ج.م")
        addParagraph(card, "محفوظ " + DateText.any(record.createdAt), col(R.color.text_tertiary))
        addButton(card, "افتح التحليل") {
            startActivity(Intent(this, HistoryActivity::class.java))
        }
    }

    private fun render() {
        body.removeAllViews()
        header()
        headline()
        sheet()
        verdictCard()
        actions()
        lastAnalysis()
        refreshPriceLine()
        recompute()
    }

    private fun refreshPrices() {
        Thread {
            val result = runCatching { PricesRepository(this).load() }.getOrNull() ?: return@Thread
            val s = result.snapshot ?: return@Thread
            runOnUiThread {
                snap = s
                render()
            }
        }.start()
    }

    private fun openVerdict() {
        val man = parseNum(workField.text.toString())
        val r = computeResult()
        if (r == null || man == null) {
            toastMsg("اكتب الوزن والمصنعية الأول")
            return
        }
        val i = Intent(this, VerdictActivity::class.java)
        i.putExtra("karat", karat.toString())
        i.putExtra("kind", kindName)
        i.putExtra("weight", parseNum(weightField.text.toString())?.toPlainString() ?: "")
        i.putExtra("gramPrice", (snap?.gold(karat.toString()) ?: BigDecimal.ZERO).toPlainString())
        i.putExtra("workPerGram", man.toPlainString())
        i.putExtra("rangeMin", r.rangeMin?.toPlainString() ?: "")
        i.putExtra("rangeMax", r.rangeMax?.toPlainString() ?: "")
        i.putExtra("verdict", r.rangeVerdict?.name ?: "")
        i.putExtra("metalValue", r.metalValue?.toPlainString() ?: "")
        i.putExtra("workTotal", r.workmanship?.toPlainString() ?: "")
        i.putExtra("hallmark", r.hallmark?.toPlainString() ?: "")
        i.putExtra("vat", r.vat?.toPlainString() ?: "")
        i.putExtra("total", r.total?.toPlainString() ?: "")
        startActivity(i)
    }
}
