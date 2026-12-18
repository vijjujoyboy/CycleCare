package com.example.domain

import com.example.domain.model.CervicalMucusType
import com.example.domain.model.CyclePhase
import com.example.domain.model.CycleRegularity
import com.example.domain.model.CycleTrackingMode
import com.example.domain.model.DailyFlowLevel
import com.example.domain.model.DailyMoodOption
import com.example.domain.model.HealthRecordCategory
import com.example.domain.model.LhTestResult
import com.example.domain.model.PainLocation
import com.example.domain.model.PainType
import com.example.domain.model.PhaseJournalTag
import com.example.domain.model.ProfileAvatarIcon
import com.example.domain.model.RemedyFeedbackOption
import com.example.domain.model.ReminderType
import com.example.domain.model.SmokingStatus
import com.example.domain.model.SymptomCategory
import com.example.infrastructure.database.DailyHabitLogEntity
import com.example.infrastructure.database.DailySymptomCheckInEntity
import com.example.infrastructure.database.FertilityObservationEntity
import com.example.infrastructure.database.HealthRecordEntity
import com.example.infrastructure.database.MedicationReminderEntity
import com.example.infrastructure.database.PainLogEntity
import com.example.infrastructure.database.PerimenopauseLogEntity
import com.example.infrastructure.database.PeriodDayLogEntity
import com.example.infrastructure.database.PeriodEntryEntity
import com.example.infrastructure.database.PhaseJournalEntryEntity
import com.example.infrastructure.database.PregnancyCheckInEntity
import com.example.infrastructure.database.RemedySessionEntity
import com.example.infrastructure.database.ReminderSettingEntity
import com.example.infrastructure.database.SymptomLogEntity
import com.example.infrastructure.security.BackupCrypto
import com.example.ui.theme.ThemeAppearance
import com.example.ui.theme.ThemePalette
import org.json.JSONArray
import org.json.JSONObject

enum class ExportFormat(
    val label: String,
    val extension: String,
    val mimeType: String,
) {
    ENCRYPTED("Encrypted (.ccbak)", "ccbak", "application/json"),
    JSON("JSON (.json)", "json", "application/json"),
    CSV("CSV (.csv)", "csv", "text/csv"),
}

data class ExportSummary(
    val periodCount: Int = 0,
    val dayLogCount: Int = 0,
    val symptomCount: Int = 0,
    val painLogCount: Int = 0,
    val remedySessionCount: Int = 0,
    val habitLogCount: Int = 0,
    val medicationReminderCount: Int = 0,
    val dailyCheckInCount: Int = 0,
    val phaseJournalEntryCount: Int = 0,
    val fertilityObservationCount: Int = 0,
    val healthRecordCount: Int = 0,
    val pregnancyCheckInCount: Int = 0,
    val perimenopauseLogCount: Int = 0,
) {
    val totalRecordCount: Int
        get() = periodCount + dayLogCount + symptomCount + painLogCount +
            remedySessionCount + habitLogCount + medicationReminderCount +
            dailyCheckInCount + phaseJournalEntryCount +
            fertilityObservationCount + healthRecordCount +
            pregnancyCheckInCount + perimenopauseLogCount
}

object BackupExporter {

    fun summarize(
        periods: List<PeriodEntryEntity>,
        dayLogs: List<PeriodDayLogEntity>,
        symptoms: List<SymptomLogEntity>,
        painLogs: List<PainLogEntity>,
        remedySessions: List<RemedySessionEntity>,
        dailyHabitLogs: List<DailyHabitLogEntity> = emptyList(),
        medicationReminders: List<MedicationReminderEntity> = emptyList(),
        dailyCheckIns: List<DailySymptomCheckInEntity> = emptyList(),
        phaseJournalEntries: List<PhaseJournalEntryEntity> = emptyList(),
        fertilityObservations: List<FertilityObservationEntity> = emptyList(),
        healthRecords: List<HealthRecordEntity> = emptyList(),
        pregnancyCheckIns: List<PregnancyCheckInEntity> = emptyList(),
        perimenopauseLogs: List<PerimenopauseLogEntity> = emptyList(),
    ): ExportSummary = ExportSummary(
        periodCount = periods.size,
        dayLogCount = dayLogs.size,
        symptomCount = symptoms.size,
        painLogCount = painLogs.size,
        remedySessionCount = remedySessions.size,
        habitLogCount = dailyHabitLogs.size,
        medicationReminderCount = medicationReminders.size,
        dailyCheckInCount = dailyCheckIns.size,
        phaseJournalEntryCount = phaseJournalEntries.size,
        fertilityObservationCount = fertilityObservations.size,
        healthRecordCount = healthRecords.size,
        pregnancyCheckInCount = pregnancyCheckIns.size,
        perimenopauseLogCount = perimenopauseLogs.size,
    )

    fun suggestedFileName(format: ExportFormat, todayIso: String): String {
        val safeDate = if (CycleCalculator.isValidIsoDate(todayIso)) todayIso else CycleCalculator.todayIsoLocal()
        return "cyclecare-backup-$safeDate.${format.extension}"
    }

    fun buildPayload(
        format: ExportFormat,
        periods: List<PeriodEntryEntity>,
        dayLogs: List<PeriodDayLogEntity>,
        symptoms: List<SymptomLogEntity>,
        painLogs: List<PainLogEntity>,
        remedySessions: List<RemedySessionEntity>,
        preferredLanguageCode: String,
        typicalCycleLengthDays: Int?,
        typicalPeriodDurationDays: Int?,
        regularity: CycleRegularity,
        exportedDateIso: String,
        dailyHabitLogs: List<DailyHabitLogEntity> = emptyList(),
        medicationReminders: List<MedicationReminderEntity> = emptyList(),
        dailyCheckIns: List<DailySymptomCheckInEntity> = emptyList(),
        reminderSettings: List<ReminderSettingEntity> = emptyList(),
        themeAppearance: ThemeAppearance = ThemeAppearance.SYSTEM,
        themePalette: ThemePalette = ThemePalette.PLUM_IVORY,
        profileIcon: ProfileAvatarIcon = ProfileAvatarIcon.BLOOM,
        patternAlertsEnabled: Boolean = true,
        aiInsightsEnabled: Boolean = false,
        passphrase: String = "",
        phaseJournalEntries: List<PhaseJournalEntryEntity> = emptyList(),
        trackingMode: CycleTrackingMode = CycleTrackingMode.STANDARD,
        pregnancyLmpDate: String? = null,
        pregnancyDueDate: String? = null,
        fertilityObservations: List<FertilityObservationEntity> = emptyList(),
        healthRecords: List<HealthRecordEntity> = emptyList(),
        pregnancyCheckIns: List<PregnancyCheckInEntity> = emptyList(),
        perimenopauseLogs: List<PerimenopauseLogEntity> = emptyList(),
        smokingStatus: SmokingStatus = SmokingStatus.UNSPECIFIED,
    ): String {
        return when (format) {
            ExportFormat.ENCRYPTED -> {
                val jsonPayload = toJson(
                    periods = periods,
                    dayLogs = dayLogs,
                    symptoms = symptoms,
                    painLogs = painLogs,
                    remedySessions = remedySessions,
                    preferredLanguageCode = preferredLanguageCode,
                    typicalCycleLengthDays = typicalCycleLengthDays,
                    typicalPeriodDurationDays = typicalPeriodDurationDays,
                    regularity = regularity,
                    exportedDateIso = exportedDateIso,
                    dailyHabitLogs = dailyHabitLogs,
                    medicationReminders = medicationReminders,
                    dailyCheckIns = dailyCheckIns,
                    reminderSettings = reminderSettings,
                    themeAppearance = themeAppearance,
                    themePalette = themePalette,
                    profileIcon = profileIcon,
                    patternAlertsEnabled = patternAlertsEnabled,
                    aiInsightsEnabled = aiInsightsEnabled,
                    phaseJournalEntries = phaseJournalEntries,
                    trackingMode = trackingMode,
                    pregnancyLmpDate = pregnancyLmpDate,
                    pregnancyDueDate = pregnancyDueDate,
                    fertilityObservations = fertilityObservations,
                    healthRecords = healthRecords,
                    pregnancyCheckIns = pregnancyCheckIns,
                    perimenopauseLogs = perimenopauseLogs,
                    smokingStatus = smokingStatus,
                )
                if (passphrase.isNotEmpty()) {
                    BackupCrypto.encrypt(jsonPayload, passphrase)
                } else {
                    JSONObject().apply {
                        put("format", BackupCrypto.ENVELOPE_FORMAT_V1)
                        put("kdf", BackupCrypto.KDF_NAME)
                        put("iterations", BackupCrypto.PBKDF2_ITERATIONS)
                        put("cipher", BackupCrypto.CIPHER_NAME)
                        put("salt", "<generated on save>")
                        put("iv", "<generated on save>")
                        put("ciphertext", "<AES-256-GCM encrypted payload>")
                    }.toString(2)
                }
            }
            ExportFormat.JSON -> toJson(
                periods = periods,
                dayLogs = dayLogs,
                symptoms = symptoms,
                painLogs = painLogs,
                remedySessions = remedySessions,
                preferredLanguageCode = preferredLanguageCode,
                typicalCycleLengthDays = typicalCycleLengthDays,
                typicalPeriodDurationDays = typicalPeriodDurationDays,
                regularity = regularity,
                exportedDateIso = exportedDateIso,
                dailyHabitLogs = dailyHabitLogs,
                medicationReminders = medicationReminders,
                dailyCheckIns = dailyCheckIns,
                reminderSettings = reminderSettings,
                themeAppearance = themeAppearance,
                themePalette = themePalette,
                profileIcon = profileIcon,
                patternAlertsEnabled = patternAlertsEnabled,
                aiInsightsEnabled = aiInsightsEnabled,
                phaseJournalEntries = phaseJournalEntries,
                trackingMode = trackingMode,
                pregnancyLmpDate = pregnancyLmpDate,
                pregnancyDueDate = pregnancyDueDate,
                fertilityObservations = fertilityObservations,
                healthRecords = healthRecords,
                pregnancyCheckIns = pregnancyCheckIns,
                perimenopauseLogs = perimenopauseLogs,
                smokingStatus = smokingStatus,
            )
            ExportFormat.CSV -> toCsv(
                periods = periods,
                dayLogs = dayLogs,
                symptoms = symptoms,
                painLogs = painLogs,
                remedySessions = remedySessions,
                dailyHabitLogs = dailyHabitLogs,
                medicationReminders = medicationReminders,
                dailyCheckIns = dailyCheckIns,
                phaseJournalEntries = phaseJournalEntries,
                fertilityObservations = fertilityObservations,
                healthRecords = healthRecords,
                pregnancyCheckIns = pregnancyCheckIns,
                perimenopauseLogs = perimenopauseLogs,
            )
        }
    }

    fun toJson(
        periods: List<PeriodEntryEntity>,
        dayLogs: List<PeriodDayLogEntity>,
        symptoms: List<SymptomLogEntity>,
        painLogs: List<PainLogEntity>,
        remedySessions: List<RemedySessionEntity>,
        preferredLanguageCode: String,
        typicalCycleLengthDays: Int?,
        typicalPeriodDurationDays: Int?,
        regularity: CycleRegularity,
        exportedDateIso: String,
        dailyHabitLogs: List<DailyHabitLogEntity> = emptyList(),
        medicationReminders: List<MedicationReminderEntity> = emptyList(),
        dailyCheckIns: List<DailySymptomCheckInEntity> = emptyList(),
        reminderSettings: List<ReminderSettingEntity> = emptyList(),
        themeAppearance: ThemeAppearance = ThemeAppearance.SYSTEM,
        themePalette: ThemePalette = ThemePalette.PLUM_IVORY,
        profileIcon: ProfileAvatarIcon = ProfileAvatarIcon.BLOOM,
        patternAlertsEnabled: Boolean = true,
        aiInsightsEnabled: Boolean = false,
        phaseJournalEntries: List<PhaseJournalEntryEntity> = emptyList(),
        trackingMode: CycleTrackingMode = CycleTrackingMode.STANDARD,
        pregnancyLmpDate: String? = null,
        pregnancyDueDate: String? = null,
        fertilityObservations: List<FertilityObservationEntity> = emptyList(),
        healthRecords: List<HealthRecordEntity> = emptyList(),
        pregnancyCheckIns: List<PregnancyCheckInEntity> = emptyList(),
        perimenopauseLogs: List<PerimenopauseLogEntity> = emptyList(),
        smokingStatus: SmokingStatus = SmokingStatus.UNSPECIFIED,
    ): String {
        val root = JSONObject()
        root.put("schemaVersion", 1)
        root.put("app", "CycleCare")
        root.put("exportedDate", exportedDateIso)
        root.put("storageModel", "local_room_sqlite_sqlcipher")

        val summaryObj = JSONObject().apply {
            put("periods", periods.size)
            put("dailyFlowLogs", dayLogs.size)
            put("symptoms", symptoms.size)
            put("painLogs", painLogs.size)
            put("remedySessions", remedySessions.size)
            put("dailyHabitLogs", dailyHabitLogs.size)
            put("medicationReminders", medicationReminders.size)
            put("dailyCheckIns", dailyCheckIns.size)
            put("phaseJournalEntries", phaseJournalEntries.size)
            put("fertilityObservations", fertilityObservations.size)
            put("healthRecords", healthRecords.size)
            put("pregnancyCheckIns", pregnancyCheckIns.size)
            put("perimenopauseLogs", perimenopauseLogs.size)
        }
        root.put("summary", summaryObj)

        val profileObj = JSONObject().apply {
            put("preferredLanguage", preferredLanguageCode)
            put("typicalCycleLengthDays", typicalCycleLengthDays ?: JSONObject.NULL)
            put("typicalPeriodDurationDays", typicalPeriodDurationDays ?: JSONObject.NULL)
            put("regularity", regularity.name)
            put("themeAppearance", themeAppearance.name)
            put("themePalette", themePalette.name)
            put("profileIconId", profileIcon.name)
            put("patternAlertsEnabled", patternAlertsEnabled)
            put("aiInsightsEnabled", aiInsightsEnabled)
            put("trackingMode", trackingMode.name)
            put("pregnancyLmpDate", pregnancyLmpDate ?: JSONObject.NULL)
            put("pregnancyDueDate", pregnancyDueDate ?: JSONObject.NULL)
            put("smokingStatus", smokingStatus.name)
        }
        root.put("profilePreferences", profileObj)

        val periodsArray = JSONArray()
        periods.sortedByDescending { it.startDate }.forEach { entry ->
            periodsArray.put(
                JSONObject().apply {
                    put("id", entry.id)
                    put("startDate", entry.startDate)
                    put("endDate", entry.endDate ?: JSONObject.NULL)
                    put("status", entry.status)
                    put("notes", entry.notes ?: JSONObject.NULL)
                    put("createdAt", entry.createdAt)
                    put("updatedAt", entry.updatedAt)
                },
            )
        }
        root.put("periods", periodsArray)

        val dayLogsArray = JSONArray()
        dayLogs.sortedByDescending { it.date }.forEach { log ->
            dayLogsArray.put(
                JSONObject().apply {
                    put("id", log.id)
                    put("periodEntryId", log.periodEntryId)
                    put("date", log.date)
                    put("flow", log.flow)
                    put("notes", log.notes ?: JSONObject.NULL)
                },
            )
        }
        root.put("dailyFlowLogs", dayLogsArray)

        val symptomsArray = JSONArray()
        symptoms.sortedWith(compareByDescending<SymptomLogEntity> { it.date }.thenByDescending { it.recordedAt })
            .forEach { sym ->
                val label = runCatching { SymptomCategory.valueOf(sym.symptomCode).label }
                    .getOrDefault(sym.symptomCode)
                symptomsArray.put(
                    JSONObject().apply {
                        put("id", sym.id)
                        put("date", sym.date)
                        put("recordedAt", sym.recordedAt)
                        put("symptomCode", sym.symptomCode)
                        put("symptomLabel", label)
                        put("severity", sym.severity ?: JSONObject.NULL)
                        put("notes", sym.notes ?: JSONObject.NULL)
                        put("tags", sym.tags ?: JSONObject.NULL)
                    },
                )
            }
        root.put("symptoms", symptomsArray)

        val painArray = JSONArray()
        painLogs.sortedWith(compareByDescending<PainLogEntity> { it.date }.thenByDescending { it.recordedAt })
            .forEach { pain ->
                val locationLabel = runCatching { PainLocation.valueOf(pain.location).label }
                    .getOrDefault(pain.location)
                val typeLabel = runCatching { PainType.valueOf(pain.painType).label }
                    .getOrDefault(pain.painType)
                painArray.put(
                    JSONObject().apply {
                        put("id", pain.id)
                        put("date", pain.date)
                        put("recordedAt", pain.recordedAt)
                        put("intensity", pain.intensity)
                        put("location", pain.location)
                        put("locationLabel", locationLabel)
                        put("painType", pain.painType)
                        put("painTypeLabel", typeLabel)
                        put("durationMinutes", pain.durationMinutes ?: JSONObject.NULL)
                        put("associatedSymptoms", pain.associatedSymptoms ?: JSONObject.NULL)
                        put("notes", pain.notes ?: JSONObject.NULL)
                    },
                )
            }
        root.put("painLogs", painArray)

        val remedyArray = JSONArray()
        remedySessions.sortedByDescending { it.date }.forEach { rem ->
            val feedbackLabel = runCatching { RemedyFeedbackOption.valueOf(rem.feedback).label }
                .getOrDefault(rem.feedback)
            remedyArray.put(
                JSONObject().apply {
                    put("id", rem.id)
                    put("date", rem.date)
                    put("remedyCode", rem.remedyCode)
                    put("startedAt", rem.startedAt)
                    put("completedAt", rem.completedAt)
                    put("painBefore", rem.painBefore)
                    put("painAfter", rem.painAfter)
                    put("feedback", rem.feedback)
                    put("feedbackLabel", feedbackLabel)
                },
            )
        }
        root.put("remedySessions", remedyArray)

        val habitArray = JSONArray()
        dailyHabitLogs.sortedByDescending { it.date }.forEach { habit ->
            habitArray.put(
                JSONObject().apply {
                    put("date", habit.date)
                    put("waterMl", habit.waterMl)
                    put("waterGoalMl", habit.waterGoalMl)
                    put("walkingSteps", habit.walkingSteps)
                    put("runningMinutes", habit.runningMinutes)
                    put("stretchingMinutes", habit.stretchingMinutes)
                    put("herbalTeaCount", habit.herbalTeaCount)
                    put("balancedMealsCount", habit.balancedMealsCount)
                    put("junkFoodCount", habit.junkFoodCount)
                    put("highSugarCount", habit.highSugarCount)
                    put("caffeineCount", habit.caffeineCount)
                    put("smokingCount", habit.smokingCount)
                    put("updatedAt", habit.updatedAt)
                },
            )
        }
        root.put("dailyHabitLogs", habitArray)

        val medsArray = JSONArray()
        medicationReminders.sortedBy { it.localTime }.forEach { med ->
            medsArray.put(
                JSONObject().apply {
                    put("id", med.id)
                    put("name", med.name)
                    put("dosageOrNote", med.dosageOrNote)
                    put("localTime", med.localTime)
                    put("enabled", med.enabled)
                    put("discreetNotification", med.discreetNotification)
                    put("createdAt", med.createdAt)
                },
            )
        }
        root.put("medicationReminders", medsArray)

        val checkInsArray = JSONArray()
        dailyCheckIns.sortedByDescending { it.date }.forEach { checkIn ->
            checkInsArray.put(
                JSONObject().apply {
                    put("date", checkIn.date)
                    put("mood", checkIn.mood ?: JSONObject.NULL)
                    put("energyLevel", checkIn.energyLevel ?: JSONObject.NULL)
                    put("flowIntensity", checkIn.flowIntensity)
                    put("discomfortLevel", checkIn.discomfortLevel)
                    put("discomfortTagsCsv", checkIn.discomfortTagsCsv)
                    put("notes", checkIn.notes ?: JSONObject.NULL)
                    put("updatedAt", checkIn.updatedAt)
                },
            )
        }
        root.put("dailyCheckIns", checkInsArray)

        val phaseJournalsArray = JSONArray()
        phaseJournalEntries.sortedWith(
            compareByDescending<PhaseJournalEntryEntity> { it.date }.thenByDescending { it.updatedAt },
        ).forEach { entry ->
            phaseJournalsArray.put(
                JSONObject().apply {
                    put("id", entry.id)
                    put("date", entry.date)
                    put("cycleDay", entry.cycleDay ?: JSONObject.NULL)
                    put("phase", entry.phase)
                    put("contextTag", entry.contextTag ?: JSONObject.NULL)
                    put("title", entry.title ?: JSONObject.NULL)
                    put("reflectionText", entry.reflectionText)
                    put("moodContext", entry.moodContext ?: JSONObject.NULL)
                    put("createdAt", entry.createdAt)
                    put("updatedAt", entry.updatedAt)
                },
            )
        }
        root.put("phaseJournalEntries", phaseJournalsArray)

        val remindersArray = JSONArray()
        reminderSettings.forEach { setting ->
            remindersArray.put(
                JSONObject().apply {
                    put("id", setting.id)
                    put("reminderType", setting.reminderType)
                    put("enabled", setting.enabled)
                    put("localTime", setting.localTime)
                    put("leadDays", setting.leadDays)
                    put("discreetNotification", setting.discreetNotification)
                },
            )
        }
        root.put("reminderSettings", remindersArray)

        val fertilityArray = JSONArray()
        fertilityObservations.sortedByDescending { it.date }.forEach { obs ->
            fertilityArray.put(
                JSONObject().apply {
                    put("id", obs.id)
                    put("date", obs.date)
                    put("bbtCelsius", obs.bbtCelsius ?: JSONObject.NULL)
                    put("cervicalMucus", obs.cervicalMucus)
                    put("lhTestResult", obs.lhTestResult)
                    put("notes", obs.notes ?: JSONObject.NULL)
                    put("updatedAt", obs.updatedAt)
                },
            )
        }
        root.put("fertilityObservations", fertilityArray)

        val recordsArray = JSONArray()
        healthRecords.sortedByDescending { it.date }.forEach { rec ->
            recordsArray.put(
                JSONObject().apply {
                    put("id", rec.id)
                    put("date", rec.date)
                    put("category", rec.category)
                    put("title", rec.title)
                    put("providerName", rec.providerName ?: JSONObject.NULL)
                    put("summary", rec.summary)
                    put("createdAt", rec.createdAt)
                    put("updatedAt", rec.updatedAt)
                },
            )
        }
        root.put("healthRecords", recordsArray)

        val pregnancyArray = JSONArray()
        pregnancyCheckIns.sortedByDescending { it.date }.forEach { chk ->
            pregnancyArray.put(
                JSONObject().apply {
                    put("id", chk.id)
                    put("date", chk.date)
                    put("gestationalWeek", chk.gestationalWeek ?: JSONObject.NULL)
                    put("fetalMovementCount", chk.fetalMovementCount ?: JSONObject.NULL)
                    put("bloodPressureNote", chk.bloodPressureNote ?: JSONObject.NULL)
                    put("notes", chk.notes)
                    put("warningSignFlagged", chk.warningSignFlagged)
                    put("updatedAt", chk.updatedAt)
                },
            )
        }
        root.put("pregnancyCheckIns", pregnancyArray)

        val periArray = JSONArray()
        perimenopauseLogs.sortedByDescending { it.date }.forEach { log ->
            periArray.put(
                JSONObject().apply {
                    put("id", log.id)
                    put("date", log.date)
                    put("hotFlashCount", log.hotFlashCount)
                    put("nightSweatsSeverity", log.nightSweatsSeverity)
                    put("sleepDisruptionSeverity", log.sleepDisruptionSeverity)
                    put("cycleShiftNote", log.cycleShiftNote ?: JSONObject.NULL)
                    put("notes", log.notes ?: JSONObject.NULL)
                    put("updatedAt", log.updatedAt)
                },
            )
        }
        root.put("perimenopauseLogs", periArray)

        return root.toString(2)
    }

    private data class CsvRow(
        val sortDate: String,
        val recordType: String,
        val date: String,
        val endDate: String,
        val categoryOrStatus: String,
        val intensityOrFlow: String,
        val locationOrFeedback: String,
        val painAfter: String,
        val notes: String,
    )

    fun toCsv(
        periods: List<PeriodEntryEntity>,
        dayLogs: List<PeriodDayLogEntity>,
        symptoms: List<SymptomLogEntity>,
        painLogs: List<PainLogEntity>,
        remedySessions: List<RemedySessionEntity>,
        dailyHabitLogs: List<DailyHabitLogEntity> = emptyList(),
        medicationReminders: List<MedicationReminderEntity> = emptyList(),
        dailyCheckIns: List<DailySymptomCheckInEntity> = emptyList(),
        phaseJournalEntries: List<PhaseJournalEntryEntity> = emptyList(),
        fertilityObservations: List<FertilityObservationEntity> = emptyList(),
        healthRecords: List<HealthRecordEntity> = emptyList(),
        pregnancyCheckIns: List<PregnancyCheckInEntity> = emptyList(),
        perimenopauseLogs: List<PerimenopauseLogEntity> = emptyList(),
    ): String {
        val rows = mutableListOf<CsvRow>()

        periods.forEach { p ->
            rows += CsvRow(
                sortDate = p.startDate,
                recordType = "period",
                date = p.startDate,
                endDate = p.endDate.orEmpty(),
                categoryOrStatus = p.status,
                intensityOrFlow = "",
                locationOrFeedback = "",
                painAfter = "",
                notes = p.notes.orEmpty(),
            )
        }

        dayLogs.forEach { d ->
            rows += CsvRow(
                sortDate = d.date,
                recordType = "daily_flow",
                date = d.date,
                endDate = "",
                categoryOrStatus = "flow",
                intensityOrFlow = d.flow,
                locationOrFeedback = "",
                painAfter = "",
                notes = d.notes.orEmpty(),
            )
        }

        symptoms.forEach { s ->
            val label = runCatching { SymptomCategory.valueOf(s.symptomCode).label }
                .getOrDefault(s.symptomCode)
            rows += CsvRow(
                sortDate = s.date,
                recordType = "symptom",
                date = s.date,
                endDate = "",
                categoryOrStatus = label,
                intensityOrFlow = s.severity?.toString().orEmpty(),
                locationOrFeedback = "",
                painAfter = "",
                notes = s.notes.orEmpty(),
            )
        }

        painLogs.forEach { p ->
            val locationLabel = runCatching { PainLocation.valueOf(p.location).label }
                .getOrDefault(p.location)
            val typeLabel = runCatching { PainType.valueOf(p.painType).label }
                .getOrDefault(p.painType)
            rows += CsvRow(
                sortDate = p.date,
                recordType = "pain_log",
                date = p.date,
                endDate = "",
                categoryOrStatus = typeLabel,
                intensityOrFlow = p.intensity.toString(),
                locationOrFeedback = locationLabel,
                painAfter = "",
                notes = p.notes.orEmpty(),
            )
        }

        remedySessions.forEach { r ->
            val feedbackLabel = runCatching { RemedyFeedbackOption.valueOf(r.feedback).label }
                .getOrDefault(r.feedback)
            rows += CsvRow(
                sortDate = r.date,
                recordType = "remedy_session",
                date = r.date,
                endDate = "",
                categoryOrStatus = r.remedyCode,
                intensityOrFlow = r.painBefore.toString(),
                locationOrFeedback = feedbackLabel,
                painAfter = r.painAfter.toString(),
                notes = "",
            )
        }

        dailyHabitLogs.forEach { h ->
            val smokingNote = if (h.smokingCount > 0) ";smoking=${h.smokingCount}" else ""
            rows += CsvRow(
                sortDate = h.date,
                recordType = "daily_habit",
                date = h.date,
                endDate = "",
                categoryOrStatus = "water=${h.waterMl}ml/${h.waterGoalMl}ml;steps=${h.walkingSteps};run=${h.runningMinutes}m;stretch=${h.stretchingMinutes}m",
                intensityOrFlow = "tea=${h.herbalTeaCount};meal=${h.balancedMealsCount}",
                locationOrFeedback = "junk=${h.junkFoodCount};sugar=${h.highSugarCount};caffeine=${h.caffeineCount}$smokingNote",
                painAfter = "",
                notes = "",
            )
        }

        medicationReminders.forEach { med ->
            rows += CsvRow(
                sortDate = "9999-99-99",
                recordType = "medication_reminder",
                date = med.localTime,
                endDate = "",
                categoryOrStatus = med.name,
                intensityOrFlow = if (med.enabled) "enabled" else "paused",
                locationOrFeedback = if (med.discreetNotification) "discreet" else "detailed",
                painAfter = "",
                notes = med.dosageOrNote,
            )
        }

        dailyCheckIns.forEach { checkIn ->
            val moodLabel = checkIn.mood?.let { code ->
                runCatching { DailyMoodOption.valueOf(code).label }.getOrDefault(code)
            }.orEmpty()
            val flowLabel = runCatching { DailyFlowLevel.valueOf(checkIn.flowIntensity).label }
                .getOrDefault(checkIn.flowIntensity)
            rows += CsvRow(
                sortDate = checkIn.date,
                recordType = "daily_check_in",
                date = checkIn.date,
                endDate = "",
                categoryOrStatus = moodLabel,
                intensityOrFlow = flowLabel,
                locationOrFeedback = "discomfort=${checkIn.discomfortLevel}/10;tags=${checkIn.discomfortTagsCsv}",
                painAfter = "",
                notes = checkIn.notes.orEmpty(),
            )
        }

        phaseJournalEntries.forEach { entry ->
            val phaseLabel = runCatching { CyclePhase.valueOf(entry.phase).label }
                .getOrDefault(entry.phase)
            val tagLabel = entry.contextTag?.let { code ->
                runCatching { PhaseJournalTag.valueOf(code).label }.getOrDefault(code)
            }.orEmpty()
            val moodLabel = entry.moodContext?.let { code ->
                runCatching { DailyMoodOption.valueOf(code).label }.getOrDefault(code)
            }.orEmpty()
            val noteBody = listOfNotNull(entry.title, entry.reflectionText).joinToString(": ")
            rows += CsvRow(
                sortDate = entry.date,
                recordType = "phase_journal",
                date = entry.date,
                endDate = "",
                categoryOrStatus = phaseLabel,
                intensityOrFlow = entry.cycleDay?.let { "day=$it" }.orEmpty(),
                locationOrFeedback = listOf(tagLabel, moodLabel).filter { it.isNotEmpty() }.joinToString(";"),
                painAfter = "",
                notes = noteBody,
            )
        }

        fertilityObservations.forEach { obs ->
            val mucusLabel = runCatching { CervicalMucusType.valueOf(obs.cervicalMucus).label }.getOrDefault(obs.cervicalMucus)
            val lhLabel = runCatching { LhTestResult.valueOf(obs.lhTestResult).label }.getOrDefault(obs.lhTestResult)
            rows += CsvRow(
                sortDate = obs.date,
                recordType = "fertility_observation",
                date = obs.date,
                endDate = "",
                categoryOrStatus = obs.bbtCelsius?.let { "${it}°C" }.orEmpty(),
                intensityOrFlow = mucusLabel,
                locationOrFeedback = "LH=$lhLabel",
                painAfter = "",
                notes = obs.notes.orEmpty(),
            )
        }

        healthRecords.forEach { rec ->
            val catLabel = runCatching { HealthRecordCategory.valueOf(rec.category).label }.getOrDefault(rec.category)
            rows += CsvRow(
                sortDate = rec.date,
                recordType = "health_record",
                date = rec.date,
                endDate = "",
                categoryOrStatus = catLabel,
                intensityOrFlow = rec.title,
                locationOrFeedback = rec.providerName.orEmpty(),
                painAfter = "",
                notes = rec.summary,
            )
        }

        pregnancyCheckIns.forEach { chk ->
            rows += CsvRow(
                sortDate = chk.date,
                recordType = "pregnancy_checkin",
                date = chk.date,
                endDate = "",
                categoryOrStatus = chk.gestationalWeek?.let { "week=$it" }.orEmpty(),
                intensityOrFlow = chk.fetalMovementCount?.let { "kicks=$it" }.orEmpty(),
                locationOrFeedback = chk.bloodPressureNote.orEmpty(),
                painAfter = if (chk.warningSignFlagged) "warning_flagged" else "",
                notes = chk.notes,
            )
        }

        perimenopauseLogs.forEach { log ->
            rows += CsvRow(
                sortDate = log.date,
                recordType = "perimenopause_log",
                date = log.date,
                endDate = "",
                categoryOrStatus = "flashes=${log.hotFlashCount}",
                intensityOrFlow = "sweats=${log.nightSweatsSeverity}/10;sleep=${log.sleepDisruptionSeverity}/10",
                locationOrFeedback = log.cycleShiftNote.orEmpty(),
                painAfter = "",
                notes = log.notes.orEmpty(),
            )
        }

        val sorted = rows.sortedWith(
            compareByDescending<CsvRow> { it.sortDate }.thenBy { it.recordType },
        )

        val sb = StringBuilder()
        sb.appendLine(
            "record_type,date,end_date,category_or_status,intensity_or_flow,location_or_feedback,pain_after,notes",
        )
        sorted.forEach { r ->
            val line = listOf(
                r.recordType,
                r.date,
                r.endDate,
                r.categoryOrStatus,
                r.intensityOrFlow,
                r.locationOrFeedback,
                r.painAfter,
                r.notes,
            ).joinToString(",") { escapeCsvCell(it) }
            sb.appendLine(line)
        }
        return sb.toString().trimEnd()
    }

    fun escapeCsvCell(value: String): String {
        val needsQuotes = value.contains(',') ||
            value.contains('"') ||
            value.contains('\n') ||
            value.contains('\r')
        return if (needsQuotes) {
            "\"${value.replace("\"", "\"\"")}\""
        } else {
            value
        }
    }

    fun buildPreview(payload: String, maxLines: Int = 8): String {
        val lines = payload.lines()
        return if (lines.size <= maxLines) {
            payload
        } else {
            lines.take(maxLines).joinToString("\n") + "\n…"
        }
    }
}
