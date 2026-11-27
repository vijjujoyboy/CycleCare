package com.example.infrastructure.security

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.application.CycleCareUiState
import com.example.domain.CycleCalculator
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class PartnerSnapshotOptions(
    val includeCycleSummary: Boolean = true,
    val includeSymptomsSummary: Boolean = false,
    val includeFertilityObservations: Boolean = false,
    val includePregnancyMilestones: Boolean = false,
) {
    val hasAnySelected: Boolean
        get() = includeCycleSummary ||
            includeSymptomsSummary ||
            includeFertilityObservations ||
            includePregnancyMilestones
}

object PartnerSnapshotSharer {
    private const val SHARED_DIR_NAME = "shared_snapshots"

    fun buildSnapshotJson(
        uiState: CycleCareUiState,
        options: PartnerSnapshotOptions,
        todayIso: String = CycleCalculator.todayIsoLocal(),
    ): String {
        val root = JSONObject()
        root.put("app", "CycleCare")
        root.put("snapshotType", "encrypted_partner_caregiver_snapshot_v1")
        root.put("generatedDate", todayIso)
        root.put("trackingMode", uiState.trackingMode.name)
        root.put("cloudSyncActive", false)
        root.put(
            "safetyNotice",
            "Informational snapshot shared by the CycleCare user. Not medical advice and never indicates safe days for contraception.",
        )

        if (options.includeCycleSummary) {
            val summary = uiState.cycleSummary
            root.put(
                "cycleSummary",
                JSONObject().apply {
                    put("currentCycleDay", summary.currentCycleDay ?: JSONObject.NULL)
                    put("currentPhase", summary.currentPhase.name)
                    put("averageCycleLengthDays", summary.averageCycleLengthDays ?: JSONObject.NULL)
                    val windowLabel = when {
                        summary.prediction.predictedPeriodEarliest != null &&
                            summary.prediction.predictedPeriodLatest != null ->
                            "${summary.prediction.predictedPeriodEarliest} to ${summary.prediction.predictedPeriodLatest}"
                        summary.prediction.predictedPeriodStart != null ->
                            summary.prediction.predictedPeriodStart
                        else -> null
                    }
                    put("nextExpectedPeriodWindow", windowLabel ?: JSONObject.NULL)
                    put("recentPeriodCount", uiState.periods.size)
                },
            )
            val periodsArr = JSONArray()
            uiState.periods.take(6).forEach { entry ->
                periodsArr.put(
                    JSONObject().apply {
                        put("startDate", entry.startDate)
                        put("endDate", entry.endDate ?: JSONObject.NULL)
                        put("status", entry.status)
                    },
                )
            }
            root.put("recentPeriods", periodsArr)
        }

        if (options.includeSymptomsSummary) {
            val symptomsArr = JSONArray()
            uiState.symptoms.take(20).forEach { sym ->
                symptomsArr.put(
                    JSONObject().apply {
                        put("date", sym.date)
                        put("symptomCode", sym.symptomCode)
                        put("severity", sym.severity ?: JSONObject.NULL)
                    },
                )
            }
            root.put("recentSymptoms", symptomsArr)
        }

        if (options.includeFertilityObservations) {
            val fertilityArr = JSONArray()
            uiState.fertilityObservations.take(30).forEach { obs ->
                fertilityArr.put(
                    JSONObject().apply {
                        put("date", obs.date)
                        put("bbtCelsius", obs.bbtCelsius ?: JSONObject.NULL)
                        put("cervicalMucus", obs.cervicalMucus)
                        put("lhTestResult", obs.lhTestResult)
                    },
                )
            }
            root.put("fertilityObservations", fertilityArr)
        }

        if (options.includePregnancyMilestones) {
            val pregObj = JSONObject().apply {
                put("lmpDate", uiState.pregnancyLmpDate ?: JSONObject.NULL)
                put("dueDate", uiState.pregnancyDueDate ?: JSONObject.NULL)
                put("milestoneWeek", uiState.pregnancyMilestone?.gestationalWeeks ?: JSONObject.NULL)
                put("trimester", uiState.pregnancyMilestone?.trimester ?: JSONObject.NULL)
            }
            root.put("pregnancySummary", pregObj)
        }

        return root.toString(2)
    }

    fun createEncryptedSnapshotShareIntent(
        context: Context,
        uiState: CycleCareUiState,
        options: PartnerSnapshotOptions,
        passphrase: String,
        todayIso: String = CycleCalculator.todayIsoLocal(),
    ): Intent {
        require(options.hasAnySelected) { "Select at least one section to share." }
        require(passphrase.length >= 6) { "Enter a passphrase of at least 6 characters." }

        val json = buildSnapshotJson(uiState = uiState, options = options, todayIso = todayIso)
        val encryptedEnvelope = BackupCrypto.encrypt(json, passphrase)

        val dir = File(context.cacheDir, SHARED_DIR_NAME).apply { mkdirs() }
        dir.listFiles()?.forEach { old -> runCatching { old.delete() } }
        val file = File(dir, "cyclecare-caregiver-snapshot-$todayIso.ccbak")
        file.writeText(encryptedEnvelope, Charsets.UTF_8)

        val authority = "${context.packageName}.fileprovider"
        val contentUri = FileProvider.getUriForFile(context, authority, file)

        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, contentUri)
            putExtra(
                Intent.EXTRA_SUBJECT,
                "CycleCare encrypted snapshot ($todayIso)",
            )
            putExtra(
                Intent.EXTRA_TEXT,
                "Encrypted CycleCare snapshot (.ccbak). Open using the CycleCare passphrase shared separately.",
            )
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(sendIntent, "Share encrypted CycleCare snapshot")
    }

    fun clearCachedSnapshots(context: Context) {
        val dir = File(context.applicationContext.cacheDir, SHARED_DIR_NAME)
        if (dir.exists()) {
            dir.listFiles()?.forEach { file -> runCatching { file.delete() } }
        }
    }
}
