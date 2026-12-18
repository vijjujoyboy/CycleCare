package com.example.infrastructure.database

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(tableName = "app_profiles")
data class AppProfileEntity(
    @PrimaryKey val id: String = "default_profile",
    val createdAt: Long = System.currentTimeMillis(),
    val preferredLanguage: String = "en",
    val timezone: String = "",
    val onboardingCompleted: Boolean = false,
    val welcomeCompleted: Boolean = false,
    val typicalCycleLengthDays: Int? = null,
    val typicalPeriodDurationDays: Int? = null,
    val regularity: String = "NOT_SURE",
    val themeAppearance: String = "SYSTEM",
    val ageBand: String? = null,
    val patternAlertsEnabled: Boolean = true,
    val themePalette: String = "PLUM_IVORY",
    val profileIconId: String = "BLOOM",
    val profilePhotoUri: String? = null,
    val aiInsightsEnabled: Boolean = false,
    val trackingMode: String = "STANDARD",
    val pregnancyLmpDate: String? = null,
    val pregnancyDueDate: String? = null,
    val displayName: String = "",
    val termsAccepted: Boolean = false,
    val termsAcceptedAt: Long? = null,
    val smokingStatus: String = "UNSPECIFIED",
)

@Entity(
    tableName = "period_entries",
    indices = [Index(value = ["startDate"])],
)
data class PeriodEntryEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val startDate: String, // Date-only YYYY-MM-DD
    val endDate: String? = null, // Date-only YYYY-MM-DD
    val status: String = "completed", // "ongoing" or "completed"
    val notes: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "period_day_logs",
    foreignKeys = [
        ForeignKey(
            entity = PeriodEntryEntity::class,
            parentColumns = ["id"],
            childColumns = ["periodEntryId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["periodEntryId"]),
        Index(value = ["date"], unique = true),
    ],
)
data class PeriodDayLogEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val periodEntryId: String,
    val date: String, // Date-only YYYY-MM-DD
    val flow: String, // "spotting", "light", "medium", "heavy"
    val notes: String? = null,
)

@Entity(
    tableName = "symptom_logs",
    indices = [Index(value = ["date"])],
)
data class SymptomLogEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val date: String, // Date-only YYYY-MM-DD
    val recordedAt: Long = System.currentTimeMillis(), // UTC epoch millis
    val symptomCode: String, // Maps to SymptomCategory.name
    val severity: Int? = null, // 1..10
    val notes: String? = null,
    val tags: String? = null,
)

@Entity(
    tableName = "pain_logs",
    indices = [Index(value = ["date"])],
)
data class PainLogEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val date: String, // Date-only YYYY-MM-DD
    val recordedAt: Long = System.currentTimeMillis(),
    val intensity: Int, // 1..10
    val location: String, // PainLocation.name
    val painType: String, // PainType.name
    val durationMinutes: Int? = null,
    val associatedSymptoms: String? = null,
    val notes: String? = null,
)

@Entity(
    tableName = "remedy_sessions",
    indices = [Index(value = ["date"])],
)
data class RemedySessionEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val date: String, // Date-only YYYY-MM-DD
    val remedyCode: String,
    val startedAt: Long,
    val completedAt: Long,
    val painBefore: Int,
    val painAfter: Int,
    val feedback: String, // RemedyFeedbackOption.name
)

@Entity(tableName = "reminder_settings")
data class ReminderSettingEntity(
    @PrimaryKey val id: String, // ReminderType.name
    val reminderType: String,
    val enabled: Boolean = false,
    val localTime: String = "09:00",
    val leadDays: Int = 2,
    val discreetNotification: Boolean = true,
)

@Entity(tableName = "daily_habit_logs")
data class DailyHabitLogEntity(
    @PrimaryKey val date: String, // Date-only YYYY-MM-DD
    val waterMl: Int = 0,
    val waterGoalMl: Int = 2000,
    val walkingSteps: Int = 0,
    val runningMinutes: Int = 0,
    val stretchingMinutes: Int = 0,
    val herbalTeaCount: Int = 0,
    val balancedMealsCount: Int = 0,
    val junkFoodCount: Int = 0,
    val highSugarCount: Int = 0,
    val caffeineCount: Int = 0,
    val smokingCount: Int = 0,
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "medication_reminders")
data class MedicationReminderEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    val dosageOrNote: String = "",
    val localTime: String = "09:00",
    val enabled: Boolean = true,
    val discreetNotification: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "symptom_pattern_alerts")
data class SymptomPatternAlertEntity(
    @PrimaryKey val ruleId: String,
    val lastFingerprint: String,
    val title: String,
    val summary: String,
    val consultationAdvice: String,
    val urgency: String,
    val latestDateIso: String,
    val evidenceDatesCsv: String = "",
    val detectedAt: Long = System.currentTimeMillis(),
    val lastNotifiedFingerprint: String? = null,
    val lastNotifiedAt: Long? = null,
    val acknowledgedFingerprint: String? = null,
    val acknowledgedAt: Long? = null,
)

@Entity(
    tableName = "daily_symptom_check_ins",
    indices = [Index(value = ["updatedAt"])],
)
data class DailySymptomCheckInEntity(
    @PrimaryKey val date: String, // Date-only YYYY-MM-DD
    val mood: String? = null, // DailyMoodOption.name
    val energyLevel: String? = null, // DailyEnergyLevel.name
    val flowIntensity: String = "NONE", // DailyFlowLevel.name
    val discomfortLevel: Int = 0, // 0..10
    val discomfortTagsCsv: String = "", // Comma-separated SymptomCategory.name
    val notes: String? = null,
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "phase_journal_entries",
    indices = [
        Index(value = ["date"]),
        Index(value = ["phase"]),
    ],
)
data class PhaseJournalEntryEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val date: String, // Date-only YYYY-MM-DD
    val cycleDay: Int? = null,
    val phase: String, // CyclePhase.name
    val contextTag: String? = null, // PhaseJournalTag.name
    val title: String? = null,
    val reflectionText: String,
    val moodContext: String? = null, // DailyMoodOption.name
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "fertility_observations",
    indices = [Index(value = ["date"], unique = true)],
)
data class FertilityObservationEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val date: String, // Date-only YYYY-MM-DD
    val bbtCelsius: Double? = null, // Optional 35.0..41.0
    val cervicalMucus: String = "NONE", // CervicalMucusType.name
    val lhTestResult: String = "NOT_TESTED", // LhTestResult.name
    val notes: String? = null,
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "health_records",
    indices = [Index(value = ["date"])],
)
data class HealthRecordEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val date: String, // Date-only YYYY-MM-DD
    val category: String, // HealthRecordCategory.name
    val title: String,
    val providerName: String? = null,
    val summary: String,
    val attachmentUri: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "pregnancy_check_ins",
    indices = [Index(value = ["date"])],
)
data class PregnancyCheckInEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val date: String, // Date-only YYYY-MM-DD
    val gestationalWeek: Int? = null,
    val fetalMovementCount: Int? = null,
    val bloodPressureNote: String? = null,
    val notes: String,
    val warningSignFlagged: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "perimenopause_logs",
    indices = [Index(value = ["date"], unique = true)],
)
data class PerimenopauseLogEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val date: String, // Date-only YYYY-MM-DD
    val hotFlashCount: Int = 0,
    val nightSweatsSeverity: Int = 0, // 0..10
    val sleepDisruptionSeverity: Int = 0, // 0..10
    val cycleShiftNote: String? = null,
    val notes: String? = null,
    val updatedAt: Long = System.currentTimeMillis(),
)

