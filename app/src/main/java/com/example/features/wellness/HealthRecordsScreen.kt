package com.example.features.wellness

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.CycleCalculator
import com.example.domain.model.HealthRecordCategory
import com.example.infrastructure.database.HealthRecordEntity
import com.example.ui.components.CalmSectionCard
import com.example.ui.components.CycleCareSubScreenTopBar
import com.example.ui.components.IsoDatePickerField
import com.example.ui.components.LocalStorageBanner
import com.example.ui.components.ResponsiveScreenContainer
import com.example.ui.components.SectionHeader
import com.example.ui.theme.CycleCareThemeExtras

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HealthRecordsScreen(
    records: List<HealthRecordEntity>,
    statusMessage: String?,
    errorMessage: String?,
    onSaveRecord: (
        date: String,
        category: HealthRecordCategory,
        title: String,
        providerName: String?,
        summary: String,
        attachmentUri: Uri?,
    ) -> Unit,
    onDeleteRecord: (HealthRecordEntity) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var dateInput by remember { mutableStateOf(CycleCalculator.todayIsoLocal()) }
    var selectedCategory by remember { mutableStateOf(HealthRecordCategory.DOCTOR_VISIT) }
    var titleInput by remember { mutableStateOf("") }
    var providerInput by remember { mutableStateOf("") }
    var summaryInput by remember { mutableStateOf("") }
    var pickedPhotoUri by remember { mutableStateOf<Uri?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            pickedPhotoUri = uri
        }
    }

    val extended = CycleCareThemeExtras.colors

    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            CycleCareSubScreenTopBar(
                title = stringResource(R.string.health_records_title),
                onBack = onBack,
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 24.dp),
            ) {
                ResponsiveScreenContainer {
                    LocalStorageBanner(message = stringResource(R.string.health_records_local_notice))
                    Spacer(modifier = Modifier.height(14.dp))

                    CalmSectionCard {
                        Text(
                            text = stringResource(R.string.health_records_category_label),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            HealthRecordCategory.entries.forEach { category ->
                                FilterChip(
                                    selected = selectedCategory == category,
                                    onClick = { selectedCategory = category },
                                    label = { Text(category.label) },
                                    modifier = Modifier.testTag("record_category_${category.name.lowercase()}"),
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        IsoDatePickerField(
                            value = dateInput,
                            onDateSelected = { dateInput = it },
                            label = stringResource(R.string.fertility_date_label),
                            maxDateIso = CycleCalculator.todayIsoLocal(),
                            fieldTestTag = "health_record_date_input",
                            pickerButtonTestTag = "health_record_date_picker_button",
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = titleInput,
                            onValueChange = { titleInput = it },
                            label = { Text(stringResource(R.string.health_records_title_label)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("health_record_title_input"),
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = providerInput,
                            onValueChange = { providerInput = it },
                            label = { Text(stringResource(R.string.health_records_provider_label)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("health_record_provider_input"),
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = summaryInput,
                            onValueChange = { summaryInput = it },
                            label = { Text(stringResource(R.string.health_records_summary_label)) },
                            minLines = 3,
                            modifier = Modifier.fillMaxWidth().testTag("health_record_summary_input"),
                        )

                        Spacer(modifier = Modifier.height(12.dp))
                        FilledTonalButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                )
                            },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("health_record_attach_photo_button"),
                        ) {
                            Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                if (pickedPhotoUri != null) {
                                    stringResource(R.string.health_records_photo_attached)
                                } else {
                                    stringResource(R.string.health_records_attach_photo)
                                },
                            )
                        }

                        errorMessage?.let { err ->
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(text = err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                        statusMessage?.let { msg ->
                            Spacer(modifier = Modifier.height(8.dp))
                            Surface(shape = MaterialTheme.shapes.medium, color = extended.wellnessContainer) {
                                Text(
                                    text = msg,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = extended.onWellnessContainer,
                                    modifier = Modifier.padding(10.dp),
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = {
                                onSaveRecord(
                                    dateInput,
                                    selectedCategory,
                                    titleInput,
                                    providerInput,
                                    summaryInput,
                                    pickedPhotoUri,
                                )
                                if (titleInput.isNotBlank() && summaryInput.isNotBlank()) {
                                    titleInput = ""
                                    providerInput = ""
                                    summaryInput = ""
                                    pickedPhotoUri = null
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("health_record_save_button"),
                        ) {
                            Text(stringResource(R.string.health_records_save_cta))
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))
                    SectionHeader(title = stringResource(R.string.health_records_list_title))
                    Spacer(modifier = Modifier.height(10.dp))

                    if (records.isEmpty()) {
                        CalmSectionCard {
                            Text(
                                text = stringResource(R.string.health_records_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            records.forEach { rec ->
                                val catLabel = runCatching { HealthRecordCategory.valueOf(rec.category).label }
                                    .getOrDefault(rec.category)
                                CalmSectionCard(modifier = Modifier.testTag("health_record_item_${rec.id}")) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.Top,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "$catLabel · ${rec.date}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = rec.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                            rec.providerName?.let { provider ->
                                                Text(
                                                    text = provider,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(text = rec.summary, style = MaterialTheme.typography.bodySmall)
                                            rec.attachmentUri?.let { uriStr ->
                                                Spacer(modifier = Modifier.height(8.dp))
                                                AsyncImage(
                                                    model = Uri.parse(uriStr),
                                                    contentDescription = stringResource(R.string.cd_health_record_photo, rec.title),
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(140.dp)
                                                        .clip(MaterialTheme.shapes.medium),
                                                )
                                            }
                                        }
                                        IconButton(
                                            onClick = { onDeleteRecord(rec) },
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("health_record_delete_${rec.id}"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.DeleteOutline,
                                                contentDescription = stringResource(R.string.cd_delete_entry),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
