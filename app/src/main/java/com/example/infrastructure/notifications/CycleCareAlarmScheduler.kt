package com.example.infrastructure.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.AlarmManagerCompat
import com.example.domain.CyclePredictionResult
import com.example.domain.MedicationReminderSpec
import com.example.domain.ReminderSchedulerEngine
import com.example.domain.ScheduledReminderSpec
import com.example.domain.model.ReminderType
import com.example.infrastructure.database.MedicationReminderEntity
import com.example.infrastructure.database.PeriodEntryEntity
import com.example.infrastructure.database.ReminderSettingEntity

object ReminderIntentExtras {
    const val EXTRA_REMINDER_KIND = "extra_reminder_kind"
    const val KIND_CYCLE = "cycle"
    const val KIND_MEDICATION = "medication"

    const val EXTRA_REMINDER_TYPE = "extra_reminder_type"
    const val EXTRA_MEDICATION_ID = "extra_medication_id"
    const val EXTRA_TITLE = "extra_reminder_title"
    const val EXTRA_BODY = "extra_reminder_body"
    const val EXTRA_DISCREET_TITLE = "extra_reminder_discreet_title"
    const val EXTRA_DISCREET_BODY = "extra_reminder_discreet_body"
    const val EXTRA_DISCREET_ENABLED = "extra_reminder_discreet_enabled"
    const val EXTRA_REMINDER_ROUTE = "extra_reminder_route"
}

interface AlarmScheduler {
    fun syncReminders(
        settings: List<ReminderSettingEntity>,
        prediction: CyclePredictionResult,
        periods: List<PeriodEntryEntity>,
        nowMillis: Long = System.currentTimeMillis(),
    ): List<ScheduledReminderSpec>

    fun syncMedicationReminders(
        medications: List<MedicationReminderEntity>,
        nowMillis: Long = System.currentTimeMillis(),
    ): List<MedicationReminderSpec> = emptyList()

    fun cancelMedicationReminder(medicationId: String) {}

    fun cancelAll()
}

class CycleCareAlarmScheduler(
    private val context: Context,
) : AlarmScheduler {

    private val alarmManager: AlarmManager?
        get() = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager

    private val prefs by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    override fun syncReminders(
        settings: List<ReminderSettingEntity>,
        prediction: CyclePredictionResult,
        periods: List<PeriodEntryEntity>,
        nowMillis: Long,
    ): List<ScheduledReminderSpec> {
        val manager = alarmManager ?: return emptyList()
        val plan = ReminderSchedulerEngine.computeSchedulePlan(
            settings = settings,
            prediction = prediction,
            periods = periods,
            nowMillis = nowMillis,
        )
        val scheduledTypes = plan.map { it.type }.toSet()

        // Cancel any reminder types that are currently disabled or lack future triggers
        ReminderType.entries
            .filter { it !in scheduledTypes }
            .forEach { type -> cancelByRequestCode(manager, ReminderSchedulerEngine.requestCodeFor(type)) }

        // Schedule each enabled reminder via AlarmManager
        plan.forEach { spec ->
            val pendingIntent = buildBroadcastPendingIntent(spec)
            AlarmManagerCompat.setAndAllowWhileIdle(
                manager,
                AlarmManager.RTC_WAKEUP,
                spec.triggerAtMillis,
                pendingIntent,
            )
        }

        return plan
    }

    override fun syncMedicationReminders(
        medications: List<MedicationReminderEntity>,
        nowMillis: Long,
    ): List<MedicationReminderSpec> {
        val manager = alarmManager ?: return emptyList()
        val plan = ReminderSchedulerEngine.computeMedicationSchedulePlan(
            medications = medications,
            nowMillis = nowMillis,
        )
        val activeCodes = plan.map { it.requestCode.toString() }.toSet()
        val previouslyStored = prefs.getStringSet(KEY_MED_REQUEST_CODES, emptySet()).orEmpty()

        // Cancel any previously scheduled medication alarms that are now disabled or deleted
        previouslyStored
            .filter { it !in activeCodes }
            .mapNotNull { it.toIntOrNull() }
            .forEach { code -> cancelByRequestCode(manager, code) }

        medications
            .filter { !it.enabled }
            .forEach { med ->
                cancelByRequestCode(manager, ReminderSchedulerEngine.medicationRequestCodeFor(med.id))
            }

        plan.forEach { spec ->
            val pendingIntent = buildMedicationPendingIntent(spec)
            AlarmManagerCompat.setAndAllowWhileIdle(
                manager,
                AlarmManager.RTC_WAKEUP,
                spec.triggerAtMillis,
                pendingIntent,
            )
        }

        prefs.edit().putStringSet(KEY_MED_REQUEST_CODES, activeCodes).apply()
        return plan
    }

    override fun cancelMedicationReminder(medicationId: String) {
        val manager = alarmManager ?: return
        val code = ReminderSchedulerEngine.medicationRequestCodeFor(medicationId)
        cancelByRequestCode(manager, code)
        val remaining = prefs.getStringSet(KEY_MED_REQUEST_CODES, emptySet()).orEmpty() - code.toString()
        prefs.edit().putStringSet(KEY_MED_REQUEST_CODES, remaining).apply()
    }

    override fun cancelAll() {
        val manager = alarmManager ?: return
        ReminderType.entries.forEach { type ->
            cancelByRequestCode(manager, ReminderSchedulerEngine.requestCodeFor(type))
        }
        val medCodes = prefs.getStringSet(KEY_MED_REQUEST_CODES, emptySet()).orEmpty()
        medCodes.mapNotNull { it.toIntOrNull() }.forEach { code ->
            cancelByRequestCode(manager, code)
        }
        prefs.edit().remove(KEY_MED_REQUEST_CODES).apply()
    }

    private fun cancelByRequestCode(manager: AlarmManager, requestCode: Int) {
        val intent = Intent(context, ReminderAlarmReceiver::class.java)
        val existing = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )
        if (existing != null) {
            manager.cancel(existing)
            existing.cancel()
        }
    }

    private fun buildBroadcastPendingIntent(spec: ScheduledReminderSpec): PendingIntent {
        val intent = Intent(context, ReminderAlarmReceiver::class.java).apply {
            putExtra(ReminderIntentExtras.EXTRA_REMINDER_KIND, ReminderIntentExtras.KIND_CYCLE)
            putExtra(ReminderIntentExtras.EXTRA_REMINDER_TYPE, spec.type.name)
            putExtra(ReminderIntentExtras.EXTRA_TITLE, spec.title)
            putExtra(ReminderIntentExtras.EXTRA_BODY, spec.body)
            putExtra(ReminderIntentExtras.EXTRA_DISCREET_TITLE, spec.discreetTitle)
            putExtra(ReminderIntentExtras.EXTRA_DISCREET_BODY, spec.discreetBody)
            putExtra(ReminderIntentExtras.EXTRA_DISCREET_ENABLED, spec.discreetEnabled)
            putExtra(ReminderIntentExtras.EXTRA_REMINDER_ROUTE, spec.targetRoute)
        }
        return PendingIntent.getBroadcast(
            context,
            spec.requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun buildMedicationPendingIntent(spec: MedicationReminderSpec): PendingIntent {
        val intent = Intent(context, ReminderAlarmReceiver::class.java).apply {
            putExtra(ReminderIntentExtras.EXTRA_REMINDER_KIND, ReminderIntentExtras.KIND_MEDICATION)
            putExtra(ReminderIntentExtras.EXTRA_MEDICATION_ID, spec.medicationId)
            putExtra(ReminderIntentExtras.EXTRA_TITLE, spec.title)
            putExtra(ReminderIntentExtras.EXTRA_BODY, spec.body)
            putExtra(ReminderIntentExtras.EXTRA_DISCREET_TITLE, spec.discreetTitle)
            putExtra(ReminderIntentExtras.EXTRA_DISCREET_BODY, spec.discreetBody)
            putExtra(ReminderIntentExtras.EXTRA_DISCREET_ENABLED, spec.discreetEnabled)
            putExtra(ReminderIntentExtras.EXTRA_REMINDER_ROUTE, spec.targetRoute)
        }
        return PendingIntent.getBroadcast(
            context,
            spec.requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        private const val PREFS_NAME = "cyclecare_alarm_prefs"
        private const val KEY_MED_REQUEST_CODES = "scheduled_med_codes"
    }
}
