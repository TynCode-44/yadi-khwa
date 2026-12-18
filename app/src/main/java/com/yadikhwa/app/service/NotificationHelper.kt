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
import com.yadikhwa.app.util.PermissionHelper

object NotificationHelper {

    const val CHANNEL_ID = "zikr_guardian_channel"
    const val REMINDERS_CHANNEL_ID = "zikr_checkin_reminders_channel"
    const val NOTIFICATION_ID = 1001
    const val RECOVERY_NOTIFICATION_ID = 1002
    const val DAILY_CHECK_IN_NOTIFICATION_ID = 1003
    const val INACTIVITY_ALERT_NOTIFICATION_ID = 1004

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

    fun ensureCheckInChannel(context: Context, language: AppLanguage) {
        val strings = StringsRepository.forLanguage(language)
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            REMINDERS_CHANNEL_ID,
            strings.notifCheckInChannelName,
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = strings.notifCheckInChannelDesc
            setShowBadge(true)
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

        // Android 14+ allows swiping away ongoing FGS notifications; restore it immediately
        // so OEM background cleaners never classify the FGS as headless and kill it.
        val restoreIntent = Intent(context, ServiceRestartReceiver::class.java).apply {
            action = ServiceRestartReceiver.ACTION_RESTORE_NOTIFICATION
        }
        val restorePendingIntent = PendingIntent.getBroadcast(
            context,
            2,
            restoreIntent,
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
            .setDeleteIntent(restorePendingIntent)
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(0, actionLabel, togglePendingIntent)
            .build()
    }

    fun showStoppedRecoveryNotification(
        context: Context,
        language: AppLanguage
    ) {
        if (!PermissionHelper.hasNotificationPermission(context)) return
        ensureChannel(context, language)
        val strings = StringsRepository.forLanguage(language)

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPendingIntent = PendingIntent.getActivity(
            context,
            3,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val resumeServiceIntent = Intent(context, ZikrForegroundService::class.java).apply {
            action = ZikrForegroundService.ACTION_START_OR_SYNC
        }
        val resumePendingIntent = PendingIntent.getForegroundService(
            context,
            4,
            resumeServiceIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_zikr)
            .setContentTitle(strings.notifRecoveryTitle)
            .setContentText(strings.notifRecoveryBody)
            .setStyle(NotificationCompat.BigTextStyle().bigText(strings.notifRecoveryBody))
            .setContentIntent(openPendingIntent)
            .setAutoCancel(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .addAction(0, strings.resumeService, resumePendingIntent)
            .build()

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        runCatching { manager.notify(RECOVERY_NOTIFICATION_ID, notification) }
    }

    fun cancelStoppedRecoveryNotification(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        runCatching { manager.cancel(RECOVERY_NOTIFICATION_ID) }
    }

    fun showDailyCheckInNotification(
        context: Context,
        language: AppLanguage
    ) {
        if (!PermissionHelper.hasNotificationPermission(context)) return
        ensureCheckInChannel(context, language)
        val strings = StringsRepository.forLanguage(language)
        postOpenAppReminder(
            context = context,
            notificationId = DAILY_CHECK_IN_NOTIFICATION_ID,
            requestCode = 5,
            title = strings.notifDailyCheckInTitle,
            body = strings.notifDailyCheckInBody,
            actionLabel = strings.notifOpenAppAction
        )
    }

    fun showInactivityAlertNotification(
        context: Context,
        language: AppLanguage
    ) {
        if (!PermissionHelper.hasNotificationPermission(context)) return
        ensureCheckInChannel(context, language)
        val strings = StringsRepository.forLanguage(language)
        postOpenAppReminder(
            context = context,
            notificationId = INACTIVITY_ALERT_NOTIFICATION_ID,
            requestCode = 6,
            title = strings.notifInactivityTitle,
            body = strings.notifInactivityBody,
            actionLabel = strings.notifOpenAppAction
        )
    }

    fun cancelCheckInNotifications(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        runCatching { manager.cancel(DAILY_CHECK_IN_NOTIFICATION_ID) }
        runCatching { manager.cancel(INACTIVITY_ALERT_NOTIFICATION_ID) }
    }

    private fun postOpenAppReminder(
        context: Context,
        notificationId: Int,
        requestCode: Int,
        title: String,
        body: String,
        actionLabel: String
    ) {
        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPendingIntent = PendingIntent.getActivity(
            context,
            requestCode,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, REMINDERS_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_zikr)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(openPendingIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .addAction(0, actionLabel, openPendingIntent)
            .build()

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        runCatching { manager.notify(notificationId, notification) }
    }
}
