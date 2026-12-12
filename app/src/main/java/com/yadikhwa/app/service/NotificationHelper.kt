package com.yadikhwa.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.yadikhwa.app.MainActivity
import com.yadikhwa.app.R
import com.yadikhwa.app.i18n.AppLanguage
import com.yadikhwa.app.i18n.StringsRepository

object NotificationHelper {

    const val CHANNEL_ID = "zikr_guardian_channel"
    const val NOTIFICATION_ID = 1001

    fun ensureChannel(context: Context, language: AppLanguage) {
        val strings = StringsRepository.forLanguage(language)
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            strings.notifChannelName,
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = strings.notifChannelDesc
            setShowBadge(false)
            enableLights(false)
            enableVibration(false)
            setSound(null, null)
        }
        manager.createNotificationChannel(channel)
    }

    fun buildServiceNotification(
        context: Context,
        language: AppLanguage,
        isPaused: Boolean
    ): Notification {
        ensureChannel(context, language)
        val strings = StringsRepository.forLanguage(language)

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val toggleIntent = Intent(context, ZikrForegroundService::class.java).apply {
            action = ZikrForegroundService.ACTION_TOGGLE_PAUSE
        }
        val togglePendingIntent = PendingIntent.getForegroundService(
            context,
            1,
            toggleIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (isPaused) strings.notifTitlePaused else strings.notifTitleActive
        val body = if (isPaused) strings.notifBodyPaused else strings.notifBodyActive
        val actionLabel = if (isPaused) strings.resumeService else strings.pauseService

        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_zikr)
            .setContentTitle(title)
            .setContentText(body)
            .setContentIntent(contentPendingIntent)
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(0, actionLabel, togglePendingIntent)
            .build()
    }
}
