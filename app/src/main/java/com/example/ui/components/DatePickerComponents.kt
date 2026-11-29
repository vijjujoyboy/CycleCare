package com.example.ui.components

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.example.R
import com.example.domain.CycleCalculator

private const val MILLIS_PER_DAY = 86_400_000L

@Composable
fun IsoDatePickerField(
    value: String,
    onDateSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String = stringResource(R.string.date_picker_choose_hint),
    supportingText: String? = null,
    maxDateIso: String? = null,
    fieldTestTag: String? = null,
    pickerButtonTestTag: String? = null,
) {
    var showDatePicker by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }

    LaunchedEffect(interactionSource) {
        interactionSource.interactions.collect { interaction ->
            if (interaction is PressInteraction.Release) {
                showDatePicker = true
            }
        }
    }

    val displayText = remember(value) {
        when {
            value.isBlank() -> ""
            CycleCalculator.isValidIsoDate(value) -> CycleCalculator.formatFriendlyDate(value)
            else -> value
        }
    }

    OutlinedTextField(
        value = displayText,
        onValueChange = {},
        readOnly = true,
        singleLine = true,
        interactionSource = interactionSource,
        label = label?.let { text -> { Text(text) } },
        placeholder = { Text(placeholder) },
        supportingText = if (!supportingText.isNullOrBlank()) {
            { Text(supportingText, style = MaterialTheme.typography.bodySmall) }
        } else if (CycleCalculator.isValidIsoDate(value)) {
            { Text(value, style = MaterialTheme.typography.bodySmall) }
        } else {
            null
        },
        trailingIcon = {
            IconButton(
                onClick = { showDatePicker = true },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .let { base -> if (pickerButtonTestTag != null) base.testTag(pickerButtonTestTag) else base },
            ) {
                Icon(
                    imageVector = Icons.Outlined.CalendarMonth,
                    contentDescription = stringResource(R.string.date_picker_cd_open),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        },
        modifier = modifier
            .fillMaxWidth()
            .let { base -> if (fieldTestTag != null) base.testTag(fieldTestTag) else base },
    )

    if (showDatePicker) {
        IsoDatePickerDialog(
            initialIsoDate = value,
            maxDateIso = maxDateIso,
            onConfirm = { pickedIso ->
                showDatePicker = false
                onDateSelected(pickedIso)
            },
            onDismiss = { showDatePicker = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IsoDatePickerDialog(
    initialIsoDate: String?,
    maxDateIso: String? = null,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val initialMillis = remember(initialIsoDate) {
        val candidate = initialIsoDate?.takeIf { CycleCalculator.isValidIsoDate(it) }
            ?: CycleCalculator.todayIsoLocal()
        CycleCalculator.toEpochDay(candidate)?.times(MILLIS_PER_DAY)
    }
    val maxEpochDay = remember(maxDateIso) {
        maxDateIso?.let { CycleCalculator.toEpochDay(it) }
    }
    val maxYear = remember(maxDateIso) {
        maxDateIso?.take(4)?.toIntOrNull()
    }

    val selectableDates = remember(maxEpochDay, maxYear) {
        object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                val maxDay = maxEpochDay ?: return true
                return Math.floorDiv(utcTimeMillis, MILLIS_PER_DAY) <= maxDay
            }

            override fun isSelectableYear(year: Int): Boolean {
                val cap = maxYear ?: return true
                return year <= cap
            }
        }
    }

    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = initialMillis,
        selectableDates = selectableDates,
    )

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val millis = datePickerState.selectedDateMillis
                    if (millis != null) {
                        val epochDay = Math.floorDiv(millis, MILLIS_PER_DAY)
                        onConfirm(CycleCalculator.fromEpochDay(epochDay))
                    } else {
                        onDismiss()
                    }
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("date_picker_confirm_button"),
            ) {
                Text(stringResource(R.string.date_picker_confirm))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("date_picker_cancel_button"),
            ) {
                Text(stringResource(R.string.date_picker_cancel))
            }
        },
        modifier = Modifier.testTag("iso_date_picker_dialog"),
    ) {
        DatePicker(state = datePickerState)
    }
}
