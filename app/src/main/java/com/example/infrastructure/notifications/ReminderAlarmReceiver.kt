package com.example.infrastructure.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.domain.CycleCalculator
import com.example.domain.CyclePredictionEngine
import com.example.domain.ReminderSchedulerEngine
import com.example.domain.SymptomPatternAlertEngine
import com.example.domain.model.CycleRegularity
import com.example.domain.model.ReminderType
import com.example.infrastructure.database.CycleCareDatabase
import com.example.infrastructure.repositories.CycleCareRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ReminderAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val kind = intent.getStringExtra(ReminderIntentExtras.EXTRA_REMINDER_KIND)
        val medId = intent.getStringExtra(ReminderIntentExtras.EXTRA_MEDICATION_ID)

        if (kind == ReminderIntentExtras.KIND_MEDICATION || medId != null) {
            val safeMedId = medId ?: return
            val title = intent.getStringExtra(ReminderIntentExtras.EXTRA_TITLE) ?: "Health routine reminder"
            val body = intent.getStringExtra(ReminderIntentExtras.EXTRA_BODY)
                ?: "Time for your scheduled medication or supplement."
            val discreetTitle = intent.getStringExtra(ReminderIntentExtras.EXTRA_DISCREET_TITLE) ?: "CycleCare"
            val discreetBody = intent.getStringExtra(ReminderIntentExtras.EXTRA_DISCREET_BODY)
                ?: "You have a health routine reminder"
            val discreetEnabled = intent.getBooleanExtra(ReminderIntentExtras.EXTRA_DISCREET_ENABLED, true)
            val targetRoute = intent.getStringExtra(ReminderIntentExtras.EXTRA_REMINDER_ROUTE)
                ?: ReminderSchedulerEngine.ROUTE_MEDICATION_REMINDERS

            CycleCareNotificationHelper.showMedicationNotification(
                context = context,
                medicationId = safeMedId,
                title = title,
                body = body,
                discreetTitle = discreetTitle,
                discreetBody = discreetBody,
                discreetEnabled = discreetEnabled,
                targetRoute = targetRoute,
            )
        } else {
            val typeName = intent.getStringExtra(ReminderIntentExtras.EXTRA_REMINDER_TYPE) ?: return
            val type = runCatching { ReminderType.valueOf(typeName) }.getOrNull() ?: return

            val title = intent.getStringExtra(ReminderIntentExtras.EXTRA_TITLE) ?: type.title
            val body = intent.getStringExtra(ReminderIntentExtras.EXTRA_BODY)
                ?: "Open CycleCare to view your cycle log."
            val discreetTitle = intent.getStringExtra(ReminderIntentExtras.EXTRA_DISCREET_TITLE) ?: "CycleCare"
            val discreetBody = intent.getStringExtra(ReminderIntentExtras.EXTRA_DISCREET_BODY) ?: "You have a reminder"
            val discreetEnabled = intent.getBooleanExtra(ReminderIntentExtras.EXTRA_DISCREET_ENABLED, true)
            val targetRoute = intent.getStringExtra(ReminderIntentExtras.EXTRA_REMINDER_ROUTE)
                ?: if (type == ReminderType.SYMPTOM_CHECKIN) {
                    ReminderSchedulerEngine.ROUTE_SYMPTOM_SHEET
                } else {
                    ReminderSchedulerEngine.ROUTE_CALENDAR
                }

            CycleCareNotificationHelper.showReminderNotification(
                context = context,
                type = type,
                title = title,
                body = body,
                discreetTitle = discreetTitle,
                discreetBody = discreetBody,
                discreetEnabled = discreetEnabled,
                targetRoute = targetRoute,
                notificationId = ReminderSchedulerEngine.requestCodeFor(type),
            )
        }

        // Reschedule subsequent occurrences (e.g., tomorrow's daily symptom/medication alerts or next cycle phase)
        val pendingResult: PendingResult? = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                rescheduleFromRoom(context.applicationContext)
            } finally {
                pendingResult?.finish()
            }
        }
    }

    companion object {
        internal suspend fun rescheduleFromRoom(
            context: Context,
            scheduler: AlarmScheduler = CycleCareAlarmScheduler(context),
            nowMillis: Long = System.currentTimeMillis(),
        ) {
            val db = CycleCareDatabase.getInstance(context)
            val settings = db.reminderDao().getReminderSettingsOnce()
            val medications = db.medicationReminderDao().getAllMedicationRemindersOnce()

            if (settings.none { it.enabled } && medications.none { it.enabled }) {
                scheduler.cancelAll()
                return
            }

            if (settings.any { it.enabled }) {
                val profile = db.appProfileDao().getProfileOnce()
                val periods = db.periodDao().getAllPeriodsOnce()
                val dayLogs = db.periodDao().getAllDayLogsOnce()
                val symptoms = db.symptomDao().getAllSymptomsOnce()
                val painLogs = db.painAndRemedyDao().getAllPainLogsOnce()
                val regularity = profile?.regularity
                    ?.let { runCatching { CycleRegularity.valueOf(it) }.getOrNull() }
                    ?: CycleRegularity.NOT_SURE

                val prediction = CyclePredictionEngine.predict(
                    periods = periods,
                    symptoms = symptoms,
                    painLogs = painLogs,
                    dayLogs = dayLogs,
                    todayIso = CycleCalculator.todayIsoLocal(),
                    typicalCycleLengthFallback = profile?.typicalCycleLengthDays,
                    typicalPeriodDurationFallback = profile?.typicalPeriodDurationDays,
                    regularity = regularity,
                )

                scheduler.syncReminders(
                    settings = settings,
                    prediction = prediction,
                    periods = periods,
                    nowMillis = nowMillis,
                )
            }

            scheduler.syncMedicationReminders(
                medications = medications,
                nowMillis = nowMillis,
            )

            // Automated background evaluation of recurring/unusual symptom patterns
            val profile = db.appProfileDao().getProfileOnce()
            val patternAlertsEnabled = profile?.patternAlertsEnabled ?: true
            val periods = db.periodDao().getAllPeriodsOnce()
            val dayLogs = db.periodDao().getAllDayLogsOnce()
            val symptoms = db.symptomDao().getAllSymptomsOnce()
            val painLogs = db.painAndRemedyDao().getAllPainLogsOnce()
            val detected = SymptomPatternAlertEngine.detectAlerts(
                periods = periods,
                dayLogs = dayLogs,
                symptoms = symptoms,
                painLogs = painLogs,
                todayIso = CycleCalculator.todayIsoLocal(),
            )
            val repository = CycleCareRepository(db)
            val newlyDetected = repository.syncDetectedPatternAlerts(detected, nowMillis = nowMillis)
            if (patternAlertsEnabled && newlyDetected.isNotEmpty()) {
                val discreet = settings.firstOrNull()?.discreetNotification ?: true
                val posted = newlyDetected.filter { alert ->
                    CycleCareNotificationHelper.showPatternAlertNotification(
                        context = context,
                        alert = alert,
                        discreetEnabled = discreet,
                    )
                }
                repository.markPatternAlertsNotified(posted, nowMillis = nowMillis)
            }
        }
    }
}
