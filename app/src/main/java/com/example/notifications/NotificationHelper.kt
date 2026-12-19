package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.AurumDatabase
import com.example.data.local.NotificationLogEntity

object NotificationHelper {
    const val CHANNEL_ALERTS = "aurum_economic_alerts"
    const val CHANNEL_RELEASES = "aurum_release_results"

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val preRelease = NotificationChannel(
                CHANNEL_ALERTS,
                "Economic Event Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Pre-release countdown alerts (60m, 30m, 15m, 5m) for USD & Gold macro events."
            }
            val releases = NotificationChannel(
                CHANNEL_RELEASES,
                "Data Release Results",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Immediate notifications when verified actual economic values are synced."
            }
            nm.createNotificationChannel(preRelease)
            nm.createNotificationChannel(releases)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else true
    }

    suspend fun sendDeduplicatedAlert(
        context: Context,
        database: AurumDatabase,
        eventId: String,
        triggerType: String,
        title: String,
        body: String,
        channelId: String = CHANNEL_ALERTS
    ): Boolean {
        val dedupeKey = "$eventId::$triggerType"
        val inserted = database.notificationLogDao().insertLog(
            NotificationLogEntity(
                dedupeKey = dedupeKey,
                eventId = eventId,
                triggerType = triggerType,
                sentAtEpochMs = System.currentTimeMillis()
            )
        )
        // -1 means row already existed — prevent duplicate notification!
        if (inserted == -1L) return false
        if (!hasNotificationPermission(context)) return false

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("extra_event_id", eventId)
        }
        val pi = PendingIntent.getActivity(
            context,
            dedupeKey.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(dedupeKey.hashCode(), notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }
}
