package com.mersad.gold

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.mersad.gold.prices.Http
import com.mersad.gold.update.UpdateChecker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * فحص التحديث لازم يقرا المستودعين وياخد الأحدث: الإصدارات بتتنشر على
 * elsayedabosama1-cmyk والمستودع الرسمي وراه، فقراءة واحد بس بتخلي
 * التطبيق يقول «مفيش تحديث» وفيه تحديث منشور.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class UpdateMirrorTest {

    private fun release(tag: String, url: String) =
        "{\"tag_name\":\"" + tag + "\",\"html_url\":\"" + url + "\"}"

    private fun ctx(): Context = ApplicationProvider.getApplicationContext()

    @Test
    fun picks_the_newer_release_from_the_two_repos() {
        Http.override = { url ->
            when {
                url.contains("elsayed-app-support") ->
                    release("v3.6.0", "https://github.com/elsayed-app-support/mersad-gold/releases/tag/v3.6.0")
                url.contains("elsayedabosama1-cmyk") ->
                    release("v3.7.0", "https://github.com/elsayedabosama1-cmyk/mersad-gold/releases/tag/v3.7.0")
                else -> throw IllegalStateException("طلب مش متوقع: " + url)
            }
        }
        try {
            val info = UpdateChecker(ctx()).checkAndStore()
            assertNotNull("مفيش نتيجة فحص", info)
            assertEquals("v3.7.0", info!!.tag)
            assertTrue("اللينك مش على الإصدار الأحدث: " + info.url, info.url.contains("v3.7.0"))
        } finally {
            Http.override = null
        }
    }

    @Test
    fun keeps_working_when_one_repo_fails() {
        Http.override = { url ->
            if (url.contains("elsayed-app-support")) throw IllegalStateException("HTTP 404")
            release("v3.7.0", "https://github.com/elsayedabosama1-cmyk/mersad-gold/releases/tag/v3.7.0")
        }
        try {
            val info = UpdateChecker(ctx()).checkAndStore()
            assertNotNull("مفيش نتيجة فحص رغم إن مستودع واحد رد", info)
            assertEquals("v3.7.0", info!!.tag)
        } finally {
            Http.override = null
        }
    }
}
