package com.example.infrastructure.health

import android.content.Context
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.BasalBodyTemperatureRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.MenstruationPeriodRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import com.example.domain.CycleCalculator
import com.example.domain.model.CervicalMucusType
import com.example.domain.model.FlowIntensity
import com.example.domain.model.LhTestResult
import com.example.infrastructure.database.PeriodEntryEntity
import com.example.infrastructure.repositories.CycleCareRepository
import com.example.infrastructure.repositories.PersistenceResult
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

sealed interface HealthConnectAvailability {
    data object Available : HealthConnectAvailability
    data object UpdateRequired : HealthConnectAvailability
    data object NotInstalled : HealthConnectAvailability
    data object UnsupportedOs : HealthConnectAvailability
}

data class HealthConnectSyncSummary(
    val availability: HealthConnectAvailability = HealthConnectAvailability.NotInstalled,
    val grantedPermissions: Set<String> = emptySet(),
    val requiredPermissionsCount: Int = HealthConnectSyncManager.REQUIRED_PERMISSIONS.size,
    val isSyncing: Boolean = false,
    val lastSyncedStepsToday: Long? = null,
    val lastSyncedRunningMinutesToday: Int? = null,
    val importedPeriodsCount: Int = 0,
    val importedBbtCount: Int = 0,
    val exportedPeriodsCount: Int = 0,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
) {
    val allPermissionsGranted: Boolean
        get() = grantedPermissions.containsAll(HealthConnectSyncManager.REQUIRED_PERMISSIONS)
}

class HealthConnectSyncManager(
    private val context: Context,
) {
    private val appContext = context.applicationContext

    fun checkAvailability(): HealthConnectAvailability {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return HealthConnectAvailability.UnsupportedOs
        }
        return when (HealthConnectClient.getSdkStatus(appContext)) {
            HealthConnectClient.SDK_AVAILABLE -> HealthConnectAvailability.Available
            HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED ->
                HealthConnectAvailability.UpdateRequired
            else -> HealthConnectAvailability.NotInstalled
        }
    }

    suspend fun getGrantedPermissions(): Set<String> {
        if (checkAvailability() != HealthConnectAvailability.Available) return emptySet()
        return runCatching {
            val client = HealthConnectClient.getOrCreate(appContext)
            client.permissionController.getGrantedPermissions()
        }.getOrDefault(emptySet())
    }

    suspend fun syncFromHealthConnect(
        repository: CycleCareRepository,
        todayIso: String = CycleCalculator.todayIsoLocal(),
    ): HealthConnectSyncSummary {
        val availability = checkAvailability()
        if (availability != HealthConnectAvailability.Available || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return HealthConnectSyncSummary(
                availability = availability,
                errorMessage = "Health Connect is unavailable on this device.",
            )
        }
        return syncFromHealthConnectApi26(repository, todayIso)
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private suspend fun syncFromHealthConnectApi26(
        repository: CycleCareRepository,
        todayIso: String,
    ): HealthConnectSyncSummary {
        return try {
            val client = HealthConnectClient.getOrCreate(appContext)
            val granted = client.permissionController.getGrantedPermissions()
            if (granted.none { it in REQUIRED_PERMISSIONS }) {
                return HealthConnectSyncSummary(
                    availability = HealthConnectAvailability.Available,
                    grantedPermissions = granted,
                    errorMessage = "Grant at least one Health Connect permission before syncing.",
                )
            }

            val zone = ZoneId.systemDefault()
            val today = LocalDate.parse(todayIso)
            val startOfToday = today.atStartOfDay(zone).toInstant()
            val nowInstant = Instant.now()
            val thirtyDaysAgo = today.minusDays(30).atStartOfDay(zone).toInstant()

            var syncedSteps: Long? = null
            if (HealthPermission.getReadPermission(StepsRecord::class) in granted) {
                val agg = client.aggregate(
                    AggregateRequest(
                        metrics = setOf(StepsRecord.COUNT_TOTAL),
                        timeRangeFilter = TimeRangeFilter.between(startOfToday, nowInstant),
                    ),
                )
                syncedSteps = agg[StepsRecord.COUNT_TOTAL]
                if (syncedSteps != null && syncedSteps > 0L) {
                    val stepsInt = syncedSteps.coerceAtMost(100_000L).toInt()
                    repository.updateDailyHabit(todayIso) { current ->
                        current.copy(walkingSteps = maxOf(current.walkingSteps, stepsInt))
                    }
                }
            }

            var syncedRunMinutes = 0
            if (HealthPermission.getReadPermission(ExerciseSessionRecord::class) in granted) {
                val exercises = client.readRecords(
                    ReadRecordsRequest(
                        recordType = ExerciseSessionRecord::class,
                        timeRangeFilter = TimeRangeFilter.between(startOfToday, nowInstant),
                    ),
                ).records
                exercises
                    .filter {
                        it.exerciseType == ExerciseSessionRecord.EXERCISE_TYPE_RUNNING ||
                            it.exerciseType == ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL
                    }
                    .forEach { session ->
                        val minutes = ((session.endTime.epochSecond - session.startTime.epochSecond) / 60L)
                            .toInt()
                            .coerceAtLeast(1)
                        syncedRunMinutes += minutes
                    }
                if (syncedRunMinutes > 0) {
                    repository.updateDailyHabit(todayIso) { current ->
                        current.copy(runningMinutes = maxOf(current.runningMinutes, syncedRunMinutes.coerceAtMost(300)))
                    }
                }
            }

            var importedPeriods = 0
            if (HealthPermission.getReadPermission(MenstruationPeriodRecord::class) in granted) {
                val periodRecords = client.readRecords(
                    ReadRecordsRequest(
                        recordType = MenstruationPeriodRecord::class,
                        timeRangeFilter = TimeRangeFilter.between(
                            today.minusDays(180).atStartOfDay(zone).toInstant(),
                            nowInstant,
                        ),
                    ),
                ).records
                val existingPeriods = repository.getAllPeriodsOnce()
                periodRecords.forEach { hcRecord ->
                    val startIso = hcRecord.startTime.atZone(zone).toLocalDate()
                        .format(DateTimeFormatter.ISO_LOCAL_DATE)
                    val endIso = hcRecord.endTime.atZone(zone).toLocalDate()
                        .format(DateTimeFormatter.ISO_LOCAL_DATE)
                    val overlaps = CycleCalculator.hasPeriodOverlap(startIso, endIso, existingPeriods)
                    if (!overlaps) {
                        val res = repository.createOrUpdatePeriodEntry(
                            startDate = startIso,
                            endDate = endIso,
                            isOngoing = false,
                            initialFlow = FlowIntensity.MEDIUM,
                            notes = "Synced from Health Connect",
                        )
                        if (res is PersistenceResult.Success) {
                            importedPeriods += 1
                        }
                    }
                }
            }

            var importedBbt = 0
            if (HealthPermission.getReadPermission(BasalBodyTemperatureRecord::class) in granted) {
                val bbtRecords = client.readRecords(
                    ReadRecordsRequest(
                        recordType = BasalBodyTemperatureRecord::class,
                        timeRangeFilter = TimeRangeFilter.between(thirtyDaysAgo, nowInstant),
                    ),
                ).records
                val existingObsByDate = repository.lifeStageStore.getAllFertilityOnce().associateBy { it.date }
                bbtRecords.forEach { bbt ->
                    val dateIso = bbt.time.atZone(zone).toLocalDate().format(DateTimeFormatter.ISO_LOCAL_DATE)
                    val celsius = ((bbt.temperature.inCelsius * 100.0).roundToInt() / 100.0)
                    if (celsius in 35.0..41.0) {
                        val prev = existingObsByDate[dateIso]
                        val res = repository.lifeStageStore.saveFertilityObservation(
                            date = dateIso,
                            bbtCelsius = celsius,
                            cervicalMucus = prev?.cervicalMucus?.let {
                                runCatching { CervicalMucusType.valueOf(it) }.getOrNull()
                            } ?: CervicalMucusType.NONE,
                            lhTestResult = prev?.lhTestResult?.let {
                                runCatching { LhTestResult.valueOf(it) }.getOrNull()
                            } ?: LhTestResult.NOT_TESTED,
                            notes = prev?.notes ?: "BBT synced from Health Connect",
                        )
                        if (res is PersistenceResult.Success) {
                            importedBbt += 1
                        }
                    }
                }
            }

            HealthConnectSyncSummary(
                availability = HealthConnectAvailability.Available,
                grantedPermissions = granted,
                lastSyncedStepsToday = syncedSteps,
                lastSyncedRunningMinutesToday = if (syncedRunMinutes > 0) syncedRunMinutes else null,
                importedPeriodsCount = importedPeriods,
                importedBbtCount = importedBbt,
                statusMessage = "Health Connect sync finished: $importedPeriods new periods, $importedBbt BBT readings.",
            )
        } catch (e: Exception) {
            HealthConnectSyncSummary(
                availability = checkAvailability(),
                grantedPermissions = getGrantedPermissions(),
                errorMessage = e.localizedMessage ?: "Health Connect read failed.",
            )
        }
    }

    suspend fun exportPeriodsToHealthConnect(
        periods: List<PeriodEntryEntity>,
    ): HealthConnectSyncSummary {
        val availability = checkAvailability()
        if (availability != HealthConnectAvailability.Available || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return HealthConnectSyncSummary(
                availability = availability,
                errorMessage = "Health Connect is unavailable on this device.",
            )
        }
        return exportPeriodsApi26(periods)
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private suspend fun exportPeriodsApi26(
        periods: List<PeriodEntryEntity>,
    ): HealthConnectSyncSummary {
        return try {
            val client = HealthConnectClient.getOrCreate(appContext)
            val granted = client.permissionController.getGrantedPermissions()
            if (HealthPermission.getWritePermission(MenstruationPeriodRecord::class) !in granted) {
                return HealthConnectSyncSummary(
                    availability = HealthConnectAvailability.Available,
                    grantedPermissions = granted,
                    errorMessage = "Grant Health Connect write permission for Menstruation periods first.",
                )
            }

            val zone = ZoneId.systemDefault()
            val records = periods.mapNotNull { entry ->
                val startDate = runCatching { LocalDate.parse(entry.startDate) }.getOrNull() ?: return@mapNotNull null
                val endDate = entry.endDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: startDate
                val startTime = startDate.atStartOfDay(zone).toInstant()
                val endTime = endDate.plusDays(1).atStartOfDay(zone).toInstant()
                val offset: ZoneOffset = zone.rules.getOffset(startTime)
                MenstruationPeriodRecord(
                    startTime = startTime,
                    startZoneOffset = offset,
                    endTime = endTime,
                    endZoneOffset = offset,
                    metadata = Metadata.manualEntry(clientRecordId = "cyclecare_period_${entry.id}"),
                )
            }
            if (records.isEmpty()) {
                return HealthConnectSyncSummary(
                    availability = HealthConnectAvailability.Available,
                    grantedPermissions = granted,
                    statusMessage = "No completed or ongoing period entries available to export.",
                )
            }
            client.insertRecords(records)
            HealthConnectSyncSummary(
                availability = HealthConnectAvailability.Available,
                grantedPermissions = granted,
                exportedPeriodsCount = records.size,
                statusMessage = "Exported ${records.size} period entries to Health Connect.",
            )
        } catch (e: Exception) {
            HealthConnectSyncSummary(
                availability = checkAvailability(),
                grantedPermissions = getGrantedPermissions(),
                errorMessage = e.localizedMessage ?: "Health Connect export failed.",
            )
        }
    }

    companion object {
        val REQUIRED_PERMISSIONS: Set<String> = setOf(
            HealthPermission.getReadPermission(MenstruationPeriodRecord::class),
            HealthPermission.getWritePermission(MenstruationPeriodRecord::class),
            HealthPermission.getReadPermission(StepsRecord::class),
            HealthPermission.getReadPermission(ExerciseSessionRecord::class),
            HealthPermission.getReadPermission(BasalBodyTemperatureRecord::class),
        )

        fun createPermissionsLauncherContract() =
            PermissionController.createRequestPermissionResultContract()
    }
}
