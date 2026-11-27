package com.example

import android.content.Context
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.application.CycleCareViewModel
import com.example.domain.model.SymptomCategory
import com.example.features.calendar.CalendarScreen
import com.example.features.wellness.DailySymptomBottomSheet
import com.example.infrastructure.database.CycleCareDatabase
import com.example.infrastructure.repositories.CycleCareRepository
import com.example.ui.theme.CycleCareTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DailySymptomBottomSheetTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var database: CycleCareDatabase
    private lateinit var repository: CycleCareRepository
    private lateinit var viewModel: CycleCareViewModel

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = CycleCareDatabase.buildInMemory(context)
        repository = CycleCareRepository(database)
        viewModel = CycleCareViewModel(repository)
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun waitForCondition(timeoutMillis: Long = 5_000, condition: () -> Boolean) {
        composeRule.waitUntil(timeoutMillis = timeoutMillis) {
            ShadowLooper.idleMainLooper()
            condition()
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `logs and deletes daily symptoms linked to selected date in Room database`() {
        viewModel.selectCalendarDay(15)
        val expectedIso = viewModel.selectedIsoDate()
        viewModel.openSymptomSheetForDate()

        composeRule.setContent {
            val uiState by viewModel.uiState.collectAsState()
            CycleCareTheme {
                if (uiState.isSymptomSheetOpen) {
                    DailySymptomBottomSheet(
                        selectedDateIso = uiState.symptomDraft.date,
                        draft = uiState.symptomDraft,
                        existingSymptomsForDate = uiState.symptoms.filter { it.date == uiState.symptomDraft.date },
                        onToggleCategory = viewModel::toggleSymptomCategory,
                        onUpdateSeverity = viewModel::updateSymptomSeverity,
                        onUpdateNotes = viewModel::updateSymptomNotes,
                        onSave = viewModel::saveSymptomLog,
                        onDeleteSymptom = viewModel::deleteSymptomLog,
                        onDismiss = viewModel::closeSymptomSheet,
                    )
                }
            }
        }

        waitForCondition { !viewModel.uiState.value.isLoading }
        composeRule.onNodeWithTag("daily_symptom_bottom_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("symptom_sheet_date_badge")
            .assertTextContains(expectedIso, substring = true)

        // Empty save triggers validation error
        composeRule.onNodeWithTag("symptom_sheet_save_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("symptom_sheet_error").performScrollTo().assertIsDisplayed()

        // Select cramps + fatigue and enter notes
        composeRule.onNodeWithTag("symptom_sheet_chip_${SymptomCategory.CRAMPS.name.lowercase()}")
            .performScrollTo()
            .performClick()
        composeRule.onNodeWithTag("symptom_sheet_chip_${SymptomCategory.FATIGUE.name.lowercase()}")
            .performScrollTo()
            .performClick()
        composeRule.onNodeWithTag("symptom_sheet_notes_input")
            .performScrollTo()
            .performTextInput("Evening cramps and low energy")

        composeRule.onNodeWithTag("symptom_sheet_save_button").performScrollTo().performClick()

        waitForCondition {
            runBlocking { repository.symptomsFlow.first().size == 2 }
        }

        val savedInDb = runBlocking { repository.symptomsFlow.first() }
        assertEquals(2, savedInDb.size)
        assertTrue(savedInDb.all { it.date == expectedIso })
        assertTrue(savedInDb.all { it.notes == "Evening cramps and low energy" })
        assertEquals(
            setOf(SymptomCategory.CRAMPS.name, SymptomCategory.FATIGUE.name),
            savedInDb.map { it.symptomCode }.toSet(),
        )

        composeRule.onNodeWithTag("symptom_sheet_saved_banner").performScrollTo().assertIsDisplayed()

        // Delete one saved symptom directly from the sheet's Room-backed list
        val crampsEntry = savedInDb.first { it.symptomCode == SymptomCategory.CRAMPS.name }
        composeRule.onNodeWithTag("symptom_sheet_delete_${crampsEntry.id}")
            .performScrollTo()
            .performClick()

        waitForCondition {
            runBlocking { repository.symptomsFlow.first().size == 1 }
        }

        val remainingInDb = runBlocking { repository.symptomsFlow.first() }
        assertEquals(1, remainingInDb.size)
        assertEquals(SymptomCategory.FATIGUE.name, remainingInDb.first().symptomCode)

        // Close sheet
        composeRule.onNodeWithTag("symptom_sheet_done_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertFalse(viewModel.uiState.value.isSymptomSheetOpen)
        assertEquals(0, composeRule.onAllNodesWithTag("daily_symptom_bottom_sheet").fetchSemanticsNodes().size)
    }

    @Test
    fun `calendar screen opens DailySymptomBottomSheet for selected calendar day`() {
        composeRule.setContent {
            val uiState by viewModel.uiState.collectAsState()
            CycleCareTheme {
                if (!uiState.isLoading) {
                    CalendarScreen(
                        uiState = uiState,
                        onSelectDay = viewModel::selectCalendarDay,
                        onShiftMonth = viewModel::shiftCalendarMonth,
                        onJumpToToday = viewModel::jumpToToday,
                        onLogDayFlow = viewModel::logSelectedDayFlow,
                        onAddPeriodForSelectedDate = {},
                        onEditPeriod = {},
                        onOpenSymptomSheet = { iso -> viewModel.openSymptomSheetForDate(iso) },
                        onOpenDateDetails = {},
                    )
                }
                if (uiState.isSymptomSheetOpen) {
                    DailySymptomBottomSheet(
                        selectedDateIso = uiState.symptomDraft.date,
                        draft = uiState.symptomDraft,
                        existingSymptomsForDate = uiState.symptoms.filter { it.date == uiState.symptomDraft.date },
                        onToggleCategory = viewModel::toggleSymptomCategory,
                        onUpdateSeverity = viewModel::updateSymptomSeverity,
                        onUpdateNotes = viewModel::updateSymptomNotes,
                        onSave = viewModel::saveSymptomLog,
                        onDeleteSymptom = viewModel::deleteSymptomLog,
                        onDismiss = viewModel::closeSymptomSheet,
                    )
                }
            }
        }

        waitForCondition { !viewModel.uiState.value.isLoading }

        composeRule.onNodeWithTag("calendar_day_12").performScrollTo().performClick()
        composeRule.waitForIdle()
        val expectedIso = viewModel.selectedIsoDate()
        assertTrue(expectedIso.endsWith("-12"))

        composeRule.onNodeWithTag("calendar_log_symptoms_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("daily_symptom_bottom_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("symptom_sheet_date_badge")
            .assertTextContains(expectedIso, substring = true)
    }
}
