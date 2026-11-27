package com.example.infrastructure.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface AppProfileDao {
    @Query("SELECT * FROM app_profiles LIMIT 1")
    fun observeProfile(): Flow<AppProfileEntity?>

    @Query("SELECT * FROM app_profiles LIMIT 1")
    suspend fun getProfileOnce(): AppProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: AppProfileEntity)

    @Query("DELETE FROM app_profiles")
    suspend fun deleteAllProfiles()
}

@Dao
interface PeriodDao {
    @Query("SELECT * FROM period_entries ORDER BY startDate DESC")
    fun observeAllPeriods(): Flow<List<PeriodEntryEntity>>

    @Query("SELECT * FROM period_entries ORDER BY startDate DESC")
    suspend fun getAllPeriodsOnce(): List<PeriodEntryEntity>

    @Query("SELECT * FROM period_entries WHERE id = :id LIMIT 1")
    suspend fun getPeriodById(id: String): PeriodEntryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPeriod(entry: PeriodEntryEntity)

    @Query("DELETE FROM period_entries WHERE id = :id")
    suspend fun deletePeriodById(id: String)

    @Query("DELETE FROM period_entries")
    suspend fun deleteAllPeriods()

    @Query("SELECT * FROM period_day_logs ORDER BY date DESC")
    fun observeAllDayLogs(): Flow<List<PeriodDayLogEntity>>

    @Query("SELECT * FROM period_day_logs ORDER BY date DESC")
    suspend fun getAllDayLogsOnce(): List<PeriodDayLogEntity>

    @Query("SELECT * FROM period_day_logs WHERE periodEntryId = :periodEntryId ORDER BY date ASC")
    fun observeDayLogsForPeriod(periodEntryId: String): Flow<List<PeriodDayLogEntity>>

    @Query("SELECT * FROM period_day_logs WHERE date = :date LIMIT 1")
    suspend fun getDayLogByDate(date: String): PeriodDayLogEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDayLog(dayLog: PeriodDayLogEntity)

    @Query("DELETE FROM period_day_logs WHERE date = :date")
    suspend fun deleteDayLogByDate(date: String)

    @Query("DELETE FROM period_day_logs")
    suspend fun deleteAllDayLogs()
}

data class MonthlySymptomStatTuple(
    val symptomCode: String,
    val loggedDays: Int,
    val entryCount: Int,
    val averageSeverity: Float?,
)

data class MonthlyMoodStatTuple(
    val mood: String,
    val loggedDays: Int,
)

@Dao
interface SymptomDao {
    @Query("SELECT * FROM symptom_logs ORDER BY date DESC, recordedAt DESC")
    fun observeAllSymptoms(): Flow<List<SymptomLogEntity>>

    @Query("SELECT * FROM symptom_logs ORDER BY date DESC, recordedAt DESC")
    suspend fun getAllSymptomsOnce(): List<SymptomLogEntity>

    @Query("SELECT * FROM symptom_logs WHERE date = :date ORDER BY recordedAt DESC")
    fun observeSymptomsByDate(date: String): Flow<List<SymptomLogEntity>>

    @Query("SELECT * FROM symptom_logs WHERE date BETWEEN :startDate AND :endDate ORDER BY date DESC, recordedAt DESC")
    fun observeSymptomsInRange(startDate: String, endDate: String): Flow<List<SymptomLogEntity>>

    @Query(
        """
        SELECT symptomCode AS symptomCode,
               COUNT(DISTINCT date) AS loggedDays,
               COUNT(*) AS entryCount,
               AVG(CASE WHEN severity IS NOT NULL THEN severity * 1.0 ELSE 5.0 END) AS averageSeverity
        FROM symptom_logs
        WHERE date BETWEEN :startDate AND :endDate
        GROUP BY symptomCode
        ORDER BY loggedDays DESC, entryCount DESC, symptomCode ASC
        """,
    )
    fun observeSymptomStatsInRange(startDate: String, endDate: String): Flow<List<MonthlySymptomStatTuple>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSymptom(log: SymptomLogEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSymptoms(logs: List<SymptomLogEntity>)

    @Query("SELECT * FROM symptom_logs WHERE date = :date ORDER BY recordedAt DESC")
    suspend fun getSymptomsByDateOnce(date: String): List<SymptomLogEntity>

    @Query("DELETE FROM symptom_logs WHERE date = :date AND symptomCode = :symptomCode")
    suspend fun deleteSymptomsByDateAndCode(date: String, symptomCode: String)

    @Query("DELETE FROM symptom_logs WHERE id = :id")
    suspend fun deleteSymptomById(id: String)

    @Query("DELETE FROM symptom_logs")
    suspend fun deleteAllSymptoms()
}

@Dao
interface PainAndRemedyDao {
    @Query("SELECT * FROM pain_logs ORDER BY date DESC, recordedAt DESC")
    fun observeAllPainLogs(): Flow<List<PainLogEntity>>

    @Query("SELECT * FROM pain_logs ORDER BY date DESC, recordedAt DESC")
    suspend fun getAllPainLogsOnce(): List<PainLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPainLog(log: PainLogEntity)

    @Query("DELETE FROM pain_logs WHERE id = :id")
    suspend fun deletePainLogById(id: String)

    @Query("DELETE FROM pain_logs")
    suspend fun deleteAllPainLogs()

    @Query("SELECT * FROM remedy_sessions ORDER BY completedAt DESC")
    fun observeAllRemedySessions(): Flow<List<RemedySessionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRemedySession(session: RemedySessionEntity)

    @Query("DELETE FROM remedy_sessions")
    suspend fun deleteAllRemedySessions()
}

@Dao
interface ReminderDao {
    @Query("SELECT * FROM reminder_settings")
    fun observeReminderSettings(): Flow<List<ReminderSettingEntity>>

    @Query("SELECT * FROM reminder_settings")
    suspend fun getReminderSettingsOnce(): List<ReminderSettingEntity>

    @Query("SELECT * FROM reminder_settings WHERE id = :id LIMIT 1")
    suspend fun getReminderSettingById(id: String): ReminderSettingEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReminderSetting(setting: ReminderSettingEntity)

    @Query("DELETE FROM reminder_settings")
    suspend fun deleteAllReminders()
}

@Dao
interface DailyHabitDao {
    @Query("SELECT * FROM daily_habit_logs ORDER BY date DESC")
    fun observeAllHabitLogs(): Flow<List<DailyHabitLogEntity>>

    @Query("SELECT * FROM daily_habit_logs ORDER BY date DESC")
    suspend fun getAllHabitLogsOnce(): List<DailyHabitLogEntity>

    @Query("SELECT * FROM daily_habit_logs WHERE date = :date LIMIT 1")
    suspend fun getHabitLogByDate(date: String): DailyHabitLogEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHabitLog(log: DailyHabitLogEntity)

    @Query("DELETE FROM daily_habit_logs")
    suspend fun deleteAllHabitLogs()
}

@Dao
interface MedicationReminderDao {
    @Query("SELECT * FROM medication_reminders ORDER BY localTime ASC, createdAt ASC")
    fun observeAllMedicationReminders(): Flow<List<MedicationReminderEntity>>

    @Query("SELECT * FROM medication_reminders ORDER BY localTime ASC, createdAt ASC")
    suspend fun getAllMedicationRemindersOnce(): List<MedicationReminderEntity>

    @Query("SELECT * FROM medication_reminders WHERE id = :id LIMIT 1")
    suspend fun getMedicationReminderById(id: String): MedicationReminderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMedicationReminder(item: MedicationReminderEntity)

    @Query("DELETE FROM medication_reminders WHERE id = :id")
    suspend fun deleteMedicationReminderById(id: String)

    @Query("DELETE FROM medication_reminders")
    suspend fun deleteAllMedicationReminders()
}

@Dao
interface SymptomPatternAlertDao {
    @Query("SELECT * FROM symptom_pattern_alerts ORDER BY detectedAt DESC")
    fun observeAllAlerts(): Flow<List<SymptomPatternAlertEntity>>

    @Query("SELECT * FROM symptom_pattern_alerts ORDER BY detectedAt DESC")
    suspend fun getAllAlertsOnce(): List<SymptomPatternAlertEntity>

    @Query("SELECT * FROM symptom_pattern_alerts WHERE ruleId = :ruleId LIMIT 1")
    suspend fun getAlertByRuleId(ruleId: String): SymptomPatternAlertEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAlert(alert: SymptomPatternAlertEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAlerts(alerts: List<SymptomPatternAlertEntity>)

    @Query("DELETE FROM symptom_pattern_alerts WHERE ruleId = :ruleId")
    suspend fun deleteAlertByRuleId(ruleId: String)

    @Query("UPDATE symptom_pattern_alerts SET acknowledgedFingerprint = NULL, acknowledgedAt = NULL")
    suspend fun clearAllAcknowledgements()

    @Query("DELETE FROM symptom_pattern_alerts")
    suspend fun deleteAllAlerts()
}

@Dao
interface DailyCheckInDao {
    @Query("SELECT * FROM daily_symptom_check_ins ORDER BY date DESC")
    fun observeAllCheckIns(): Flow<List<DailySymptomCheckInEntity>>

    @Query("SELECT * FROM daily_symptom_check_ins ORDER BY date DESC")
    suspend fun getAllCheckInsOnce(): List<DailySymptomCheckInEntity>

    @Query("SELECT * FROM daily_symptom_check_ins WHERE date = :date LIMIT 1")
    fun observeCheckInByDate(date: String): Flow<DailySymptomCheckInEntity?>

    @Query("SELECT * FROM daily_symptom_check_ins WHERE date = :date LIMIT 1")
    suspend fun getCheckInByDate(date: String): DailySymptomCheckInEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCheckIn(checkIn: DailySymptomCheckInEntity)

    @Query("DELETE FROM daily_symptom_check_ins WHERE date = :date")
    suspend fun deleteCheckInByDate(date: String)

    @Query(
        """
        SELECT mood AS mood,
               COUNT(*) AS loggedDays
        FROM daily_symptom_check_ins
        WHERE date BETWEEN :startDate AND :endDate
          AND mood IS NOT NULL
        GROUP BY mood
        ORDER BY loggedDays DESC, mood ASC
        """,
    )
    fun observeMoodStatsInRange(startDate: String, endDate: String): Flow<List<MonthlyMoodStatTuple>>

    @Query("DELETE FROM daily_symptom_check_ins")
    suspend fun deleteAllCheckIns()
}

@Dao
interface PhaseJournalDao {
    @Query("SELECT * FROM phase_journal_entries ORDER BY date DESC, updatedAt DESC")
    fun observeAllEntries(): Flow<List<PhaseJournalEntryEntity>>

    @Query("SELECT * FROM phase_journal_entries ORDER BY date DESC, updatedAt DESC")
    suspend fun getAllEntriesOnce(): List<PhaseJournalEntryEntity>

    @Query("SELECT * FROM phase_journal_entries WHERE id = :id LIMIT 1")
    suspend fun getEntryById(id: String): PhaseJournalEntryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEntry(entry: PhaseJournalEntryEntity)

    @Query("DELETE FROM phase_journal_entries WHERE id = :id")
    suspend fun deleteEntryById(id: String)

    @Query("DELETE FROM phase_journal_entries")
    suspend fun deleteAllEntries()
}

@Dao
interface FertilityObservationDao {
    @Query("SELECT * FROM fertility_observations ORDER BY date DESC")
    fun observeAllObservations(): Flow<List<FertilityObservationEntity>>

    @Query("SELECT * FROM fertility_observations ORDER BY date DESC")
    suspend fun getAllObservationsOnce(): List<FertilityObservationEntity>

    @Query("SELECT * FROM fertility_observations WHERE date = :date LIMIT 1")
    suspend fun getObservationByDate(date: String): FertilityObservationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertObservation(entry: FertilityObservationEntity)

    @Query("DELETE FROM fertility_observations WHERE id = :id")
    suspend fun deleteObservationById(id: String)

    @Query("DELETE FROM fertility_observations")
    suspend fun deleteAllObservations()
}

@Dao
interface HealthRecordDao {
    @Query("SELECT * FROM health_records ORDER BY date DESC, updatedAt DESC")
    fun observeAllRecords(): Flow<List<HealthRecordEntity>>

    @Query("SELECT * FROM health_records ORDER BY date DESC, updatedAt DESC")
    suspend fun getAllRecordsOnce(): List<HealthRecordEntity>

    @Query("SELECT * FROM health_records WHERE id = :id LIMIT 1")
    suspend fun getRecordById(id: String): HealthRecordEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecord(record: HealthRecordEntity)

    @Query("DELETE FROM health_records WHERE id = :id")
    suspend fun deleteRecordById(id: String)

    @Query("DELETE FROM health_records")
    suspend fun deleteAllRecords()
}

@Dao
interface PregnancyCheckInDao {
    @Query("SELECT * FROM pregnancy_check_ins ORDER BY date DESC, updatedAt DESC")
    fun observeAllCheckIns(): Flow<List<PregnancyCheckInEntity>>

    @Query("SELECT * FROM pregnancy_check_ins ORDER BY date DESC, updatedAt DESC")
    suspend fun getAllCheckInsOnce(): List<PregnancyCheckInEntity>

    @Query("SELECT * FROM pregnancy_check_ins WHERE id = :id LIMIT 1")
    suspend fun getCheckInById(id: String): PregnancyCheckInEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCheckIn(entry: PregnancyCheckInEntity)

    @Query("DELETE FROM pregnancy_check_ins WHERE id = :id")
    suspend fun deleteCheckInById(id: String)

    @Query("DELETE FROM pregnancy_check_ins")
    suspend fun deleteAllCheckIns()
}

@Dao
interface PerimenopauseLogDao {
    @Query("SELECT * FROM perimenopause_logs ORDER BY date DESC, updatedAt DESC")
    fun observeAllLogs(): Flow<List<PerimenopauseLogEntity>>

    @Query("SELECT * FROM perimenopause_logs ORDER BY date DESC, updatedAt DESC")
    suspend fun getAllLogsOnce(): List<PerimenopauseLogEntity>

    @Query("SELECT * FROM perimenopause_logs WHERE date = :date LIMIT 1")
    suspend fun getLogByDate(date: String): PerimenopauseLogEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLog(entry: PerimenopauseLogEntity)

    @Query("DELETE FROM perimenopause_logs WHERE id = :id")
    suspend fun deleteLogById(id: String)

    @Query("DELETE FROM perimenopause_logs")
    suspend fun deleteAllLogs()
}
