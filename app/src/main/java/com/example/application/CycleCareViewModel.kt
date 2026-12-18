package com.example.application

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import android.util.Log
import com.example.domain.AiInsightsUiState
import com.example.domain.BackupExporter
import com.example.domain.BackupImportResult
import com.example.domain.BackupImporter
import com.example.domain.CalendarMonthModel
import com.example.domain.CycleCalculator
import com.example.domain.CycleInsightsPromptBuilder
import com.example.domain.CyclePredictionEngine
import com.example.domain.CycleSummaryMetrics
import com.example.domain.DetectedSymptomAlert
import com.example.domain.ExportFormat
import com.example.domain.ImportRestoreMode
import com.example.domain.MedicationReminderSpec
import com.example.domain.MonthlyTrendsAggregator
import com.example.domain.MonthlyTrendsDashboardSummary
import com.example.domain.PhaseJournalSentimentPromptBuilder
import com.example.domain.PhaseJournalSentimentUiState
import com.example.domain.ReminderSchedulerEngine
import com.example.domain.ScheduledReminderSpec
import com.example.domain.SymptomPatternAlertEngine
import com.example.domain.SymptomTrendCalculator
import com.example.domain.ThreeMonthSymptomTrendsModel
import com.example.domain.model.AppLanguage
import com.example.domain.model.CervicalMucusType
import com.example.domain.model.CyclePhase
import com.example.domain.model.CycleRegularity
import com.example.domain.model.CycleTrackingMode
import com.example.domain.model.DailyEnergyLevel
import com.example.domain.model.DailyFlowLevel
import com.example.domain.model.DailyHabitCounterType
import com.example.domain.model.DailyMoodOption
import com.example.domain.model.FlowIntensity
import com.example.domain.model.HealthRecordCategory
import com.example.domain.model.LhTestResult
import com.example.domain.model.PainLocation
import com.example.domain.model.PainType
import com.example.domain.model.PhaseJournalTag
import com.example.domain.model.PregnancyCalculator
import com.example.domain.model.PregnancyMilestoneInfo
import com.example.domain.model.ProfileAvatarIcon
import com.example.domain.model.RemedyFeedbackOption
import com.example.domain.model.ReminderType
import com.example.domain.model.SmokingStatus
import com.example.domain.model.SymptomCategory
import com.example.infrastructure.ai.CycleInsightsAiClient
import com.example.infrastructure.ai.FirebaseAiCycleInsightsClient
import com.example.infrastructure.database.AppProfileEntity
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
import com.example.infrastructure.database.SymptomPatternAlertEntity
import com.example.infrastructure.health.HealthConnectSyncManager
import com.example.infrastructure.health.HealthConnectSyncSummary
import com.example.infrastructure.health.StepSensorReader
import com.example.infrastructure.ml.CycleMlPredictor
import com.example.infrastructure.ml.TfliteCyclePredictor
import com.example.infrastructure.notifications.AlarmScheduler
import com.example.infrastructure.notifications.PatternAlertNotifier
import com.example.infrastructure.repositories.CycleCareRepository
import com.example.infrastructure.repositories.PersistenceResult
import com.example.infrastructure.security.AppLockManager
import com.example.infrastructure.security.BackupCrypto
import com.example.infrastructure.security.PartnerSnapshotSharer
import com.example.ui.theme.ThemeAppearance
import com.example.ui.theme.ThemePalette
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.Closeable
import java.io.File
import java.util.Locale

data class OnboardingDraft(
    val lastPeriodStartDate: String = "",
    val cycleLengthDays: String = "28",
    val periodDurationDays: String = "5",
    val regularity: CycleRegularity = CycleRegularity.NOT_SURE,
    val preferredLanguage: AppLanguage = AppLanguage.ENGLISH,
    val remindersOptIn: Boolean = false,
    val smokingStatus: SmokingStatus = SmokingStatus.UNSPECIFIED,
)

data class PeriodDraft(
    val editingId: String? = null,
    val startDate: String = CycleCalculator.todayIsoLocal(),
    val endDate: String = "",
    val isOngoing: Boolean = true,
    val flow: FlowIntensity = FlowIntensity.MEDIUM,
    val notes: String = "",
    val errorMessage: String? = null,
    val savedBannerVisible: Boolean = false,
)

data class SymptomDraft(
    val date: String = CycleCalculator.todayIsoLocal(),
    val selectedMood: DailyMoodOption? = null,
    val selectedEnergy: DailyEnergyLevel? = null,
    val flowLevel: DailyFlowLevel = DailyFlowLevel.NONE,
    val selectedCategories: Set<SymptomCategory> = emptySet(),
    val severity: Int = 4,
    val notes: String = "",
    val errorMessage: String? = null,
    val savedBannerVisible: Boolean = false,
)

data class PainSessionDraft(
    val intensity: Int = 5,
    val location: PainLocation = PainLocation.LOWER_ABDOMEN,
    val painType: PainType = PainType.CRAMPING,
    val selectedRemedyId: String = "heat_therapy",
    val selectedRemedyTitle: String = "Heat therapy",
    val timerTotalSeconds: Int = 15 * 60,
    val sessionStartedAt: Long = System.currentTimeMillis(),
    val painAfter: Int = 3,
    val feedback: RemedyFeedbackOption = RemedyFeedbackOption.A_LITTLE_BETTER,
    val feedbackSaved: Boolean = false,
)

data class ReminderPreviewState(
    val expectedPeriodEnabled: Boolean = false,
    val expectedPeriodLeadDays: Int = 2,
    val cycleCheckInEnabled: Boolean = false,
    val symptomCheckInEnabled: Boolean = false,
    val fertileWindowEnabled: Boolean = false,
    val localTime: String = "09:00",
    val discreetLockScreen: Boolean = true,
    val patternAlertsEnabled: Boolean = true,
    val scheduledReminders: List<ScheduledReminderSpec> = emptyList(),
    val medicationReminders: List<MedicationReminderEntity> = emptyList(),
    val scheduledMedicationReminders: List<MedicationReminderSpec> = emptyList(),
    val rawSettings: List<ReminderSettingEntity> = emptyList(),
)

data class ExportDraft(
    val selectedFormat: ExportFormat = ExportFormat.ENCRYPTED,
    val passphrase: String = "",
    val confirmPassphrase: String = "",
    val isExporting: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
)

data class ImportDraft(
    val selectedFileName: String? = null,
    val rawFileContent: String? = null,
    val requiresPassphrase: Boolean = false,
    val passphrase: String = "",
    val restoreMode: ImportRestoreMode = ImportRestoreMode.REPLACE_ALL,
    val isImporting: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val lastRestoredCount: Int? = null,
)

data class PhaseJournalDraft(
    val editingId: String? = null,
    val date: String = CycleCalculator.todayIsoLocal(),
    val selectedPhase: CyclePhase = CyclePhase.GENERAL,
    val phaseExplicitlyChosen: Boolean = false,
    val selectedTag: PhaseJournalTag? = null,
    val selectedMoodContext: DailyMoodOption? = null,
    val title: String = "",
    val reflectionText: String = "",
    val errorMessage: String? = null,
    val savedBannerVisible: Boolean = false,
)

private data class DraftState(
    val onboardingDraft: OnboardingDraft = OnboardingDraft(),
    val periodDraft: PeriodDraft = PeriodDraft(),
    val symptomDraft: SymptomDraft = SymptomDraft(),
    val phaseJournalDraft: PhaseJournalDraft = PhaseJournalDraft(),
    val selectedPhaseJournalFilter: CyclePhase? = null,
    val painSession: PainSessionDraft = PainSessionDraft(),
    val exportDraft: ExportDraft = ExportDraft(),
    val importDraft: ImportDraft = ImportDraft(),
    val selectedCalendarDay: Int = 21,
    val calendarYear: Int = 2026,
    val calendarMonth: Int = 11,
    val selectedTrendCategory: SymptomCategory? = null,
    val selectedTrendCompareCategory: SymptomCategory? = null,
    val aiInsightsState: AiInsightsUiState = AiInsightsUiState.Idle,
    val phaseJournalSentimentState: PhaseJournalSentimentUiState = PhaseJournalSentimentUiState.Idle,
    val isSymptomSheetOpen: Boolean = false,
    val pendingNotificationRoute: String? = null,
    val deleteCompletedBanner: Boolean = false,
    val globalError: String? = null,
    val lifeStageStatus: String? = null,
    val lifeStageError: String? = null,
)

data class CycleCareUiState(
    val isLoading: Boolean = true,
    val hasCompletedWelcome: Boolean = false,
    val hasAcceptedTerms: Boolean = false,
    val displayName: String = "",
    val hasCompletedOnboarding: Boolean = false,
    val themeAppearance: ThemeAppearance = ThemeAppearance.SYSTEM,
    val themePalette: ThemePalette = ThemePalette.PLUM_IVORY,
    val profileIcon: ProfileAvatarIcon = ProfileAvatarIcon.BLOOM,
    val profilePhotoUri: String? = null,
    val preferredLanguage: AppLanguage = AppLanguage.ENGLISH,
    val cycleRegularity: CycleRegularity = CycleRegularity.NOT_SURE,
    val typicalCycleLengthDays: Int? = null,
    val typicalPeriodDurationDays: Int? = null,
    val smokingStatus: SmokingStatus = SmokingStatus.UNSPECIFIED,
    val selectedCalendarDay: Int = 21,
    val calendarYear: Int = 2026,
    val calendarMonth: Int = 11,
    val periods: List<PeriodEntryEntity> = emptyList(),
    val periodDayLogs: List<PeriodDayLogEntity> = emptyList(),
    val symptoms: List<SymptomLogEntity> = emptyList(),
    val painLogs: List<PainLogEntity> = emptyList(),
    val remedySessions: List<RemedySessionEntity> = emptyList(),
    val dailyHabitLogs: List<DailyHabitLogEntity> = emptyList(),
    val todayHabitLog: DailyHabitLogEntity = DailyHabitLogEntity(date = CycleCalculator.todayIsoLocal()),
    val dailyCheckIns: List<DailySymptomCheckInEntity> = emptyList(),
    val phaseJournalEntries: List<PhaseJournalEntryEntity> = emptyList(),
    val medicationReminders: List<MedicationReminderEntity> = emptyList(),
    val cycleSummary: CycleSummaryMetrics = CycleSummaryMetrics(),
    val calendarMonthModel: CalendarMonthModel = CycleCalculator.buildCalendarMonth(
        year = 2026,
        month = 11,
        todayIso = CycleCalculator.todayIsoLocal(),
        periods = emptyList(),
        dayLogs = emptyList(),
        symptomDates = emptySet(),
        painDates = emptySet(),
        summary = CycleSummaryMetrics(),
    ),
    val onboardingDraft: OnboardingDraft = OnboardingDraft(),
    val periodDraft: PeriodDraft = PeriodDraft(),
    val symptomDraft: SymptomDraft = SymptomDraft(),
    val phaseJournalDraft: PhaseJournalDraft = PhaseJournalDraft(),
    val selectedPhaseJournalFilter: CyclePhase? = null,
    val painSession: PainSessionDraft = PainSessionDraft(),
    val exportDraft: ExportDraft = ExportDraft(),
    val importDraft: ImportDraft = ImportDraft(),
    val reminders: ReminderPreviewState = ReminderPreviewState(),
    val selectedTrendCategory: SymptomCategory? = null,
    val selectedTrendCompareCategory: SymptomCategory? = null,
    val symptomTrends: ThreeMonthSymptomTrendsModel = SymptomTrendCalculator.buildThreeMonthTrends(
        periods = emptyList(),
        symptoms = emptyList(),
        todayIso = CycleCalculator.todayIsoLocal(),
    ),
    val monthlyTrends: MonthlyTrendsDashboardSummary = MonthlyTrendsDashboardSummary(),
    val patternAlertsEnabled: Boolean = true,
    val activePatternAlerts: List<DetectedSymptomAlert> = emptyList(),
    val dismissedPatternAlerts: List<DetectedSymptomAlert> = emptyList(),
    val aiInsightsEnabled: Boolean = false,
    val aiInsightsState: AiInsightsUiState = AiInsightsUiState.Idle,
    val phaseJournalSentimentState: PhaseJournalSentimentUiState = PhaseJournalSentimentUiState.Idle,
    val isSymptomSheetOpen: Boolean = false,
    val pendingNotificationRoute: String? = null,
    val deleteCompletedBanner: Boolean = false,
    val globalError: String? = null,
    val trackingMode: CycleTrackingMode = CycleTrackingMode.STANDARD,
    val pregnancyLmpDate: String? = null,
    val pregnancyDueDate: String? = null,
    val pregnancyMilestone: PregnancyMilestoneInfo? = null,
    val fertilityObservations: List<FertilityObservationEntity> = emptyList(),
    val healthRecords: List<HealthRecordEntity> = emptyList(),
    val pregnancyCheckIns: List<PregnancyCheckInEntity> = emptyList(),
    val perimenopauseLogs: List<PerimenopauseLogEntity> = emptyList(),
    val lifeStageStatus: String? = null,
    val lifeStageError: String? = null,
)

class CycleCareViewModel(
    private val repository: CycleCareRepository,
    private val alarmScheduler: AlarmScheduler? = null,
    private val aiClient: CycleInsightsAiClient = FirebaseAiCycleInsightsClient(),
    private val patternAlertNotifier: PatternAlertNotifier? = null,
    private val appContext: Context? = null,
    private val mlPredictor: CycleMlPredictor? = appContext?.let { TfliteCyclePredictor(it) },
) : ViewModel() {

    private val initialToday = CycleCalculator.todayIsoLocal()
    private val initialYear = initialToday.substring(0, 4).toIntOrNull() ?: 2026
    private val initialMonth = initialToday.substring(5, 7).toIntOrNull() ?: 11
    private val initialDay = initialToday.substring(8, 10).toIntOrNull() ?: 21

    private val drafts = MutableStateFlow(
        DraftState(
            selectedCalendarDay = initialDay,
            calendarYear = initialYear,
            calendarMonth = initialMonth,
            periodDraft = PeriodDraft(startDate = initialToday),
            symptomDraft = SymptomDraft(date = initialToday),
        ),
    )

    private val dbSnapshotFlow = combine(
        repository.profileFlow,
        repository.periodsFlow,
        repository.periodDayLogsFlow,
        repository.symptomsFlow,
        repository.painLogsFlow,
    ) { profile, periods, dayLogs, symptoms, painLogs ->
        DbCoreSnapshot(profile, periods, dayLogs, symptoms, painLogs)
    }

    private val dbSecondaryFlow = combine(
        repository.remedySessionsFlow,
        repository.remindersFlow,
        repository.dailyHabitLogsFlow,
        repository.medicationRemindersFlow,
        repository.patternAlertsFlow,
    ) { remedySessions, reminderSettings, dailyHabitLogs, medicationReminders, patternAlertEntities ->
        DbSecondarySnapshot(
            remedySessions = remedySessions,
            reminderSettings = reminderSettings,
            dailyHabitLogs = dailyHabitLogs,
            medicationReminders = medicationReminders,
            patternAlerts = patternAlertEntities,
        )
    }

    init {
        viewModelScope.launch {
            combine(
                dbSnapshotFlow,
                repository.remindersFlow,
            ) { core, reminderSettings ->
                core to reminderSettings
            }
                .distinctUntilChanged()
                .catch { error ->
                    if (error is IllegalStateException && error.message?.contains("closed", ignoreCase = true) == true) {
                        // Database closed during lifecycle/test teardown
                    } else {
                        throw error
                    }
                }
                .collect { (core, reminderSettings) ->
                    val todayIso = CycleCalculator.todayIsoLocal()
                    val detected = SymptomPatternAlertEngine.detectAlerts(
                        periods = core.periods,
                        dayLogs = core.dayLogs,
                        symptoms = core.symptoms,
                        painLogs = core.painLogs,
                        todayIso = todayIso,
                    )
                    val newlyDetected = withContext(Dispatchers.IO) {
                        repository.syncDetectedPatternAlerts(detected)
                    }
                    val patternAlertsEnabled = core.profile?.patternAlertsEnabled ?: true
                    if (patternAlertsEnabled && newlyDetected.isNotEmpty()) {
                        val discreet = reminderSettings.firstOrNull()?.discreetNotification ?: true
                        val posted = newlyDetected.filter { alert ->
                            patternAlertNotifier?.notifyPatternAlert(alert, discreet) == true
                        }
                        if (posted.isNotEmpty()) {
                            withContext(Dispatchers.IO) {
                                repository.markPatternAlertsNotified(posted)
                            }
                        }
                    }
                }
        }
    }

    private val checkInsAndJournalsFlow = combine(
        repository.dailyCheckInsFlow,
        repository.phaseJournalEntriesFlow,
    ) { dailyCheckIns, phaseJournalEntries ->
        dailyCheckIns to phaseJournalEntries
    }

    private val lifeStageFlow = combine(
        repository.fertilityObservationsFlow,
        repository.healthRecordsFlow,
        repository.pregnancyCheckInsFlow,
        repository.perimenopauseLogsFlow,
    ) { fertility, healthRecords, pregnancyCheckIns, perimenopauseLogs ->
        DbLifeStageSnapshot(
            fertilityObservations = fertility,
            healthRecords = healthRecords,
            pregnancyCheckIns = pregnancyCheckIns,
            perimenopauseLogs = perimenopauseLogs,
        )
    }

    val uiState: StateFlow<CycleCareUiState> = combine(
        dbSnapshotFlow,
        dbSecondaryFlow,
        checkInsAndJournalsFlow,
        lifeStageFlow,
        drafts,
    ) { core, secondary, checkInsAndJournals, lifeStage, draft ->
        val (dailyCheckIns, phaseJournalEntries) = checkInsAndJournals
        val remedySessions = secondary.remedySessions
        val reminderSettings = secondary.reminderSettings
        val dailyHabitLogs = secondary.dailyHabitLogs
        val medicationReminders = secondary.medicationReminders
        val storedPatternAlerts = secondary.patternAlerts
        val profile = core.profile
        val appearance = profile?.themeAppearance
            ?.let { runCatching { ThemeAppearance.valueOf(it) }.getOrNull() }
            ?: ThemeAppearance.SYSTEM
        val palette = profile?.themePalette
            ?.let { runCatching { ThemePalette.valueOf(it) }.getOrNull() }
            ?: ThemePalette.PLUM_IVORY
        val profileIcon = profile?.profileIconId
            ?.let { runCatching { ProfileAvatarIcon.valueOf(it) }.getOrNull() }
            ?: ProfileAvatarIcon.BLOOM
        val profilePhotoUri = profile?.profilePhotoUri?.takeIf { it.isNotBlank() }
        val lang = AppLanguage.entries.firstOrNull { it.code == profile?.preferredLanguage }
            ?: draft.onboardingDraft.preferredLanguage
        val regularity = profile?.regularity
            ?.let { runCatching { CycleRegularity.valueOf(it) }.getOrNull() }
            ?: draft.onboardingDraft.regularity

        val todayIso = CycleCalculator.todayIsoLocal()
        val summary = CycleCalculator.calculateSummary(
            periods = core.periods,
            todayIso = todayIso,
            typicalCycleLengthFallback = profile?.typicalCycleLengthDays,
            isIrregularSelfReported = regularity == CycleRegularity.IRREGULAR || regularity == CycleRegularity.PCOS_PCOD,
            symptoms = core.symptoms,
            painLogs = core.painLogs,
            dayLogs = core.dayLogs,
            typicalPeriodDurationFallback = profile?.typicalPeriodDurationDays,
            regularity = regularity,
            mlPredictor = mlPredictor,
        )
        val monthModel = CycleCalculator.buildCalendarMonth(
            year = draft.calendarYear,
            month = draft.calendarMonth,
            todayIso = todayIso,
            periods = core.periods,
            dayLogs = core.dayLogs,
            symptomDates = core.symptoms.map { it.date }.toSet(),
            painDates = core.painLogs.map { it.date }.toSet(),
            summary = summary,
            isIrregularSelfReported = regularity == CycleRegularity.IRREGULAR || regularity == CycleRegularity.PCOS_PCOD,
        )
        val trends = SymptomTrendCalculator.buildThreeMonthTrends(
            periods = core.periods,
            symptoms = core.symptoms,
            todayIso = todayIso,
            selectedCategory = draft.selectedTrendCategory,
            compareCategory = draft.selectedTrendCompareCategory,
        )
        val monthlyDashboardTrends = MonthlyTrendsAggregator.aggregate(
            periods = core.periods,
            symptoms = core.symptoms,
            checkIns = dailyCheckIns,
            painLogs = core.painLogs,
            cycleSummary = summary,
            typicalCycleLengthFallback = profile?.typicalCycleLengthDays,
            todayIso = todayIso,
        )

        val detectedAlerts = SymptomPatternAlertEngine.detectAlerts(
            periods = core.periods,
            dayLogs = core.dayLogs,
            symptoms = core.symptoms,
            painLogs = core.painLogs,
            todayIso = todayIso,
        )
        val alertEntityByRule = storedPatternAlerts.associateBy { it.ruleId }
        val activePatternAlerts = detectedAlerts.filter { alert ->
            alertEntityByRule[alert.rule.name]?.acknowledgedFingerprint != alert.fingerprint
        }
        val dismissedPatternAlerts = detectedAlerts.filter { alert ->
            alertEntityByRule[alert.rule.name]?.acknowledgedFingerprint == alert.fingerprint
        }
        val patternAlertsEnabled = profile?.patternAlertsEnabled ?: true

        val resolvedPhaseDraft = if (draft.phaseJournalDraft.editingId == null &&
            !draft.phaseJournalDraft.phaseExplicitlyChosen
        ) {
            draft.phaseJournalDraft.copy(selectedPhase = summary.currentPhase)
        } else {
            draft.phaseJournalDraft
        }

        val trackingMode = profile?.trackingMode
            ?.let { raw -> runCatching { CycleTrackingMode.valueOf(raw) }.getOrNull() }
            ?: CycleTrackingMode.STANDARD
        val pregnancyMilestone = PregnancyCalculator.calculateFromDates(
            lmpDateIso = profile?.pregnancyLmpDate,
            dueDateIso = profile?.pregnancyDueDate,
            todayIso = todayIso,
        )

        CycleCareUiState(
            isLoading = false,
            hasCompletedWelcome = profile?.welcomeCompleted == true,
            hasAcceptedTerms = profile?.termsAccepted == true,
            displayName = profile?.displayName.orEmpty().trim(),
            hasCompletedOnboarding = profile?.onboardingCompleted == true,
            themeAppearance = appearance,
            themePalette = palette,
            profileIcon = profileIcon,
            profilePhotoUri = profilePhotoUri,
            preferredLanguage = lang,
            cycleRegularity = regularity,
            typicalCycleLengthDays = profile?.typicalCycleLengthDays,
            typicalPeriodDurationDays = profile?.typicalPeriodDurationDays,
            smokingStatus = SmokingStatus.fromStored(profile?.smokingStatus),
            selectedCalendarDay = draft.selectedCalendarDay,
            calendarYear = draft.calendarYear,
            calendarMonth = draft.calendarMonth,
            periods = core.periods,
            periodDayLogs = core.dayLogs,
            symptoms = core.symptoms,
            painLogs = core.painLogs,
            remedySessions = remedySessions,
            dailyHabitLogs = dailyHabitLogs,
            todayHabitLog = dailyHabitLogs.firstOrNull { it.date == todayIso }
                ?: DailyHabitLogEntity(date = todayIso),
            dailyCheckIns = dailyCheckIns,
            phaseJournalEntries = phaseJournalEntries,
            medicationReminders = medicationReminders,
            cycleSummary = summary,
            calendarMonthModel = monthModel,
            onboardingDraft = draft.onboardingDraft,
            periodDraft = draft.periodDraft,
            symptomDraft = draft.symptomDraft,
            phaseJournalDraft = resolvedPhaseDraft,
            selectedPhaseJournalFilter = draft.selectedPhaseJournalFilter,
            painSession = draft.painSession,
            exportDraft = draft.exportDraft,
            importDraft = draft.importDraft,
            reminders = mapReminders(
                list = reminderSettings,
                medicationReminders = medicationReminders,
                summary = summary,
                periods = core.periods,
                patternAlertsEnabled = patternAlertsEnabled,
            ),
            selectedTrendCategory = draft.selectedTrendCategory,
            selectedTrendCompareCategory = draft.selectedTrendCompareCategory,
            symptomTrends = trends,
            monthlyTrends = monthlyDashboardTrends,
            patternAlertsEnabled = patternAlertsEnabled,
            activePatternAlerts = activePatternAlerts,
            dismissedPatternAlerts = dismissedPatternAlerts,
            aiInsightsEnabled = profile?.aiInsightsEnabled == true,
            aiInsightsState = draft.aiInsightsState,
            phaseJournalSentimentState = draft.phaseJournalSentimentState,
            isSymptomSheetOpen = draft.isSymptomSheetOpen,
            pendingNotificationRoute = draft.pendingNotificationRoute,
            deleteCompletedBanner = draft.deleteCompletedBanner,
            globalError = draft.globalError,
            trackingMode = trackingMode,
            pregnancyLmpDate = profile?.pregnancyLmpDate,
            pregnancyDueDate = profile?.pregnancyDueDate,
            pregnancyMilestone = pregnancyMilestone,
            fertilityObservations = lifeStage.fertilityObservations,
            healthRecords = lifeStage.healthRecords,
            pregnancyCheckIns = lifeStage.pregnancyCheckIns,
            perimenopauseLogs = lifeStage.perimenopauseLogs,
            lifeStageStatus = draft.lifeStageStatus,
            lifeStageError = draft.lifeStageError,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = CycleCareUiState(isLoading = true),
    )

    private fun mapReminders(
        list: List<ReminderSettingEntity>,
        medicationReminders: List<MedicationReminderEntity>,
        summary: CycleSummaryMetrics,
        periods: List<PeriodEntryEntity>,
        patternAlertsEnabled: Boolean,
    ): ReminderPreviewState {
        val byType = list.associateBy { it.reminderType }
        val expected = byType[ReminderType.EXPECTED_PERIOD.name]
        val cycle = byType[ReminderType.CYCLE_CHECKIN.name]
        val symptom = byType[ReminderType.SYMPTOM_CHECKIN.name]
        val fertile = byType[ReminderType.FERTILE_WINDOW.name]
        val activeTime = symptom?.localTime ?: cycle?.localTime ?: fertile?.localTime ?: expected?.localTime ?: "09:00"
        val discreet = list.firstOrNull()?.discreetNotification
            ?: medicationReminders.firstOrNull()?.discreetNotification
            ?: true
        val scheduled = ReminderSchedulerEngine.computeSchedulePlan(
            settings = list,
            prediction = summary.prediction,
            periods = periods,
        )
        val scheduledMedications = ReminderSchedulerEngine.computeMedicationSchedulePlan(
            medications = medicationReminders,
        )
        return ReminderPreviewState(
            expectedPeriodEnabled = expected?.enabled ?: false,
            expectedPeriodLeadDays = expected?.leadDays ?: ReminderType.EXPECTED_PERIOD.defaultLeadDays,
            cycleCheckInEnabled = cycle?.enabled ?: false,
            symptomCheckInEnabled = symptom?.enabled ?: false,
            fertileWindowEnabled = fertile?.enabled ?: false,
            localTime = activeTime,
            discreetLockScreen = discreet,
            patternAlertsEnabled = patternAlertsEnabled,
            scheduledReminders = scheduled,
            medicationReminders = medicationReminders,
            scheduledMedicationReminders = scheduledMedications,
            rawSettings = list,
        )
    }

    fun selectedIsoDate(): String {
        val d = drafts.value
        return String.format(Locale.US, "%04d-%02d-%02d", d.calendarYear, d.calendarMonth, d.selectedCalendarDay)
    }

    fun completeWelcome(
        skipToDashboard: Boolean = false,
        displayName: String = uiState.value.displayName,
    ) {
        viewModelScope.launch {
            val current = uiState.value
            repository.saveWelcomeConsentAndName(
                displayName = displayName,
                onboardingCompleted = skipToDashboard || current.hasCompletedOnboarding,
                preferredLanguage = current.preferredLanguage,
                typicalCycleLengthDays = current.typicalCycleLengthDays ?: current.onboardingDraft.cycleLengthDays.toIntOrNull(),
                typicalPeriodDurationDays = current.typicalPeriodDurationDays ?: current.onboardingDraft.periodDurationDays.toIntOrNull(),
                regularity = current.onboardingDraft.regularity,
                themeAppearance = current.themeAppearance,
            )
        }
    }

    fun updateDisplayName(rawName: String) {
        viewModelScope.launch {
            repository.updateDisplayName(rawName)
        }
    }

    fun prepareOnboardingFromProfile() {
        val state = uiState.value
        drafts.update { current ->
            current.copy(
                onboardingDraft = current.onboardingDraft.copy(
                    cycleLengthDays = (state.typicalCycleLengthDays ?: current.onboardingDraft.cycleLengthDays.toIntOrNull() ?: 28).toString(),
                    periodDurationDays = (state.typicalPeriodDurationDays ?: current.onboardingDraft.periodDurationDays.toIntOrNull() ?: 5).toString(),
                    regularity = state.cycleRegularity,
                    preferredLanguage = state.preferredLanguage,
                    smokingStatus = state.smokingStatus,
                ),
            )
        }
    }

    fun updateOnboarding(transform: (OnboardingDraft) -> OnboardingDraft) {
        drafts.update { it.copy(onboardingDraft = transform(it.onboardingDraft)) }
    }

    fun finishOnboarding(skipped: Boolean = false) {
        viewModelScope.launch {
            val draft = drafts.value.onboardingDraft
            val currentTheme = uiState.value.themeAppearance
            repository.saveProfilePreferences(
                welcomeCompleted = true,
                onboardingCompleted = true,
                preferredLanguage = draft.preferredLanguage,
                typicalCycleLengthDays = if (skipped) null else draft.cycleLengthDays.toIntOrNull(),
                typicalPeriodDurationDays = if (skipped) null else draft.periodDurationDays.toIntOrNull(),
                regularity = if (skipped) CycleRegularity.NOT_SURE else draft.regularity,
                themeAppearance = currentTheme,
                smokingStatus = if (skipped) null else draft.smokingStatus,
            )
            val onboardingStart = draft.lastPeriodStartDate.trim()
            if (!skipped && CycleCalculator.isValidIsoDate(onboardingStart)) {
                val todayIso = CycleCalculator.todayIsoLocal()
                val daysSinceStart = CycleCalculator.daysBetween(onboardingStart, todayIso)
                val typicalDur = draft.periodDurationDays.toIntOrNull()?.coerceIn(2, 10) ?: 5
                val isCompletedPastPeriod = daysSinceStart != null && daysSinceStart >= typicalDur
                val estimatedEnd = if (isCompletedPastPeriod) {
                    CycleCalculator.addDays(onboardingStart, typicalDur - 1)
                } else {
                    null
                }
                repository.createOrUpdatePeriodEntry(
                    startDate = onboardingStart,
                    endDate = estimatedEnd,
                    isOngoing = !isCompletedPastPeriod,
                    initialFlow = FlowIntensity.MEDIUM,
                    notes = null,
                )
            }
            if (!skipped && draft.remindersOptIn) {
                ReminderType.entries.forEach { type ->
                    repository.upsertReminderSetting(type = type, enabled = true)
                }
            }
            syncAlarmsFromDatabase()
        }
    }

    fun setThemeAppearance(appearance: ThemeAppearance) {
        viewModelScope.launch {
            repository.updateThemeAppearance(appearance)
        }
    }

    fun setThemePalette(palette: ThemePalette) {
        viewModelScope.launch {
            repository.updateThemePalette(palette)
        }
    }

    fun toggleDarkMode(currentlyDark: Boolean) {
        val next = if (currentlyDark) ThemeAppearance.LIGHT else ThemeAppearance.DARK
        setThemeAppearance(next)
    }

    fun setProfileIcon(icon: ProfileAvatarIcon) {
        val previousUri = uiState.value.profilePhotoUri
        viewModelScope.launch {
            deleteLocalAvatarUri(previousUri)
            repository.updateProfileIcon(icon = icon, clearPhoto = true)
        }
    }

    fun savePickedProfilePhoto(context: Context, sourceUri: Uri) {
        val previousUri = uiState.value.profilePhotoUri
        viewModelScope.launch {
            val savedResult = withContext(Dispatchers.IO) {
                runCatching {
                    val avatarDir = File(context.filesDir, "profile_avatars").apply { mkdirs() }
                    avatarDir.listFiles()?.forEach { file ->
                        runCatching { file.delete() }
                    }
                    val destFile = File(avatarDir, "avatar_${System.currentTimeMillis()}.jpg")
                    val input = context.contentResolver.openInputStream(sourceUri)
                        ?: error("Could not read selected image.")
                    input.use { stream ->
                        destFile.outputStream().use { out ->
                            stream.copyTo(out)
                        }
                    }
                    Uri.fromFile(destFile).toString()
                }
            }
            if (savedResult.isSuccess) {
                deleteLocalAvatarUri(previousUri)
                repository.updateProfilePhotoUri(savedResult.getOrThrow())
                drafts.update { it.copy(globalError = null) }
            } else {
                drafts.update {
                    it.copy(
                        globalError = savedResult.exceptionOrNull()?.localizedMessage
                            ?: "Unable to load selected profile photo.",
                    )
                }
            }
        }
    }

    fun clearProfilePhoto(context: Context? = null) {
        val previousUri = uiState.value.profilePhotoUri
        viewModelScope.launch {
            deleteLocalAvatarUri(previousUri)
            if (context != null) {
                withContext(Dispatchers.IO) {
                    File(context.filesDir, "profile_avatars").listFiles()?.forEach {
                        runCatching { it.delete() }
                    }
                }
            }
            repository.updateProfilePhotoUri(null)
        }
    }

    private suspend fun deleteLocalAvatarUri(uriString: String?) {
        if (uriString.isNullOrBlank()) return
        withContext(Dispatchers.IO) {
            runCatching {
                val parsed = Uri.parse(uriString)
                if (parsed.scheme == "file" && !parsed.path.isNullOrBlank()) {
                    File(parsed.path!!).delete()
                }
            }
        }
    }

    fun setPreferredLanguage(language: AppLanguage) {
        drafts.update { it.copy(onboardingDraft = it.onboardingDraft.copy(preferredLanguage = language)) }
        viewModelScope.launch {
            repository.updatePreferredLanguage(language)
        }
    }

    fun setSmokingStatus(status: SmokingStatus) {
        drafts.update { it.copy(onboardingDraft = it.onboardingDraft.copy(smokingStatus = status)) }
        viewModelScope.launch {
            repository.updateSmokingStatus(status)
        }
    }

    fun updateCustomCycleDefaults(
        cycleLengthDays: Int?,
        periodDurationDays: Int?,
    ) {
        drafts.update { current ->
            current.copy(
                onboardingDraft = current.onboardingDraft.copy(
                    cycleLengthDays = cycleLengthDays?.toString() ?: "28",
                    periodDurationDays = periodDurationDays?.toString() ?: "5",
                ),
            )
        }
        viewModelScope.launch {
            val result = repository.updateCustomCycleDefaults(
                typicalCycleLengthDays = cycleLengthDays,
                typicalPeriodDurationDays = periodDurationDays,
            )
            if (result is PersistenceResult.Success) {
                syncAlarmsFromDatabase()
            } else if (result is PersistenceResult.Failure) {
                drafts.update { it.copy(globalError = result.message) }
            }
        }
    }

    fun setCycleRegularity(regularity: CycleRegularity) {
        drafts.update { it.copy(onboardingDraft = it.onboardingDraft.copy(regularity = regularity)) }
        viewModelScope.launch {
            val state = uiState.value
            repository.saveProfilePreferences(
                welcomeCompleted = state.hasCompletedWelcome,
                onboardingCompleted = state.hasCompletedOnboarding,
                preferredLanguage = state.preferredLanguage,
                typicalCycleLengthDays = state.typicalCycleLengthDays,
                typicalPeriodDurationDays = state.typicalPeriodDurationDays,
                regularity = regularity,
                themeAppearance = state.themeAppearance,
            )
            syncAlarmsFromDatabase()
        }
    }

    fun selectCalendarDay(day: Int) {
        drafts.update {
            val maxDay = CycleCalculator.daysInMonth(it.calendarYear, it.calendarMonth)
            val safeDay = day.coerceIn(1, maxDay)
            val iso = String.format(Locale.US, "%04d-%02d-%02d", it.calendarYear, it.calendarMonth, safeDay)
            it.copy(
                selectedCalendarDay = safeDay,
                symptomDraft = it.symptomDraft.copy(date = iso, savedBannerVisible = false, errorMessage = null),
            )
        }
    }

    fun shiftCalendarMonth(delta: Int) {
        drafts.update { state ->
            var month = state.calendarMonth + delta
            var year = state.calendarYear
            while (month < 1) {
                month += 12
                year -= 1
            }
            while (month > 12) {
                month -= 12
                year += 1
            }
            val maxDay = CycleCalculator.daysInMonth(year, month)
            val safeDay = state.selectedCalendarDay.coerceIn(1, maxDay)
            state.copy(
                calendarYear = year,
                calendarMonth = month,
                selectedCalendarDay = safeDay,
            )
        }
    }

    fun jumpToToday() {
        val today = CycleCalculator.todayIsoLocal()
        val year = today.substring(0, 4).toIntOrNull() ?: 2026
        val month = today.substring(5, 7).toIntOrNull() ?: 11
        val day = today.substring(8, 10).toIntOrNull() ?: 1
        drafts.update {
            it.copy(
                calendarYear = year,
                calendarMonth = month,
                selectedCalendarDay = day,
                symptomDraft = it.symptomDraft.copy(date = today),
            )
        }
    }

    fun logSelectedDayFlow(periodEntryId: String, date: String, flow: FlowIntensity) {
        viewModelScope.launch {
            repository.logDailyFlow(periodEntryId = periodEntryId, date = date, flow = flow)
            drafts.update { it.copy(globalError = null) }
        }
    }

    fun quickMarkCycleStart(dateIso: String) {
        viewModelScope.launch {
            val result = repository.createOrUpdatePeriodEntry(
                id = null,
                startDate = dateIso.trim(),
                endDate = null,
                isOngoing = true,
                initialFlow = FlowIntensity.MEDIUM,
                notes = null,
            )
            when (result) {
                is PersistenceResult.Success -> {
                    drafts.update { it.copy(globalError = null) }
                    syncAlarmsFromDatabase()
                }
                is PersistenceResult.Failure -> {
                    drafts.update { it.copy(globalError = result.message) }
                }
            }
        }
    }

    fun quickSetDateFlow(dateIso: String, flow: FlowIntensity) {
        viewModelScope.launch {
            when (val res = repository.upsertQuickCalendarFlow(date = dateIso, flow = flow)) {
                is PersistenceResult.Success -> {
                    drafts.update { it.copy(globalError = null) }
                    syncAlarmsFromDatabase()
                }
                is PersistenceResult.Failure -> {
                    drafts.update { it.copy(globalError = res.message) }
                }
            }
        }
    }

    fun quickToggleCalendarSymptom(dateIso: String, category: SymptomCategory) {
        viewModelScope.launch {
            when (val res = repository.toggleQuickCalendarSymptom(date = dateIso, category = category)) {
                is PersistenceResult.Success -> {
                    drafts.update { it.copy(globalError = null) }
                    syncAlarmsFromDatabase()
                }
                is PersistenceResult.Failure -> {
                    drafts.update { it.copy(globalError = res.message) }
                }
            }
        }
    }

    fun clearGlobalError() {
        drafts.update { it.copy(globalError = null) }
    }

    fun prepareNewPeriodForDate(isoDate: String? = null) {
        val targetDate = isoDate ?: selectedIsoDate()
        drafts.update {
            it.copy(
                periodDraft = PeriodDraft(
                    editingId = null,
                    startDate = targetDate,
                    endDate = "",
                    isOngoing = true,
                    flow = FlowIntensity.MEDIUM,
                    notes = "",
                    errorMessage = null,
                    savedBannerVisible = false,
                ),
            )
        }
    }

    fun prepareEditPeriod(entry: PeriodEntryEntity) {
        drafts.update {
            it.copy(
                periodDraft = PeriodDraft(
                    editingId = entry.id,
                    startDate = entry.startDate,
                    endDate = entry.endDate ?: "",
                    isOngoing = entry.status == "ongoing",
                    flow = FlowIntensity.MEDIUM,
                    notes = entry.notes ?: "",
                    errorMessage = null,
                    savedBannerVisible = false,
                ),
            )
        }
    }

    fun updatePeriodDraft(transform: (PeriodDraft) -> PeriodDraft) {
        drafts.update {
            it.copy(
                periodDraft = transform(it.periodDraft).copy(
                    savedBannerVisible = false,
                    errorMessage = null,
                ),
            )
        }
    }

    fun savePeriodEntry() {
        val draft = drafts.value.periodDraft
        viewModelScope.launch {
            val result = repository.createOrUpdatePeriodEntry(
                id = draft.editingId,
                startDate = draft.startDate.trim(),
                endDate = draft.endDate.trim().takeIf { !draft.isOngoing && it.isNotEmpty() },
                isOngoing = draft.isOngoing,
                initialFlow = draft.flow,
                notes = draft.notes,
            )
            when (result) {
                is PersistenceResult.Success -> {
                    drafts.update {
                        it.copy(
                            periodDraft = it.periodDraft.copy(
                                editingId = result.data,
                                errorMessage = null,
                                savedBannerVisible = true,
                            ),
                        )
                    }
                    syncAlarmsFromDatabase()
                }
                is PersistenceResult.Failure -> {
                    drafts.update {
                        it.copy(
                            periodDraft = it.periodDraft.copy(
                                errorMessage = result.message,
                                savedBannerVisible = false,
                            ),
                        )
                    }
                }
            }
        }
    }

    fun deletePeriodEntry(periodId: String) {
        viewModelScope.launch {
            repository.deletePeriodEntry(periodId)
            syncAlarmsFromDatabase()
        }
    }

    fun prepareSymptomLogForDate(isoDate: String? = null) {
        val target = isoDate ?: selectedIsoDate()
        drafts.update {
            it.copy(
                symptomDraft = SymptomDraft(
                    date = target,
                    selectedCategories = emptySet(),
                    severity = 4,
                    notes = "",
                    errorMessage = null,
                    savedBannerVisible = false,
                ),
            )
        }
    }

    fun openSymptomSheetForDate(isoDate: String? = null) {
        val target = isoDate ?: selectedIsoDate()
        drafts.update {
            it.copy(
                isSymptomSheetOpen = true,
                symptomDraft = SymptomDraft(
                    date = target,
                    selectedCategories = emptySet(),
                    severity = 4,
                    notes = "",
                    errorMessage = null,
                    savedBannerVisible = false,
                ),
            )
        }
    }

    fun closeSymptomSheet() {
        drafts.update {
            it.copy(
                isSymptomSheetOpen = false,
                symptomDraft = it.symptomDraft.copy(
                    errorMessage = null,
                    savedBannerVisible = false,
                ),
            )
        }
    }

    fun toggleSymptomCategory(category: SymptomCategory) {
        drafts.update { state ->
            val current = state.symptomDraft.selectedCategories
            val updated = if (category in current) current - category else current + category
            state.copy(
                symptomDraft = state.symptomDraft.copy(
                    selectedCategories = updated,
                    errorMessage = null,
                    savedBannerVisible = false,
                ),
            )
        }
    }

    fun selectSymptomMood(mood: DailyMoodOption?) {
        drafts.update { state ->
            val nextMood = if (state.symptomDraft.selectedMood == mood) null else mood
            state.copy(
                symptomDraft = state.symptomDraft.copy(
                    selectedMood = nextMood,
                    errorMessage = null,
                    savedBannerVisible = false,
                ),
            )
        }
    }

    fun selectSymptomEnergy(energy: DailyEnergyLevel?) {
        drafts.update { state ->
            val nextEnergy = if (state.symptomDraft.selectedEnergy == energy) null else energy
            state.copy(
                symptomDraft = state.symptomDraft.copy(
                    selectedEnergy = nextEnergy,
                    errorMessage = null,
                    savedBannerVisible = false,
                ),
            )
        }
    }

    fun selectSymptomFlow(flow: DailyFlowLevel) {
        drafts.update { state ->
            state.copy(
                symptomDraft = state.symptomDraft.copy(
                    flowLevel = flow,
                    errorMessage = null,
                    savedBannerVisible = false,
                ),
            )
        }
    }

    fun loadCheckInIntoDraft(checkIn: DailySymptomCheckInEntity) {
        val mood = checkIn.mood?.let { runCatching { DailyMoodOption.valueOf(it) }.getOrNull() }
        val energy = checkIn.energyLevel?.let { runCatching { DailyEnergyLevel.valueOf(it) }.getOrNull() }
        val flow = runCatching { DailyFlowLevel.valueOf(checkIn.flowIntensity) }.getOrDefault(DailyFlowLevel.NONE)
        val categories = checkIn.discomfortTagsCsv
            .split(",")
            .mapNotNull { token ->
                val clean = token.trim()
                if (clean.isEmpty()) null else runCatching { SymptomCategory.valueOf(clean) }.getOrNull()
            }
            .toSet()
        drafts.update {
            it.copy(
                symptomDraft = SymptomDraft(
                    date = checkIn.date,
                    selectedMood = mood,
                    selectedEnergy = energy,
                    flowLevel = flow,
                    selectedCategories = categories,
                    severity = checkIn.discomfortLevel.coerceIn(1, 10),
                    notes = checkIn.notes ?: "",
                    errorMessage = null,
                    savedBannerVisible = false,
                ),
            )
        }
    }

    fun deleteDailyCheckIn(dateIso: String) {
        viewModelScope.launch {
            repository.deleteDailyCheckIn(dateIso)
        }
    }

    fun updateSymptomSeverity(severity: Int) {
        drafts.update {
            it.copy(
                symptomDraft = it.symptomDraft.copy(
                    severity = severity,
                    savedBannerVisible = false,
                ),
            )
        }
    }

    fun updateSymptomDate(date: String) {
        drafts.update {
            it.copy(
                symptomDraft = it.symptomDraft.copy(
                    date = date,
                    errorMessage = null,
                    savedBannerVisible = false,
                ),
            )
        }
    }

    fun updateSymptomNotes(notes: String) {
        drafts.update {
            it.copy(
                symptomDraft = it.symptomDraft.copy(
                    notes = notes,
                    savedBannerVisible = false,
                ),
            )
        }
    }

    fun saveSymptomLog() {
        val draft = drafts.value.symptomDraft
        viewModelScope.launch {
            val result = repository.saveDailyCheckIn(
                date = draft.date.trim(),
                mood = draft.selectedMood,
                flowLevel = draft.flowLevel,
                categories = draft.selectedCategories,
                discomfortLevel = draft.severity,
                notes = draft.notes,
                energyLevel = draft.selectedEnergy,
            )
            when (result) {
                is PersistenceResult.Success -> {
                    drafts.update {
                        it.copy(
                            symptomDraft = it.symptomDraft.copy(
                                selectedMood = null,
                                selectedEnergy = null,
                                flowLevel = DailyFlowLevel.NONE,
                                selectedCategories = emptySet(),
                                notes = "",
                                errorMessage = null,
                                savedBannerVisible = true,
                            ),
                        )
                    }
                    syncAlarmsFromDatabase()
                }
                is PersistenceResult.Failure -> {
                    drafts.update {
                        it.copy(
                            symptomDraft = it.symptomDraft.copy(
                                errorMessage = result.message,
                                savedBannerVisible = false,
                            ),
                        )
                    }
                }
            }
        }
    }

    fun deleteSymptomLog(id: String) {
        viewModelScope.launch {
            repository.deleteSymptomLog(id)
        }
    }

    fun prepareNewPhaseJournal(
        phase: CyclePhase = uiState.value.cycleSummary.currentPhase,
        dateIso: String = CycleCalculator.todayIsoLocal(),
    ) {
        drafts.update {
            it.copy(
                phaseJournalDraft = PhaseJournalDraft(
                    editingId = null,
                    date = dateIso,
                    selectedPhase = phase,
                    phaseExplicitlyChosen = false,
                    selectedTag = null,
                    selectedMoodContext = null,
                    title = "",
                    reflectionText = "",
                    errorMessage = null,
                    savedBannerVisible = false,
                ),
            )
        }
    }

    fun selectPhaseJournalPhase(phase: CyclePhase) {
        drafts.update { state ->
            state.copy(
                phaseJournalDraft = state.phaseJournalDraft.copy(
                    selectedPhase = phase,
                    phaseExplicitlyChosen = true,
                    errorMessage = null,
                    savedBannerVisible = false,
                ),
            )
        }
    }

    fun selectPhaseJournalTag(tag: PhaseJournalTag?) {
        drafts.update { state ->
            val next = if (state.phaseJournalDraft.selectedTag == tag) null else tag
            state.copy(
                phaseJournalDraft = state.phaseJournalDraft.copy(
                    selectedTag = next,
                    errorMessage = null,
                    savedBannerVisible = false,
                ),
            )
        }
    }

    fun selectPhaseJournalMood(mood: DailyMoodOption?) {
        drafts.update { state ->
            val next = if (state.phaseJournalDraft.selectedMoodContext == mood) null else mood
            state.copy(
                phaseJournalDraft = state.phaseJournalDraft.copy(
                    selectedMoodContext = next,
                    errorMessage = null,
                    savedBannerVisible = false,
                ),
            )
        }
    }

    fun updatePhaseJournalDate(date: String) {
        drafts.update { state ->
            state.copy(
                phaseJournalDraft = state.phaseJournalDraft.copy(
                    date = date,
                    errorMessage = null,
                    savedBannerVisible = false,
                ),
            )
        }
    }

    fun updatePhaseJournalTitle(title: String) {
        drafts.update { state ->
            state.copy(
                phaseJournalDraft = state.phaseJournalDraft.copy(
                    title = title,
                    errorMessage = null,
                    savedBannerVisible = false,
                ),
            )
        }
    }

    fun updatePhaseJournalReflectionText(text: String) {
        drafts.update { state ->
            state.copy(
                phaseJournalDraft = state.phaseJournalDraft.copy(
                    reflectionText = text,
                    errorMessage = null,
                    savedBannerVisible = false,
                ),
            )
        }
    }

    fun applyPhaseJournalPrompt(promptText: String) {
        drafts.update { state ->
            val current = state.phaseJournalDraft.reflectionText.trim()
            val updatedText = if (current.isEmpty()) {
                "$promptText\n"
            } else if (current.contains(promptText)) {
                state.phaseJournalDraft.reflectionText
            } else {
                "$current\n\n$promptText\n"
            }
            state.copy(
                phaseJournalDraft = state.phaseJournalDraft.copy(
                    reflectionText = updatedText,
                    errorMessage = null,
                    savedBannerVisible = false,
                ),
            )
        }
    }

    fun editPhaseJournalEntry(entry: PhaseJournalEntryEntity) {
        val phase = runCatching { CyclePhase.valueOf(entry.phase) }.getOrDefault(CyclePhase.GENERAL)
        val tag = entry.contextTag?.let { runCatching { PhaseJournalTag.valueOf(it) }.getOrNull() }
        val mood = entry.moodContext?.let { runCatching { DailyMoodOption.valueOf(it) }.getOrNull() }
        drafts.update { state ->
            state.copy(
                phaseJournalDraft = PhaseJournalDraft(
                    editingId = entry.id,
                    date = entry.date,
                    selectedPhase = phase,
                    phaseExplicitlyChosen = true,
                    selectedTag = tag,
                    selectedMoodContext = mood,
                    title = entry.title ?: "",
                    reflectionText = entry.reflectionText,
                    errorMessage = null,
                    savedBannerVisible = false,
                ),
            )
        }
    }

    fun savePhaseJournalEntry() {
        val currentState = uiState.value
        val draft = currentState.phaseJournalDraft
        val chosenPhase = if (draft.editingId == null && !draft.phaseExplicitlyChosen) {
            currentState.cycleSummary.currentPhase
        } else {
            draft.selectedPhase
        }
        viewModelScope.launch {
            val result = repository.savePhaseJournalEntry(
                id = draft.editingId,
                date = draft.date.trim(),
                cycleDay = currentState.cycleSummary.currentCycleDay,
                phase = chosenPhase,
                contextTag = draft.selectedTag,
                title = draft.title,
                reflectionText = draft.reflectionText,
                moodContext = draft.selectedMoodContext,
            )
            when (result) {
                is PersistenceResult.Success -> {
                    drafts.update {
                        it.copy(
                            phaseJournalDraft = PhaseJournalDraft(
                                editingId = null,
                                date = CycleCalculator.todayIsoLocal(),
                                selectedPhase = currentState.cycleSummary.currentPhase,
                                phaseExplicitlyChosen = false,
                                selectedTag = null,
                                selectedMoodContext = null,
                                title = "",
                                reflectionText = "",
                                errorMessage = null,
                                savedBannerVisible = true,
                            ),
                        )
                    }
                }
                is PersistenceResult.Failure -> {
                    drafts.update {
                        it.copy(
                            phaseJournalDraft = it.phaseJournalDraft.copy(
                                errorMessage = result.message,
                                savedBannerVisible = false,
                            ),
                        )
                    }
                }
            }
        }
    }

    fun deletePhaseJournalEntry(id: String) {
        viewModelScope.launch {
            repository.deletePhaseJournalEntry(id)
            if (drafts.value.phaseJournalDraft.editingId == id) {
                prepareNewPhaseJournal()
            }
        }
    }

    fun selectPhaseJournalFilter(phase: CyclePhase?) {
        drafts.update { it.copy(selectedPhaseJournalFilter = phase) }
    }

    fun updatePainAssessment(
        intensity: Int? = null,
        location: PainLocation? = null,
        painType: PainType? = null,
    ) {
        drafts.update { state ->
            state.copy(
                painSession = state.painSession.copy(
                    intensity = intensity ?: state.painSession.intensity,
                    location = location ?: state.painSession.location,
                    painType = painType ?: state.painSession.painType,
                    feedbackSaved = false,
                ),
            )
        }
    }

    fun persistPainLogAndContinue() {
        val session = drafts.value.painSession
        viewModelScope.launch {
            repository.savePainLog(
                date = CycleCalculator.todayIsoLocal(),
                intensity = session.intensity,
                location = session.location,
                painType = session.painType,
            )
        }
    }

    fun selectRemedyForTimer(remedyId: String, title: String, minutes: Int) {
        drafts.update { state ->
            state.copy(
                painSession = state.painSession.copy(
                    selectedRemedyId = remedyId,
                    selectedRemedyTitle = title,
                    timerTotalSeconds = minutes * 60,
                    sessionStartedAt = System.currentTimeMillis(),
                    feedbackSaved = false,
                ),
            )
        }
    }

    fun updateRemedyFeedback(painAfter: Int? = null, feedback: RemedyFeedbackOption? = null) {
        drafts.update { state ->
            state.copy(
                painSession = state.painSession.copy(
                    painAfter = painAfter ?: state.painSession.painAfter,
                    feedback = feedback ?: state.painSession.feedback,
                    feedbackSaved = false,
                ),
            )
        }
    }

    fun saveRemedyFeedback() {
        val session = drafts.value.painSession
        viewModelScope.launch {
            repository.saveRemedySession(
                date = CycleCalculator.todayIsoLocal(),
                remedyCode = session.selectedRemedyId,
                startedAt = session.sessionStartedAt,
                completedAt = System.currentTimeMillis(),
                painBefore = session.intensity,
                painAfter = session.painAfter,
                feedback = session.feedback,
            )
            drafts.update {
                it.copy(painSession = it.painSession.copy(feedbackSaved = true))
            }
        }
    }

    fun updateReminderToggle(type: ReminderType, enabled: Boolean) {
        viewModelScope.launch {
            repository.upsertReminderSetting(type = type, enabled = enabled)
            syncAlarmsFromDatabase()
        }
    }

    fun updateReminderTime(localTime: String) {
        viewModelScope.launch {
            repository.updateAllReminderTimes(localTime = localTime)
            syncAlarmsFromDatabase()
        }
    }

    fun updateExpectedPeriodLeadDays(leadDays: Int) {
        viewModelScope.launch {
            val currentEnabled = uiState.value.reminders.expectedPeriodEnabled
            repository.upsertReminderSetting(
                type = ReminderType.EXPECTED_PERIOD,
                enabled = currentEnabled,
                leadDays = leadDays.coerceIn(0, 14),
            )
            syncAlarmsFromDatabase()
        }
    }

    fun updateDiscreetNotifications(discreet: Boolean) {
        viewModelScope.launch {
            repository.updateDiscreetNotifications(discreet = discreet)
            val existingMeds = repository.getAllMedicationRemindersOnce()
            existingMeds.forEach { med ->
                repository.upsertMedicationReminder(
                    id = med.id,
                    name = med.name,
                    dosageOrNote = med.dosageOrNote,
                    localTime = med.localTime,
                    enabled = med.enabled,
                    discreetNotification = discreet,
                )
            }
            syncAlarmsFromDatabase()
        }
    }

    fun addMedicationReminder(
        name: String,
        dosageOrNote: String = "",
        localTime: String = "09:00",
        discreet: Boolean = uiState.value.reminders.discreetLockScreen,
    ) {
        viewModelScope.launch {
            val result = repository.upsertMedicationReminder(
                name = name,
                dosageOrNote = dosageOrNote,
                localTime = localTime,
                enabled = true,
                discreetNotification = discreet,
            )
            if (result is PersistenceResult.Failure) {
                drafts.update { it.copy(globalError = result.message) }
            } else {
                drafts.update { it.copy(globalError = null) }
                syncMedicationAlarmsFromDatabase()
            }
        }
    }

    fun toggleMedicationReminder(id: String, enabled: Boolean) {
        viewModelScope.launch {
            repository.toggleMedicationReminder(id = id, enabled = enabled)
            syncMedicationAlarmsFromDatabase()
        }
    }

    fun updateMedicationReminderTime(id: String, localTime: String) {
        viewModelScope.launch {
            repository.updateMedicationReminderTime(id = id, localTime = localTime)
            syncMedicationAlarmsFromDatabase()
        }
    }

    fun deleteMedicationReminder(id: String) {
        viewModelScope.launch {
            alarmScheduler?.cancelMedicationReminder(id)
            repository.deleteMedicationReminder(id)
            syncMedicationAlarmsFromDatabase()
        }
    }

    fun updatePatternAlertsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setPatternAlertsEnabled(enabled)
        }
    }

    fun acknowledgePatternAlert(ruleId: String, fingerprint: String) {
        viewModelScope.launch {
            repository.acknowledgePatternAlert(ruleId = ruleId, fingerprint = fingerprint)
        }
    }

    fun restoreDismissedPatternAlerts() {
        viewModelScope.launch {
            repository.restoreDismissedPatternAlerts()
        }
    }

    fun handleNotificationIntentRoute(route: String?) {
        if (route.isNullOrBlank()) return
        drafts.update { it.copy(pendingNotificationRoute = route) }
    }

    fun consumePendingNotificationRoute() {
        drafts.update { it.copy(pendingNotificationRoute = null) }
    }

    private suspend fun syncMedicationAlarmsFromDatabase() {
        val scheduler = alarmScheduler ?: return
        val meds = repository.getAllMedicationRemindersOnce()
        scheduler.syncMedicationReminders(medications = meds)
    }

    private suspend fun syncAlarmsFromDatabase() {
        val scheduler = alarmScheduler ?: return
        val settings = repository.getReminderSettingsOnce()
        val medications = repository.getAllMedicationRemindersOnce()
        if (settings.none { it.enabled } && medications.none { it.enabled }) {
            scheduler.cancelAll()
            return
        }

        if (settings.any { it.enabled }) {
            val profile = repository.getProfileOnce()
            val periods = repository.getAllPeriodsOnce()
            val dayLogs = repository.getAllDayLogsOnce()
            val symptoms = repository.getAllSymptomsOnce()
            val painLogs = repository.getAllPainLogsOnce()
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
                mlPredictor = mlPredictor,
            )
            scheduler.syncReminders(
                settings = settings,
                prediction = prediction,
                periods = periods,
            )
        } else {
            scheduler.syncReminders(
                settings = settings,
                prediction = com.example.domain.CyclePredictionResult(),
                periods = emptyList(),
            )
        }
        scheduler.syncMedicationReminders(medications = medications)
    }

    fun adjustTodayHydration(deltaMl: Int, dateIso: String = CycleCalculator.todayIsoLocal()) {
        viewModelScope.launch {
            repository.updateDailyHabit(dateIso) { current ->
                current.copy(waterMl = (current.waterMl + deltaMl).coerceIn(0, 6000))
            }
        }
    }

    fun setTodayHydrationMl(waterMl: Int, dateIso: String = CycleCalculator.todayIsoLocal()) {
        viewModelScope.launch {
            repository.updateDailyHabit(dateIso) { current ->
                current.copy(waterMl = waterMl.coerceIn(0, 6000))
            }
        }
    }

    fun setTodayWaterGoal(goalMl: Int, dateIso: String = CycleCalculator.todayIsoLocal()) {
        viewModelScope.launch {
            repository.updateDailyHabit(dateIso) { current ->
                current.copy(waterGoalMl = goalMl.coerceIn(1000, 4000))
            }
        }
    }

    fun adjustTodayWalkingSteps(deltaSteps: Int, dateIso: String = CycleCalculator.todayIsoLocal()) {
        viewModelScope.launch {
            repository.updateDailyHabit(dateIso) { current ->
                current.copy(walkingSteps = (current.walkingSteps + deltaSteps).coerceIn(0, 50_000))
            }
        }
    }

    fun setTodayWalkingSteps(steps: Int, dateIso: String = CycleCalculator.todayIsoLocal()) {
        viewModelScope.launch {
            repository.updateDailyHabit(dateIso) { current ->
                current.copy(walkingSteps = steps.coerceIn(0, 50_000))
            }
        }
    }

    fun adjustTodayRunningMinutes(deltaMinutes: Int, dateIso: String = CycleCalculator.todayIsoLocal()) {
        viewModelScope.launch {
            repository.updateDailyHabit(dateIso) { current ->
                current.copy(runningMinutes = (current.runningMinutes + deltaMinutes).coerceIn(0, 300))
            }
        }
    }

    fun adjustTodayStretchingMinutes(deltaMinutes: Int, dateIso: String = CycleCalculator.todayIsoLocal()) {
        viewModelScope.launch {
            repository.updateDailyHabit(dateIso) { current ->
                current.copy(stretchingMinutes = (current.stretchingMinutes + deltaMinutes).coerceIn(0, 240))
            }
        }
    }

    fun adjustTodayHabitCounter(
        counterType: DailyHabitCounterType,
        delta: Int,
        dateIso: String = CycleCalculator.todayIsoLocal(),
    ) {
        if (counterType == DailyHabitCounterType.SMOKING &&
            delta > 0 &&
            uiState.value.smokingStatus == SmokingStatus.NON_SMOKER
        ) {
            return
        }
        viewModelScope.launch {
            repository.adjustHabitCounter(dateIso = dateIso, counterType = counterType, delta = delta)
        }
    }

    fun setTrackingMode(mode: CycleTrackingMode) {
        drafts.update { it.copy(lifeStageStatus = null, lifeStageError = null) }
        viewModelScope.launch {
            when (val res = repository.lifeStageStore.updateTrackingMode(mode)) {
                is PersistenceResult.Success -> drafts.update {
                    it.copy(lifeStageStatus = "Tracking mode updated to ${mode.label}.", lifeStageError = null)
                }
                is PersistenceResult.Failure -> drafts.update {
                    it.copy(lifeStageError = res.message)
                }
            }
        }
    }

    fun updatePregnancyDates(lmpDateIso: String?, dueDateIso: String?) {
        viewModelScope.launch {
            when (val res = repository.lifeStageStore.updatePregnancyDates(lmpDateIso, dueDateIso)) {
                is PersistenceResult.Success -> drafts.update {
                    it.copy(lifeStageStatus = "Pregnancy dates updated locally.", lifeStageError = null)
                }
                is PersistenceResult.Failure -> drafts.update {
                    it.copy(lifeStageError = res.message)
                }
            }
        }
    }

    fun saveFertilityObservation(
        date: String,
        bbtCelsius: Double?,
        cervicalMucus: CervicalMucusType,
        lhTestResult: LhTestResult,
        notes: String?,
    ) {
        viewModelScope.launch {
            when (
                val res = repository.lifeStageStore.saveFertilityObservation(
                    date = date,
                    bbtCelsius = bbtCelsius,
                    cervicalMucus = cervicalMucus,
                    lhTestResult = lhTestResult,
                    notes = notes,
                )
            ) {
                is PersistenceResult.Success -> drafts.update {
                    it.copy(lifeStageStatus = "Fertility observation saved for $date.", lifeStageError = null)
                }
                is PersistenceResult.Failure -> drafts.update {
                    it.copy(lifeStageError = res.message)
                }
            }
        }
    }

    fun deleteFertilityObservation(id: String) {
        viewModelScope.launch {
            repository.lifeStageStore.deleteFertilityObservation(id)
        }
    }

    fun saveHealthRecord(
        date: String,
        category: HealthRecordCategory,
        title: String,
        providerName: String?,
        summary: String,
        pickedAttachmentUri: Uri? = null,
    ) {
        viewModelScope.launch {
            val storedAttachment = if (pickedAttachmentUri != null && appContext != null) {
                withContext(Dispatchers.IO) {
                    runCatching {
                        val dir = File(appContext.filesDir, "health_record_attachments").apply { mkdirs() }
                        val destFile = File(dir, "record_${System.currentTimeMillis()}.jpg")
                        appContext.contentResolver.openInputStream(pickedAttachmentUri)?.use { input ->
                            destFile.outputStream().use { out -> input.copyTo(out) }
                        } ?: error("Unable to read selected attachment.")
                        Uri.fromFile(destFile).toString()
                    }.getOrNull()
                }
            } else null

            when (
                val res = repository.lifeStageStore.saveHealthRecord(
                    date = date,
                    category = category,
                    title = title,
                    providerName = providerName,
                    summary = summary,
                    attachmentUri = storedAttachment,
                )
            ) {
                is PersistenceResult.Success -> drafts.update {
                    it.copy(lifeStageStatus = "Health record saved locally.", lifeStageError = null)
                }
                is PersistenceResult.Failure -> drafts.update {
                    it.copy(lifeStageError = res.message)
                }
            }
        }
    }

    fun deleteHealthRecord(record: HealthRecordEntity) {
        viewModelScope.launch {
            deleteLocalAvatarUri(record.attachmentUri)
            repository.lifeStageStore.deleteHealthRecord(record.id)
        }
    }

    fun savePregnancyCheckIn(
        date: String,
        gestationalWeek: Int?,
        fetalMovementCount: Int?,
        bloodPressureNote: String?,
        notes: String,
        warningSignFlagged: Boolean,
    ) {
        viewModelScope.launch {
            when (
                val res = repository.lifeStageStore.savePregnancyCheckIn(
                    date = date,
                    gestationalWeek = gestationalWeek,
                    fetalMovementCount = fetalMovementCount,
                    bloodPressureNote = bloodPressureNote,
                    notes = notes,
                    warningSignFlagged = warningSignFlagged,
                )
            ) {
                is PersistenceResult.Success -> drafts.update {
                    it.copy(lifeStageStatus = "Pregnancy check-in saved locally.", lifeStageError = null)
                }
                is PersistenceResult.Failure -> drafts.update {
                    it.copy(lifeStageError = res.message)
                }
            }
        }
    }

    fun deletePregnancyCheckIn(id: String) {
        viewModelScope.launch {
            repository.lifeStageStore.deletePregnancyCheckIn(id)
        }
    }

    fun savePerimenopauseLog(
        date: String,
        hotFlashCount: Int,
        nightSweatsSeverity: Int,
        sleepDisruptionSeverity: Int,
        cycleShiftNote: String?,
        notes: String?,
    ) {
        viewModelScope.launch {
            when (
                val res = repository.lifeStageStore.savePerimenopauseLog(
                    date = date,
                    hotFlashCount = hotFlashCount,
                    nightSweatsSeverity = nightSweatsSeverity,
                    sleepDisruptionSeverity = sleepDisruptionSeverity,
                    cycleShiftNote = cycleShiftNote,
                    notes = notes,
                )
            ) {
                is PersistenceResult.Success -> drafts.update {
                    it.copy(lifeStageStatus = "Perimenopause log saved locally.", lifeStageError = null)
                }
                is PersistenceResult.Failure -> drafts.update {
                    it.copy(lifeStageError = res.message)
                }
            }
        }
    }

    fun deletePerimenopauseLog(id: String) {
        viewModelScope.launch {
            repository.lifeStageStore.deletePerimenopauseLog(id)
        }
    }

    fun clearLifeStageMessages() {
        drafts.update { it.copy(lifeStageStatus = null, lifeStageError = null) }
    }

    suspend fun syncHealthConnect(manager: HealthConnectSyncManager): HealthConnectSyncSummary {
        return manager.syncFromHealthConnect(repository)
    }

    fun deleteAllLocalData() {
        val previousAvatarUri = uiState.value.profilePhotoUri
        val recordAttachmentUris = uiState.value.healthRecords.mapNotNull { it.attachmentUri }
        viewModelScope.launch {
            alarmScheduler?.cancelAll()
            deleteLocalAvatarUri(previousAvatarUri)
            recordAttachmentUris.forEach { deleteLocalAvatarUri(it) }
            if (appContext != null) {
                withContext(Dispatchers.IO) {
                    File(appContext.filesDir, "profile_avatars").listFiles()?.forEach { runCatching { it.delete() } }
                    File(appContext.filesDir, "health_record_attachments").listFiles()?.forEach { runCatching { it.delete() } }
                    PartnerSnapshotSharer.clearCachedSnapshots(appContext)
                    AppLockManager.from(appContext).clearAll()
                    StepSensorReader(appContext).clearBaseline()
                }
            }
            repository.deleteAllLocalData()
            drafts.update {
                DraftState(
                    selectedCalendarDay = initialDay,
                    calendarYear = initialYear,
                    calendarMonth = initialMonth,
                    periodDraft = PeriodDraft(startDate = initialToday),
                    symptomDraft = SymptomDraft(date = initialToday),
                    deleteCompletedBanner = true,
                )
            }
        }
    }

    fun clearDeleteBanner() {
        drafts.update { it.copy(deleteCompletedBanner = false) }
    }

    fun selectTrendCategory(category: SymptomCategory?) {
        drafts.update { state ->
            val updatedCompare = when {
                category == null -> null
                state.selectedTrendCompareCategory == category -> null
                else -> state.selectedTrendCompareCategory
            }
            state.copy(
                selectedTrendCategory = category,
                selectedTrendCompareCategory = updatedCompare,
            )
        }
    }

    fun selectTrendCompareCategory(category: SymptomCategory?) {
        drafts.update { state ->
            if (category == null) {
                state.copy(selectedTrendCompareCategory = null)
            } else if (state.selectedTrendCategory == null) {
                val autoPrimary = when {
                    category != SymptomCategory.CRAMPS -> SymptomCategory.CRAMPS
                    else -> SymptomCategory.MOOD
                }
                state.copy(
                    selectedTrendCategory = autoPrimary,
                    selectedTrendCompareCategory = category,
                )
            } else if (state.selectedTrendCategory == category) {
                state.copy(selectedTrendCompareCategory = null)
            } else {
                state.copy(selectedTrendCompareCategory = category)
            }
        }
    }

    fun selectTrendComparisonPair(primary: SymptomCategory, compare: SymptomCategory) {
        drafts.update { state ->
            if (primary == compare) {
                state.copy(selectedTrendCategory = primary, selectedTrendCompareCategory = null)
            } else {
                state.copy(selectedTrendCategory = primary, selectedTrendCompareCategory = compare)
            }
        }
    }

    fun setAiInsightsEnabled(enabled: Boolean) {
        drafts.update {
            it.copy(
                aiInsightsState = AiInsightsUiState.Idle,
                phaseJournalSentimentState = PhaseJournalSentimentUiState.Idle,
            )
        }
        viewModelScope.launch {
            repository.setAiInsightsEnabled(enabled)
        }
    }

    fun generateAiInsights() {
        if (drafts.value.aiInsightsState is AiInsightsUiState.Loading) return
        val currentState = uiState.value
        if (!currentState.aiInsightsEnabled) {
            drafts.update {
                it.copy(
                    aiInsightsState = AiInsightsUiState.Error(
                        "Optional Gemini AI insights are off. Enable the AI Insights opt-in toggle first to analyze your logged trends.",
                    ),
                )
            }
            return
        }
        val todayIso = CycleCalculator.todayIsoLocal()
        val digest = CycleInsightsPromptBuilder.buildDigest(
            periods = currentState.periods,
            symptoms = currentState.symptoms,
            painLogs = currentState.painLogs,
            remedySessions = currentState.remedySessions,
            dailyHabitLogs = currentState.dailyHabitLogs,
            medicationReminders = currentState.medicationReminders,
            cycleSummary = currentState.cycleSummary,
            symptomTrends = currentState.symptomTrends,
            todayIso = todayIso,
            phaseJournalEntries = currentState.phaseJournalEntries,
            dailyCheckIns = currentState.dailyCheckIns,
            smokingStatus = currentState.smokingStatus,
        )

        if (!digest.hasSufficientData) {
            drafts.update {
                it.copy(
                    aiInsightsState = AiInsightsUiState.Error(
                        "Log at least one period, symptom, phase reflection, or daily habit first so Gemini can personalize recommendations.",
                    ),
                )
            }
            return
        }

        drafts.update { it.copy(aiInsightsState = AiInsightsUiState.Loading) }
        viewModelScope.launch {
            try {
                val analysis = withContext(Dispatchers.IO) {
                    aiClient.analyzeTrends(digest)
                }
                val now = java.util.Calendar.getInstance()
                val timestampLabel = String.format(
                    Locale.US,
                    "%s · %02d:%02d",
                    todayIso,
                    now.get(java.util.Calendar.HOUR_OF_DAY),
                    now.get(java.util.Calendar.MINUTE),
                )
                drafts.update {
                    it.copy(
                        aiInsightsState = AiInsightsUiState.Success(
                            analysis = analysis,
                            generatedAtLabel = timestampLabel,
                        ),
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: TimeoutCancellationException) {
                Log.e("CycleCareViewModel", "Gemini insights timed out", e)
                drafts.update {
                    it.copy(
                        aiInsightsState = AiInsightsUiState.Error(
                            "Analysis timed out after 60 seconds. Please try again.",
                        ),
                    )
                }
            } catch (e: Exception) {
                Log.e("CycleCareViewModel", "Gemini insights generation failed", e)
                drafts.update {
                    it.copy(
                        aiInsightsState = AiInsightsUiState.Error(
                            e.localizedMessage ?: "Unable to generate AI insights right now.",
                        ),
                    )
                }
            }
        }
    }

    fun analyzePhaseJournalSentiment() {
        if (drafts.value.phaseJournalSentimentState is PhaseJournalSentimentUiState.Loading) return
        val currentState = uiState.value
        if (!currentState.aiInsightsEnabled) {
            drafts.update {
                it.copy(
                    phaseJournalSentimentState = PhaseJournalSentimentUiState.Error(
                        "Optional Gemini AI insights are off. Enable AI insights first to analyze sentiment trends across your notes.",
                    ),
                )
            }
            return
        }
        val todayIso = CycleCalculator.todayIsoLocal()
        val digest = PhaseJournalSentimentPromptBuilder.buildDigest(
            entries = currentState.phaseJournalEntries,
            cycleSummary = currentState.cycleSummary,
            todayIso = todayIso,
        )
        if (!digest.hasEntries) {
            drafts.update {
                it.copy(
                    phaseJournalSentimentState = PhaseJournalSentimentUiState.Error(
                        "Save at least one Phase Journal reflection first so Gemini can analyze sentiment trends.",
                    ),
                )
            }
            return
        }

        drafts.update { it.copy(phaseJournalSentimentState = PhaseJournalSentimentUiState.Loading) }
        viewModelScope.launch {
            try {
                val sentimentResult = withContext(Dispatchers.IO) {
                    aiClient.analyzePhaseJournalSentiment(digest)
                }
                val now = java.util.Calendar.getInstance()
                val timestampLabel = String.format(
                    Locale.US,
                    "%s · %02d:%02d",
                    todayIso,
                    now.get(java.util.Calendar.HOUR_OF_DAY),
                    now.get(java.util.Calendar.MINUTE),
                )
                drafts.update {
                    it.copy(
                        phaseJournalSentimentState = PhaseJournalSentimentUiState.Success(
                            result = sentimentResult,
                            generatedAtLabel = timestampLabel,
                        ),
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: TimeoutCancellationException) {
                Log.e("CycleCareViewModel", "Gemini phase journal sentiment timed out", e)
                drafts.update {
                    it.copy(
                        phaseJournalSentimentState = PhaseJournalSentimentUiState.Error(
                            "Sentiment analysis timed out after 60 seconds. Please try again.",
                        ),
                    )
                }
            } catch (e: Exception) {
                Log.e("CycleCareViewModel", "Gemini phase journal sentiment analysis failed", e)
                drafts.update {
                    it.copy(
                        phaseJournalSentimentState = PhaseJournalSentimentUiState.Error(
                            e.localizedMessage ?: "Unable to analyze journal sentiment right now.",
                        ),
                    )
                }
            }
        }
    }

    fun selectExportFormat(format: ExportFormat) {
        drafts.update {
            it.copy(
                exportDraft = it.exportDraft.copy(
                    selectedFormat = format,
                    statusMessage = null,
                    errorMessage = null,
                ),
            )
        }
    }

    fun updateExportPassphrase(passphrase: String) {
        drafts.update {
            it.copy(
                exportDraft = it.exportDraft.copy(
                    passphrase = passphrase,
                    statusMessage = null,
                    errorMessage = null,
                ),
            )
        }
    }

    fun updateExportConfirmPassphrase(confirmPassphrase: String) {
        drafts.update {
            it.copy(
                exportDraft = it.exportDraft.copy(
                    confirmPassphrase = confirmPassphrase,
                    statusMessage = null,
                    errorMessage = null,
                ),
            )
        }
    }

    fun clearExportStatus() {
        drafts.update {
            it.copy(
                exportDraft = it.exportDraft.copy(
                    isExporting = false,
                    statusMessage = null,
                    errorMessage = null,
                ),
            )
        }
    }

    fun reportExportCancelled(message: String) {
        drafts.update {
            it.copy(
                exportDraft = it.exportDraft.copy(
                    isExporting = false,
                    statusMessage = null,
                    errorMessage = message,
                ),
            )
        }
    }

    fun buildExportPayload(
        format: ExportFormat = drafts.value.exportDraft.selectedFormat,
        passphrase: String = drafts.value.exportDraft.passphrase,
    ): String {
        val state = uiState.value
        return BackupExporter.buildPayload(
            format = format,
            periods = state.periods,
            dayLogs = state.periodDayLogs,
            symptoms = state.symptoms,
            painLogs = state.painLogs,
            remedySessions = state.remedySessions,
            preferredLanguageCode = state.preferredLanguage.code,
            typicalCycleLengthDays = state.typicalCycleLengthDays ?: state.onboardingDraft.cycleLengthDays.toIntOrNull(),
            typicalPeriodDurationDays = state.typicalPeriodDurationDays ?: state.onboardingDraft.periodDurationDays.toIntOrNull(),
            regularity = state.cycleRegularity,
            exportedDateIso = CycleCalculator.todayIsoLocal(),
            dailyHabitLogs = state.dailyHabitLogs,
            medicationReminders = state.medicationReminders,
            dailyCheckIns = state.dailyCheckIns,
            reminderSettings = state.reminders.rawSettings,
            themeAppearance = state.themeAppearance,
            themePalette = state.themePalette,
            profileIcon = state.profileIcon,
            patternAlertsEnabled = state.patternAlertsEnabled,
            aiInsightsEnabled = state.aiInsightsEnabled,
            passphrase = passphrase,
            phaseJournalEntries = state.phaseJournalEntries,
            trackingMode = state.trackingMode,
            pregnancyLmpDate = state.pregnancyLmpDate,
            pregnancyDueDate = state.pregnancyDueDate,
            fertilityObservations = state.fertilityObservations,
            healthRecords = state.healthRecords,
            pregnancyCheckIns = state.pregnancyCheckIns,
            perimenopauseLogs = state.perimenopauseLogs,
            smokingStatus = state.smokingStatus,
        )
    }

    fun exportBackupToUri(
        contentResolver: ContentResolver,
        uri: Uri,
        fileName: String,
        format: ExportFormat,
        passphrase: String = drafts.value.exportDraft.passphrase,
    ) {
        if (format == ExportFormat.ENCRYPTED && passphrase.length < 6) {
            drafts.update {
                it.copy(
                    exportDraft = it.exportDraft.copy(
                        isExporting = false,
                        statusMessage = null,
                        errorMessage = "Enter a passphrase of at least 6 characters to encrypt your backup.",
                    ),
                )
            }
            return
        }

        val state = uiState.value
        val summary = BackupExporter.summarize(
            periods = state.periods,
            dayLogs = state.periodDayLogs,
            symptoms = state.symptoms,
            painLogs = state.painLogs,
            remedySessions = state.remedySessions,
            dailyHabitLogs = state.dailyHabitLogs,
            medicationReminders = state.medicationReminders,
            dailyCheckIns = state.dailyCheckIns,
            phaseJournalEntries = state.phaseJournalEntries,
            fertilityObservations = state.fertilityObservations,
            healthRecords = state.healthRecords,
            pregnancyCheckIns = state.pregnancyCheckIns,
            perimenopauseLogs = state.perimenopauseLogs,
        )

        drafts.update {
            it.copy(
                exportDraft = it.exportDraft.copy(
                    isExporting = true,
                    statusMessage = null,
                    errorMessage = null,
                ),
            )
        }

        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val reminderSettings = repository.getReminderSettingsOnce()
                    val payload = BackupExporter.buildPayload(
                        format = format,
                        periods = state.periods,
                        dayLogs = state.periodDayLogs,
                        symptoms = state.symptoms,
                        painLogs = state.painLogs,
                        remedySessions = state.remedySessions,
                        preferredLanguageCode = state.preferredLanguage.code,
                        typicalCycleLengthDays = state.typicalCycleLengthDays ?: state.onboardingDraft.cycleLengthDays.toIntOrNull(),
                        typicalPeriodDurationDays = state.typicalPeriodDurationDays ?: state.onboardingDraft.periodDurationDays.toIntOrNull(),
                        regularity = state.cycleRegularity,
                        exportedDateIso = CycleCalculator.todayIsoLocal(),
                        dailyHabitLogs = state.dailyHabitLogs,
                        medicationReminders = state.medicationReminders,
                        dailyCheckIns = state.dailyCheckIns,
                        reminderSettings = reminderSettings,
                        themeAppearance = state.themeAppearance,
                        themePalette = state.themePalette,
                        profileIcon = state.profileIcon,
                        patternAlertsEnabled = state.patternAlertsEnabled,
                        aiInsightsEnabled = state.aiInsightsEnabled,
                        passphrase = passphrase,
                        phaseJournalEntries = state.phaseJournalEntries,
                        trackingMode = state.trackingMode,
                        pregnancyLmpDate = state.pregnancyLmpDate,
                        pregnancyDueDate = state.pregnancyDueDate,
                        fertilityObservations = state.fertilityObservations,
                        healthRecords = state.healthRecords,
                        pregnancyCheckIns = state.pregnancyCheckIns,
                        perimenopauseLogs = state.perimenopauseLogs,
                        smokingStatus = state.smokingStatus,
                    )
                    val stream = contentResolver.openOutputStream(uri, "wt")
                        ?: contentResolver.openOutputStream(uri)
                        ?: error("Could not open destination file.")
                    stream.use { out ->
                        out.write(payload.toByteArray(Charsets.UTF_8))
                        out.flush()
                    }
                }
            }
            if (result.isSuccess) {
                drafts.update {
                    it.copy(
                        exportDraft = it.exportDraft.copy(
                            isExporting = false,
                            statusMessage = "Backup saved locally as $fileName (${summary.totalRecordCount} records).",
                            errorMessage = null,
                        ),
                    )
                }
            } else {
                drafts.update {
                    it.copy(
                        exportDraft = it.exportDraft.copy(
                            isExporting = false,
                            statusMessage = null,
                            errorMessage = result.exceptionOrNull()?.localizedMessage
                                ?: "Unable to write backup file.",
                        ),
                    )
                }
            }
        }
    }

    fun clearImportState() {
        drafts.update {
            it.copy(importDraft = ImportDraft())
        }
    }

    fun updateImportPassphrase(passphrase: String) {
        drafts.update {
            it.copy(
                importDraft = it.importDraft.copy(
                    passphrase = passphrase,
                    errorMessage = null,
                    statusMessage = null,
                ),
            )
        }
    }

    fun selectImportRestoreMode(mode: ImportRestoreMode) {
        drafts.update {
            it.copy(
                importDraft = it.importDraft.copy(
                    restoreMode = mode,
                    errorMessage = null,
                ),
            )
        }
    }

    fun loadImportFileFromUri(
        contentResolver: ContentResolver,
        uri: Uri,
        fileName: String,
    ) {
        drafts.update {
            it.copy(
                importDraft = it.importDraft.copy(
                    isImporting = true,
                    statusMessage = null,
                    errorMessage = null,
                ),
            )
        }
        viewModelScope.launch {
            val readResult = withContext(Dispatchers.IO) {
                runCatching {
                    val stream = contentResolver.openInputStream(uri)
                        ?: error("Could not open selected backup file.")
                    stream.use { input ->
                        val bytes = input.readBytes()
                        require(bytes.size <= 10 * 1024 * 1024) {
                            "Backup file exceeds maximum supported size."
                        }
                        String(bytes, Charsets.UTF_8)
                    }
                }
            }
            if (readResult.isSuccess) {
                val content = readResult.getOrThrow()
                val encrypted = BackupCrypto.isEncryptedEnvelope(content)
                drafts.update {
                    it.copy(
                        importDraft = it.importDraft.copy(
                            selectedFileName = fileName,
                            rawFileContent = content,
                            requiresPassphrase = encrypted,
                            passphrase = "",
                            isImporting = false,
                            statusMessage = null,
                            errorMessage = null,
                            lastRestoredCount = null,
                        ),
                    )
                }
            } else {
                drafts.update {
                    it.copy(
                        importDraft = it.importDraft.copy(
                            isImporting = false,
                            errorMessage = readResult.exceptionOrNull()?.localizedMessage
                                ?: "Unable to read the selected backup file.",
                        ),
                    )
                }
            }
        }
    }

    fun executeImportBackup() {
        val currentImport = drafts.value.importDraft
        val raw = currentImport.rawFileContent
        if (raw.isNullOrBlank()) {
            drafts.update {
                it.copy(
                    importDraft = it.importDraft.copy(
                        errorMessage = "Choose a backup file first.",
                    ),
                )
            }
            return
        }

        drafts.update {
            it.copy(
                importDraft = it.importDraft.copy(
                    isImporting = true,
                    statusMessage = null,
                    errorMessage = null,
                ),
            )
        }

        viewModelScope.launch {
            val validationResult = withContext(Dispatchers.Default) {
                BackupImporter.parseAndValidate(
                    rawContent = raw,
                    passphrase = currentImport.passphrase,
                )
            }

            when (validationResult) {
                is BackupImportResult.Failure -> {
                    drafts.update {
                        it.copy(
                            importDraft = it.importDraft.copy(
                                isImporting = false,
                                statusMessage = null,
                                errorMessage = "${validationResult.errorCode.name}: ${validationResult.message}",
                            ),
                        )
                    }
                }
                is BackupImportResult.Success -> {
                    val bundle = validationResult.bundle
                    val persistResult = repository.restoreValidatedBackup(
                        bundle = bundle,
                        mode = currentImport.restoreMode,
                    )
                    when (persistResult) {
                        is PersistenceResult.Success -> {
                            syncAlarmsFromDatabase()
                            val count = persistResult.data
                            drafts.update {
                                it.copy(
                                    importDraft = it.importDraft.copy(
                                        isImporting = false,
                                        errorMessage = null,
                                        lastRestoredCount = count,
                                        statusMessage = "Restored $count local records (${bundle.periods.size} periods, ${bundle.symptoms.size} symptoms, ${bundle.dailyCheckIns.size} daily check-ins, ${bundle.phaseJournalEntries.size} phase reflections).",
                                    ),
                                )
                            }
                        }
                        is PersistenceResult.Failure -> {
                            drafts.update {
                                it.copy(
                                    importDraft = it.importDraft.copy(
                                        isImporting = false,
                                        statusMessage = null,
                                        errorMessage = persistResult.message,
                                    ),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    private data class DbCoreSnapshot(
        val profile: AppProfileEntity?,
        val periods: List<PeriodEntryEntity>,
        val dayLogs: List<PeriodDayLogEntity>,
        val symptoms: List<SymptomLogEntity>,
        val painLogs: List<PainLogEntity>,
    )

    private data class DbSecondarySnapshot(
        val remedySessions: List<RemedySessionEntity>,
        val reminderSettings: List<ReminderSettingEntity>,
        val dailyHabitLogs: List<DailyHabitLogEntity>,
        val medicationReminders: List<MedicationReminderEntity>,
        val patternAlerts: List<SymptomPatternAlertEntity>,
    )

    private data class DbLifeStageSnapshot(
        val fertilityObservations: List<FertilityObservationEntity>,
        val healthRecords: List<HealthRecordEntity>,
        val pregnancyCheckIns: List<PregnancyCheckInEntity>,
        val perimenopauseLogs: List<PerimenopauseLogEntity>,
    )

    override fun onCleared() {
        (mlPredictor as? Closeable)?.close()
        super.onCleared()
    }

    class Factory(
        private val repository: CycleCareRepository,
        private val alarmScheduler: AlarmScheduler? = null,
        private val aiClient: CycleInsightsAiClient = FirebaseAiCycleInsightsClient(),
        private val patternAlertNotifier: PatternAlertNotifier? = null,
        private val appContext: Context? = null,
        private val mlPredictor: CycleMlPredictor? = appContext?.let { TfliteCyclePredictor(it) },
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return CycleCareViewModel(
                repository = repository,
                alarmScheduler = alarmScheduler,
                aiClient = aiClient,
                patternAlertNotifier = patternAlertNotifier,
                appContext = appContext,
                mlPredictor = mlPredictor,
            ) as T
        }
    }
}
