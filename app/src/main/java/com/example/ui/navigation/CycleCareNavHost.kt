package com.example.ui.navigation

import android.app.Activity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.application.CycleCareUiState
import com.example.application.CycleCareViewModel
import com.example.domain.CycleCalculator
import com.example.domain.model.ReminderType
import com.example.infrastructure.notifications.CycleCareNotificationHelper
import com.example.features.calendar.CalendarScreen
import com.example.features.calendar.DateDetailsScreen
import com.example.features.calendar.PeriodEntryScreen
import com.example.features.home.HomeScreen
import com.example.features.insights.InsightsScreen
import com.example.features.onboarding.OnboardingScreen
import com.example.features.onboarding.WelcomeScreen
import com.example.features.settings.ConnectedHealthScreen
import com.example.features.settings.DeleteAllScreen
import com.example.features.settings.ExportBackupScreen
import com.example.features.settings.ImportBackupScreen
import com.example.features.settings.MyHealthScreen
import com.example.features.settings.PolicyTab
import com.example.features.settings.PrivacyPolicyScreen
import com.example.features.settings.PrivacySafetyScreen
import com.example.features.settings.ReminderSettingsScreen
import com.example.features.wellness.ComfortMeasuresScreen
import com.example.features.wellness.DailySymptomBottomSheet
import com.example.features.wellness.EducationLibraryScreen
import com.example.features.wellness.FertilityObservationsScreen
import com.example.features.wellness.HealthRecordsScreen
import com.example.features.wellness.LifeStageCareScreen
import com.example.features.wellness.PainAssessmentScreen
import com.example.features.wellness.PhaseJournalScreen
import com.example.features.wellness.RemedyFeedbackScreen
import com.example.features.wellness.RemedyTimerScreen
import com.example.features.wellness.SymptomLogScreen
import com.example.features.wellness.WellnessHubScreen

private data class TopLevelDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val topLevelDestinations = listOf(
    TopLevelDestination(
        route = CycleCareRoutes.ROUTE_HOME,
        labelRes = R.string.nav_home,
        selectedIcon = Icons.Filled.Home,
        unselectedIcon = Icons.Outlined.Home,
        testTag = "nav_tab_home",
    ),
    TopLevelDestination(
        route = CycleCareRoutes.ROUTE_CALENDAR,
        labelRes = R.string.nav_calendar,
        selectedIcon = Icons.Filled.CalendarMonth,
        unselectedIcon = Icons.Outlined.CalendarMonth,
        testTag = "nav_tab_calendar",
    ),
    TopLevelDestination(
        route = CycleCareRoutes.ROUTE_WELLNESS,
        labelRes = R.string.nav_wellness,
        selectedIcon = Icons.Filled.Favorite,
        unselectedIcon = Icons.Outlined.FavoriteBorder,
        testTag = "nav_tab_wellness",
    ),
    TopLevelDestination(
        route = CycleCareRoutes.ROUTE_INSIGHTS,
        labelRes = R.string.nav_insights,
        selectedIcon = Icons.Filled.BarChart,
        unselectedIcon = Icons.Outlined.BarChart,
        testTag = "nav_tab_insights",
    ),
    TopLevelDestination(
        route = CycleCareRoutes.ROUTE_MY_HEALTH,
        labelRes = R.string.nav_my_health,
        selectedIcon = Icons.Filled.Person,
        unselectedIcon = Icons.Outlined.PersonOutline,
        testTag = "nav_tab_my_health",
    ),
)

@Composable
fun CycleCareNavHost(
    uiState: CycleCareUiState,
    viewModel: CycleCareViewModel,
    onHideInRecentsChanged: (Boolean) -> Unit = {},
    onLockAppNow: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    if (uiState.isLoading) {
        Surface(
            modifier = modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
        }
        return
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val topLevelRoutes = topLevelDestinations.map { it.route }.toSet()
    val showTopLevelChrome = currentDestination?.route in topLevelRoutes

    val startRoute = when {
        !uiState.hasAcceptedTerms || !uiState.hasCompletedWelcome -> CycleCareRoutes.ROUTE_WELCOME
        uiState.hasCompletedOnboarding -> CycleCareRoutes.ROUTE_HOME
        else -> CycleCareRoutes.ROUTE_ONBOARDING
    }

    val navigateToTopLevel: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(CycleCareRoutes.ROUTE_HOME) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    val currentRoute = currentDestination?.route
    LaunchedEffect(
        uiState.isLoading,
        uiState.hasAcceptedTerms,
        uiState.hasCompletedWelcome,
        currentRoute,
    ) {
        if (!uiState.isLoading && (!uiState.hasAcceptedTerms || !uiState.hasCompletedWelcome)) {
            val allowedBeforeTerms = setOf(
                CycleCareRoutes.ROUTE_WELCOME,
                CycleCareRoutes.ROUTE_PRIVACY_POLICY,
                CycleCareRoutes.ROUTE_TERMS_LEGAL,
            )
            if (currentRoute != null && currentRoute !in allowedBeforeTerms) {
                navController.navigate(CycleCareRoutes.ROUTE_WELCOME) {
                    popUpTo(0) { inclusive = true }
                    launchSingleTop = true
                }
            }
        }
    }

    LaunchedEffect(
        uiState.isLoading,
        uiState.hasAcceptedTerms,
        uiState.hasCompletedWelcome,
        uiState.hasCompletedOnboarding,
        uiState.pendingNotificationRoute,
    ) {
        val target = uiState.pendingNotificationRoute ?: return@LaunchedEffect
        if (uiState.isLoading ||
            !uiState.hasAcceptedTerms ||
            !uiState.hasCompletedWelcome ||
            !uiState.hasCompletedOnboarding
        ) {
            return@LaunchedEffect
        }
        when (target) {
            com.example.domain.ReminderSchedulerEngine.ROUTE_CALENDAR -> {
                navigateToTopLevel(CycleCareRoutes.ROUTE_CALENDAR)
            }
            com.example.domain.ReminderSchedulerEngine.ROUTE_INSIGHTS -> {
                navigateToTopLevel(CycleCareRoutes.ROUTE_INSIGHTS)
            }
            com.example.domain.ReminderSchedulerEngine.ROUTE_MEDICATION_REMINDERS -> {
                navController.navigate(CycleCareRoutes.ROUTE_REMINDER_SETTINGS) {
                    launchSingleTop = true
                }
            }
            com.example.domain.ReminderSchedulerEngine.ROUTE_SYMPTOM_SHEET -> {
                navigateToTopLevel(CycleCareRoutes.ROUTE_HOME)
                viewModel.openSymptomSheetForDate(CycleCalculator.todayIsoLocal())
            }
        }
        viewModel.consumePendingNotificationRoute()
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 840.dp

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (showTopLevelChrome && !useNavRail) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        topLevelDestinations.forEach { dest ->
                            val selected = currentDestination?.hierarchy?.any { it.route == dest.route } == true
                            val label = stringResource(dest.labelRes)
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTopLevel(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = label,
                                    )
                                },
                                label = { Text(label, maxLines = 1) },
                                modifier = Modifier.testTag(dest.testTag),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (showTopLevelChrome && useNavRail) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        topLevelDestinations.forEach { dest ->
                            val selected = currentDestination?.hierarchy?.any { it.route == dest.route } == true
                            val label = stringResource(dest.labelRes)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTopLevel(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = label,
                                    )
                                },
                                label = { Text(label, maxLines = 1) },
                                modifier = Modifier.testTag(dest.testTag),
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    NavHost(
                        navController = navController,
                        startDestination = startRoute,
                    ) {
                        composable(CycleCareRoutes.ROUTE_WELCOME) {
                            val welcomeContext = LocalContext.current
                            WelcomeScreen(
                                initialDisplayName = uiState.displayName,
                                startAtLanding = uiState.hasCompletedWelcome && !uiState.hasAcceptedTerms,
                                onContinueToOnboarding = { enteredName ->
                                    if (uiState.hasCompletedOnboarding) {
                                        viewModel.completeWelcome(skipToDashboard = true, displayName = enteredName)
                                        navController.navigate(CycleCareRoutes.ROUTE_HOME) {
                                            popUpTo(CycleCareRoutes.ROUTE_WELCOME) { inclusive = true }
                                        }
                                    } else {
                                        viewModel.completeWelcome(skipToDashboard = false, displayName = enteredName)
                                        navController.navigate(CycleCareRoutes.ROUTE_ONBOARDING)
                                    }
                                },
                                onOpenTerms = { navController.navigate(CycleCareRoutes.ROUTE_PRIVACY_POLICY) },
                                onExitApp = {
                                    (welcomeContext as? Activity)?.finishAffinity()
                                },
                            )
                        }

                        composable(CycleCareRoutes.ROUTE_ONBOARDING) {
                            OnboardingScreen(
                                draft = uiState.onboardingDraft,
                                onUpdateDraft = viewModel::updateOnboarding,
                                onSelectLanguage = viewModel::setPreferredLanguage,
                                onSaveAndContinue = {
                                    viewModel.finishOnboarding(skipped = false)
                                    navController.navigate(CycleCareRoutes.ROUTE_HOME) {
                                        popUpTo(CycleCareRoutes.ROUTE_WELCOME) { inclusive = true }
                                    }
                                },
                                onSkipAll = {
                                    viewModel.finishOnboarding(skipped = true)
                                    navController.navigate(CycleCareRoutes.ROUTE_HOME) {
                                        popUpTo(CycleCareRoutes.ROUTE_WELCOME) { inclusive = true }
                                    }
                                },
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable(CycleCareRoutes.ROUTE_HOME) {
                            val homeContext = LocalContext.current
                            HomeScreen(
                                uiState = uiState,
                                onLogPeriod = {
                                    viewModel.prepareNewPeriodForDate()
                                    navController.navigate(CycleCareRoutes.ROUTE_PERIOD_ENTRY)
                                },
                                onLogSymptoms = {
                                    viewModel.openSymptomSheetForDate(CycleCalculator.todayIsoLocal())
                                },
                                onOpenPainRelief = { navController.navigate(CycleCareRoutes.ROUTE_PAIN_ASSESSMENT) },
                                onOpenCalendar = { navigateToTopLevel(CycleCareRoutes.ROUTE_CALENDAR) },
                                onOpenReminders = { navController.navigate(CycleCareRoutes.ROUTE_REMINDER_SETTINGS) },
                                onEnableFertileWindowAlerts = {
                                    if (CycleCareNotificationHelper.hasNotificationPermission(homeContext)) {
                                        viewModel.updateReminderToggle(ReminderType.FERTILE_WINDOW, true)
                                    } else {
                                        navController.navigate(CycleCareRoutes.ROUTE_REMINDER_SETTINGS)
                                    }
                                },
                                onOpenInsights = { navigateToTopLevel(CycleCareRoutes.ROUTE_INSIGHTS) },
                                onOpenMyHealth = { navigateToTopLevel(CycleCareRoutes.ROUTE_MY_HEALTH) },
                                onOpenPhaseJournal = {
                                    viewModel.prepareNewPhaseJournal(uiState.cycleSummary.currentPhase)
                                    navController.navigate(CycleCareRoutes.ROUTE_PHASE_JOURNAL)
                                },
                                onOpenLifeStageCare = {
                                    navController.navigate(CycleCareRoutes.ROUTE_LIFE_STAGE_CARE)
                                },
                                onAcknowledgePatternAlert = viewModel::acknowledgePatternAlert,
                                onAdjustHydrationMl = { viewModel.adjustTodayHydration(it) },
                                onSetHydrationMl = { viewModel.setTodayHydrationMl(it) },
                                onSetWaterGoalMl = { viewModel.setTodayWaterGoal(it) },
                                onAdjustSteps = { viewModel.adjustTodayWalkingSteps(it) },
                                onSetSteps = { viewModel.setTodayWalkingSteps(it) },
                                onAdjustRunningMinutes = { viewModel.adjustTodayRunningMinutes(it) },
                                onAdjustStretchingMinutes = { viewModel.adjustTodayStretchingMinutes(it) },
                                onAdjustHabitCounter = { type, delta -> viewModel.adjustTodayHabitCounter(type, delta) },
                                onSelectSmokingStatus = viewModel::setSmokingStatus,
                                onQuickToggleTodaySymptom = { category ->
                                    viewModel.quickToggleCalendarSymptom(CycleCalculator.todayIsoLocal(), category)
                                },
                            )
                        }

                        composable(CycleCareRoutes.ROUTE_CALENDAR) {
                            CalendarScreen(
                                uiState = uiState,
                                onSelectDay = viewModel::selectCalendarDay,
                                onShiftMonth = viewModel::shiftCalendarMonth,
                                onJumpToToday = viewModel::jumpToToday,
                                onLogDayFlow = viewModel::logSelectedDayFlow,
                                onAddPeriodForSelectedDate = { iso ->
                                    viewModel.prepareNewPeriodForDate(iso)
                                    navController.navigate(CycleCareRoutes.ROUTE_PERIOD_ENTRY)
                                },
                                onEditPeriod = { entry ->
                                    viewModel.prepareEditPeriod(entry)
                                    navController.navigate(CycleCareRoutes.ROUTE_PERIOD_ENTRY)
                                },
                                onOpenSymptomSheet = { iso ->
                                    viewModel.openSymptomSheetForDate(iso)
                                },
                                onOpenDateDetails = { navController.navigate(CycleCareRoutes.ROUTE_DATE_DETAILS) },
                                onMarkCycleStart = viewModel::quickMarkCycleStart,
                                onQuickSetFlow = viewModel::quickSetDateFlow,
                                onQuickToggleSymptom = viewModel::quickToggleCalendarSymptom,
                            )
                        }

                        composable(CycleCareRoutes.ROUTE_WELLNESS) {
                            WellnessHubScreen(
                                onOpenSymptomLog = {
                                    viewModel.prepareSymptomLogForDate()
                                    navController.navigate(CycleCareRoutes.ROUTE_SYMPTOM_LOG)
                                },
                                onOpenPainAssessment = { navController.navigate(CycleCareRoutes.ROUTE_PAIN_ASSESSMENT) },
                                onOpenComfortMeasures = { navController.navigate(CycleCareRoutes.ROUTE_COMFORT_MEASURES) },
                                onOpenPhaseJournal = {
                                    viewModel.prepareNewPhaseJournal(uiState.cycleSummary.currentPhase)
                                    navController.navigate(CycleCareRoutes.ROUTE_PHASE_JOURNAL)
                                },
                                onOpenFertilityLogs = {
                                    viewModel.clearLifeStageMessages()
                                    navController.navigate(CycleCareRoutes.ROUTE_FERTILITY_OBSERVATIONS)
                                },
                                onOpenHealthRecords = {
                                    viewModel.clearLifeStageMessages()
                                    navController.navigate(CycleCareRoutes.ROUTE_HEALTH_RECORDS)
                                },
                                onOpenLifeStageCare = {
                                    viewModel.clearLifeStageMessages()
                                    navController.navigate(CycleCareRoutes.ROUTE_LIFE_STAGE_CARE)
                                },
                                onOpenEducationLibrary = {
                                    navController.navigate(CycleCareRoutes.ROUTE_EDUCATION_LIBRARY)
                                },
                            )
                        }

                        composable(CycleCareRoutes.ROUTE_INSIGHTS) {
                            InsightsScreen(
                                uiState = uiState,
                                onSelectTrendCategory = viewModel::selectTrendCategory,
                                onSelectTrendCompareCategory = viewModel::selectTrendCompareCategory,
                                onSelectTrendComparisonPair = viewModel::selectTrendComparisonPair,
                                onOpenSymptomSheet = {
                                    viewModel.openSymptomSheetForDate(CycleCalculator.todayIsoLocal())
                                },
                                onToggleAiInsightsEnabled = viewModel::setAiInsightsEnabled,
                                onAnalyzeWithGemini = viewModel::generateAiInsights,
                                onAcknowledgePatternAlert = viewModel::acknowledgePatternAlert,
                                onRestorePatternAlerts = viewModel::restoreDismissedPatternAlerts,
                                onOpenExport = {
                                    viewModel.clearExportStatus()
                                    navController.navigate(CycleCareRoutes.ROUTE_EXPORT_BACKUP)
                                },
                                onOpenReminders = { navController.navigate(CycleCareRoutes.ROUTE_REMINDER_SETTINGS) },
                                onOpenPhaseJournal = {
                                    viewModel.prepareNewPhaseJournal(uiState.cycleSummary.currentPhase)
                                    navController.navigate(CycleCareRoutes.ROUTE_PHASE_JOURNAL)
                                },
                            )
                        }

                        composable(CycleCareRoutes.ROUTE_MY_HEALTH) {
                            val context = LocalContext.current
                            MyHealthScreen(
                                uiState = uiState,
                                onSetAppearance = viewModel::setThemeAppearance,
                                onSetPalette = viewModel::setThemePalette,
                                onSelectProfileIcon = viewModel::setProfileIcon,
                                onPickProfilePhoto = { uri ->
                                    viewModel.savePickedProfilePhoto(context, uri)
                                },
                                onClearProfilePhoto = {
                                    viewModel.clearProfilePhoto(context)
                                },
                                onSelectLanguage = viewModel::setPreferredLanguage,
                                onSelectRegularity = viewModel::setCycleRegularity,
                                onUpdateCustomCycleDefaults = viewModel::updateCustomCycleDefaults,
                                onSelectSmokingStatus = viewModel::setSmokingStatus,
                                onUpdateDisplayName = viewModel::updateDisplayName,
                                onToggleAiInsightsEnabled = viewModel::setAiInsightsEnabled,
                                onOpenOnboarding = {
                                    viewModel.prepareOnboardingFromProfile()
                                    navController.navigate(CycleCareRoutes.ROUTE_ONBOARDING)
                                },
                                onOpenReminders = { navController.navigate(CycleCareRoutes.ROUTE_REMINDER_SETTINGS) },
                                onOpenExport = {
                                    viewModel.clearExportStatus()
                                    navController.navigate(CycleCareRoutes.ROUTE_EXPORT_BACKUP)
                                },
                                onOpenImport = {
                                    viewModel.clearImportState()
                                    navController.navigate(CycleCareRoutes.ROUTE_IMPORT_BACKUP)
                                },
                                onOpenDeleteAll = {
                                    viewModel.clearDeleteBanner()
                                    navController.navigate(CycleCareRoutes.ROUTE_DELETE_ALL)
                                },
                                onOpenPrivacySafety = { navController.navigate(CycleCareRoutes.ROUTE_PRIVACY_SAFETY) },
                                onOpenPrivacyPolicy = { navController.navigate(CycleCareRoutes.ROUTE_PRIVACY_POLICY) },
                                onOpenTermsAndLegal = { navController.navigate(CycleCareRoutes.ROUTE_TERMS_LEGAL) },
                                onOpenConnectedHealth = { navController.navigate(CycleCareRoutes.ROUTE_CONNECTED_HEALTH) },
                                onHideInRecentsChanged = onHideInRecentsChanged,
                                onLockAppNow = onLockAppNow,
                            )
                        }

                        composable(CycleCareRoutes.ROUTE_PERIOD_ENTRY) {
                            PeriodEntryScreen(
                                draft = uiState.periodDraft,
                                periods = uiState.periods,
                                onUpdateDraft = viewModel::updatePeriodDraft,
                                onSavePeriod = viewModel::savePeriodEntry,
                                onEditExisting = viewModel::prepareEditPeriod,
                                onDeletePeriod = viewModel::deletePeriodEntry,
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable(CycleCareRoutes.ROUTE_DATE_DETAILS) {
                            DateDetailsScreen(
                                uiState = uiState,
                                onEditPeriod = { iso ->
                                    viewModel.prepareNewPeriodForDate(iso)
                                    navController.navigate(CycleCareRoutes.ROUTE_PERIOD_ENTRY)
                                },
                                onLogSymptoms = { iso ->
                                    viewModel.prepareSymptomLogForDate(iso)
                                    navController.navigate(CycleCareRoutes.ROUTE_SYMPTOM_LOG)
                                },
                                onOpenPainRelief = { navController.navigate(CycleCareRoutes.ROUTE_PAIN_ASSESSMENT) },
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable(CycleCareRoutes.ROUTE_SYMPTOM_LOG) {
                            SymptomLogScreen(
                                draft = uiState.symptomDraft,
                                savedSymptoms = uiState.symptoms,
                                onUpdateDate = viewModel::updateSymptomDate,
                                onToggleCategory = viewModel::toggleSymptomCategory,
                                onUpdateSeverity = viewModel::updateSymptomSeverity,
                                onUpdateNotes = viewModel::updateSymptomNotes,
                                onSave = viewModel::saveSymptomLog,
                                onDeleteSymptom = viewModel::deleteSymptomLog,
                                onBack = { navController.popBackStack() },
                                savedCheckIns = uiState.dailyCheckIns,
                                onSelectMood = viewModel::selectSymptomMood,
                                onSelectEnergy = viewModel::selectSymptomEnergy,
                                onSelectFlow = viewModel::selectSymptomFlow,
                                onEditCheckIn = viewModel::loadCheckInIntoDraft,
                                onDeleteCheckIn = viewModel::deleteDailyCheckIn,
                            )
                        }

                        composable(CycleCareRoutes.ROUTE_PHASE_JOURNAL) {
                            PhaseJournalScreen(
                                uiState = uiState,
                                onUpdateDate = viewModel::updatePhaseJournalDate,
                                onSelectPhase = viewModel::selectPhaseJournalPhase,
                                onSelectTag = viewModel::selectPhaseJournalTag,
                                onSelectMood = viewModel::selectPhaseJournalMood,
                                onUpdateTitle = viewModel::updatePhaseJournalTitle,
                                onUpdateReflectionText = viewModel::updatePhaseJournalReflectionText,
                                onApplyPrompt = viewModel::applyPhaseJournalPrompt,
                                onSave = viewModel::savePhaseJournalEntry,
                                onCancelEdit = {
                                    viewModel.prepareNewPhaseJournal(uiState.cycleSummary.currentPhase)
                                },
                                onEditEntry = viewModel::editPhaseJournalEntry,
                                onDeleteEntry = viewModel::deletePhaseJournalEntry,
                                onSelectFilter = viewModel::selectPhaseJournalFilter,
                                onBack = { navController.popBackStack() },
                                onToggleAiInsights = viewModel::setAiInsightsEnabled,
                                onAnalyzeSentiment = viewModel::analyzePhaseJournalSentiment,
                            )
                        }

                        composable(CycleCareRoutes.ROUTE_PAIN_ASSESSMENT) {
                            PainAssessmentScreen(
                                session = uiState.painSession,
                                onUpdatePain = viewModel::updatePainAssessment,
                                onContinueToComfort = {
                                    viewModel.persistPainLogAndContinue()
                                    navController.navigate(CycleCareRoutes.ROUTE_COMFORT_MEASURES)
                                },
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable(CycleCareRoutes.ROUTE_COMFORT_MEASURES) {
                            ComfortMeasuresScreen(
                                onStartTimer = { id, title, minutes ->
                                    viewModel.selectRemedyForTimer(id, title, minutes)
                                    navController.navigate(CycleCareRoutes.ROUTE_REMEDY_TIMER)
                                },
                                onOpenFeedback = { navController.navigate(CycleCareRoutes.ROUTE_REMEDY_FEEDBACK) },
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable(CycleCareRoutes.ROUTE_REMEDY_TIMER) {
                            RemedyTimerScreen(
                                remedyTitle = uiState.painSession.selectedRemedyTitle,
                                totalSeconds = uiState.painSession.timerTotalSeconds,
                                onFinishToFeedback = { navController.navigate(CycleCareRoutes.ROUTE_REMEDY_FEEDBACK) },
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable(CycleCareRoutes.ROUTE_REMEDY_FEEDBACK) {
                            RemedyFeedbackScreen(
                                session = uiState.painSession,
                                onUpdateFeedback = viewModel::updateRemedyFeedback,
                                onSaveFeedback = viewModel::saveRemedyFeedback,
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable(CycleCareRoutes.ROUTE_REMINDER_SETTINGS) {
                            ReminderSettingsScreen(
                                reminders = uiState.reminders,
                                onToggleReminder = viewModel::updateReminderToggle,
                                onSelectReminderTime = viewModel::updateReminderTime,
                                onSelectLeadDays = viewModel::updateExpectedPeriodLeadDays,
                                onToggleDiscreet = viewModel::updateDiscreetNotifications,
                                onAddMedicationReminder = { name, note, time ->
                                    viewModel.addMedicationReminder(
                                        name = name,
                                        dosageOrNote = note,
                                        localTime = time,
                                    )
                                },
                                onToggleMedicationReminder = viewModel::toggleMedicationReminder,
                                onDeleteMedicationReminder = viewModel::deleteMedicationReminder,
                                onTogglePatternAlerts = viewModel::updatePatternAlertsEnabled,
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable(CycleCareRoutes.ROUTE_EXPORT_BACKUP) {
                            val context = LocalContext.current
                            ExportBackupScreen(
                                uiState = uiState,
                                onSelectFormat = viewModel::selectExportFormat,
                                onUpdatePassphrase = viewModel::updateExportPassphrase,
                                onUpdateConfirmPassphrase = viewModel::updateExportConfirmPassphrase,
                                onExportToUri = { uri, fileName, format ->
                                    viewModel.exportBackupToUri(
                                        contentResolver = context.contentResolver,
                                        uri = uri,
                                        fileName = fileName,
                                        format = format,
                                    )
                                },
                                onExportCancelled = viewModel::reportExportCancelled,
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable(CycleCareRoutes.ROUTE_IMPORT_BACKUP) {
                            val context = LocalContext.current
                            ImportBackupScreen(
                                uiState = uiState,
                                onLoadFileFromUri = { uri, fileName ->
                                    viewModel.loadImportFileFromUri(
                                        contentResolver = context.contentResolver,
                                        uri = uri,
                                        fileName = fileName,
                                    )
                                },
                                onUpdatePassphrase = viewModel::updateImportPassphrase,
                                onSelectRestoreMode = viewModel::selectImportRestoreMode,
                                onExecuteImport = viewModel::executeImportBackup,
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable(CycleCareRoutes.ROUTE_DELETE_ALL) {
                            DeleteAllScreen(
                                deleteCompleted = uiState.deleteCompletedBanner,
                                onConfirmDeleteAll = viewModel::deleteAllLocalData,
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable(CycleCareRoutes.ROUTE_PRIVACY_SAFETY) {
                            PrivacySafetyScreen(
                                onBack = { navController.popBackStack() },
                                onOpenPrivacyPolicy = { navController.navigate(CycleCareRoutes.ROUTE_PRIVACY_POLICY) },
                            )
                        }

                        composable(CycleCareRoutes.ROUTE_PRIVACY_POLICY) {
                            PrivacyPolicyScreen(
                                initialTab = PolicyTab.PRIVACY,
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable(CycleCareRoutes.ROUTE_TERMS_LEGAL) {
                            PrivacyPolicyScreen(
                                initialTab = PolicyTab.TERMS_MISUSE,
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable(CycleCareRoutes.ROUTE_FERTILITY_OBSERVATIONS) {
                            FertilityObservationsScreen(
                                observations = uiState.fertilityObservations,
                                statusMessage = uiState.lifeStageStatus,
                                errorMessage = uiState.lifeStageError,
                                onSaveObservation = viewModel::saveFertilityObservation,
                                onDeleteObservation = viewModel::deleteFertilityObservation,
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable(CycleCareRoutes.ROUTE_HEALTH_RECORDS) {
                            HealthRecordsScreen(
                                records = uiState.healthRecords,
                                statusMessage = uiState.lifeStageStatus,
                                errorMessage = uiState.lifeStageError,
                                onSaveRecord = viewModel::saveHealthRecord,
                                onDeleteRecord = viewModel::deleteHealthRecord,
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable(CycleCareRoutes.ROUTE_LIFE_STAGE_CARE) {
                            LifeStageCareScreen(
                                uiState = uiState,
                                onSelectTrackingMode = viewModel::setTrackingMode,
                                onUpdatePregnancyDates = viewModel::updatePregnancyDates,
                                onSavePregnancyCheckIn = viewModel::savePregnancyCheckIn,
                                onDeletePregnancyCheckIn = viewModel::deletePregnancyCheckIn,
                                onSavePerimenopauseLog = viewModel::savePerimenopauseLog,
                                onDeletePerimenopauseLog = viewModel::deletePerimenopauseLog,
                                onOpenFertilityLogs = {
                                    viewModel.clearLifeStageMessages()
                                    navController.navigate(CycleCareRoutes.ROUTE_FERTILITY_OBSERVATIONS)
                                },
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable(CycleCareRoutes.ROUTE_EDUCATION_LIBRARY) {
                            EducationLibraryScreen(onBack = { navController.popBackStack() })
                        }

                        composable(CycleCareRoutes.ROUTE_CONNECTED_HEALTH) {
                            ConnectedHealthScreen(
                                uiState = uiState,
                                onSyncFromHealthConnect = viewModel::syncHealthConnect,
                                onUpdateWalkingStepsFromHardware = { steps ->
                                    viewModel.setTodayWalkingSteps(steps)
                                },
                                onBack = { navController.popBackStack() },
                            )
                        }
                    }
                }
            }
        }

        if (uiState.isSymptomSheetOpen && uiState.hasAcceptedTerms && uiState.hasCompletedWelcome) {
            val activeDate = uiState.symptomDraft.date
            DailySymptomBottomSheet(
                selectedDateIso = activeDate,
                draft = uiState.symptomDraft,
                existingSymptomsForDate = uiState.symptoms.filter { it.date == activeDate },
                onToggleCategory = viewModel::toggleSymptomCategory,
                onUpdateSeverity = viewModel::updateSymptomSeverity,
                onUpdateNotes = viewModel::updateSymptomNotes,
                onSave = viewModel::saveSymptomLog,
                onDeleteSymptom = viewModel::deleteSymptomLog,
                onDismiss = viewModel::closeSymptomSheet,
                onSelectMood = viewModel::selectSymptomMood,
                onSelectEnergy = viewModel::selectSymptomEnergy,
                onSelectFlow = viewModel::selectSymptomFlow,
                existingCheckInForDate = uiState.dailyCheckIns.firstOrNull { it.date == activeDate },
                onEditCheckIn = viewModel::loadCheckInIntoDraft,
                onDeleteCheckIn = viewModel::deleteDailyCheckIn,
            )
        }
    }
}
