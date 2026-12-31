package com.mersad.gold.alerts

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import android.content.pm.PackageManager
import com.mersad.gold.R

/** إشعار محلي واحد لكل تنبيه عدّى الرقم — مفيش سيرفر ولا دفع خارجي. */
object AlertNotifier {

    private const val CHANNEL_ID = "price_alerts"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "تنبيهات أسعار الذهب",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply { description = "إشعار لما سعر العيار يوصل الرقم اللي كتبته" }
        manager.createNotificationChannel(channel)
    }

    fun canPost(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun notify(context: Context, alert: PriceAlert, price: String) {
        ensureChannel(context)
        if (!canPost(context)) return
        val text = if (alert.above) "عيار ${alert.karat} وصل $price جنيه (المستهدف ${alert.target.stripTrailingZeros().toPlainString()})"
        else "عيار ${alert.karat} نزل إلى $price جنيه (المستهدف ${alert.target.stripTrailingZeros().toPlainString()})"
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_bell)
            .setContentTitle("تنبيه سعر الذهب")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(alert.id.hashCode(), notification)
        }
    }
}
