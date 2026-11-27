package com.example.infrastructure.notifications

import android.Manifest
import android.app.Notification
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
import com.example.domain.DetectedSymptomAlert
import com.example.domain.ReminderSchedulerEngine
import com.example.domain.model.ReminderType

interface PatternAlertNotifier {
    fun notifyPatternAlert(alert: DetectedSymptomAlert, discreetEnabled: Boolean): Boolean
}

class AndroidPatternAlertNotifier(
    private val context: Context,
) : PatternAlertNotifier {
    override fun notifyPatternAlert(alert: DetectedSymptomAlert, discreetEnabled: Boolean): Boolean {
        return CycleCareNotificationHelper.showPatternAlertNotification(
            context = context.applicationContext,
            alert = alert,
            discreetEnabled = discreetEnabled,
        )
    }
}

object CycleCareNotificationHelper {

    const val CHANNEL_DAILY_SYMPTOMS = "cyclecare_daily_symptoms"
    const val CHANNEL_CYCLE_PHASES = "cyclecare_cycle_phases"
    const val CHANNEL_MEDICATION = "cyclecare_medication_reminders"
    const val CHANNEL_PATTERN_ALERTS = "cyclecare_pattern_alerts"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val symptomChannel = NotificationChannel(
            CHANNEL_DAILY_SYMPTOMS,
            "Daily symptom reminders",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Opt-in daily reminders to log cramps, mood, fatigue, and flow locally."
        }

        val phaseChannel = NotificationChannel(
            CHANNEL_CYCLE_PHASES,
            "Upcoming cycle phase updates",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Opt-in local reminders for expected period and estimated cycle phases."
        }

        val medicationChannel = NotificationChannel(
            CHANNEL_MEDICATION,
            "Medication & supplement reminders",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Opt-in daily alerts for personal medication and supplement routines."
        }

        val patternAlertChannel = NotificationChannel(
            CHANNEL_PATTERN_ALERTS,
            "Symptom pattern alerts",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Automated alerts when recurring or unusual symptom patterns are detected in your logs."
        }

        manager.createNotificationChannels(
            listOf(symptomChannel, phaseChannel, medicationChannel, patternAlertChannel),
        )
    }

    fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun showReminderNotification(
        context: Context,
        type: ReminderType,
        title: String,
        body: String,
        discreetTitle: String = "CycleCare",
        discreetBody: String = "You have a reminder",
        discreetEnabled: Boolean = true,
        targetRoute: String = if (type == ReminderType.SYMPTOM_CHECKIN) {
            ReminderSchedulerEngine.ROUTE_SYMPTOM_SHEET
        } else {
            ReminderSchedulerEngine.ROUTE_CALENDAR
        },
        notificationId: Int = ReminderSchedulerEngine.requestCodeFor(type),
    ): Boolean {
        ensureChannels(context)
        if (!hasNotificationPermission(context)) return false

        val channelId = if (type == ReminderType.SYMPTOM_CHECKIN) {
            CHANNEL_DAILY_SYMPTOMS
        } else {
            CHANNEL_CYCLE_PHASES
        }

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(ReminderIntentExtras.EXTRA_REMINDER_ROUTE, targetRoute)
        }
        val tapPendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val publicVersion: Notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(discreetTitle)
            .setContentText(discreetBody)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(tapPendingIntent)
            .setAutoCancel(true)

        if (discreetEnabled) {
            builder
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setPublicVersion(publicVersion)
        } else {
            builder.setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        }

        return try {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
            true
        } catch (_: SecurityException) {
            false
        }
    }

    fun showMedicationNotification(
        context: Context,
        medicationId: String,
        title: String,
        body: String,
        discreetTitle: String = "CycleCare",
        discreetBody: String = "You have a health routine reminder",
        discreetEnabled: Boolean = true,
        targetRoute: String = ReminderSchedulerEngine.ROUTE_MEDICATION_REMINDERS,
    ): Boolean {
        ensureChannels(context)
        if (!hasNotificationPermission(context)) return false

        val notificationId = ReminderSchedulerEngine.medicationRequestCodeFor(medicationId)
        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(ReminderIntentExtras.EXTRA_REMINDER_ROUTE, targetRoute)
        }
        val tapPendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val publicVersion: Notification = NotificationCompat.Builder(context, CHANNEL_MEDICATION)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(discreetTitle)
            .setContentText(discreetBody)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()

        val builder = NotificationCompat.Builder(context, CHANNEL_MEDICATION)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(tapPendingIntent)
            .setAutoCancel(true)

        if (discreetEnabled) {
            builder
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setPublicVersion(publicVersion)
        } else {
            builder.setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        }

        return try {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
            true
        } catch (_: SecurityException) {
            false
        }
    }

    fun showPatternAlertNotification(
        context: Context,
        alert: DetectedSymptomAlert,
        discreetEnabled: Boolean = true,
        targetRoute: String = ReminderSchedulerEngine.ROUTE_INSIGHTS,
    ): Boolean {
        ensureChannels(context)
        if (!hasNotificationPermission(context)) return false

        val notificationId = ReminderSchedulerEngine.patternAlertRequestCodeFor(alert.rule.name)
        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(ReminderIntentExtras.EXTRA_REMINDER_ROUTE, targetRoute)
        }
        val tapPendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val publicVersion: Notification = NotificationCompat.Builder(context, CHANNEL_PATTERN_ALERTS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(alert.discreetTitle)
            .setContentText(alert.discreetBody)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()

        val fullBody = "${alert.summary} ${alert.consultationAdvice}"
        val builder = NotificationCompat.Builder(context, CHANNEL_PATTERN_ALERTS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(alert.title)
            .setContentText(fullBody)
            .setStyle(NotificationCompat.BigTextStyle().bigText(fullBody))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
            .setContentIntent(tapPendingIntent)
            .setAutoCancel(true)

        if (discreetEnabled) {
            builder
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setPublicVersion(publicVersion)
        } else {
            builder.setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        }

        return try {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
            true
        } catch (_: SecurityException) {
            false
        }
    }
}
