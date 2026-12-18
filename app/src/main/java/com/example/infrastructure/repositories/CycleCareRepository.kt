package com.example.infrastructure.repositories

import androidx.room.withTransaction
import com.example.domain.CycleCalculator
import com.example.domain.DetectedSymptomAlert
import com.example.domain.ImportRestoreMode
import com.example.domain.ValidatedBackupBundle
import com.example.domain.model.AppLanguage
import com.example.domain.model.CyclePhase
import com.example.domain.model.CycleRegularity
import com.example.domain.model.DailyEnergyLevel
import com.example.domain.model.DailyFlowLevel
import com.example.domain.model.DailyHabitCounterType
import com.example.domain.model.DailyMoodOption
import com.example.domain.model.FlowIntensity
import com.example.domain.model.PainLocation
import com.example.domain.model.PainType
import com.example.domain.model.PhaseJournalTag
import com.example.domain.model.ProfileAvatarIcon
import com.example.domain.model.RemedyFeedbackOption
import com.example.domain.model.ReminderType
import com.example.domain.model.SmokingStatus
import com.example.domain.model.SymptomCategory
import com.example.infrastructure.database.AppProfileEntity
import com.example.infrastructure.database.CycleCareDatabase
import com.example.infrastructure.database.DailyHabitLogEntity
import com.example.infrastructure.database.DailySymptomCheckInEntity
import com.example.infrastructure.database.MedicationReminderEntity
import com.example.infrastructure.database.MonthlyMoodStatTuple
import com.example.infrastructure.database.MonthlySymptomStatTuple
import com.example.infrastructure.database.PainLogEntity
import com.example.infrastructure.database.PeriodDayLogEntity
import com.example.infrastructure.database.PeriodEntryEntity
import com.example.infrastructure.database.PhaseJournalEntryEntity
import com.example.infrastructure.database.RemedySessionEntity
import com.example.infrastructure.database.ReminderSettingEntity
import com.example.infrastructure.database.SymptomLogEntity
import com.example.infrastructure.database.SymptomPatternAlertEntity
import com.example.ui.theme.ThemeAppearance
import com.example.ui.theme.ThemePalette
import kotlinx.coroutines.flow.Flow
import java.util.TimeZone
import java.util.UUID

sealed class PersistenceResult<out T> {
    data class Success<T>(val data: T) : PersistenceResult<T>()
    data class Failure(val errorCode: CycleCareErrorCode, val message: String) : PersistenceResult<Nothing>()
}

enum class CycleCareErrorCode {
    VALIDATION_ERROR,
    CONFLICTING_PERIOD,
    DATABASE_UNAVAILABLE,
}

class CycleCareRepository(
    private val database: CycleCareDatabase,
) {
    private val profileDao = database.appProfileDao()
    private val periodDao = database.periodDao()
    private val symptomDao = database.symptomDao()
    private val painAndRemedyDao = database.painAndRemedyDao()
    private val reminderDao = database.reminderDao()
    private val dailyHabitDao = database.dailyHabitDao()
    private val medicationReminderDao = database.medicationReminderDao()
    private val symptomPatternAlertDao = database.symptomPatternAlertDao()
    private val dailyCheckInDao = database.dailyCheckInDao()
    private val phaseJournalDao = database.phaseJournalDao()
    val lifeStageStore = LifeStageStore(database)

    val profileFlow: Flow<AppProfileEntity?> = profileDao.observeProfile()
    val periodsFlow: Flow<List<PeriodEntryEntity>> = periodDao.observeAllPeriods()
    val periodDayLogsFlow: Flow<List<PeriodDayLogEntity>> = periodDao.observeAllDayLogs()
    val symptomsFlow: Flow<List<SymptomLogEntity>> = symptomDao.observeAllSymptoms()
    val painLogsFlow: Flow<List<PainLogEntity>> = painAndRemedyDao.observeAllPainLogs()
    val remedySessionsFlow: Flow<List<RemedySessionEntity>> = painAndRemedyDao.observeAllRemedySessions()
    val remindersFlow: Flow<List<ReminderSettingEntity>> = reminderDao.observeReminderSettings()
    val dailyHabitLogsFlow: Flow<List<DailyHabitLogEntity>> = dailyHabitDao.observeAllHabitLogs()
    val medicationRemindersFlow: Flow<List<MedicationReminderEntity>> =
        medicationReminderDao.observeAllMedicationReminders()
    val patternAlertsFlow: Flow<List<SymptomPatternAlertEntity>> =
        symptomPatternAlertDao.observeAllAlerts()
    val dailyCheckInsFlow: Flow<List<DailySymptomCheckInEntity>> =
        dailyCheckInDao.observeAllCheckIns()
    val phaseJournalEntriesFlow: Flow<List<PhaseJournalEntryEntity>> =
        phaseJournalDao.observeAllEntries()
    val fertilityObservationsFlow = lifeStageStore.fertilityObservationsFlow
    val healthRecordsFlow = lifeStageStore.healthRecordsFlow
    val pregnancyCheckInsFlow = lifeStageStore.pregnancyCheckInsFlow
    val perimenopauseLogsFlow = lifeStageStore.perimenopauseLogsFlow

    fun observeMonthlySymptomStats(
        startDate: String,
        endDate: String,
    ): Flow<List<MonthlySymptomStatTuple>> =
        symptomDao.observeSymptomStatsInRange(startDate, endDate)

    fun observeMonthlyMoodStats(
        startDate: String,
        endDate: String,
    ): Flow<List<MonthlyMoodStatTuple>> =
        dailyCheckInDao.observeMoodStatsInRange(startDate, endDate)

    suspend fun saveProfilePreferences(
        welcomeCompleted: Boolean,
        onboardingCompleted: Boolean,
        preferredLanguage: AppLanguage,
        typicalCycleLengthDays: Int?,
        typicalPeriodDurationDays: Int?,
        regularity: CycleRegularity,
        themeAppearance: ThemeAppearance,
        smokingStatus: SmokingStatus? = null,
    ): PersistenceResult<Unit> {
        return try {
            val existing = profileDao.getProfileOnce()
            val updated = (existing ?: AppProfileEntity(timezone = TimeZone.getDefault().id)).copy(
                welcomeCompleted = welcomeCompleted,
                onboardingCompleted = onboardingCompleted,
                preferredLanguage = preferredLanguage.code,
                timezone = TimeZone.getDefault().id,
                typicalCycleLengthDays = typicalCycleLengthDays,
                typicalPeriodDurationDays = typicalPeriodDurationDays,
                regularity = regularity.name,
                themeAppearance = themeAppearance.name,
                smokingStatus = smokingStatus?.name ?: existing?.smokingStatus ?: SmokingStatus.UNSPECIFIED.name,
            )
            profileDao.upsertProfile(updated)
            PersistenceResult.Success(Unit)
        } catch (_: Exception) {
            PersistenceResult.Failure(
                CycleCareErrorCode.DATABASE_UNAVAILABLE,
                "Unable to save local preferences.",
            )
        }
    }

    suspend fun saveWelcomeConsentAndName(
        displayName: String,
        onboardingCompleted: Boolean,
        preferredLanguage: AppLanguage,
        typicalCycleLengthDays: Int?,
        typicalPeriodDurationDays: Int?,
        regularity: CycleRegularity,
        themeAppearance: ThemeAppearance,
        acceptedAtMillis: Long = System.currentTimeMillis(),
    ): PersistenceResult<Unit> {
        return try {
            val existing = profileDao.getProfileOnce()
            val normalizedName = normalizeDisplayName(displayName)
            val updated = (existing ?: AppProfileEntity(timezone = TimeZone.getDefault().id)).copy(
                welcomeCompleted = true,
                termsAccepted = true,
                termsAcceptedAt = existing?.termsAcceptedAt ?: acceptedAtMillis,
                displayName = normalizedName,
                onboardingCompleted = onboardingCompleted,
                preferredLanguage = preferredLanguage.code,
                timezone = TimeZone.getDefault().id,
                typicalCycleLengthDays = typicalCycleLengthDays,
                typicalPeriodDurationDays = typicalPeriodDurationDays,
                regularity = regularity.name,
                themeAppearance = themeAppearance.name,
            )
            profileDao.upsertProfile(updated)
            PersistenceResult.Success(Unit)
        } catch (_: Exception) {
            PersistenceResult.Failure(
                CycleCareErrorCode.DATABASE_UNAVAILABLE,
                "Unable to save welcome consent locally.",
            )
        }
    }

    suspend fun updateDisplayName(displayName: String): PersistenceResult<Unit> {
        return try {
            val existing = profileDao.getProfileOnce()
                ?: AppProfileEntity(timezone = TimeZone.getDefault().id)
            profileDao.upsertProfile(
                existing.copy(displayName = normalizeDisplayName(displayName)),
            )
            PersistenceResult.Success(Unit)
        } catch (_: Exception) {
            PersistenceResult.Failure(
                CycleCareErrorCode.DATABASE_UNAVAILABLE,
                "Unable to update display name.",
            )
        }
    }

    companion object {
        const val MAX_DISPLAY_NAME_LENGTH = 40
        const val MIN_CYCLE_LENGTH_DAYS = 21
        const val MAX_CYCLE_LENGTH_DAYS = 90
        const val MIN_PERIOD_DURATION_DAYS = 2
        const val MAX_PERIOD_DURATION_DAYS = 10

        fun normalizeDisplayName(raw: String): String {
            return raw
                .replace(Regex("\\s+"), " ")
                .trim()
                .take(MAX_DISPLAY_NAME_LENGTH)
        }
    }

    suspend fun updateThemeAppearance(appearance: ThemeAppearance): PersistenceResult<Unit> {
        return try {
            val existing = profileDao.getProfileOnce()
                ?: AppProfileEntity(timezone = TimeZone.getDefault().id)
            profileDao.upsertProfile(existing.copy(themeAppearance = appearance.name))
            PersistenceResult.Success(Unit)
        } catch (_: Exception) {
            PersistenceResult.Failure(
                CycleCareErrorCode.DATABASE_UNAVAILABLE,
                "Unable to update theme appearance.",
            )
        }
    }

    suspend fun updateThemePalette(palette: ThemePalette): PersistenceResult<Unit> {
        return try {
            val existing = profileDao.getProfileOnce()
                ?: AppProfileEntity(timezone = TimeZone.getDefault().id)
            profileDao.upsertProfile(existing.copy(themePalette = palette.name))
            PersistenceResult.Success(Unit)
        } catch (_: Exception) {
            PersistenceResult.Failure(
                CycleCareErrorCode.DATABASE_UNAVAILABLE,
                "Unable to update theme color palette.",
            )
        }
    }

    suspend fun updateProfileIcon(
        icon: ProfileAvatarIcon,
        clearPhoto: Boolean = true,
    ): PersistenceResult<Unit> {
        return try {
            val existing = profileDao.getProfileOnce()
                ?: AppProfileEntity(timezone = TimeZone.getDefault().id)
            profileDao.upsertProfile(
                existing.copy(
                    profileIconId = icon.name,
                    profilePhotoUri = if (clearPhoto) null else existing.profilePhotoUri,
                ),
            )
            PersistenceResult.Success(Unit)
        } catch (_: Exception) {
            PersistenceResult.Failure(
                CycleCareErrorCode.DATABASE_UNAVAILABLE,
                "Unable to update profile icon.",
            )
        }
    }

    suspend fun updateProfilePhotoUri(uri: String?): PersistenceResult<Unit> {
        return try {
            val existing = profileDao.getProfileOnce()
                ?: AppProfileEntity(timezone = TimeZone.getDefault().id)
            profileDao.upsertProfile(existing.copy(profilePhotoUri = uri))
            PersistenceResult.Success(Unit)
        } catch (_: Exception) {
            PersistenceResult.Failure(
                CycleCareErrorCode.DATABASE_UNAVAILABLE,
                "Unable to update profile photo.",
            )
        }
    }

    suspend fun updatePreferredLanguage(language: AppLanguage): PersistenceResult<Unit> {
        return try {
            val existing = profileDao.getProfileOnce()
                ?: AppProfileEntity(timezone = TimeZone.getDefault().id)
            profileDao.upsertProfile(existing.copy(preferredLanguage = language.code))
            PersistenceResult.Success(Unit)
        } catch (_: Exception) {
            PersistenceResult.Failure(
                CycleCareErrorCode.DATABASE_UNAVAILABLE,
                "Unable to update preferred language.",
            )
        }
    }

    suspend fun setAiInsightsEnabled(enabled: Boolean): PersistenceResult<Unit> {
        return try {
            val existing = profileDao.getProfileOnce()
                ?: AppProfileEntity(timezone = TimeZone.getDefault().id)
            profileDao.upsertProfile(existing.copy(aiInsightsEnabled = enabled))
            PersistenceResult.Success(Unit)
        } catch (_: Exception) {
            PersistenceResult.Failure(
                CycleCareErrorCode.DATABASE_UNAVAILABLE,
                "Unable to update AI insights preference.",
            )
        }
    }

    suspend fun updateSmokingStatus(status: SmokingStatus): PersistenceResult<Unit> {
        return try {
            val existing = profileDao.getProfileOnce()
                ?: AppProfileEntity(timezone = TimeZone.getDefault().id)
            profileDao.upsertProfile(existing.copy(smokingStatus = status.name))
            PersistenceResult.Success(Unit)
        } catch (_: Exception) {
            PersistenceResult.Failure(
                CycleCareErrorCode.DATABASE_UNAVAILABLE,
                "Unable to update smoking preference.",
            )
        }
    }

    suspend fun updateCustomCycleDefaults(
        typicalCycleLengthDays: Int?,
        typicalPeriodDurationDays: Int?,
    ): PersistenceResult<Unit> {
        if (typicalCycleLengthDays != null &&
            typicalCycleLengthDays !in MIN_CYCLE_LENGTH_DAYS..MAX_CYCLE_LENGTH_DAYS
        ) {
            return PersistenceResult.Failure(
                CycleCareErrorCode.VALIDATION_ERROR,
                "Cycle length must be between $MIN_CYCLE_LENGTH_DAYS and $MAX_CYCLE_LENGTH_DAYS days.",
            )
        }
        if (typicalPeriodDurationDays != null &&
            typicalPeriodDurationDays !in MIN_PERIOD_DURATION_DAYS..MAX_PERIOD_DURATION_DAYS
        ) {
            return PersistenceResult.Failure(
                CycleCareErrorCode.VALIDATION_ERROR,
                "Period duration must be between $MIN_PERIOD_DURATION_DAYS and $MAX_PERIOD_DURATION_DAYS days.",
            )
        }
        return try {
            val existing = profileDao.getProfileOnce()
                ?: AppProfileEntity(timezone = TimeZone.getDefault().id)
            profileDao.upsertProfile(
                existing.copy(
                    typicalCycleLengthDays = typicalCycleLengthDays,
                    typicalPeriodDurationDays = typicalPeriodDurationDays,
                ),
            )
            PersistenceResult.Success(Unit)
        } catch (_: Exception) {
            PersistenceResult.Failure(
                CycleCareErrorCode.DATABASE_UNAVAILABLE,
                "Unable to update cycle and period defaults.",
            )
        }
    }

    suspend fun createOrUpdatePeriodEntry(
        id: String? = null,
        startDate: String,
        endDate: String?,
        isOngoing: Boolean,
        initialFlow: FlowIntensity,
        notes: String?,
    ): PersistenceResult<String> {
        if (!CycleCalculator.isValidIsoDate(startDate)) {
            return PersistenceResult.Failure(
                CycleCareErrorCode.VALIDATION_ERROR,
                "Please enter a valid start date in YYYY-MM-DD format.",
            )
        }
        val normalizedEnd = if (isOngoing || endDate.isNullOrBlank()) null else endDate.trim()
        if (normalizedEnd != null) {
            if (!CycleCalculator.isValidIsoDate(normalizedEnd)) {
                return PersistenceResult.Failure(
                    CycleCareErrorCode.VALIDATION_ERROR,
                    "Please enter a valid end date in YYYY-MM-DD format.",
                )
            }
            val span = CycleCalculator.daysBetween(startDate, normalizedEnd) ?: -1
            if (span < 0) {
                return PersistenceResult.Failure(
                    CycleCareErrorCode.VALIDATION_ERROR,
                    "End date cannot be earlier than start date.",
                )
            }
        }
        // Cycle day 1 rule: spotting alone is not counted as menstrual day 1 start unless user confirms bleeding.
        if (id == null && initialFlow == FlowIntensity.SPOTTING) {
            return PersistenceResult.Failure(
                CycleCareErrorCode.VALIDATION_ERROR,
                "Cycle Day 1 requires menstrual bleeding (Light, Medium, or Heavy). Record isolated spotting as a symptom observation or choose bleeding flow.",
            )
        }

        return try {
            val existingPeriods = periodDao.getAllPeriodsOnce()
            if (CycleCalculator.hasPeriodOverlap(startDate, normalizedEnd, existingPeriods, excludeId = id)) {
                return PersistenceResult.Failure(
                    CycleCareErrorCode.CONFLICTING_PERIOD,
                    "This date range overlaps an existing period record. Edit the existing entry instead.",
                )
            }

            val entryId = id ?: UUID.randomUUID().toString()
            val now = System.currentTimeMillis()
            val existing = if (id != null) periodDao.getPeriodById(id) else null
            val entry = PeriodEntryEntity(
                id = entryId,
                startDate = startDate.trim(),
                endDate = normalizedEnd,
                status = if (isOngoing || normalizedEnd == null) "ongoing" else "completed",
                notes = notes?.trim()?.takeIf { it.isNotEmpty() },
                createdAt = existing?.createdAt ?: now,
                updatedAt = now,
            )

            database.withTransaction {
                periodDao.upsertPeriod(entry)
                val existingDayLog = periodDao.getDayLogByDate(startDate.trim())
                periodDao.upsertDayLog(
                    PeriodDayLogEntity(
                        id = existingDayLog?.id ?: UUID.randomUUID().toString(),
                        periodEntryId = entryId,
                        date = startDate.trim(),
                        flow = initialFlow.name.lowercase(),
                        notes = notes?.trim()?.takeIf { it.isNotEmpty() },
                    ),
                )
            }
            PersistenceResult.Success(entryId)
        } catch (_: Exception) {
            PersistenceResult.Failure(
                CycleCareErrorCode.DATABASE_UNAVAILABLE,
                "Unable to store period entry locally.",
            )
        }
    }

    suspend fun logDailyFlow(
        periodEntryId: String,
        date: String,
        flow: FlowIntensity,
        notes: String? = null,
    ): PersistenceResult<Unit> {
        if (!CycleCalculator.isValidIsoDate(date)) {
            return PersistenceResult.Failure(
                CycleCareErrorCode.VALIDATION_ERROR,
                "Invalid date format (expected YYYY-MM-DD).",
            )
        }
        return try {
            val existing = periodDao.getDayLogByDate(date)
            periodDao.upsertDayLog(
                PeriodDayLogEntity(
                    id = existing?.id ?: UUID.randomUUID().toString(),
                    periodEntryId = periodEntryId,
                    date = date,
                    flow = flow.name.lowercase(),
                    notes = notes?.trim()?.takeIf { it.isNotEmpty() },
                ),
            )
            PersistenceResult.Success(Unit)
        } catch (_: Exception) {
            PersistenceResult.Failure(
                CycleCareErrorCode.DATABASE_UNAVAILABLE,
                "Unable to save daily flow log.",
            )
        }
    }

    suspend fun deletePeriodEntry(periodId: String): PersistenceResult<Unit> {
        return try {
            periodDao.deletePeriodById(periodId)
            PersistenceResult.Success(Unit)
        } catch (_: Exception) {
            PersistenceResult.Failure(
                CycleCareErrorCode.DATABASE_UNAVAILABLE,
                "Unable to delete period entry.",
            )
        }
    }

    suspend fun createSymptomLogs(
        date: String,
        categories: Set<SymptomCategory>,
        severity: Int?,
        notes: String?,
    ): PersistenceResult<Unit> {
        if (!CycleCalculator.isValidIsoDate(date)) {
            return PersistenceResult.Failure(
                CycleCareErrorCode.VALIDATION_ERROR,
                "Invalid date format (expected YYYY-MM-DD).",
            )
        }
        if (categories.isEmpty()) {
            return PersistenceResult.Failure(
                CycleCareErrorCode.VALIDATION_ERROR,
                "Select at least one symptom category before saving.",
            )
        }
        if (severity != null && severity !in 1..10) {
            return PersistenceResult.Failure(
                CycleCareErrorCode.VALIDATION_ERROR,
                "Severity must be between 1 and 10.",
            )
        }
        return try {
            val now = System.currentTimeMillis()
            val cleanNotes = notes?.trim()?.takeIf { it.isNotEmpty() }
            val entities = categories.map { category ->
                SymptomLogEntity(
                    id = UUID.randomUUID().toString(),
                    date = date,
                    recordedAt = now,
                    symptomCode = category.name,
                    severity = severity,
                    notes = cleanNotes,
                )
            }
            symptomDao.upsertSymptoms(entities)
            PersistenceResult.Success(Unit)
        } catch (_: Exception) {
            PersistenceResult.Failure(
                CycleCareErrorCode.DATABASE_UNAVAILABLE,
                "Unable to save symptom entry locally.",
            )
        }
    }

    suspend fun deleteSymptomLog(id: String): PersistenceResult<Unit> {
        return try {
            symptomDao.deleteSymptomById(id)
            PersistenceResult.Success(Unit)
        } catch (_: Exception) {
            PersistenceResult.Failure(
                CycleCareErrorCode.DATABASE_UNAVAILABLE,
                "Unable to delete symptom entry.",
            )
        }
    }

    suspend fun getDailyCheckInOnce(date: String): DailySymptomCheckInEntity? =
        dailyCheckInDao.getCheckInByDate(date)

    suspend fun getAllDailyCheckInsOnce(): List<DailySymptomCheckInEntity> =
        dailyCheckInDao.getAllCheckInsOnce()

    suspend fun saveDailyCheckIn(
        date: String,
        mood: DailyMoodOption?,
        flowLevel: DailyFlowLevel,
        categories: Set<SymptomCategory>,
        discomfortLevel: Int,
        notes: String?,
        energyLevel: DailyEnergyLevel? = null,
    ): PersistenceResult<Unit> {
        val cleanDate = date.trim()
        if (!CycleCalculator.isValidIsoDate(cleanDate)) {
            return PersistenceResult.Failure(
                CycleCareErrorCode.VALIDATION_ERROR,
                "Invalid date format (expected YYYY-MM-DD).",
            )
        }
        val cleanNotes = notes?.trim()?.takeIf { it.isNotEmpty() }
        if (mood == null && energyLevel == null && flowLevel == DailyFlowLevel.NONE && categories.isEmpty() && cleanNotes == null) {
            return PersistenceResult.Failure(
                CycleCareErrorCode.VALIDATION_ERROR,
                "Select a mood, energy level, flow intensity, or symptom before saving.",
            )
        }
        if (discomfortLevel !in 0..10) {
            return PersistenceResult.Failure(
                CycleCareErrorCode.VALIDATION_ERROR,
                "Discomfort intensity must be between 0 and 10.",
            )
        }
        return try {
            val now = System.currentTimeMillis()
            val normalizedDiscomfort = if (categories.isNotEmpty()) discomfortLevel.coerceIn(1, 10) else discomfortLevel
            database.withTransaction {
                dailyCheckInDao.upsertCheckIn(
                    DailySymptomCheckInEntity(
                        date = cleanDate,
                        mood = mood?.name,
                        energyLevel = energyLevel?.name,
                        flowIntensity = flowLevel.name,
                        discomfortLevel = normalizedDiscomfort,
                        discomfortTagsCsv = categories.joinToString(",") { it.name },
                        notes = cleanNotes,
                        updatedAt = now,
                    ),
                )
                if (categories.isNotEmpty()) {
                    val entities = categories.map { category ->
                        SymptomLogEntity(
                            id = UUID.randomUUID().toString(),
                            date = cleanDate,
                            recordedAt = now,
                            symptomCode = category.name,
                            severity = normalizedDiscomfort,
                            notes = cleanNotes,
                            tags = "daily_checkin",
                        )
                    }
                    symptomDao.upsertSymptoms(entities)
                }
                val mappedFlow = flowLevel.flowIntensity
                if (mappedFlow != null) {
                    val selEpoch = CycleCalculator.toEpochDay(cleanDate)
                    val matchingPeriod = if (selEpoch != null) {
                        periodDao.getAllPeriodsOnce().firstOrNull { period ->
                            val s = CycleCalculator.toEpochDay(period.startDate)
                            val e = period.endDate?.let { CycleCalculator.toEpochDay(it) } ?: s
                            s != null && e != null && selEpoch in s..e
                        }
                    } else {
                        null
                    }
                    if (matchingPeriod != null) {
                        val existingDayLog = periodDao.getDayLogByDate(cleanDate)
                        periodDao.upsertDayLog(
                            PeriodDayLogEntity(
                                id = existingDayLog?.id ?: UUID.randomUUID().toString(),
                                periodEntryId = matchingPeriod.id,
                                date = cleanDate,
                                flow = mappedFlow.name.lowercase(),
                                notes = cleanNotes ?: existingDayLog?.notes,
                            ),
                        )
                    }
                }
            }
            PersistenceResult.Success(Unit)
        } catch (_: Exception) {
            PersistenceResult.Failure(
                CycleCareErrorCode.DATABASE_UNAVAILABLE,
                "Unable to save daily symptom check-in locally.",
            )
        }
    }

    suspend fun deleteDailyCheckIn(date: String): PersistenceResult<Unit> {
        return try {
            dailyCheckInDao.deleteCheckInByDate(date)
            PersistenceResult.Success(Unit)
        } catch (_: Exception) {
            PersistenceResult.Failure(
                CycleCareErrorCode.DATABASE_UNAVAILABLE,
                "Unable to delete daily symptom check-in.",
            )
        }
    }

    suspend fun upsertQuickCalendarFlow(
        date: String,
        flow: FlowIntensity,
    ): PersistenceResult<Unit> {
        val cleanDate = date.trim()
        if (!CycleCalculator.isValidIsoDate(cleanDate)) {
            return PersistenceResult.Failure(
                CycleCareErrorCode.VALIDATION_ERROR,
                "Invalid date format (expected YYYY-MM-DD).",
            )
        }
        val mappedLevel = DailyFlowLevel.entries.firstOrNull { it.flowIntensity == flow }
            ?: DailyFlowLevel.NONE
        return try {
            val now = System.currentTimeMillis()
            database.withTransaction {
                val selEpoch = CycleCalculator.toEpochDay(cleanDate)
                val matchingPeriod = if (selEpoch != null) {
                    periodDao.getAllPeriodsOnce().firstOrNull { period ->
                        val s = CycleCalculator.toEpochDay(period.startDate)
                        val e = period.endDate?.let { CycleCalculator.toEpochDay(it) } ?: s
                        s != null && e != null && selEpoch in s..e
                    }
                } else {
                    null
                }
                if (matchingPeriod != null) {
                    val existingDayLog = periodDao.getDayLogByDate(cleanDate)
                    periodDao.upsertDayLog(
                        PeriodDayLogEntity(
                            id = existingDayLog?.id ?: UUID.randomUUID().toString(),
                            periodEntryId = matchingPeriod.id,
                            date = cleanDate,
                            flow = flow.name.lowercase(),
                            notes = existingDayLog?.notes,
                        ),
                    )
                }
                val existingCheckIn = dailyCheckInDao.getCheckInByDate(cleanDate)
                dailyCheckInDao.upsertCheckIn(
                    DailySymptomCheckInEntity(
                        date = cleanDate,
                        mood = existingCheckIn?.mood,
                        flowIntensity = mappedLevel.name,
                        discomfortLevel = existingCheckIn?.discomfortLevel ?: 0,
                        discomfortTagsCsv = existingCheckIn?.discomfortTagsCsv ?: "",
                        notes = existingCheckIn?.notes,
                        updatedAt = now,
                    ),
                )
            }
            PersistenceResult.Success(Unit)
        } catch (_: Exception) {
            PersistenceResult.Failure(
                CycleCareErrorCode.DATABASE_UNAVAILABLE,
                "Unable to save daily flow log.",
            )
        }
    }

    suspend fun toggleQuickCalendarSymptom(
        date: String,
        category: SymptomCategory,
        defaultSeverity: Int = 4,
    ): PersistenceResult<Boolean> {
        val cleanDate = date.trim()
        if (!CycleCalculator.isValidIsoDate(cleanDate)) {
            return PersistenceResult.Failure(
                CycleCareErrorCode.VALIDATION_ERROR,
                "Invalid date format (expected YYYY-MM-DD).",
            )
        }
        return try {
            var added = false
            val now = System.currentTimeMillis()
            database.withTransaction {
                val existingSymptoms = symptomDao.getSymptomsByDateOnce(cleanDate)
                val existingCheckIn = dailyCheckInDao.getCheckInByDate(cleanDate)
                val existingTags = existingCheckIn?.discomfortTagsCsv
                    .orEmpty()
                    .split(",")
                    .mapNotNull { token ->
                        val trimmed = token.trim()
                        if (trimmed.isEmpty()) null else runCatching { SymptomCategory.valueOf(trimmed) }.getOrNull()
                    }
                    .toMutableSet()

                val isCurrentlyLogged = existingSymptoms.any { it.symptomCode == category.name } ||
                    category in existingTags

                if (isCurrentlyLogged) {
                    symptomDao.deleteSymptomsByDateAndCode(cleanDate, category.name)
                    existingTags.remove(category)
                    if (existingCheckIn != null) {
                        val hasOtherContent = existingCheckIn.mood != null ||
                            existingCheckIn.flowIntensity != DailyFlowLevel.NONE.name ||
                            existingTags.isNotEmpty() ||
                            !existingCheckIn.notes.isNullOrBlank()
                        if (hasOtherContent) {
                            dailyCheckInDao.upsertCheckIn(
                                existingCheckIn.copy(
                                    discomfortTagsCsv = existingTags.joinToString(",") { it.name },
                                    updatedAt = now,
                                ),
                            )
                        } else {
                            dailyCheckInDao.deleteCheckInByDate(cleanDate)
                        }
                    }
                    added = false
                } else {
                    val severity = existingCheckIn?.discomfortLevel?.takeIf { it in 1..10 }
                        ?: defaultSeverity.coerceIn(1, 10)
                    symptomDao.upsertSymptom(
                        SymptomLogEntity(
                            id = UUID.randomUUID().toString(),
                            date = cleanDate,
                            recordedAt = now,
                            symptomCode = category.name,
                            severity = severity,
                            notes = null,
                            tags = "calendar_quick",
                        ),
                    )
                    existingTags.add(category)
                    dailyCheckInDao.upsertCheckIn(
                        DailySymptomCheckInEntity(
                            date = cleanDate,
                            mood = existingCheckIn?.mood,
                            flowIntensity = existingCheckIn?.flowIntensity ?: DailyFlowLevel.NONE.name,
                            discomfortLevel = existingCheckIn?.discomfortLevel?.takeIf { it > 0 } ?: severity,
                            discomfortTagsCsv = existingTags.joinToString(",") { it.name },
                            notes = existingCheckIn?.notes,
                            updatedAt = now,
                        ),
                    )
                    added = true
                }
            }
            PersistenceResult.Success(added)
        } catch (_: Exception) {
            PersistenceResult.Failure(
                CycleCareErrorCode.DATABASE_UNAVAILABLE,
                "Unable to update symptom for this date.",
            )
        }
    }

    suspend fun getAllPhaseJournalEntriesOnce(): List<PhaseJournalEntryEntity> =
        phaseJournalDao.getAllEntriesOnce()

    suspend fun savePhaseJournalEntry(
        id: String? = null,
        date: String,
        cycleDay: Int?,
        phase: CyclePhase,
        contextTag: PhaseJournalTag? = null,
        title: String? = null,
        reflectionText: String,
        moodContext: DailyMoodOption? = null,
    ): PersistenceResult<String> {
        val cleanDate = date.trim()
        if (!CycleCalculator.isValidIsoDate(cleanDate)) {
            return PersistenceResult.Failure(
                CycleCareErrorCode.VALIDATION_ERROR,
                "Please enter a valid date in YYYY-MM-DD format.",
            )
        }
        val cleanReflection = reflectionText.trim()
        if (cleanReflection.isEmpty()) {
            return PersistenceResult.Failure(
                CycleCareErrorCode.VALIDATION_ERROR,
                "Write a short reflective note before saving.",
            )
        }
        return try {
            val now = System.currentTimeMillis()
            val entryId = id ?: UUID.randomUUID().toString()
            val existing = if (id != null) phaseJournalDao.getEntryById(id) else null
            phaseJournalDao.upsertEntry(
                PhaseJournalEntryEntity(
                    id = entryId,
                    date = cleanDate,
                    cycleDay = cycleDay,
                    phase = phase.name,
                    contextTag = contextTag?.name,
                    title = title?.trim()?.takeIf { it.isNotEmpty() },
                    reflectionText = cleanReflection,
                    moodContext = moodContext?.name,
                    createdAt = existing?.createdAt ?: now,
                    updatedAt = now,
                ),
            )
            PersistenceResult.Success(entryId)
        } catch (_: Exception) {
            PersistenceResult.Failure(
                CycleCareErrorCode.DATABASE_UNAVAILABLE,
                "Unable to save phase journal reflection locally.",
            )
        }
    }

    suspend fun deletePhaseJournalEntry(id: String): PersistenceResult<Unit> {
        return try {
            phaseJournalDao.deleteEntryById(id)
            PersistenceResult.Success(Unit)
        } catch (_: Exception) {
            PersistenceResult.Failure(
                CycleCareErrorCode.DATABASE_UNAVAILABLE,
                "Unable to delete phase journal entry.",
            )
        }
    }

    suspend fun savePainLog(
        date: String,
        intensity: Int,
        location: PainLocation,
        painType: PainType,
        notes: String? = null,
    ): PersistenceResult<Unit> {
        if (!CycleCalculator.isValidIsoDate(date) || intensity !in 1..10) {
            return PersistenceResult.Failure(
                CycleCareErrorCode.VALIDATION_ERROR,
                "Invalid pain log values.",
            )
        }
        return try {
            painAndRemedyDao.upsertPainLog(
                PainLogEntity(
                    id = UUID.randomUUID().toString(),
                    date = date,
                    recordedAt = System.currentTimeMillis(),
                    intensity = intensity,
                    location = location.name,
                    painType = painType.name,
                    notes = notes?.trim()?.takeIf { it.isNotEmpty() },
                ),
            )
            PersistenceResult.Success(Unit)
        } catch (_: Exception) {
            PersistenceResult.Failure(
                CycleCareErrorCode.DATABASE_UNAVAILABLE,
                "Unable to save pain log.",
            )
        }
    }

    suspend fun saveRemedySession(
        date: String,
        remedyCode: String,
        startedAt: Long,
        completedAt: Long,
        painBefore: Int,
        painAfter: Int,
        feedback: RemedyFeedbackOption,
    ): PersistenceResult<Unit> {
        return try {
            painAndRemedyDao.upsertRemedySession(
                RemedySessionEntity(
                    id = UUID.randomUUID().toString(),
                    date = date,
                    remedyCode = remedyCode,
                    startedAt = startedAt,
                    completedAt = completedAt,
                    painBefore = painBefore,
                    painAfter = painAfter,
                    feedback = feedback.name,
                ),
            )
            PersistenceResult.Success(Unit)
        } catch (_: Exception) {
            PersistenceResult.Failure(
                CycleCareErrorCode.DATABASE_UNAVAILABLE,
                "Unable to save remedy feedback.",
            )
        }
    }

    suspend fun getProfileOnce(): AppProfileEntity? = profileDao.getProfileOnce()

    suspend fun getAllPeriodsOnce(): List<PeriodEntryEntity> = periodDao.getAllPeriodsOnce()

    suspend fun getAllDayLogsOnce(): List<PeriodDayLogEntity> = periodDao.getAllDayLogsOnce()

    suspend fun getAllSymptomsOnce(): List<SymptomLogEntity> = symptomDao.getAllSymptomsOnce()

    suspend fun getAllPainLogsOnce(): List<PainLogEntity> = painAndRemedyDao.getAllPainLogsOnce()

    suspend fun getReminderSettingsOnce(): List<ReminderSettingEntity> = reminderDao.getReminderSettingsOnce()

    suspend fun upsertReminderSetting(
        type: ReminderType,
        enabled: Boolean,
        localTime: String? = null,
        leadDays: Int? = null,
        discreet: Boolean? = null,
    ): PersistenceResult<Unit> {
        return try {
            val allExisting = reminderDao.getReminderSettingsOnce()
            val existing = allExisting.firstOrNull { it.id == type.name }
            val fallbackTime = allExisting.firstOrNull()?.localTime ?: "09:00"
            val fallbackDiscreet = allExisting.firstOrNull()?.discreetNotification ?: true
            reminderDao.upsertReminderSetting(
                ReminderSettingEntity(
                    id = type.name,
                    reminderType = type.name,
                    enabled = enabled,
                    localTime = localTime ?: existing?.localTime ?: fallbackTime,
                    leadDays = leadDays ?: existing?.leadDays ?: type.defaultLeadDays,
                    discreetNotification = discreet ?: existing?.discreetNotification ?: fallbackDiscreet,
                ),
            )
            PersistenceResult.Success(Unit)
        } catch (_: Exception) {
            PersistenceResult.Failure(
                CycleCareErrorCode.DATABASE_UNAVAILABLE,
                "Unable to update reminder preference.",
            )
        }
    }

    suspend fun updateAllReminderTimes(localTime: String): PersistenceResult<Unit> {
        return try {
            val existingByType = reminderDao.getReminderSettingsOnce().associateBy { it.id }
            val discreet = existingByType.values.firstOrNull()?.discreetNotification ?: true
            ReminderType.entries.forEach { type ->
                val cur = existingByType[type.name]
                reminderDao.upsertReminderSetting(
                    ReminderSettingEntity(
                        id = type.name,
                        reminderType = type.name,
                        enabled = cur?.enabled ?: false,
                        localTime = localTime,
                        leadDays = cur?.leadDays ?: type.defaultLeadDays,
                        discreetNotification = cur?.discreetNotification ?: discreet,
                    ),
                )
            }
            PersistenceResult.Success(Unit)
        } catch (_: Exception) {
            PersistenceResult.Failure(
                CycleCareErrorCode.DATABASE_UNAVAILABLE,
                "Unable to update reminder time.",
            )
        }
    }

    suspend fun updateDiscreetNotifications(discreet: Boolean): PersistenceResult<Unit> {
        return try {
            val existingByType = reminderDao.getReminderSettingsOnce().associateBy { it.id }
            val fallbackTime = existingByType.values.firstOrNull()?.localTime ?: "09:00"
            ReminderType.entries.forEach { type ->
                val cur = existingByType[type.name]
                reminderDao.upsertReminderSetting(
                    ReminderSettingEntity(
                        id = type.name,
                        reminderType = type.name,
                        enabled = cur?.enabled ?: false,
                        localTime = cur?.localTime ?: fallbackTime,
                        leadDays = cur?.leadDays ?: type.defaultLeadDays,
                        discreetNotification = discreet,
                    ),
                )
            }
            PersistenceResult.Success(Unit)
        } catch (_: Exception) {
            PersistenceResult.Failure(
                CycleCareErrorCode.DATABASE_UNAVAILABLE,
                "Unable to update discreet notification setting.",
            )
        }
    }

    suspend fun getAllHabitLogsOnce(): List<DailyHabitLogEntity> = dailyHabitDao.getAllHabitLogsOnce()

    suspend fun updateDailyHabit(
        dateIso: String,
        transform: (DailyHabitLogEntity) -> DailyHabitLogEntity,
    ): PersistenceResult<Unit> {
        if (!CycleCalculator.isValidIsoDate(dateIso)) {
            return PersistenceResult.Failure(
                CycleCareErrorCode.VALIDATION_ERROR,
                "Invalid date for daily habit log.",
            )
        }
        return try {
            database.withTransaction {
                val existing = dailyHabitDao.getHabitLogByDate(dateIso) ?: DailyHabitLogEntity(date = dateIso)
                val updated = transform(existing).copy(
                    date = dateIso,
                    updatedAt = System.currentTimeMillis(),
                )
                dailyHabitDao.upsertHabitLog(updated)
            }
            PersistenceResult.Success(Unit)
        } catch (_: Exception) {
            PersistenceResult.Failure(
                CycleCareErrorCode.DATABASE_UNAVAILABLE,
                "Unable to update daily habit log.",
            )
        }
    }

    suspend fun adjustHabitCounter(
        dateIso: String,
        counterType: DailyHabitCounterType,
        delta: Int,
    ): PersistenceResult<Unit> {
        if (counterType == DailyHabitCounterType.SMOKING && delta > 0) {
            val status = SmokingStatus.fromStored(profileDao.getProfileOnce()?.smokingStatus)
            if (status == SmokingStatus.NON_SMOKER) {
                return PersistenceResult.Success(Unit)
            }
        }
        return updateDailyHabit(dateIso) { current ->
            when (counterType) {
                DailyHabitCounterType.HERBAL_TEA ->
                    current.copy(herbalTeaCount = (current.herbalTeaCount + delta).coerceIn(0, 20))
                DailyHabitCounterType.BALANCED_MEAL ->
                    current.copy(balancedMealsCount = (current.balancedMealsCount + delta).coerceIn(0, 12))
                DailyHabitCounterType.JUNK_FOOD ->
                    current.copy(junkFoodCount = (current.junkFoodCount + delta).coerceIn(0, 20))
                DailyHabitCounterType.HIGH_SUGAR ->
                    current.copy(highSugarCount = (current.highSugarCount + delta).coerceIn(0, 20))
                DailyHabitCounterType.CAFFEINE ->
                    current.copy(caffeineCount = (current.caffeineCount + delta).coerceIn(0, 15))
                DailyHabitCounterType.SMOKING ->
                    current.copy(smokingCount = (current.smokingCount + delta).coerceIn(0, 60))
            }
        }
    }

    suspend fun getAllMedicationRemindersOnce(): List<MedicationReminderEntity> =
        medicationReminderDao.getAllMedicationRemindersOnce()

    suspend fun upsertMedicationReminder(
        id: String? = null,
        name: String,
        dosageOrNote: String = "",
        localTime: String = "09:00",
        enabled: Boolean = true,
        discreetNotification: Boolean = true,
    ): PersistenceResult<String> {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) {
            return PersistenceResult.Failure(
                CycleCareErrorCode.VALIDATION_ERROR,
                "Please enter a medication or supplement name.",
            )
        }
        return try {
            val existing = if (id != null) medicationReminderDao.getMedicationReminderById(id) else null
            val targetId = id ?: UUID.randomUUID().toString()
            val normalizedTime = com.example.domain.ReminderSchedulerEngine.let { engine ->
                val (h, m) = engine.parseLocalTime(localTime)
                engine.formatLocalTime(h, m)
            }
            medicationReminderDao.upsertMedicationReminder(
                MedicationReminderEntity(
                    id = targetId,
                    name = cleanName,
                    dosageOrNote = dosageOrNote.trim(),
                    localTime = normalizedTime,
                    enabled = enabled,
                    discreetNotification = discreetNotification,
                    createdAt = existing?.createdAt ?: System.currentTimeMillis(),
                ),
            )
            PersistenceResult.Success(targetId)
        } catch (_: Exception) {
            PersistenceResult.Failure(
                CycleCareErrorCode.DATABASE_UNAVAILABLE,
                "Unable to save medication or supplement reminder.",
            )
        }
    }

    suspend fun toggleMedicationReminder(id: String, enabled: Boolean): PersistenceResult<Unit> {
        return try {
            val existing = medicationReminderDao.getMedicationReminderById(id)
                ?: return PersistenceResult.Failure(
                    CycleCareErrorCode.VALIDATION_ERROR,
                    "Reminder not found.",
                )
            medicationReminderDao.upsertMedicationReminder(existing.copy(enabled = enabled))
            PersistenceResult.Success(Unit)
        } catch (_: Exception) {
            PersistenceResult.Failure(
                CycleCareErrorCode.DATABASE_UNAVAILABLE,
                "Unable to update medication reminder.",
            )
        }
    }

    suspend fun updateMedicationReminderTime(id: String, localTime: String): PersistenceResult<Unit> {
        return try {
            val existing = medicationReminderDao.getMedicationReminderById(id)
                ?: return PersistenceResult.Failure(
                    CycleCareErrorCode.VALIDATION_ERROR,
                    "Reminder not found.",
                )
            val (h, m) = com.example.domain.ReminderSchedulerEngine.parseLocalTime(localTime)
            val formatted = com.example.domain.ReminderSchedulerEngine.formatLocalTime(h, m)
            medicationReminderDao.upsertMedicationReminder(existing.copy(localTime = formatted))
            PersistenceResult.Success(Unit)
        } catch (_: Exception) {
            PersistenceResult.Failure(
                CycleCareErrorCode.DATABASE_UNAVAILABLE,
                "Unable to update medication reminder time.",
            )
        }
    }

    suspend fun deleteMedicationReminder(id: String): PersistenceResult<Unit> {
        return try {
            medicationReminderDao.deleteMedicationReminderById(id)
            PersistenceResult.Success(Unit)
        } catch (_: Exception) {
            PersistenceResult.Failure(
                CycleCareErrorCode.DATABASE_UNAVAILABLE,
                "Unable to delete medication reminder.",
            )
        }
    }

    suspend fun setPatternAlertsEnabled(enabled: Boolean): PersistenceResult<Unit> {
        return try {
            val existing = profileDao.getProfileOnce()
                ?: AppProfileEntity(timezone = TimeZone.getDefault().id)
            profileDao.upsertProfile(existing.copy(patternAlertsEnabled = enabled))
            PersistenceResult.Success(Unit)
        } catch (_: Exception) {
            PersistenceResult.Failure(
                CycleCareErrorCode.DATABASE_UNAVAILABLE,
                "Unable to update pattern alert preference.",
            )
        }
    }

    /**
     * Synchronizes currently detected symptom patterns with Room and returns the subset
     * of active alerts whose current fingerprint has not yet been notified or acknowledged.
     */
    suspend fun syncDetectedPatternAlerts(
        detected: List<DetectedSymptomAlert>,
        nowMillis: Long = System.currentTimeMillis(),
    ): List<DetectedSymptomAlert> {
        val existingByRule = symptomPatternAlertDao.getAllAlertsOnce().associateBy { it.ruleId }
        val activeRuleIds = detected.map { it.rule.name }.toSet()

        // Remove stale alerts that are no longer supported by current logged history
        existingByRule.keys
            .filter { it !in activeRuleIds }
            .forEach { staleRule -> symptomPatternAlertDao.deleteAlertByRuleId(staleRule) }

        if (detected.isEmpty()) return emptyList()

        val newlyNotifiable = mutableListOf<DetectedSymptomAlert>()
        val toUpsert = detected.map { alert ->
            val ruleId = alert.rule.name
            val prev = existingByRule[ruleId]
            val isAcknowledged = prev?.acknowledgedFingerprint == alert.fingerprint
            val isAlreadyNotified = prev?.lastNotifiedFingerprint == alert.fingerprint
            if (!isAcknowledged && !isAlreadyNotified) {
                newlyNotifiable += alert
            }
            SymptomPatternAlertEntity(
                ruleId = ruleId,
                lastFingerprint = alert.fingerprint,
                title = alert.title,
                summary = alert.summary,
                consultationAdvice = alert.consultationAdvice,
                urgency = alert.urgency.name,
                latestDateIso = alert.latestDateIso,
                evidenceDatesCsv = alert.evidenceDates.joinToString(","),
                detectedAt = prev?.detectedAt ?: nowMillis,
                lastNotifiedFingerprint = prev?.lastNotifiedFingerprint,
                lastNotifiedAt = prev?.lastNotifiedAt,
                acknowledgedFingerprint = prev?.acknowledgedFingerprint,
                acknowledgedAt = prev?.acknowledgedAt,
            )
        }
        symptomPatternAlertDao.upsertAlerts(toUpsert)
        return newlyNotifiable
    }

    suspend fun markPatternAlertsNotified(
        alerts: List<DetectedSymptomAlert>,
        nowMillis: Long = System.currentTimeMillis(),
    ) {
        if (alerts.isEmpty()) return
        alerts.forEach { alert ->
            val existing = symptomPatternAlertDao.getAlertByRuleId(alert.rule.name) ?: return@forEach
            symptomPatternAlertDao.upsertAlert(
                existing.copy(
                    lastNotifiedFingerprint = alert.fingerprint,
                    lastNotifiedAt = nowMillis,
                ),
            )
        }
    }

    suspend fun acknowledgePatternAlert(
        ruleId: String,
        fingerprint: String,
        nowMillis: Long = System.currentTimeMillis(),
    ): PersistenceResult<Unit> {
        return try {
            val existing = symptomPatternAlertDao.getAlertByRuleId(ruleId)
            if (existing != null) {
                symptomPatternAlertDao.upsertAlert(
                    existing.copy(
                        acknowledgedFingerprint = fingerprint,
                        acknowledgedAt = nowMillis,
                    ),
                )
            }
            PersistenceResult.Success(Unit)
        } catch (_: Exception) {
            PersistenceResult.Failure(
                CycleCareErrorCode.DATABASE_UNAVAILABLE,
                "Unable to update alert review state.",
            )
        }
    }

    suspend fun restoreDismissedPatternAlerts(): PersistenceResult<Unit> {
        return try {
            symptomPatternAlertDao.clearAllAcknowledgements()
            PersistenceResult.Success(Unit)
        } catch (_: Exception) {
            PersistenceResult.Failure(
                CycleCareErrorCode.DATABASE_UNAVAILABLE,
                "Unable to restore dismissed pattern alerts.",
            )
        }
    }

    suspend fun restoreValidatedBackup(
        bundle: ValidatedBackupBundle,
        mode: ImportRestoreMode = ImportRestoreMode.REPLACE_ALL,
    ): PersistenceResult<Int> {
        return try {
            database.withTransaction {
                if (mode == ImportRestoreMode.REPLACE_ALL) {
                    periodDao.deleteAllDayLogs()
                    periodDao.deleteAllPeriods()
                    symptomDao.deleteAllSymptoms()
                    painAndRemedyDao.deleteAllPainLogs()
                    painAndRemedyDao.deleteAllRemedySessions()
                    dailyHabitDao.deleteAllHabitLogs()
                    medicationReminderDao.deleteAllMedicationReminders()
                    dailyCheckInDao.deleteAllCheckIns()
                    phaseJournalDao.deleteAllEntries()
                    symptomPatternAlertDao.deleteAllAlerts()
                    reminderDao.deleteAllReminders()
                }

                bundle.periods.forEach { periodDao.upsertPeriod(it) }
                bundle.dayLogs.forEach { periodDao.upsertDayLog(it) }
                if (bundle.symptoms.isNotEmpty()) {
                    symptomDao.upsertSymptoms(bundle.symptoms)
                }
                bundle.painLogs.forEach { painAndRemedyDao.upsertPainLog(it) }
                bundle.remedySessions.forEach { painAndRemedyDao.upsertRemedySession(it) }
                bundle.dailyHabitLogs.forEach { dailyHabitDao.upsertHabitLog(it) }
                bundle.medicationReminders.forEach { medicationReminderDao.upsertMedicationReminder(it) }
                bundle.dailyCheckIns.forEach { dailyCheckInDao.upsertCheckIn(it) }
                bundle.phaseJournalEntries.forEach { phaseJournalDao.upsertEntry(it) }
                bundle.reminderSettings.forEach { reminderDao.upsertReminderSetting(it) }
                lifeStageStore.restoreLifeStageTables(
                    fertilityObservations = bundle.fertilityObservations,
                    healthRecords = bundle.healthRecords,
                    pregnancyCheckIns = bundle.pregnancyCheckIns,
                    perimenopauseLogs = bundle.perimenopauseLogs,
                    replaceAll = mode == ImportRestoreMode.REPLACE_ALL,
                )

                val existingProfile = profileDao.getProfileOnce()
                    ?: AppProfileEntity(timezone = TimeZone.getDefault().id)
                profileDao.upsertProfile(
                    existingProfile.copy(
                        preferredLanguage = bundle.preferredLanguage?.code ?: existingProfile.preferredLanguage,
                        typicalCycleLengthDays = bundle.typicalCycleLengthDays ?: existingProfile.typicalCycleLengthDays,
                        typicalPeriodDurationDays = bundle.typicalPeriodDurationDays ?: existingProfile.typicalPeriodDurationDays,
                        regularity = bundle.regularity.name,
                        themeAppearance = bundle.themeAppearance?.name ?: existingProfile.themeAppearance,
                        themePalette = bundle.themePalette?.name ?: existingProfile.themePalette,
                        profileIconId = bundle.profileIcon?.name ?: existingProfile.profileIconId,
                        patternAlertsEnabled = bundle.patternAlertsEnabled ?: existingProfile.patternAlertsEnabled,
                        aiInsightsEnabled = bundle.aiInsightsEnabled ?: existingProfile.aiInsightsEnabled,
                        trackingMode = bundle.trackingMode?.name ?: existingProfile.trackingMode,
                        pregnancyLmpDate = bundle.pregnancyLmpDate ?: existingProfile.pregnancyLmpDate,
                        pregnancyDueDate = bundle.pregnancyDueDate ?: existingProfile.pregnancyDueDate,
                        smokingStatus = bundle.smokingStatus?.name ?: existingProfile.smokingStatus,
                        welcomeCompleted = true,
                        onboardingCompleted = true,
                    ),
                )
            }
            PersistenceResult.Success(bundle.totalRecordCount)
        } catch (_: Exception) {
            PersistenceResult.Failure(
                CycleCareErrorCode.DATABASE_UNAVAILABLE,
                "Unable to restore backup into local Room database.",
            )
        }
    }

    suspend fun deleteAllLocalData(): PersistenceResult<Unit> {
        return try {
            database.withTransaction {
                periodDao.deleteAllDayLogs()
                periodDao.deleteAllPeriods()
                symptomDao.deleteAllSymptoms()
                painAndRemedyDao.deleteAllPainLogs()
                painAndRemedyDao.deleteAllRemedySessions()
                reminderDao.deleteAllReminders()
                dailyHabitDao.deleteAllHabitLogs()
                medicationReminderDao.deleteAllMedicationReminders()
                symptomPatternAlertDao.deleteAllAlerts()
                dailyCheckInDao.deleteAllCheckIns()
                phaseJournalDao.deleteAllEntries()
                lifeStageStore.deleteAllLifeStageTables()
                profileDao.deleteAllProfiles()
            }
            val writableDb = database.openHelper.writableDatabase
            runCatching {
                writableDb.query("PRAGMA wal_checkpoint(TRUNCATE)").use { it.moveToFirst() }
            }
            runCatching {
                writableDb.execSQL("VACUUM")
            }
            PersistenceResult.Success(Unit)
        } catch (_: Exception) {
            PersistenceResult.Failure(
                CycleCareErrorCode.DATABASE_UNAVAILABLE,
                "Unable to clear local data.",
            )
        }
    }
}
