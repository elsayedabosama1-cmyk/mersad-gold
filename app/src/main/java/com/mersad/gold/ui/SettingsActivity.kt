package com.mersad.gold.ui

import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.mersad.gold.R
import com.mersad.gold.prices.PriceStore

/**
 * الإعدادات زي التصميم: صفوف بأيقونات — العيار الافتراضي، التنبيهات، المصدر، التحديث، حول التطبيق.
 * كل صف بيعرض القيمة الحقيقية من الجهاز، مفيش خيار شكله شغال ومش بينفّذ حاجة.
 */
class SettingsActivity : BaseActivity() {

    private lateinit var body: LinearLayout
    private val prefs by lazy { getSharedPreferences("mersad_settings", MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        body = scrollRoot()
        render()
    }

    private fun render() {
        body.removeAllViews()
        addTitle(body, "الإعدادات")

        row(
            icon = R.drawable.ic_karat_ring,
            title = "العيار الافتراضي",
            value = "عيار ${prefs.getInt("default_karat", 21)}",
            onClick = { pickKarat() }
        )
        row(
            icon = R.drawable.ic_bell,
            title = "التنبيهات",
            value = "افتح التنبيهات وأضف شرط سعر",
            onClick = { startActivity(Intent(this, AlertsActivity::class.java)) }
        )
        val snap = PriceStore(this).load()
        row(
            icon = R.drawable.ic_coins,
            title = "المصدر",
            value = snap?.sourceLabel ?: "ملف الأسعار الموحّد",
            onClick = { startActivity(Intent(this, PricesActivity::class.java)) }
        )
        row(
            icon = R.drawable.ic_stat_update,
            title = "التحديث",
            value = "تلقائي عند فتح التطبيق وعند فتح شاشة الأسعار",
            onClick = null
        )
        row(
            icon = R.drawable.ic_about_us,
            title = "حول التطبيق",
            value = "الإصدار والخصوصية",
            onClick = { startActivity(Intent(this, AboutUsActivity::class.java)) }
        )

        addParagraph(
            body,
            "التطبيق بوضع داكن دايمًا — الشكل مصمّم كده، ومفيش وضع فاتح.",
            col(R.color.text_muted)
        )
    }

    private fun pickKarat() {
        val options = arrayOf("عيار ٢٤", "عيار ٢١", "عيار ١٨")
        val values = intArrayOf(24, 21, 18)
        val current = values.indexOf(prefs.getInt("default_karat", 21)).coerceAtLeast(0)
        android.app.AlertDialog.Builder(this)
            .setTitle("العيار الافتراضي")
            .setSingleChoiceItems(options, current) { dialog, which ->
                prefs.edit().putInt("default_karat", values[which]).apply()
                dialog.dismiss()
                render()
            }
            .show()
    }

    private fun row(icon: Int, title: String, value: String, onClick: (() -> Unit)?) {
        val card = LinearLayout(this)
        card.orientation = LinearLayout.HORIZONTAL
        card.gravity = Gravity.CENTER_VERTICAL
        card.setBackgroundResource(R.drawable.bg_card)
        card.setPadding(dp(14), dp(14), dp(14), dp(14))

        val texts = LinearLayout(this)
        texts.orientation = LinearLayout.VERTICAL
        val t = TextView(this)
        t.text = title
        t.textSize = 15f
        t.setTypeface(null, android.graphics.Typeface.BOLD)
        t.setTextColor(col(R.color.text_primary))
        texts.addView(t)
        val v = TextView(this)
        v.text = value
        v.textSize = 12f
        v.setTextColor(col(R.color.text_secondary))
        texts.addView(v)
        card.addView(texts, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        val img = ImageView(this)
        img.setImageResource(icon)
        img.setColorFilter(col(R.color.gold_text))
        img.contentDescription = title
        card.addView(img, LinearLayout.LayoutParams(dp(26), dp(26)))

        if (onClick != null) {
            card.isClickable = true
            card.setOnClickListener { onClick() }
        }

        val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        lp.topMargin = dp(8)
        body.addView(card, lp)
    }
}
