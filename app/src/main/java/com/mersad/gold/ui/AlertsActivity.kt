package com.mersad.gold.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.mersad.gold.R
import com.mersad.gold.alerts.AlertNotifier
import com.mersad.gold.alerts.AlertStore
import com.mersad.gold.alerts.PriceAlert
import com.mersad.gold.prices.PriceStore
import java.math.BigDecimal
import java.util.UUID

/**
 * التنبيهات: شرط سعر لكل عيار (فوق/تحت رقم معيّن)، محفوظ على الجهاز.
 * أول ما السعر المنشور يعدّي الرقم بنبعت إشعار محلي مرة واحدة، والتنبيه يتحوّل «متفعّل».
 */
class AlertsActivity : BaseActivity() {

    private lateinit var body: LinearLayout
    private lateinit var store: AlertStore
    private var formOpen = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = AlertStore(this)
        body = scrollRoot()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 91)
        }
        render()
    }

    override fun onResume() {
        super.onResume()
        checkDue()
        render()
    }

    private fun checkDue() {
        val snapshot = PriceStore(this).load()
        val due = store.dueAlerts(snapshot)
        due.forEach { alert ->
            val price = snapshot?.gold?.get(alert.karat.toString())?.sell
            AlertNotifier.notify(this, alert, price?.stripTrailingZeros()?.toPlainString() ?: "—")
        }
        store.markTriggered(due.map { it.id })
    }

    private fun render() {
        body.removeAllViews()
        addTitle(body, "التنبيهات")
        addParagraph(body, "بنبعتلك إشعار لما سعر العيار يوصل الرقم اللي تكتبه. الأسعار من الملف المنشور، ومفيش أي إشعار من غير شرط.", col(R.color.text_secondary))

        val alerts = store.all()
        if (alerts.isEmpty()) {
            val card = addCard(body)
            val empty = TextView(this)
            empty.text = "مفيش تنبيهات لسه. اضغط «إضافة تنبيه» واكتب الرقم اللي يهمك."
            empty.textSize = 14f
            empty.setTextColor(col(R.color.text_secondary))
            card.addView(empty)
        } else {
            alerts.forEach { alert -> alertRow(alert) }
        }

        if (formOpen) form(body)

        addButton(body, if (formOpen) "إلغاء" else "＋ إضافة تنبيه", primary = !formOpen) {
            formOpen = !formOpen
            render()
        }
    }

    private fun alertRow(alert: PriceAlert) {
        val card = addCard(body)
        val head = LinearLayout(this)
        head.orientation = LinearLayout.HORIZONTAL
        head.gravity = Gravity.CENTER_VERTICAL
        val status = TextView(this)
        status.text = alert.statusLabel()
        status.textSize = 12f
        status.setTypeface(null, android.graphics.Typeface.BOLD)
        status.setTextColor(col(if (alert.triggeredAt != null) R.color.state_ok else R.color.gold_text))
        head.addView(status, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        val karatLabel = TextView(this)
        karatLabel.text = "عيار ${alert.karat}"
        karatLabel.textSize = 13f
        karatLabel.gravity = Gravity.END
        karatLabel.setTextColor(col(R.color.text_secondary))
        head.addView(karatLabel)
        card.addView(head)

        val title = TextView(this)
        title.text = alert.describe()
        title.textSize = 15f
        title.setPadding(0, dp(6), 0, 0)
        title.setTextColor(col(R.color.text_primary))
        card.addView(title)

        val actions = LinearLayout(this)
        actions.orientation = LinearLayout.HORIZONTAL
        val delete = TextView(this)
        delete.text = "حذف"
        delete.textSize = 13f
        delete.setTextColor(col(R.color.state_danger))
        delete.setPadding(0, dp(10), dp(16), 0)
        delete.setOnClickListener { store.remove(alert.id); render() }
        actions.addView(delete)
        if (alert.triggeredAt != null) {
            val again = TextView(this)
            again.text = "إعادة التنشيط"
            again.textSize = 13f
            again.setTextColor(col(R.color.accent_light))
            again.setPadding(0, dp(10), 0, 0)
            again.setOnClickListener { store.reset(alert.id); render() }
            actions.addView(again)
        }
        card.addView(actions)
    }

    private fun form(parent: LinearLayout) {
        val card = addCard(parent, "تنبيه جديد")
        val karatSpinner = Spinner(this)
        karatSpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, listOf("عيار ٢٤", "عيار ٢١", "عيار ١٨"))
        karatSpinner.setSelection(1)
        card.addView(karatSpinner)

        val dirSpinner = Spinner(this)
        dirSpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, listOf("لما يوصل أو يزيد", "لما ينزل أو يقل"))
        card.addView(dirSpinner)

        val target = EditText(this)
        target.hint = "السعر بالجنيه"
        target.inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        card.addView(target)

        addButton(card, "حفظ التنبيه", primary = true) {
            val karats = listOf(24, 21, 18)
            val value = target.text?.toString()?.trim()?.toBigDecimalOrNull()
            if (value == null || value <= BigDecimal.ZERO) {
                target.error = "اكتب سعرًا صحيحًا"
                return@addButton
            }
            store.add(
                PriceAlert(
                    id = UUID.randomUUID().toString(),
                    karat = karats[karatSpinner.selectedItemPosition],
                    above = dirSpinner.selectedItemPosition == 0,
                    target = value,
                    createdAt = System.currentTimeMillis()
                )
            )
            formOpen = false
            render()
        }
    }
}
