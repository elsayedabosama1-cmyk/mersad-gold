package com.mersad.gold

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import androidx.test.core.app.ApplicationProvider
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

/**
 * لقطات 3.6.0: شاشة المحلل (اللي بقت الأولى) وشاشة النتيجة.
 * نفس الـtheme ونفس أرقام gold.json المنشورة — الصور دي بتتحط في التقرير.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h640dp-480dpi")
class AnalyzerShotsTest {

    private val outDir = File(System.getProperty("shot.dir") ?: "/tmp/analyzer-shots")

    private fun seedPrices() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val prefs = ctx.getSharedPreferences("mersad_prices_v1", Context.MODE_PRIVATE)
        val snap = """
            {"origin":"goldjson","updatedAt":"2026-12-28T19:36:00+02:00","fetchedAt":1798472160000,
             "priceSource":"bullion-live","confirmed":true,"confirmedBy":"gramaty",
             "gold":{
               "24":{"sell":"6400","buy":"6400","label":"عيار 24"},
               "21":{"sell":"5600","buy":"5600","label":"عيار 21"},
               "18":{"sell":"4800","buy":"4800","label":"عيار 18"},
               "pound":{"sell":"44800","buy":"44800","label":"جنيه ذهب"},
               "ounce":{"label":"الأونصة (دولار)","usdOz":"3589.19"}},
             "silver":{"999":{"sell":"77","label":"فضة ٩٩٩","estimate":false},
                       "925":{"sell":"71.3","label":"فضة ٩٢٥","estimate":false}}}
        """.trimIndent()
        prefs.edit().putString("snap", snap).putLong("last_fetch", 1798472160000L).commit()
    }

    private fun <T : View> collect(root: View, cls: Class<T>): List<T> {
        val out = ArrayList<T>()
        fun walk(v: View) {
            if (cls.isInstance(v)) out.add(cls.cast(v)!!)
            if (v is ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i))
        }
        walk(root)
        return out
    }

    private fun shot(activity: Activity, name: String) {
        val dm = activity.resources.displayMetrics
        val w = dm.widthPixels
        val h = dm.heightPixels
        val decor: View = activity.window.decorView
        decor.measure(
            View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY)
        )
        decor.layout(0, 0, w, h)
        shadowOf(Looper.getMainLooper()).idle()
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        decor.draw(Canvas(bmp))
        outDir.mkdirs()
        FileOutputStream(File(outDir, "$name.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        println("SHOT $name ${w}x${h}")
    }

    private fun scrollToBottom(a: Activity) {
        val sv = collect(a.window.decorView, android.widget.ScrollView::class.java).firstOrNull() ?: return
        shadowOf(Looper.getMainLooper()).idle()
        sv.scrollTo(0, sv.getChildAt(0).height)
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun analyzerScreen() {
        seedPrices()
        val a = Robolectric.buildActivity(com.mersad.gold.ui.AnalyzerActivity::class.java).setup().get()
        shadowOf(Looper.getMainLooper()).idle()
        val edits = collect(a.window.decorView, EditText::class.java)
        edits.getOrNull(0)?.setText("4")
        edits.getOrNull(1)?.setText("140")
        shadowOf(Looper.getMainLooper()).idle()
        val sv = collect(a.window.decorView, android.widget.ScrollView::class.java).firstOrNull()
        val dock = collect(a.window.decorView, android.view.ViewGroup::class.java)
            .firstOrNull { it.id == R.id.dockBar }
        println("GEOM decor=${a.window.decorView.height} scroll=${sv?.height} scrollBottom=${sv?.bottom} dockTop=${dock?.let { d -> val loc = IntArray(2); d.getLocationInWindow(loc); loc[1] }} dockH=${dock?.height}")
        shot(a, "01-analyzer")
        scrollToBottom(a)
        shot(a, "01b-analyzer-bottom")
    }

    @Test
    fun verdictScreen() {
        seedPrices()
        val a = Robolectric.buildActivity(com.mersad.gold.ui.AnalyzerActivity::class.java).setup().get()
        shadowOf(Looper.getMainLooper()).idle()
        val edits = collect(a.window.decorView, EditText::class.java)
        edits.getOrNull(0)?.setText("4")
        edits.getOrNull(1)?.setText("140")
        shadowOf(Looper.getMainLooper()).idle()
        // نفس مسار المستخدم: الزرار بيفتح شاشة النتيجة بنفس أرقام المحلل.
        collect(a.window.decorView, android.widget.Button::class.java)
            .firstOrNull { it.text.toString().contains("احكم") }?.performClick()
        shadowOf(Looper.getMainLooper()).idle()
        val next = shadowOf(a).nextStartedActivity
        requireNotNull(next) { "الزرار مفتحش شاشة النتيجة" }
        val v = Robolectric.buildActivity(com.mersad.gold.ui.VerdictActivity::class.java, next).setup().get()
        shadowOf(Looper.getMainLooper()).idle()
        println("VERDICT_INTENT karat=" + next.getStringExtra("karat") +
            " min=" + next.getStringExtra("rangeMin") + " max=" + next.getStringExtra("rangeMax") +
            " verdict=" + next.getStringExtra("verdict"))
        shot(v, "02-verdict")
        scrollToBottom(v)
        shot(v, "02b-verdict-bottom")
    }

    @Test
    fun reviewScreen() {
        seedPrices()
        val i = Intent(ApplicationProvider.getApplicationContext(), com.mersad.gold.ui.ReviewActivity::class.java)
        i.putExtra(com.mersad.gold.ui.CaptureActivity.EXTRA_RAW_TEXT, "خاتم عيار 21 وزن 4.5 جرام مصنعية 700")
        val a = Robolectric.buildActivity(com.mersad.gold.ui.ReviewActivity::class.java, i).setup().get()
        shadowOf(Looper.getMainLooper()).idle()
        // الصنف بيتكتب نص عربي حر — بنحطه زي ما المستخدم بيكتبه.
        (a as? com.mersad.gold.ui.ReviewActivity)?.applyValue("item", "خاتم")
        shadowOf(Looper.getMainLooper()).idle()
        shot(a, "03-review")
    }

    @Test
    fun navyHome() {
        seedPrices()
        val a = Robolectric.buildActivity(com.mersad.gold.ui.HomeActivity::class.java).setup().get()
        shadowOf(Looper.getMainLooper()).idle()
        shot(a, "10-home")
        scrollToBottom(a)
        shot(a, "10b-home-bottom")
    }

    @Test
    fun navyPrices() {
        seedPrices()
        val a = Robolectric.buildActivity(com.mersad.gold.ui.PricesActivity::class.java).setup().get()
        shadowOf(Looper.getMainLooper()).idle()
        shot(a, "11-prices")
        scrollToBottom(a)
        shot(a, "11b-prices-bottom")
    }

    @Test
    fun navyAlerts() {
        seedPrices()
        val a = Robolectric.buildActivity(com.mersad.gold.ui.AlertsActivity::class.java).setup().get()
        shadowOf(Looper.getMainLooper()).idle()
        shot(a, "12-alerts")
        scrollToBottom(a)
        shot(a, "12b-alerts-bottom")
    }

    @Test
    fun navyCalculator() {
        seedPrices()
        val a = Robolectric.buildActivity(com.mersad.gold.ui.CalculatorActivity::class.java).setup().get()
        shadowOf(Looper.getMainLooper()).idle()
        // نفس مسار المستخدم: وزن ومصنعية ثم «احسب» عشان كارت النتيجة يظهر في اللقطة.
        val edits = collect(a.window.decorView, EditText::class.java)
        edits.getOrNull(0)?.setText("10")
        edits.getOrNull(1)?.setText("150")
        shadowOf(Looper.getMainLooper()).idle()
        collect(a.window.decorView, android.widget.Button::class.java)
            .firstOrNull { it.text.toString().contains("احسب") }?.performClick()
        shadowOf(Looper.getMainLooper()).idle()
        shot(a, "13-calculator")
        scrollToBottom(a)
        shot(a, "13b-calculator-bottom")
    }

    @Test
    fun navySettings() {
        seedPrices()
        val a = Robolectric.buildActivity(com.mersad.gold.ui.SettingsActivity::class.java).setup().get()
        shadowOf(Looper.getMainLooper()).idle()
        shot(a, "14-settings")
        scrollToBottom(a)
        shot(a, "14b-settings-bottom")
    }
}
