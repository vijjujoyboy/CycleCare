package com.example.domain

import com.example.domain.model.CycleRegularity
import com.example.domain.model.FlowIntensity
import com.example.domain.model.SymptomCategory
import com.example.infrastructure.database.PainLogEntity
import com.example.infrastructure.database.PeriodDayLogEntity
import com.example.infrastructure.database.PeriodEntryEntity
import com.example.infrastructure.database.SymptomLogEntity
import com.example.infrastructure.ml.CycleMlPredictor
import com.example.infrastructure.ml.CycleMlRawPrediction
import com.example.infrastructure.ml.CycleTfliteFeatures
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sqrt

enum class PredictionConfidence(val label: String) {
    LOW("Low confidence"),
    MODERATE("Moderate confidence"),
    HIGHER("Higher confidence"),
}

enum class FertileWindowAlertStatus(val badgeLabel: String) {
    PEAK_OVULATION("Peak window today"),
    ACTIVE("Fertile window active"),
    APPROACHING("Fertile window soon"),
    UPCOMING("Upcoming fertile window"),
    NONE("No window yet"),
}

data class FertileWindowAlert(
    val status: FertileWindowAlertStatus = FertileWindowAlertStatus.NONE,
    val title: String = "",
    val body: String = "",
    val daysUntilStart: Int? = null,
    val windowStartIso: String? = null,
    val windowEndIso: String? = null,
    val ovulationIso: String? = null,
    val isActionableAlert: Boolean = false,
)

data class CyclePredictionResult(
    val algorithmVersion: String = "ml-ewma-bayes-v2",
    val regularityProfile: CycleRegularity = CycleRegularity.NOT_SURE,
    val predictedCycleLengthDays: Int? = null,
    val predictedPeriodStart: String? = null,
    val predictedPeriodEarliest: String? = null,
    val predictedPeriodLatest: String? = null,
    val expectedPeriodDurationDays: Int = 5,
    val uncertaintyDays: Int = 0,
    val daysUntilNextPeriod: Int? = null,
    val estimatedOvulationDate: String? = null,
    val fertileWindowStart: String? = null,
    val fertileWindowEnd: String? = null,
    val predictedPeriodDates: Set<Long> = emptySet(),
    val fertileWindowDates: Set<Long> = emptySet(),
    val confidence: PredictionConfidence = PredictionConfidence.LOW,
    val cyclesAnalyzed: Int = 0,
    val symptomSignalsUsed: Int = 0,
    val isDelayedOrOverdue: Boolean = false,
    val explanationSummary: String = "Log at least one period start date to generate local predictions.",
    val mlBacked: Boolean = false,
    val mlModelVersion: String? = null,
    val mlDatasetAttribution: String? = null,
    val mlValidationMaeDays: Float? = null,
    val mlBackendLabel: String? = null,
    val mlPredictedCycleDays: Float? = null,
    val mlPredictedOvulationDay: Float? = null,
    val mlPredictedFertileStartDay: Float? = null,
    val mlPredictedFertileDurationDays: Float? = null,
    val fertileWindowAlert: FertileWindowAlert = FertileWindowAlert(),
)

/**
 * On-device adaptive TensorFlow Lite + statistical cycle prediction engine.
 *
 * Combines:
 * 1. Physiological cycle interval extraction (15..120 days for PCOD/PCOS and irregular profiles).
 * 2. Trained TensorFlow Lite neural network (`cycle_predictor.tflite` trained on Marquette University's
 *    real FedCycleData071012 clinical dataset) for personalized cycle length, ovulation day, and fertile window estimation.
 * 3. Robust MAD-damped Huber weighting + Exponentially Weighted Moving Average (EWMA) + Bayesian shrinkage.
 * 4. Current-cycle symptom/pain feature matching against historical pre-menstrual patterns.
 * 5. Variability-aware prediction intervals (+/- days) and proactive fertile window alerts.
 *
 * All computation runs 100% locally on-device. Never claims medical diagnosis or contraception reliability.
 */
object CyclePredictionEngine {

    private val defaultPmsSymptoms = setOf(
        SymptomCategory.CRAMPS.name,
        SymptomCategory.BLOATING.name,
        SymptomCategory.BACK_PAIN.name,
        SymptomCategory.BREAST_TENDERNESS.name,
        SymptomCategory.MOOD.name,
        SymptomCategory.IRRITABILITY.name,
    )

    fun predict(
        periods: List<PeriodEntryEntity>,
        symptoms: List<SymptomLogEntity> = emptyList(),
        painLogs: List<PainLogEntity> = emptyList(),
        dayLogs: List<PeriodDayLogEntity> = emptyList(),
        todayIso: String,
        typicalCycleLengthFallback: Int? = null,
        typicalPeriodDurationFallback: Int? = null,
        regularity: CycleRegularity = CycleRegularity.NOT_SURE,
        mlPredictor: CycleMlPredictor? = null,
    ): CyclePredictionResult {
        val sortedPeriods = periods
            .filter { CycleCalculator.isValidIsoDate(it.startDate) }
            .sortedBy { it.startDate }

        if (sortedPeriods.isEmpty()) {
            return CyclePredictionResult(
                regularityProfile = regularity,
                predictedCycleLengthDays = typicalCycleLengthFallback?.coerceIn(21, 90),
                expectedPeriodDurationDays = (typicalPeriodDurationFallback ?: 5).coerceIn(2, 10),
                confidence = PredictionConfidence.LOW,
                mlModelVersion = mlPredictor?.metadata()?.modelVersion,
                mlDatasetAttribution = mlPredictor?.metadata()?.let {
                    "${it.datasetName} (${it.totalCyclesInDataset} cycles)"
                },
                mlValidationMaeDays = mlPredictor?.metadata()?.cycleLengthMaeDays,
                explanationSummary = "Log at least one period start date so the local TensorFlow Lite model can learn from your history.",
            )
        }

        val todayEpoch = CycleCalculator.toEpochDay(todayIso) ?: return CyclePredictionResult(
            regularityProfile = regularity,
        )
        val latestPeriod = sortedPeriods.last()
        val latestStartEpoch = CycleCalculator.toEpochDay(latestPeriod.startDate) ?: return CyclePredictionResult(
            regularityProfile = regularity,
        )

        val isVariableProfile = regularity == CycleRegularity.IRREGULAR || regularity == CycleRegularity.PCOS_PCOD
        val maxValidCycleSpan = if (isVariableProfile) 120 else 90

        // 1. Extract valid consecutive cycle lengths
        val rawCycleLengths = mutableListOf<Int>()
        for (i in 0 until sortedPeriods.lastIndex) {
            val diff = CycleCalculator.daysBetween(sortedPeriods[i].startDate, sortedPeriods[i + 1].startDate)
            if (diff != null && diff in 15..maxValidCycleSpan) {
                rawCycleLengths += diff
            }
        }

        // 2. Expected period duration (from completed Room periods + day logs, or profile fallback)
        val completedDurations = sortedPeriods.mapNotNull { entry ->
            if (entry.status != "completed" || entry.endDate.isNullOrBlank()) return@mapNotNull null
            val dur = CycleCalculator.daysBetween(entry.startDate, entry.endDate)?.plus(1)
            if (dur != null && dur in 1..15) dur else null
        }
        val expectedDuration = when {
            completedDurations.isNotEmpty() -> {
                val weights = completedDurations.indices.map { idx -> exp(0.35 * (idx - completedDurations.lastIndex)) }
                val weightedAvg = completedDurations.zip(weights).sumOf { (d, w) -> d * w } / weights.sum()
                weightedAvg.roundToInt().coerceIn(2, 10)
            }
            else -> (typicalPeriodDurationFallback ?: 5).coerceIn(2, 10)
        }

        // 3. Regularity-aware Bayesian prior
        val priorCycleLength = typicalCycleLengthFallback?.coerceIn(21, 90) ?: when (regularity) {
            CycleRegularity.PCOS_PCOD -> 36
            CycleRegularity.IRREGULAR -> 32
            CycleRegularity.REGULAR -> 28
            CycleRegularity.NOT_SURE -> 28
        }

        // 4. Adaptive EWMA + Huber outlier damping + damped linear drift + Bayesian shrinkage
        val n = rawCycleLengths.size
        val decayRate = if (isVariableProfile) 0.48 else 0.35

        val (estimatedCycleFloat, empiricalStdDev) = if (n == 0) {
            priorCycleLength.toDouble() to when (regularity) {
                CycleRegularity.PCOS_PCOD -> 8.0
                CycleRegularity.IRREGULAR -> 6.0
                CycleRegularity.NOT_SURE -> 4.0
                CycleRegularity.REGULAR -> 3.0
            }
        } else {
            val sortedVals = rawCycleLengths.sorted()
            val median = if (n % 2 == 1) {
                sortedVals[n / 2].toDouble()
            } else {
                (sortedVals[n / 2 - 1] + sortedVals[n / 2]) / 2.0
            }
            val absDevs = rawCycleLengths.map { abs(it - median) }.sorted()
            val mad = if (n % 2 == 1) {
                absDevs[n / 2]
            } else {
                (absDevs[n / 2 - 1] + absDevs[n / 2]) / 2.0
            }
            val scale = maxOf(mad, 3.0)

            val weights = rawCycleLengths.mapIndexed { idx, value ->
                val recencyWeight = exp(decayRate * (idx - (n - 1)))
                val deviation = abs(value - median)
                val huberFactor = if (deviation > 2.2 * scale) (2.2 * scale) / deviation else 1.0
                recencyWeight * huberFactor
            }
            val weightSum = weights.sum().coerceAtLeast(1e-6)
            val ewmaMean = rawCycleLengths.zip(weights).sumOf { (v, w) -> v * w } / weightSum

            // Weighted linear trend when >= 3 cycles exist
            val dampedSlope = if (n >= 3) {
                val meanX = (0 until n).zip(weights).sumOf { (x, w) -> x * w } / weightSum
                val num = (0 until n).sumOf { idx -> weights[idx] * (idx - meanX) * (rawCycleLengths[idx] - ewmaMean) }
                val den = (0 until n).sumOf { idx -> weights[idx] * (idx - meanX) * (idx - meanX) }
                val rawSlope = if (den > 1e-6) num / den else 0.0
                rawSlope.coerceIn(-1.5, 1.5) * 0.30
            } else {
                0.0
            }

            // Bayesian shrinkage toward prior (stronger when history is sparse or PCOS/irregular)
            val priorWeight = when {
                n == 1 && isVariableProfile -> 1.8
                n == 1 -> 1.0
                n == 2 && isVariableProfile -> 0.9
                n == 2 -> 0.5
                else -> 0.2
            }
            val shrunkMean = (weightSum * (ewmaMean + dampedSlope) + priorWeight * priorCycleLength) /
                (weightSum + priorWeight)

            val variance = rawCycleLengths.zip(weights).sumOf { (v, w) ->
                val d = v - ewmaMean
                w * d * d
            } / weightSum
            shrunkMean to sqrt(variance)
        }

        // 4b. TensorFlow Lite neural network inference on cycle history features
        val mlPrediction: CycleMlRawPrediction? = mlPredictor?.let { predictor ->
            val features = buildMlFeatures(
                rawCycleLengths = rawCycleLengths,
                priorCycleLength = priorCycleLength,
                expectedDuration = expectedDuration,
                empiricalStdDev = empiricalStdDev,
                dayLogs = dayLogs,
                regularity = regularity,
            )
            predictor.predict(features)
        }

        val blendedCycleDouble = if (mlPrediction != null) {
            val mlCycle = mlPrediction.predictedCycleLengthDays.toDouble().coerceIn(18.0, 56.0)
            when {
                // Honor explicit custom initial cycle length before 2 periods (1 interval) are logged
                n == 0 && typicalCycleLengthFallback != null ->
                    estimatedCycleFloat
                // FedCycleData covers 21..51d; let statistical Huber model dominate extreme PCOS >50d outliers
                isVariableProfile && estimatedCycleFloat > 46.0 ->
                    0.80 * estimatedCycleFloat + 0.20 * mlCycle
                n >= 2 ->
                    0.50 * mlCycle + 0.50 * estimatedCycleFloat
                n == 1 ->
                    0.45 * mlCycle + 0.55 * estimatedCycleFloat
                else ->
                    0.35 * mlCycle + 0.65 * estimatedCycleFloat
            }
        } else {
            estimatedCycleFloat
        }

        var predictedCycleDays = blendedCycleDouble.roundToInt().coerceIn(18, maxValidCycleSpan)

        // 5. Learn personal pre-menstrual symptom signature from Room history & check active cycle
        val historicalPrePeriodCodes = HashSet<String>()
        val priorStartEpochs = sortedPeriods.mapNotNull { CycleCalculator.toEpochDay(it.startDate) }
        symptoms.forEach { sym ->
            val symEp = CycleCalculator.toEpochDay(sym.date) ?: return@forEach
            val matchesPreWindow = priorStartEpochs.any { startEp -> symEp in (startEp - 5)..(startEp - 1) }
            if (matchesPreWindow) {
                historicalPrePeriodCodes += sym.symptomCode
            }
        }
        val activeSignalVocabulary = if (historicalPrePeriodCodes.isNotEmpty()) {
            historicalPrePeriodCodes
        } else {
            defaultPmsSymptoms
        }

        val currentCycleSymptoms = symptoms.filter { sym ->
            val ep = CycleCalculator.toEpochDay(sym.date) ?: return@filter false
            ep >= latestStartEpoch && ep in (todayEpoch - 4)..todayEpoch
        }
        val currentCyclePain = painLogs.filter { pain ->
            val ep = CycleCalculator.toEpochDay(pain.date) ?: return@filter false
            ep >= latestStartEpoch && ep in (todayEpoch - 4)..todayEpoch && pain.intensity >= 5
        }
        val matchingSignals = currentCycleSymptoms.count { sym ->
            sym.symptomCode in activeSignalVocabulary && (sym.severity ?: 5) >= 4
        } + currentCyclePain.size

        // Subtle symptom-feature adjustment only when user is already near expected late-luteal window
        val isLikelyActiveMenses = latestPeriod.status == "ongoing" && (todayEpoch - latestStartEpoch) in 0L..14L
        val rawPredictedEpoch = latestStartEpoch + predictedCycleDays
        val daysToRawPrediction = (rawPredictedEpoch - todayEpoch).toInt()
        var symptomAdjustmentNote: String? = null
        if (matchingSignals > 0 && daysToRawPrediction in 2..7 && !isLikelyActiveMenses) {
            val nudge = if (matchingSignals >= 2) 2 else 1
            predictedCycleDays = (predictedCycleDays - nudge).coerceAtLeast((todayEpoch - latestStartEpoch).toInt() + 1)
            symptomAdjustmentNote = "recent pre-period symptom signals ($matchingSignals)"
        }

        // 6. Compute uncertainty margin (+/- days), expanding for PCOD/PCOS & irregular cycles
        val spread = if (rawCycleLengths.size >= 2) {
            (rawCycleLengths.max() - rawCycleLengths.min())
        } else {
            0
        }
        val baseUncertainty = when (regularity) {
            CycleRegularity.PCOS_PCOD -> maxOf(5, (empiricalStdDev * 1.15).roundToInt()).coerceIn(5, 11)
            CycleRegularity.IRREGULAR -> maxOf(4, (empiricalStdDev * 1.1).roundToInt()).coerceIn(4, 9)
            CycleRegularity.NOT_SURE -> maxOf(3, empiricalStdDev.roundToInt()).coerceIn(3, 7)
            CycleRegularity.REGULAR -> maxOf(2, empiricalStdDev.roundToInt()).coerceIn(2, 6)
        }
        var uncertaintyDays = if (n < 2) maxOf(baseUncertainty, if (isVariableProfile) 6 else 3) else baseUncertainty

        // 7. Handle delayed / overdue cycles gracefully (very common in PCOD/PCOS & irregular profiles)
        var predictedStartEpoch = latestStartEpoch + predictedCycleDays
        var isDelayed = false
        if (predictedStartEpoch < todayEpoch && !isLikelyActiveMenses) {
            isDelayed = true
            val overdueBy = (todayEpoch - predictedStartEpoch).toInt()
            uncertaintyDays = (uncertaintyDays + (overdueBy / 3).coerceAtMost(4)).coerceAtMost(12)
            // Adaptive forward horizon instead of showing stale past dates as future expectations
            predictedStartEpoch = todayEpoch + 2
        }

        val rawLatestEpoch = predictedStartEpoch + uncertaintyDays
        val rawEarliestEpoch = maxOf(todayEpoch, predictedStartEpoch - uncertaintyDays)
        val earliestEpoch = minOf(rawEarliestEpoch, rawLatestEpoch)
        val latestEpoch = maxOf(earliestEpoch, rawLatestEpoch)

        val predictedStartIso = CycleCalculator.fromEpochDay(predictedStartEpoch)
        val earliestIso = CycleCalculator.fromEpochDay(earliestEpoch)
        val latestIso = CycleCalculator.fromEpochDay(latestEpoch)
        val daysUntil = (predictedStartEpoch - todayEpoch).toInt()

        // 8. Personalized ovulation & fertile window (informed by TensorFlow Lite outputs + cycle variability)
        val effectiveCycleLen = (predictedStartEpoch - latestStartEpoch).toInt().coerceAtLeast(18)
        val statOvulationOffset = (effectiveCycleLen - 14).coerceAtLeast(7)
        val ovulationOffset = if (mlPrediction != null && !isDelayed) {
            val mlOvOffset = mlPrediction.predictedOvulationDay.roundToInt()
                .coerceIn(7, (effectiveCycleLen - 8).coerceAtLeast(8))
            if (isVariableProfile && effectiveCycleLen > 45) {
                statOvulationOffset
            } else {
                ((0.60 * mlOvOffset) + (0.40 * statOvulationOffset)).roundToInt()
                    .coerceIn(7, (effectiveCycleLen - 7).coerceAtLeast(8))
            }
        } else {
            statOvulationOffset
        }
        val ovulationEpoch = latestStartEpoch + ovulationOffset
        val ovulationIso = CycleCalculator.fromEpochDay(ovulationEpoch)

        val preExpand = if (isVariableProfile) (uncertaintyDays / 2).coerceIn(2, 4) else (uncertaintyDays / 3).coerceIn(0, 2)
        val postExpand = if (isVariableProfile) (uncertaintyDays / 3).coerceIn(1, 3) else 1

        val baseFertileStartEpoch = if (mlPrediction != null && !isDelayed && !(isVariableProfile && effectiveCycleLen > 45)) {
            val mlFertileStart = mlPrediction.predictedFertileStartDay.roundToInt()
                .coerceIn(5, (ovulationOffset - 2).coerceAtLeast(5))
            latestStartEpoch + mlFertileStart - (if (isVariableProfile) preExpand else 0)
        } else {
            ovulationEpoch - (4 + preExpand)
        }
        val fertileStartEpoch = maxOf(latestStartEpoch + 5, minOf(baseFertileStartEpoch, ovulationEpoch - 3))

        val baseFertileEndEpoch = if (mlPrediction != null && !isDelayed && !(isVariableProfile && effectiveCycleLen > 45)) {
            val mlDuration = mlPrediction.predictedFertileDurationDays.roundToInt().coerceIn(5, 12)
            maxOf(ovulationEpoch + 1, fertileStartEpoch + mlDuration - 1 + (if (isVariableProfile) postExpand else 0))
        } else {
            ovulationEpoch + (1 + postExpand)
        }
        val rawFertileEndEpoch = maxOf(fertileStartEpoch + 4, minOf(baseFertileEndEpoch, predictedStartEpoch - 3))
        val safeFertileStartEpoch = minOf(fertileStartEpoch, rawFertileEndEpoch)
        val safeFertileEndEpoch = maxOf(fertileStartEpoch, rawFertileEndEpoch)

        val fertileStartIso = CycleCalculator.fromEpochDay(safeFertileStartEpoch)
        val fertileEndIso = CycleCalculator.fromEpochDay(safeFertileEndEpoch)

        // Exclude actual logged period epochs from predicted/fertile sets
        val loggedPeriodEpochs = HashSet<Long>()
        sortedPeriods.forEach { p ->
            val s = CycleCalculator.toEpochDay(p.startDate) ?: return@forEach
            val e = p.endDate?.let { CycleCalculator.toEpochDay(it) } ?: s
            for (ep in s..e) loggedPeriodEpochs += ep
        }
        dayLogs.forEach { dl ->
            CycleCalculator.toEpochDay(dl.date)?.let { loggedPeriodEpochs += it }
        }

        val predictedPeriodSet = (predictedStartEpoch until (predictedStartEpoch + expectedDuration))
            .filter { it !in loggedPeriodEpochs }
            .toSet()
        val fertileSet = (safeFertileStartEpoch..safeFertileEndEpoch)
            .filter { it !in loggedPeriodEpochs && it !in predictedPeriodSet }
            .toSet()

        // 9. Confidence classification
        val confidence = when {
            isDelayed || n == 0 -> PredictionConfidence.LOW
            regularity == CycleRegularity.PCOS_PCOD -> {
                if (n >= 4 && spread <= 10) PredictionConfidence.MODERATE else PredictionConfidence.LOW
            }
            regularity == CycleRegularity.IRREGULAR -> {
                if (n >= 4 && spread <= 8) PredictionConfidence.MODERATE else PredictionConfidence.LOW
            }
            n >= 3 && spread <= 4 -> PredictionConfidence.HIGHER
            n >= 2 && spread <= 8 -> PredictionConfidence.MODERATE
            else -> PredictionConfidence.LOW
        }

        val cycleSourceLabel = if (n == 0) {
            "1 period + ${regularity.label} prior (${priorCycleLength}d)"
        } else {
            "$n cycle${if (n == 1) "" else "s"} (${regularity.label})"
        }
        val explanationParts = mutableListOf<String>()
        if (mlPrediction != null) {
            explanationParts += "TFLite model (${mlPrediction.metadata.trainingSamples} clinical samples) + $cycleSourceLabel"
        } else {
            explanationParts += "Model analyzed $cycleSourceLabel"
        }
        if (isVariableProfile) {
            explanationParts += "wider ±${uncertaintyDays}d window for variability"
        } else {
            explanationParts += "±${uncertaintyDays}d range"
        }
        if (symptomAdjustmentNote != null) {
            explanationParts += symptomAdjustmentNote
        }
        if (isDelayed) {
            explanationParts += "cycle is currently past baseline and shifted forward"
        }

        val fertileWindowAlert = buildFertileWindowAlert(
            todayEpoch = todayEpoch,
            fertileStartEpoch = safeFertileStartEpoch,
            fertileEndEpoch = safeFertileEndEpoch,
            ovulationEpoch = ovulationEpoch,
            fertileStartIso = fertileStartIso,
            fertileEndIso = fertileEndIso,
            ovulationIso = ovulationIso,
            mlBacked = mlPrediction != null,
        )

        return CyclePredictionResult(
            algorithmVersion = mlPrediction?.metadata?.modelVersion ?: "ml-ewma-bayes-v2",
            regularityProfile = regularity,
            predictedCycleLengthDays = predictedCycleDays,
            predictedPeriodStart = predictedStartIso,
            predictedPeriodEarliest = earliestIso,
            predictedPeriodLatest = latestIso,
            expectedPeriodDurationDays = expectedDuration,
            uncertaintyDays = uncertaintyDays,
            daysUntilNextPeriod = daysUntil,
            estimatedOvulationDate = ovulationIso,
            fertileWindowStart = fertileStartIso,
            fertileWindowEnd = fertileEndIso,
            predictedPeriodDates = predictedPeriodSet,
            fertileWindowDates = fertileSet,
            confidence = confidence,
            cyclesAnalyzed = n,
            symptomSignalsUsed = matchingSignals,
            isDelayedOrOverdue = isDelayed,
            explanationSummary = explanationParts.joinToString(" · ") + ".",
            mlBacked = mlPrediction != null,
            mlModelVersion = mlPrediction?.metadata?.modelVersion,
            mlDatasetAttribution = mlPrediction?.metadata?.let {
                "${it.datasetName} (${it.totalCyclesInDataset} cycles)"
            },
            mlValidationMaeDays = mlPrediction?.metadata?.cycleLengthMaeDays,
            mlBackendLabel = mlPrediction?.executionBackend,
            mlPredictedCycleDays = mlPrediction?.predictedCycleLengthDays,
            mlPredictedOvulationDay = mlPrediction?.predictedOvulationDay,
            mlPredictedFertileStartDay = mlPrediction?.predictedFertileStartDay,
            mlPredictedFertileDurationDays = mlPrediction?.predictedFertileDurationDays,
            fertileWindowAlert = fertileWindowAlert,
        )
    }

    private fun buildMlFeatures(
        rawCycleLengths: List<Int>,
        priorCycleLength: Int,
        expectedDuration: Int,
        empiricalStdDev: Double,
        dayLogs: List<PeriodDayLogEntity>,
        regularity: CycleRegularity,
    ): CycleTfliteFeatures {
        val prev1 = (rawCycleLengths.lastOrNull() ?: priorCycleLength).toFloat()
        val prev2 = if (rawCycleLengths.size >= 2) rawCycleLengths[rawCycleLengths.lastIndex - 1].toFloat() else prev1
        val rollMean = if (rawCycleLengths.isNotEmpty()) {
            rawCycleLengths.average().toFloat()
        } else {
            priorCycleLength.toFloat()
        }
        val prev3 = if (rawCycleLengths.size >= 3) {
            rawCycleLengths[rawCycleLengths.lastIndex - 2].toFloat()
        } else {
            rollMean
        }
        val rollStd = if (rawCycleLengths.size >= 2) {
            empiricalStdDev.toFloat()
        } else {
            when (regularity) {
                CycleRegularity.PCOS_PCOD -> 6.0f
                CycleRegularity.IRREGULAR -> 4.5f
                else -> 2.8f
            }
        }
        val recentDelta = prev1 - prev2
        val bleedingScore = if (dayLogs.isNotEmpty()) {
            dayLogs.takeLast(12).map { log ->
                when (log.flow.uppercase()) {
                    FlowIntensity.SPOTTING.name -> 1.0f
                    FlowIntensity.LIGHT.name -> 1.5f
                    FlowIntensity.MEDIUM.name -> 2.0f
                    FlowIntensity.HEAVY.name -> 3.0f
                    else -> 2.0f
                }
            }.average().toFloat()
        } else {
            1.9f
        }
        val histNorm = (rawCycleLengths.size.coerceIn(0, 8) / 8.0f)
        return CycleTfliteFeatures(
            prev1CycleLen = prev1,
            prev2CycleLen = prev2,
            prev3CycleLen = prev3,
            rollingMeanCycleLen = rollMean,
            rollingStdCycleLen = rollStd,
            recentDelta = recentDelta,
            prevMensesLen = expectedDuration.toFloat(),
            meanBleedingScore = bleedingScore,
            historyCountNorm = histNorm,
            priorLutealLen = 13.3f,
        )
    }

    private fun buildFertileWindowAlert(
        todayEpoch: Long,
        fertileStartEpoch: Long,
        fertileEndEpoch: Long,
        ovulationEpoch: Long,
        fertileStartIso: String,
        fertileEndIso: String,
        ovulationIso: String,
        mlBacked: Boolean,
    ): FertileWindowAlert {
        val modelTag = if (mlBacked) "TensorFlow Lite" else "cycle history"
        val daysUntilStart = (fertileStartEpoch - todayEpoch).toInt()
        val totalWindowDays = (fertileEndEpoch - fertileStartEpoch + 1).toInt().coerceAtLeast(1)
        val dayInWindow = (todayEpoch - fertileStartEpoch + 1).toInt()

        return when {
            todayEpoch in fertileStartEpoch..fertileEndEpoch && abs(todayEpoch - ovulationEpoch) <= 1 -> {
                FertileWindowAlert(
                    status = FertileWindowAlertStatus.PEAK_OVULATION,
                    title = "Peak fertile window around $ovulationIso",
                    body = "Your $modelTag prediction places estimated ovulation near $ovulationIso within $fertileStartIso – $fertileEndIso. Informational estimate only — never rely on it for contraception.",
                    daysUntilStart = 0,
                    windowStartIso = fertileStartIso,
                    windowEndIso = fertileEndIso,
                    ovulationIso = ovulationIso,
                    isActionableAlert = true,
                )
            }
            todayEpoch in fertileStartEpoch..fertileEndEpoch -> {
                FertileWindowAlert(
                    status = FertileWindowAlertStatus.ACTIVE,
                    title = "Fertile window active (Day $dayInWindow of $totalWindowDays)",
                    body = "Estimated fertile window runs $fertileStartIso – $fertileEndIso with ovulation near $ovulationIso ($modelTag). Informational estimate only.",
                    daysUntilStart = 0,
                    windowStartIso = fertileStartIso,
                    windowEndIso = fertileEndIso,
                    ovulationIso = ovulationIso,
                    isActionableAlert = true,
                )
            }
            daysUntilStart in 1..4 -> {
                val leadText = if (daysUntilStart == 1) "tomorrow" else "in $daysUntilStart days"
                FertileWindowAlert(
                    status = FertileWindowAlertStatus.APPROACHING,
                    title = "Fertile window starts $leadText ($fertileStartIso)",
                    body = "Your $modelTag model estimates fertile days $fertileStartIso – $fertileEndIso (ovulation near $ovulationIso). Educational estimate only.",
                    daysUntilStart = daysUntilStart,
                    windowStartIso = fertileStartIso,
                    windowEndIso = fertileEndIso,
                    ovulationIso = ovulationIso,
                    isActionableAlert = true,
                )
            }
            daysUntilStart > 4 -> {
                FertileWindowAlert(
                    status = FertileWindowAlertStatus.UPCOMING,
                    title = "Next fertile window: $fertileStartIso – $fertileEndIso",
                    body = "Starts in $daysUntilStart days · estimated ovulation $ovulationIso ($modelTag).",
                    daysUntilStart = daysUntilStart,
                    windowStartIso = fertileStartIso,
                    windowEndIso = fertileEndIso,
                    ovulationIso = ovulationIso,
                    isActionableAlert = false,
                )
            }
            else -> {
                FertileWindowAlert(
                    status = FertileWindowAlertStatus.UPCOMING,
                    title = "Fertile window passed for this cycle ($fertileStartIso – $fertileEndIso)",
                    body = "Next fertile estimate updates automatically once your next cycle is logged.",
                    daysUntilStart = daysUntilStart,
                    windowStartIso = fertileStartIso,
                    windowEndIso = fertileEndIso,
                    ovulationIso = ovulationIso,
                    isActionableAlert = false,
                )
            }
        }
    }
}
