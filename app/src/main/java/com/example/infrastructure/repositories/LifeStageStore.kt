package com.example.infrastructure.repositories

import androidx.room.withTransaction
import com.example.domain.CycleCalculator
import com.example.domain.model.CervicalMucusType
import com.example.domain.model.CycleTrackingMode
import com.example.domain.model.HealthRecordCategory
import com.example.domain.model.LhTestResult
import com.example.domain.model.PregnancyCalculator
import com.example.infrastructure.database.AppProfileEntity
import com.example.infrastructure.database.CycleCareDatabase
import com.example.infrastructure.database.FertilityObservationEntity
import com.example.infrastructure.database.HealthRecordEntity
import com.example.infrastructure.database.PerimenopauseLogEntity
import com.example.infrastructure.database.PregnancyCheckInEntity
import kotlinx.coroutines.flow.Flow
import java.util.TimeZone
import java.util.UUID

class LifeStageStore(
    private val database: CycleCareDatabase,
) {
    private val profileDao = database.appProfileDao()
    private val fertilityDao = database.fertilityObservationDao()
    private val healthRecordDao = database.healthRecordDao()
    private val pregnancyCheckInDao = database.pregnancyCheckInDao()
    private val perimenopauseDao = database.perimenopauseLogDao()

    val fertilityObservationsFlow: Flow<List<FertilityObservationEntity>> =
        fertilityDao.observeAllObservations()
    val healthRecordsFlow: Flow<List<HealthRecordEntity>> =
        healthRecordDao.observeAllRecords()
    val pregnancyCheckInsFlow: Flow<List<PregnancyCheckInEntity>> =
        pregnancyCheckInDao.observeAllCheckIns()
    val perimenopauseLogsFlow: Flow<List<PerimenopauseLogEntity>> =
        perimenopauseDao.observeAllLogs()

    suspend fun updateTrackingMode(mode: CycleTrackingMode): PersistenceResult<Unit> {
        return try {
            val existing = profileDao.getProfileOnce()
                ?: AppProfileEntity(timezone = TimeZone.getDefault().id)
            profileDao.upsertProfile(existing.copy(trackingMode = mode.name))
            PersistenceResult.Success(Unit)
        } catch (_: Exception) {
            PersistenceResult.Failure(
                CycleCareErrorCode.DATABASE_UNAVAILABLE,
                "Unable to update tracking mode.",
            )
        }
    }

    suspend fun updatePregnancyDates(
        lmpDateIso: String?,
        dueDateIso: String?,
    ): PersistenceResult<Unit> {
        val cleanLmp = lmpDateIso?.trim()?.takeIf { it.isNotEmpty() }
        val cleanDue = dueDateIso?.trim()?.takeIf { it.isNotEmpty() }
        if (cleanLmp != null && !CycleCalculator.isValidIsoDate(cleanLmp)) {
            return PersistenceResult.Failure(
                CycleCareErrorCode.VALIDATION_ERROR,
                "Enter a valid Last Menstrual Period date in YYYY-MM-DD format.",
            )
        }
        if (cleanDue != null && !CycleCalculator.isValidIsoDate(cleanDue)) {
            return PersistenceResult.Failure(
                CycleCareErrorCode.VALIDATION_ERROR,
                "Enter a valid Estimated Due Date in YYYY-MM-DD format.",
            )
        }
        val resolvedDue = cleanDue ?: cleanLmp?.let { PregnancyCalculator.estimateDueDateFromLmp(it) }
        val resolvedLmp = cleanLmp ?: cleanDue?.let { PregnancyCalculator.estimateLmpFromDueDate(it) }

        return try {
            val existing = profileDao.getProfileOnce()
                ?: AppProfileEntity(timezone = TimeZone.getDefault().id)
            profileDao.upsertProfile(
                existing.copy(
                    pregnancyLmpDate = resolvedLmp,
                    pregnancyDueDate = resolvedDue,
                ),
            )
            PersistenceResult.Success(Unit)
        } catch (_: Exception) {
            PersistenceResult.Failure(
                CycleCareErrorCode.DATABASE_UNAVAILABLE,
                "Unable to save pregnancy dates locally.",
            )
        }
    }

    suspend fun saveFertilityObservation(
        date: String,
        bbtCelsius: Double?,
        cervicalMucus: CervicalMucusType,
        lhTestResult: LhTestResult,
        notes: String?,
    ): PersistenceResult<String> {
        val cleanDate = date.trim()
        if (!CycleCalculator.isValidIsoDate(cleanDate)) {
            return PersistenceResult.Failure(
                CycleCareErrorCode.VALIDATION_ERROR,
                "Please enter a valid date in YYYY-MM-DD format.",
            )
        }
        if (bbtCelsius != null && (bbtCelsius < 35.0 || bbtCelsius > 41.0)) {
            return PersistenceResult.Failure(
                CycleCareErrorCode.VALIDATION_ERROR,
                "Basal body temperature must be between 35.0°C and 41.0°C.",
            )
        }
        val cleanNotes = notes?.trim()?.takeIf { it.isNotEmpty() }
        if (bbtCelsius == null &&
            cervicalMucus == CervicalMucusType.NONE &&
            lhTestResult == LhTestResult.NOT_TESTED &&
            cleanNotes == null
        ) {
            return PersistenceResult.Failure(
                CycleCareErrorCode.VALIDATION_ERROR,
                "Enter BBT, cervical mucus, LH test result, or a note before saving.",
            )
        }
        return try {
            val existing = fertilityDao.getObservationByDate(cleanDate)
            val id = existing?.id ?: UUID.randomUUID().toString()
            fertilityDao.upsertObservation(
                FertilityObservationEntity(
                    id = id,
                    date = cleanDate,
                    bbtCelsius = bbtCelsius,
                    cervicalMucus = cervicalMucus.name,
                    lhTestResult = lhTestResult.name,
                    notes = cleanNotes,
                    updatedAt = System.currentTimeMillis(),
                ),
            )
            PersistenceResult.Success(id)
        } catch (_: Exception) {
            PersistenceResult.Failure(
                CycleCareErrorCode.DATABASE_UNAVAILABLE,
                "Unable to save fertility observation.",
            )
        }
    }

    suspend fun deleteFertilityObservation(id: String): PersistenceResult<Unit> =
        runSafeDelete("Unable to delete fertility observation.") {
            fertilityDao.deleteObservationById(id)
        }

    suspend fun saveHealthRecord(
        id: String? = null,
        date: String,
        category: HealthRecordCategory,
        title: String,
        providerName: String?,
        summary: String,
        attachmentUri: String?,
    ): PersistenceResult<String> {
        val cleanDate = date.trim()
        val cleanTitle = title.trim()
        val cleanSummary = summary.trim()
        if (!CycleCalculator.isValidIsoDate(cleanDate)) {
            return PersistenceResult.Failure(
                CycleCareErrorCode.VALIDATION_ERROR,
                "Please enter a valid date in YYYY-MM-DD format.",
            )
        }
        if (cleanTitle.isEmpty() || cleanSummary.isEmpty()) {
            return PersistenceResult.Failure(
                CycleCareErrorCode.VALIDATION_ERROR,
                "Enter both a title and clinical note or summary.",
            )
        }
        return try {
            val now = System.currentTimeMillis()
            val targetId = id ?: UUID.randomUUID().toString()
            val existing = if (id != null) healthRecordDao.getRecordById(id) else null
            healthRecordDao.upsertRecord(
                HealthRecordEntity(
                    id = targetId,
                    date = cleanDate,
                    category = category.name,
                    title = cleanTitle,
                    providerName = providerName?.trim()?.takeIf { it.isNotEmpty() },
                    summary = cleanSummary,
                    attachmentUri = attachmentUri?.trim()?.takeIf { it.isNotEmpty() } ?: existing?.attachmentUri,
                    createdAt = existing?.createdAt ?: now,
                    updatedAt = now,
                ),
            )
            PersistenceResult.Success(targetId)
        } catch (_: Exception) {
            PersistenceResult.Failure(
                CycleCareErrorCode.DATABASE_UNAVAILABLE,
                "Unable to save health record locally.",
            )
        }
    }

    suspend fun deleteHealthRecord(id: String): PersistenceResult<Unit> =
        runSafeDelete("Unable to delete health record.") {
            healthRecordDao.deleteRecordById(id)
        }

    suspend fun savePregnancyCheckIn(
        date: String,
        gestationalWeek: Int?,
        fetalMovementCount: Int?,
        bloodPressureNote: String?,
        notes: String,
        warningSignFlagged: Boolean,
    ): PersistenceResult<String> {
        val cleanDate = date.trim()
        val cleanNotes = notes.trim()
        if (!CycleCalculator.isValidIsoDate(cleanDate)) {
            return PersistenceResult.Failure(
                CycleCareErrorCode.VALIDATION_ERROR,
                "Please enter a valid date in YYYY-MM-DD format.",
            )
        }
        if (cleanNotes.isEmpty() && fetalMovementCount == null && bloodPressureNote.isNullOrBlank()) {
            return PersistenceResult.Failure(
                CycleCareErrorCode.VALIDATION_ERROR,
                "Enter a checkup note, blood pressure note, or fetal movement count.",
            )
        }
        return try {
            val id = UUID.randomUUID().toString()
            pregnancyCheckInDao.upsertCheckIn(
                PregnancyCheckInEntity(
                    id = id,
                    date = cleanDate,
                    gestationalWeek = gestationalWeek?.coerceIn(1, 44),
                    fetalMovementCount = fetalMovementCount?.coerceIn(0, 200),
                    bloodPressureNote = bloodPressureNote?.trim()?.takeIf { it.isNotEmpty() },
                    notes = cleanNotes.ifEmpty { "Check-in recorded" },
                    warningSignFlagged = warningSignFlagged,
                    updatedAt = System.currentTimeMillis(),
                ),
            )
            PersistenceResult.Success(id)
        } catch (_: Exception) {
            PersistenceResult.Failure(
                CycleCareErrorCode.DATABASE_UNAVAILABLE,
                "Unable to save pregnancy check-in.",
            )
        }
    }

    suspend fun deletePregnancyCheckIn(id: String): PersistenceResult<Unit> =
        runSafeDelete("Unable to delete pregnancy check-in.") {
            pregnancyCheckInDao.deleteCheckInById(id)
        }

    suspend fun savePerimenopauseLog(
        date: String,
        hotFlashCount: Int,
        nightSweatsSeverity: Int,
        sleepDisruptionSeverity: Int,
        cycleShiftNote: String?,
        notes: String?,
    ): PersistenceResult<String> {
        val cleanDate = date.trim()
        if (!CycleCalculator.isValidIsoDate(cleanDate)) {
            return PersistenceResult.Failure(
                CycleCareErrorCode.VALIDATION_ERROR,
                "Please enter a valid date in YYYY-MM-DD format.",
            )
        }
        return try {
            val existing = perimenopauseDao.getLogByDate(cleanDate)
            val id = existing?.id ?: UUID.randomUUID().toString()
            perimenopauseDao.upsertLog(
                PerimenopauseLogEntity(
                    id = id,
                    date = cleanDate,
                    hotFlashCount = hotFlashCount.coerceIn(0, 50),
                    nightSweatsSeverity = nightSweatsSeverity.coerceIn(0, 10),
                    sleepDisruptionSeverity = sleepDisruptionSeverity.coerceIn(0, 10),
                    cycleShiftNote = cycleShiftNote?.trim()?.takeIf { it.isNotEmpty() },
                    notes = notes?.trim()?.takeIf { it.isNotEmpty() },
                    updatedAt = System.currentTimeMillis(),
                ),
            )
            PersistenceResult.Success(id)
        } catch (_: Exception) {
            PersistenceResult.Failure(
                CycleCareErrorCode.DATABASE_UNAVAILABLE,
                "Unable to save perimenopause log.",
            )
        }
    }

    suspend fun deletePerimenopauseLog(id: String): PersistenceResult<Unit> =
        runSafeDelete("Unable to delete perimenopause log.") {
            perimenopauseDao.deleteLogById(id)
        }

    suspend fun deleteAllLifeStageTables() {
        fertilityDao.deleteAllObservations()
        healthRecordDao.deleteAllRecords()
        pregnancyCheckInDao.deleteAllCheckIns()
        perimenopauseDao.deleteAllLogs()
    }

    suspend fun restoreLifeStageTables(
        fertilityObservations: List<FertilityObservationEntity>,
        healthRecords: List<HealthRecordEntity>,
        pregnancyCheckIns: List<PregnancyCheckInEntity>,
        perimenopauseLogs: List<PerimenopauseLogEntity>,
        replaceAll: Boolean,
    ) {
        database.withTransaction {
            if (replaceAll) {
                deleteAllLifeStageTables()
            }
            fertilityObservations.forEach { fertilityDao.upsertObservation(it) }
            healthRecords.forEach { healthRecordDao.upsertRecord(it) }
            pregnancyCheckIns.forEach { pregnancyCheckInDao.upsertCheckIn(it) }
            perimenopauseLogs.forEach { perimenopauseDao.upsertLog(it) }
        }
    }

    suspend fun getAllFertilityOnce(): List<FertilityObservationEntity> =
        fertilityDao.getAllObservationsOnce()

    suspend fun getAllHealthRecordsOnce(): List<HealthRecordEntity> =
        healthRecordDao.getAllRecordsOnce()

    suspend fun getAllPregnancyCheckInsOnce(): List<PregnancyCheckInEntity> =
        pregnancyCheckInDao.getAllCheckInsOnce()

    suspend fun getAllPerimenopauseLogsOnce(): List<PerimenopauseLogEntity> =
        perimenopauseDao.getAllLogsOnce()

    private suspend fun runSafeDelete(
        errorMessage: String,
        block: suspend () -> Unit,
    ): PersistenceResult<Unit> {
        return try {
            block()
            PersistenceResult.Success(Unit)
        } catch (_: Exception) {
            PersistenceResult.Failure(CycleCareErrorCode.DATABASE_UNAVAILABLE, errorMessage)
        }
    }
}
