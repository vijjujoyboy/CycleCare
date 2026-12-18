package com.example.domain

import com.example.domain.model.AppLanguage
import com.example.domain.model.CervicalMucusType
import com.example.domain.model.CyclePhase
import com.example.domain.model.CycleRegularity
import com.example.domain.model.CycleTrackingMode
import com.example.domain.model.DailyEnergyLevel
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
import com.example.infrastructure.security.BackupDecryptResult
import com.example.ui.theme.ThemeAppearance
import com.example.ui.theme.ThemePalette
import org.json.JSONArray
import org.json.JSONObject

enum class BackupImportErrorCode {
    BACKUP_INVALID,
    BACKUP_VERSION_UNSUPPORTED,
    ENCRYPTION_KEY_UNAVAILABLE,
    PASSPHRASE_REQUIRED,
}

enum class ImportRestoreMode {
    REPLACE_ALL,
    MERGE,
}

data class ValidatedBackupBundle(
    val schemaVersion: Int,
    val exportedDate: String,
    val preferredLanguage: AppLanguage?,
    val typicalCycleLengthDays: Int?,
    val typicalPeriodDurationDays: Int?,
    val regularity: CycleRegularity,
    val themeAppearance: ThemeAppearance?,
    val themePalette: ThemePalette?,
    val profileIcon: ProfileAvatarIcon?,
    val patternAlertsEnabled: Boolean?,
    val aiInsightsEnabled: Boolean?,
    val trackingMode: CycleTrackingMode? = null,
    val pregnancyLmpDate: String? = null,
    val pregnancyDueDate: String? = null,
    val smokingStatus: SmokingStatus? = null,
    val periods: List<PeriodEntryEntity>,
    val dayLogs: List<PeriodDayLogEntity>,
    val symptoms: List<SymptomLogEntity>,
    val painLogs: List<PainLogEntity>,
    val remedySessions: List<RemedySessionEntity>,
    val dailyHabitLogs: List<DailyHabitLogEntity>,
    val medicationReminders: List<MedicationReminderEntity>,
    val dailyCheckIns: List<DailySymptomCheckInEntity>,
    val reminderSettings: List<ReminderSettingEntity>,
    val phaseJournalEntries: List<PhaseJournalEntryEntity> = emptyList(),
    val fertilityObservations: List<FertilityObservationEntity> = emptyList(),
    val healthRecords: List<HealthRecordEntity> = emptyList(),
    val pregnancyCheckIns: List<PregnancyCheckInEntity> = emptyList(),
    val perimenopauseLogs: List<PerimenopauseLogEntity> = emptyList(),
) {
    val totalRecordCount: Int
        get() = periods.size +
            dayLogs.size +
            symptoms.size +
            painLogs.size +
            remedySessions.size +
            dailyHabitLogs.size +
            medicationReminders.size +
            dailyCheckIns.size +
            phaseJournalEntries.size +
            fertilityObservations.size +
            healthRecords.size +
            pregnancyCheckIns.size +
            perimenopauseLogs.size
}

sealed interface BackupImportResult {
    data class Success(val bundle: ValidatedBackupBundle) : BackupImportResult
    data class Failure(
        val errorCode: BackupImportErrorCode,
        val message: String,
    ) : BackupImportResult
}

object BackupImporter {
    private const val SUPPORTED_SCHEMA_VERSION = 1
    private val timeRegex = Regex("""^([01]\d|2[0-3]):[0-5]\d$""")

    fun parseAndValidate(
        rawContent: String,
        passphrase: String = "",
    ): BackupImportResult {
        val trimmed = rawContent.trim()
        if (trimmed.isEmpty()) {
            return BackupImportResult.Failure(
                BackupImportErrorCode.BACKUP_INVALID,
                "The selected backup file is empty.",
            )
        }

        val outerJson = runCatching { JSONObject(trimmed) }.getOrNull()
            ?: return BackupImportResult.Failure(
                BackupImportErrorCode.BACKUP_INVALID,
                "Backup file is not valid JSON or encrypted CycleCare backup.",
            )

        val plaintextJson = if (outerJson.has("format") &&
            outerJson.optString("format").startsWith("cyclecare_encrypted_")
        ) {
            if (passphrase.isEmpty()) {
                return BackupImportResult.Failure(
                    BackupImportErrorCode.PASSPHRASE_REQUIRED,
                    "Enter the passphrase used when this encrypted backup was created.",
                )
            }
            when (val decrypted = BackupCrypto.decrypt(trimmed, passphrase)) {
                is BackupDecryptResult.Success -> decrypted.plaintextJson
                BackupDecryptResult.UnsupportedFormat -> {
                    return BackupImportResult.Failure(
                        BackupImportErrorCode.BACKUP_VERSION_UNSUPPORTED,
                        "This encrypted backup uses an unsupported format version.",
                    )
                }
                BackupDecryptResult.WrongPassphraseOrCorrupted -> {
                    return BackupImportResult.Failure(
                        BackupImportErrorCode.ENCRYPTION_KEY_UNAVAILABLE,
                        "Incorrect passphrase or tampered encrypted backup file.",
                    )
                }
                BackupDecryptResult.InvalidEnvelope,
                BackupDecryptResult.NotEncryptedEnvelope,
                -> {
                    return BackupImportResult.Failure(
                        BackupImportErrorCode.BACKUP_INVALID,
                        "Encrypted backup header is incomplete or corrupted.",
                    )
                }
            }
        } else {
            trimmed
        }

        val root = runCatching { JSONObject(plaintextJson) }.getOrNull()
            ?: return BackupImportResult.Failure(
                BackupImportErrorCode.BACKUP_INVALID,
                "Backup payload is corrupted and cannot be parsed.",
            )

        val appName = root.optString("app", "")
        if (appName != "CycleCare") {
            return BackupImportResult.Failure(
                BackupImportErrorCode.BACKUP_INVALID,
                "This file is not a CycleCare backup.",
            )
        }

        if (!root.has("schemaVersion")) {
            return BackupImportResult.Failure(
                BackupImportErrorCode.BACKUP_INVALID,
                "Backup file is missing schemaVersion.",
            )
        }
        val schemaVersion = root.optInt("schemaVersion", -1)
        if (schemaVersion !in setOf(1, 2)) {
            return BackupImportResult.Failure(
                BackupImportErrorCode.BACKUP_VERSION_UNSUPPORTED,
                "Unsupported backup schema version ($schemaVersion). Expected version $SUPPORTED_SCHEMA_VERSION.",
            )
        }

        val exportedDate = root.optString("exportedDate", "")
        if (exportedDate.isNotBlank() && !CycleCalculator.isValidIsoDate(exportedDate)) {
            return BackupImportResult.Failure(
                BackupImportErrorCode.BACKUP_INVALID,
                "Backup exportedDate is invalid.",
            )
        }

        // Profile preferences (optional block, validated if present)
        val profileObj = root.optJSONObject("profilePreferences")
        val langCode = profileObj?.optString("preferredLanguage", "")?.takeIf { it.isNotBlank() }
        val preferredLanguage = langCode?.let { code ->
            AppLanguage.entries.firstOrNull { it.code == code }
        }
        val typicalCycleLength = profileObj?.optIntNullable("typicalCycleLengthDays")
            ?.takeIf { it in 15..120 }
        val typicalPeriodDuration = profileObj?.optIntNullable("typicalPeriodDurationDays")
            ?.takeIf { it in 1..20 }
        val regularity = profileObj?.optString("regularity", "")
            ?.takeIf { it.isNotBlank() }
            ?.let { raw -> runCatching { CycleRegularity.valueOf(raw) }.getOrNull() }
            ?: CycleRegularity.NOT_SURE
        val themeAppearance = profileObj?.optString("themeAppearance", "")
            ?.takeIf { it.isNotBlank() }
            ?.let { raw -> runCatching { ThemeAppearance.valueOf(raw) }.getOrNull() }
        val themePalette = profileObj?.optString("themePalette", "")
            ?.takeIf { it.isNotBlank() }
            ?.let { raw -> runCatching { ThemePalette.valueOf(raw) }.getOrNull() }
        val profileIcon = profileObj?.optString("profileIconId", "")
            ?.takeIf { it.isNotBlank() }
            ?.let { raw -> runCatching { ProfileAvatarIcon.valueOf(raw) }.getOrNull() }
        val patternAlertsEnabled = if (profileObj != null && profileObj.has("patternAlertsEnabled")) {
            profileObj.optBoolean("patternAlertsEnabled", true)
        } else null
        val aiInsightsEnabled = if (profileObj != null && profileObj.has("aiInsightsEnabled")) {
            profileObj.optBoolean("aiInsightsEnabled", false)
        } else null
        val trackingMode = profileObj?.optString("trackingMode", "")
            ?.takeIf { it.isNotBlank() }
            ?.let { raw -> runCatching { CycleTrackingMode.valueOf(raw) }.getOrNull() }
        val pregnancyLmpDate = profileObj?.optStringNullable("pregnancyLmpDate")
            ?.takeIf { CycleCalculator.isValidIsoDate(it) }
        val pregnancyDueDate = profileObj?.optStringNullable("pregnancyDueDate")
            ?.takeIf { CycleCalculator.isValidIsoDate(it) }
        val smokingStatus = profileObj?.optString("smokingStatus", "")
            ?.takeIf { it.isNotBlank() }
            ?.let { raw -> runCatching { SmokingStatus.valueOf(raw) }.getOrNull() }

        // Parse & strictly validate all record collections before returning Success
        val periods = parsePeriods(root.optJSONArray("periods"))
            ?: return BackupImportResult.Failure(
                BackupImportErrorCode.BACKUP_INVALID,
                "Backup contains invalid period entries.",
            )
        val periodIds = periods.map { it.id }.toSet()

        val dayLogs = parseDayLogs(root.optJSONArray("dailyFlowLogs"), periodIds)
            ?: return BackupImportResult.Failure(
                BackupImportErrorCode.BACKUP_INVALID,
                "Backup contains invalid daily flow logs or orphaned period references.",
            )

        val symptoms = parseSymptoms(root.optJSONArray("symptoms"))
            ?: return BackupImportResult.Failure(
                BackupImportErrorCode.BACKUP_INVALID,
                "Backup contains invalid symptom records.",
            )

        val painLogs = parsePainLogs(root.optJSONArray("painLogs"))
            ?: return BackupImportResult.Failure(
                BackupImportErrorCode.BACKUP_INVALID,
                "Backup contains invalid pain logs.",
            )

        val remedySessions = parseRemedySessions(root.optJSONArray("remedySessions"))
            ?: return BackupImportResult.Failure(
                BackupImportErrorCode.BACKUP_INVALID,
                "Backup contains invalid comfort remedy sessions.",
            )

        val dailyHabitLogs = parseHabitLogs(root.optJSONArray("dailyHabitLogs"))
            ?: return BackupImportResult.Failure(
                BackupImportErrorCode.BACKUP_INVALID,
                "Backup contains invalid daily habit logs.",
            )

        val medicationReminders = parseMedicationReminders(root.optJSONArray("medicationReminders"))
            ?: return BackupImportResult.Failure(
                BackupImportErrorCode.BACKUP_INVALID,
                "Backup contains invalid medication reminder entries.",
            )

        val dailyCheckIns = parseDailyCheckIns(root.optJSONArray("dailyCheckIns"))
            ?: return BackupImportResult.Failure(
                BackupImportErrorCode.BACKUP_INVALID,
                "Backup contains invalid daily check-in records.",
            )

        val reminderSettings = parseReminderSettings(root.optJSONArray("reminderSettings"))
            ?: return BackupImportResult.Failure(
                BackupImportErrorCode.BACKUP_INVALID,
                "Backup contains invalid reminder settings.",
            )

        val phaseJournalEntries = parsePhaseJournalEntries(root.optJSONArray("phaseJournalEntries"))
            ?: return BackupImportResult.Failure(
                BackupImportErrorCode.BACKUP_INVALID,
                "Backup contains invalid phase journal entries.",
            )

        val fertilityObservations = parseFertilityObservations(root.optJSONArray("fertilityObservations"))
            ?: return BackupImportResult.Failure(
                BackupImportErrorCode.BACKUP_INVALID,
                "Backup contains invalid fertility observation records.",
            )

        val healthRecords = parseHealthRecords(root.optJSONArray("healthRecords"))
            ?: return BackupImportResult.Failure(
                BackupImportErrorCode.BACKUP_INVALID,
                "Backup contains invalid health records.",
            )

        val pregnancyCheckIns = parsePregnancyCheckIns(root.optJSONArray("pregnancyCheckIns"))
            ?: return BackupImportResult.Failure(
                BackupImportErrorCode.BACKUP_INVALID,
                "Backup contains invalid pregnancy check-in records.",
            )

        val perimenopauseLogs = parsePerimenopauseLogs(root.optJSONArray("perimenopauseLogs"))
            ?: return BackupImportResult.Failure(
                BackupImportErrorCode.BACKUP_INVALID,
                "Backup contains invalid perimenopause logs.",
            )

        val bundle = ValidatedBackupBundle(
            schemaVersion = schemaVersion,
            exportedDate = exportedDate,
            preferredLanguage = preferredLanguage,
            typicalCycleLengthDays = typicalCycleLength,
            typicalPeriodDurationDays = typicalPeriodDuration,
            regularity = regularity,
            themeAppearance = themeAppearance,
            themePalette = themePalette,
            profileIcon = profileIcon,
            patternAlertsEnabled = patternAlertsEnabled,
            aiInsightsEnabled = aiInsightsEnabled,
            trackingMode = trackingMode,
            pregnancyLmpDate = pregnancyLmpDate,
            pregnancyDueDate = pregnancyDueDate,
            smokingStatus = smokingStatus,
            periods = periods,
            dayLogs = dayLogs,
            symptoms = symptoms,
            painLogs = painLogs,
            remedySessions = remedySessions,
            dailyHabitLogs = dailyHabitLogs,
            medicationReminders = medicationReminders,
            dailyCheckIns = dailyCheckIns,
            reminderSettings = reminderSettings,
            phaseJournalEntries = phaseJournalEntries,
            fertilityObservations = fertilityObservations,
            healthRecords = healthRecords,
            pregnancyCheckIns = pregnancyCheckIns,
            perimenopauseLogs = perimenopauseLogs,
        )
        return BackupImportResult.Success(bundle)
    }

    private fun parsePeriods(array: JSONArray?): List<PeriodEntryEntity>? {
        if (array == null) return emptyList()
        val result = ArrayList<PeriodEntryEntity>(array.length())
        val now = System.currentTimeMillis()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: return null
            val id = obj.optString("id", "").trim()
            val startDate = obj.optString("startDate", "").trim()
            val endDate = obj.optStringNullable("endDate")?.trim()
            val status = obj.optString("status", "completed").trim()
            if (id.isEmpty() || !CycleCalculator.isValidIsoDate(startDate)) return null
            if (endDate != null) {
                if (!CycleCalculator.isValidIsoDate(endDate)) return null
                val span = CycleCalculator.daysBetween(startDate, endDate) ?: return null
                if (span < 0) return null
            }
            if (status !in setOf("ongoing", "completed")) return null
            result += PeriodEntryEntity(
                id = id,
                startDate = startDate,
                endDate = endDate,
                status = status,
                notes = obj.optStringNullable("notes"),
                createdAt = obj.optLong("createdAt", now),
                updatedAt = obj.optLong("updatedAt", now),
            )
        }
        return result
    }

    private fun parseDayLogs(array: JSONArray?, validPeriodIds: Set<String>): List<PeriodDayLogEntity>? {
        if (array == null) return emptyList()
        val result = ArrayList<PeriodDayLogEntity>(array.length())
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: return null
            val id = obj.optString("id", "").trim()
            val periodEntryId = obj.optString("periodEntryId", "").trim()
            val date = obj.optString("date", "").trim()
            val flow = obj.optString("flow", "").trim().lowercase()
            if (id.isEmpty() || periodEntryId !in validPeriodIds || !CycleCalculator.isValidIsoDate(date)) return null
            if (flow !in setOf("spotting", "light", "medium", "heavy")) return null
            result += PeriodDayLogEntity(
                id = id,
                periodEntryId = periodEntryId,
                date = date,
                flow = flow,
                notes = obj.optStringNullable("notes"),
            )
        }
        return result
    }

    private fun parseSymptoms(array: JSONArray?): List<SymptomLogEntity>? {
        if (array == null) return emptyList()
        val result = ArrayList<SymptomLogEntity>(array.length())
        val now = System.currentTimeMillis()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: return null
            val id = obj.optString("id", "").trim()
            val date = obj.optString("date", "").trim()
            val code = obj.optString("symptomCode", "").trim()
            val severity = obj.optIntNullable("severity")
            if (id.isEmpty() || !CycleCalculator.isValidIsoDate(date)) return null
            if (runCatching { SymptomCategory.valueOf(code) }.isFailure) return null
            if (severity != null && severity !in 1..10) return null
            result += SymptomLogEntity(
                id = id,
                date = date,
                recordedAt = obj.optLong("recordedAt", now),
                symptomCode = code,
                severity = severity,
                notes = obj.optStringNullable("notes"),
                tags = obj.optStringNullable("tags"),
            )
        }
        return result
    }

    private fun parsePainLogs(array: JSONArray?): List<PainLogEntity>? {
        if (array == null) return emptyList()
        val result = ArrayList<PainLogEntity>(array.length())
        val now = System.currentTimeMillis()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: return null
            val id = obj.optString("id", "").trim()
            val date = obj.optString("date", "").trim()
            val intensity = obj.optInt("intensity", -1)
            val location = obj.optString("location", "").trim()
            val painType = obj.optString("painType", "").trim()
            if (id.isEmpty() || !CycleCalculator.isValidIsoDate(date) || intensity !in 1..10) return null
            if (runCatching { PainLocation.valueOf(location) }.isFailure) return null
            if (runCatching { PainType.valueOf(painType) }.isFailure) return null
            result += PainLogEntity(
                id = id,
                date = date,
                recordedAt = obj.optLong("recordedAt", now),
                intensity = intensity,
                location = location,
                painType = painType,
                durationMinutes = obj.optIntNullable("durationMinutes"),
                associatedSymptoms = obj.optStringNullable("associatedSymptoms"),
                notes = obj.optStringNullable("notes"),
            )
        }
        return result
    }

    private fun parseRemedySessions(array: JSONArray?): List<RemedySessionEntity>? {
        if (array == null) return emptyList()
        val result = ArrayList<RemedySessionEntity>(array.length())
        val now = System.currentTimeMillis()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: return null
            val id = obj.optString("id", "").trim()
            val date = obj.optString("date", "").trim()
            val remedyCode = obj.optString("remedyCode", "").trim()
            val painBefore = obj.optInt("painBefore", -1)
            val painAfter = obj.optInt("painAfter", -1)
            val feedback = obj.optString("feedback", "").trim()
            if (id.isEmpty() || !CycleCalculator.isValidIsoDate(date) || remedyCode.isEmpty()) return null
            if (painBefore !in 0..10 || painAfter !in 0..10) return null
            if (runCatching { RemedyFeedbackOption.valueOf(feedback) }.isFailure) return null
            result += RemedySessionEntity(
                id = id,
                date = date,
                remedyCode = remedyCode,
                startedAt = obj.optLong("startedAt", now),
                completedAt = obj.optLong("completedAt", now),
                painBefore = painBefore,
                painAfter = painAfter,
                feedback = feedback,
            )
        }
        return result
    }

    private fun parseHabitLogs(array: JSONArray?): List<DailyHabitLogEntity>? {
        if (array == null) return emptyList()
        val result = ArrayList<DailyHabitLogEntity>(array.length())
        val now = System.currentTimeMillis()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: return null
            val date = obj.optString("date", "").trim()
            if (!CycleCalculator.isValidIsoDate(date)) return null
            result += DailyHabitLogEntity(
                date = date,
                waterMl = obj.optInt("waterMl", 0).coerceIn(0, 6000),
                waterGoalMl = obj.optInt("waterGoalMl", 2000).coerceIn(1000, 4000),
                walkingSteps = obj.optInt("walkingSteps", 0).coerceIn(0, 50_000),
                runningMinutes = obj.optInt("runningMinutes", 0).coerceIn(0, 300),
                stretchingMinutes = obj.optInt("stretchingMinutes", 0).coerceIn(0, 240),
                herbalTeaCount = obj.optInt("herbalTeaCount", 0).coerceIn(0, 20),
                balancedMealsCount = obj.optInt("balancedMealsCount", 0).coerceIn(0, 12),
                junkFoodCount = obj.optInt("junkFoodCount", 0).coerceIn(0, 20),
                highSugarCount = obj.optInt("highSugarCount", 0).coerceIn(0, 20),
                caffeineCount = obj.optInt("caffeineCount", 0).coerceIn(0, 15),
                smokingCount = obj.optInt("smokingCount", 0).coerceIn(0, 60),
                updatedAt = obj.optLong("updatedAt", now),
            )
        }
        return result
    }

    private fun parseMedicationReminders(array: JSONArray?): List<MedicationReminderEntity>? {
        if (array == null) return emptyList()
        val result = ArrayList<MedicationReminderEntity>(array.length())
        val now = System.currentTimeMillis()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: return null
            val id = obj.optString("id", "").trim()
            val name = obj.optString("name", "").trim()
            val localTime = obj.optString("localTime", "09:00").trim()
            if (id.isEmpty() || name.isEmpty() || !timeRegex.matches(localTime)) return null
            result += MedicationReminderEntity(
                id = id,
                name = name,
                dosageOrNote = obj.optString("dosageOrNote", ""),
                localTime = localTime,
                enabled = obj.optBoolean("enabled", true),
                discreetNotification = obj.optBoolean("discreetNotification", true),
                createdAt = obj.optLong("createdAt", now),
            )
        }
        return result
    }

    private fun parseDailyCheckIns(array: JSONArray?): List<DailySymptomCheckInEntity>? {
        if (array == null) return emptyList()
        val result = ArrayList<DailySymptomCheckInEntity>(array.length())
        val now = System.currentTimeMillis()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: return null
            val date = obj.optString("date", "").trim()
            val mood = obj.optStringNullable("mood")?.trim()
            val energyLevel = obj.optStringNullable("energyLevel")?.trim()
            val flowIntensity = obj.optString("flowIntensity", DailyFlowLevel.NONE.name).trim()
            val discomfortLevel = obj.optInt("discomfortLevel", 0)
            if (!CycleCalculator.isValidIsoDate(date)) return null
            if (mood != null && runCatching { DailyMoodOption.valueOf(mood) }.isFailure) return null
            if (energyLevel != null && runCatching { DailyEnergyLevel.valueOf(energyLevel) }.isFailure) return null
            if (runCatching { DailyFlowLevel.valueOf(flowIntensity) }.isFailure) return null
            if (discomfortLevel !in 0..10) return null
            result += DailySymptomCheckInEntity(
                date = date,
                mood = mood,
                energyLevel = energyLevel,
                flowIntensity = flowIntensity,
                discomfortLevel = discomfortLevel,
                discomfortTagsCsv = obj.optString("discomfortTagsCsv", ""),
                notes = obj.optStringNullable("notes"),
                updatedAt = obj.optLong("updatedAt", now),
            )
        }
        return result
    }

    private fun parseReminderSettings(array: JSONArray?): List<ReminderSettingEntity>? {
        if (array == null) return emptyList()
        val result = ArrayList<ReminderSettingEntity>(array.length())
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: return null
            val id = obj.optString("id", "").trim()
            val reminderType = obj.optString("reminderType", id).trim()
            val localTime = obj.optString("localTime", "09:00").trim()
            if (id.isEmpty() || runCatching { ReminderType.valueOf(reminderType) }.isFailure) return null
            if (!timeRegex.matches(localTime)) return null
            result += ReminderSettingEntity(
                id = id,
                reminderType = reminderType,
                enabled = obj.optBoolean("enabled", false),
                localTime = localTime,
                leadDays = obj.optInt("leadDays", 2).coerceIn(0, 14),
                discreetNotification = obj.optBoolean("discreetNotification", true),
            )
        }
        return result
    }

    private fun parsePhaseJournalEntries(array: JSONArray?): List<PhaseJournalEntryEntity>? {
        if (array == null) return emptyList()
        val result = ArrayList<PhaseJournalEntryEntity>(array.length())
        val now = System.currentTimeMillis()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: return null
            val id = obj.optString("id", "").trim()
            val date = obj.optString("date", "").trim()
            val phase = obj.optString("phase", "").trim()
            val reflectionText = obj.optString("reflectionText", "").trim()
            val contextTag = obj.optStringNullable("contextTag")?.trim()
            val moodContext = obj.optStringNullable("moodContext")?.trim()
            if (id.isEmpty() || !CycleCalculator.isValidIsoDate(date) || reflectionText.isEmpty()) return null
            if (runCatching { CyclePhase.valueOf(phase) }.isFailure) return null
            if (contextTag != null && runCatching { PhaseJournalTag.valueOf(contextTag) }.isFailure) return null
            if (moodContext != null && runCatching { DailyMoodOption.valueOf(moodContext) }.isFailure) return null
            result += PhaseJournalEntryEntity(
                id = id,
                date = date,
                cycleDay = obj.optIntNullable("cycleDay"),
                phase = phase,
                contextTag = contextTag,
                title = obj.optStringNullable("title"),
                reflectionText = reflectionText,
                moodContext = moodContext,
                createdAt = obj.optLong("createdAt", now),
                updatedAt = obj.optLong("updatedAt", now),
            )
        }
        return result
    }

    private fun parseFertilityObservations(array: JSONArray?): List<FertilityObservationEntity>? {
        if (array == null) return emptyList()
        val result = ArrayList<FertilityObservationEntity>(array.length())
        val now = System.currentTimeMillis()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: return null
            val id = obj.optString("id", "").trim()
            val date = obj.optString("date", "").trim()
            val mucus = obj.optString("cervicalMucus", CervicalMucusType.NONE.name).trim()
            val lh = obj.optString("lhTestResult", LhTestResult.NOT_TESTED.name).trim()
            val bbt = if (obj.has("bbtCelsius") && !obj.isNull("bbtCelsius")) {
                runCatching { obj.getDouble("bbtCelsius") }.getOrNull() ?: return null
            } else null
            if (id.isEmpty() || !CycleCalculator.isValidIsoDate(date)) return null
            if (bbt != null && (bbt < 35.0 || bbt > 41.0)) return null
            if (runCatching { CervicalMucusType.valueOf(mucus) }.isFailure) return null
            if (runCatching { LhTestResult.valueOf(lh) }.isFailure) return null
            result += FertilityObservationEntity(
                id = id,
                date = date,
                bbtCelsius = bbt,
                cervicalMucus = mucus,
                lhTestResult = lh,
                notes = obj.optStringNullable("notes"),
                updatedAt = obj.optLong("updatedAt", now),
            )
        }
        return result
    }

    private fun parseHealthRecords(array: JSONArray?): List<HealthRecordEntity>? {
        if (array == null) return emptyList()
        val result = ArrayList<HealthRecordEntity>(array.length())
        val now = System.currentTimeMillis()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: return null
            val id = obj.optString("id", "").trim()
            val date = obj.optString("date", "").trim()
            val category = obj.optString("category", "").trim()
            val title = obj.optString("title", "").trim()
            val summary = obj.optString("summary", "").trim()
            if (id.isEmpty() || !CycleCalculator.isValidIsoDate(date) || title.isEmpty() || summary.isEmpty()) return null
            if (runCatching { HealthRecordCategory.valueOf(category) }.isFailure) return null
            result += HealthRecordEntity(
                id = id,
                date = date,
                category = category,
                title = title,
                providerName = obj.optStringNullable("providerName"),
                summary = summary,
                attachmentUri = null,
                createdAt = obj.optLong("createdAt", now),
                updatedAt = obj.optLong("updatedAt", now),
            )
        }
        return result
    }

    private fun parsePregnancyCheckIns(array: JSONArray?): List<PregnancyCheckInEntity>? {
        if (array == null) return emptyList()
        val result = ArrayList<PregnancyCheckInEntity>(array.length())
        val now = System.currentTimeMillis()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: return null
            val id = obj.optString("id", "").trim()
            val date = obj.optString("date", "").trim()
            val notes = obj.optString("notes", "").trim()
            if (id.isEmpty() || !CycleCalculator.isValidIsoDate(date) || notes.isEmpty()) return null
            result += PregnancyCheckInEntity(
                id = id,
                date = date,
                gestationalWeek = obj.optIntNullable("gestationalWeek")?.coerceIn(1, 44),
                fetalMovementCount = obj.optIntNullable("fetalMovementCount")?.coerceIn(0, 200),
                bloodPressureNote = obj.optStringNullable("bloodPressureNote"),
                notes = notes,
                warningSignFlagged = obj.optBoolean("warningSignFlagged", false),
                updatedAt = obj.optLong("updatedAt", now),
            )
        }
        return result
    }

    private fun parsePerimenopauseLogs(array: JSONArray?): List<PerimenopauseLogEntity>? {
        if (array == null) return emptyList()
        val result = ArrayList<PerimenopauseLogEntity>(array.length())
        val now = System.currentTimeMillis()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: return null
            val id = obj.optString("id", "").trim()
            val date = obj.optString("date", "").trim()
            if (id.isEmpty() || !CycleCalculator.isValidIsoDate(date)) return null
            result += PerimenopauseLogEntity(
                id = id,
                date = date,
                hotFlashCount = obj.optInt("hotFlashCount", 0).coerceIn(0, 50),
                nightSweatsSeverity = obj.optInt("nightSweatsSeverity", 0).coerceIn(0, 10),
                sleepDisruptionSeverity = obj.optInt("sleepDisruptionSeverity", 0).coerceIn(0, 10),
                cycleShiftNote = obj.optStringNullable("cycleShiftNote"),
                notes = obj.optStringNullable("notes"),
                updatedAt = obj.optLong("updatedAt", now),
            )
        }
        return result
    }

    private fun JSONObject.optStringNullable(key: String): String? {
        if (!has(key) || isNull(key)) return null
        return optString(key).takeIf { it.isNotEmpty() && it != "null" }
    }

    private fun JSONObject.optIntNullable(key: String): Int? {
        if (!has(key) || isNull(key)) return null
        return runCatching { getInt(key) }.getOrNull()
    }
}
