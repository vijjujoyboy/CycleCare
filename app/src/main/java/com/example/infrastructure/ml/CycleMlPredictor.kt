package com.example.infrastructure.ml

data class CycleMlModelMetadata(
    val modelVersion: String,
    val datasetName: String,
    val datasetSource: String,
    val totalCyclesInDataset: Int,
    val uniqueParticipantsInDataset: Int,
    val trainingSamples: Int,
    val validationSamples: Int,
    val architecture: String,
    val cycleLengthMaeDays: Float,
    val ovulationDayMaeDays: Float,
    val fertileStartMaeDays: Float,
    val fertileDurationMaeDays: Float,
    val featureMeans: FloatArray,
    val featureStds: FloatArray,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is CycleMlModelMetadata) return false
        return modelVersion == other.modelVersion &&
            datasetName == other.datasetName &&
            trainingSamples == other.trainingSamples &&
            featureMeans.contentEquals(other.featureMeans) &&
            featureStds.contentEquals(other.featureStds)
    }

    override fun hashCode(): Int {
        var result = modelVersion.hashCode()
        result = 31 * result + datasetName.hashCode()
        result = 31 * result + trainingSamples
        result = 31 * result + featureMeans.contentHashCode()
        result = 31 * result + featureStds.contentHashCode()
        return result
    }
}

data class CycleTfliteFeatures(
    val prev1CycleLen: Float,
    val prev2CycleLen: Float,
    val prev3CycleLen: Float,
    val rollingMeanCycleLen: Float,
    val rollingStdCycleLen: Float,
    val recentDelta: Float,
    val prevMensesLen: Float,
    val meanBleedingScore: Float,
    val historyCountNorm: Float,
    val priorLutealLen: Float,
) {
    fun toFloatArray(): FloatArray = floatArrayOf(
        prev1CycleLen,
        prev2CycleLen,
        prev3CycleLen,
        rollingMeanCycleLen,
        rollingStdCycleLen,
        recentDelta,
        prevMensesLen,
        meanBleedingScore,
        historyCountNorm,
        priorLutealLen,
    )
}

data class CycleMlRawPrediction(
    val predictedCycleLengthDays: Float,
    val predictedOvulationDay: Float,
    val predictedFertileStartDay: Float,
    val predictedFertileDurationDays: Float,
    val executionBackend: String,
    val metadata: CycleMlModelMetadata,
)

interface CycleMlPredictor {
    fun predict(features: CycleTfliteFeatures): CycleMlRawPrediction?
    fun metadata(): CycleMlModelMetadata?
}
