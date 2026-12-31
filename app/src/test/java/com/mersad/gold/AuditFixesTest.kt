package com.mersad.gold

import com.mersad.gold.analyzer.InvoiceAnalyzer
import com.mersad.gold.prices.GoldJsonParser
import com.mersad.gold.prices.PriceFreshness
import com.mersad.gold.prices.Snapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.math.BigDecimal

/**
 * حراسة إصلاحات تقرير المراجعة (٣١ ديسمبر ٢٠٢٦) — كل اختبار هنا بيثبت عيبًا كان موجودًا:
 * ١. مجموع فاتورة ناقصة كان بيتقدم كإنه «المطلوب دفعه».
 * ٢. صنف بفصوص غير معروفة كان ممكن يوصل «مكتمل».
 * ٣. عمر السعر كان بيتحسب من وقت التنزيل بدل وقت تحديث المصدر.
 * ٤. غياب حقل confirmed كان بيتفسر كتأكيد.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AuditFixesTest {

    private val ctx = org.robolectric.RuntimeEnvironment.getApplication()

    private fun bd(v: String) = BigDecimal(v)

    // ---------- ١: المجموع الجزئي ----------

    @Test
    fun invoice_with_one_incomplete_item_does_not_claim_a_payable_total() {
        val result = InvoiceAnalyzer.analyze(
            ctx,
            listOf(
                InvoiceAnalyzer.ItemInput(
                    karat = 21, grossGrams = bd("5"), stonesKnown = true, stonesGrams = bd("0"),
                    gramPrice = bd("5610"), workmanshipTotal = bd("1200")
                ),
                // صنف من غير سعر جرام: إجماليه مستحيل يتحسب
                InvoiceAnalyzer.ItemInput(
                    karat = 21, grossGrams = bd("3"), stonesKnown = true, stonesGrams = bd("0")
                )
            )
        )
        assertFalse("المجموع ناقص، فمينفعش يتقدم كإنه المطلوب دفعه", result.payableComplete)
        assertNull(result.items[1].total)
        // المدفوع المعروض = الأصناف المكتملة بس، مش صفر ومش رقم مخترع
        assertEquals(result.items[0].total, result.payable)
    }

    @Test
    fun invoice_with_every_item_computed_is_complete() {
        val result = InvoiceAnalyzer.analyze(
            ctx,
            listOf(
                InvoiceAnalyzer.ItemInput(
                    karat = 21, grossGrams = bd("5"), stonesKnown = true, stonesGrams = bd("0"),
                    gramPrice = bd("5610"), workmanshipTotal = bd("1200")
                )
            )
        )
        assertTrue(result.payableComplete)
        assertEquals(result.items[0].total, result.payable)
    }

    // ---------- ٢: فصوص غير معروفة ----------

    @Test
    fun buy_item_with_unknown_stone_weight_is_partial_not_complete() {
        val item = InvoiceAnalyzer.analyzeItem(
            ctx,
            InvoiceAnalyzer.ItemInput(
                name = "خاتم نصف جنيه", karat = 21, grossGrams = bd("4"),
                stonesKnown = false, gramPrice = bd("5610"), workmanshipTotal = bd("1200")
            )
        )
        assertEquals(InvoiceAnalyzer.Status.PARTIAL, item.status)
        assertTrue(item.issues.any { it.message.contains("الفصوص مش واضحة") })
    }

    @Test
    fun invoice_with_unknown_stone_weight_is_not_complete() {
        val result = InvoiceAnalyzer.analyze(
            ctx,
            listOf(
                InvoiceAnalyzer.ItemInput(
                    name = "خاتم نصف جنيه", karat = 21, grossGrams = bd("4"),
                    stonesKnown = false, gramPrice = bd("5610"), workmanshipTotal = bd("1200")
                )
            )
        )
        assertEquals(InvoiceAnalyzer.Status.PARTIAL, result.status)
    }

    // ---------- ٣: عمر السعر من المصدر ----------

    @Test
    fun price_age_comes_from_the_source_update_not_the_download_time() {
        val now = 1_766_600_000_000L
        val twoDaysAgo = java.time.Instant.ofEpochMilli(now - 48L * 60L * 60L * 1000L)
            .atOffset(java.time.ZoneOffset.ofHours(2))
        val snap = Snapshot(
            gold = emptyMap(),
            silver = emptyMap(),
            updatedAt = twoDaysAgo.toString(),
            fetchedAt = now, // نزل دلوقتي
            origin = "goldjson"
        )
        // التنزيل حالًا كان بيخلي السعر يبان حديث — ده العيب القديم
        assertEquals(PriceFreshness.State.FRESH, PriceFreshness.of(snap.fetchedAt, now).state)
        // العمر الحقيقي من المصدر: قديم
        assertEquals(PriceFreshness.State.STALE, PriceFreshness.ofSnapshot(snap, now).state)
        assertTrue(PriceFreshness.ofSnapshot(snap, now).detail.contains("وقت تحديث المصدر"))
    }

    @Test
    fun snapshot_without_a_source_timestamp_falls_back_to_the_download_time() {
        val now = 1_766_600_000_000L
        val snap = Snapshot(
            gold = emptyMap(), silver = emptyMap(), updatedAt = null,
            fetchedAt = now - 60_000L, origin = "goldjson"
        )
        assertNull(snap.sourceUpdatedAtMillis)
        assertEquals(PriceFreshness.State.FRESH, PriceFreshness.ofSnapshot(snap, now).state)
    }

    // ---------- ٤: التأكيد افتراضيًا ----------

    @Test
    fun a_file_without_the_confirmed_field_is_not_treated_as_confirmed() {
        val raw = javaClass.classLoader!!.getResourceAsStream("gold_feed.json")!!
            .bufferedReader(Charsets.UTF_8).readText()
        val stripped = raw.replace("\"confirmed\"", "\"_confirmed_removed\"")
        assertTrue("الملف الأصلي فيه الحقل", raw.contains("\"confirmed\""))
        val parsed = GoldJsonParser.parse(stripped)
        assertFalse("غياب الحقل معناه مش مؤكد، مش تأكيد ضمني", parsed.confirmed)
    }

    @Test
    fun an_explicit_confirmation_is_still_respected() {
        val raw = javaClass.classLoader!!.getResourceAsStream("gold_feed.json")!!
            .bufferedReader(Charsets.UTF_8).readText()
        val forced = raw.replace("\"confirmed\": false", "\"confirmed\": true")
            .replace("\"confirmed\":false", "\"confirmed\":true")
        val parsed = GoldJsonParser.parse(forced)
        assertTrue(parsed.confirmed)
    }
}
