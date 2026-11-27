package com.example.infrastructure.ml

import android.content.Context
import org.json.JSONObject
import org.tensorflow.lite.Interpreter
import java.io.Closeable
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel

/**
 * On-device TensorFlow Lite inference engine backed by `assets/cycle_predictor.tflite`
 * trained on Marquette University's clinical menstrual cycle dataset (`FedCycleData071012.csv`).
 *
 * Uses `org.tensorflow.lite.Interpreter` natively on Android devices, with an exact
 * FlatBuffer evaluator fallback only when native JNI is unavailable in local JVM tests.
 */
class TfliteCyclePredictor(
    context: Context,
    private val modelAssetName: String = DEFAULT_MODEL_ASSET,
    private val metadataAssetName: String = DEFAULT_METADATA_ASSET,
) : CycleMlPredictor, Closeable {

    private val appContext = context.applicationContext
    private val lock = Any()

    @Volatile
    private var cachedMetadata: CycleMlModelMetadata? = null

    @Volatile
    private var interpreter: Interpreter? = null

    @Volatile
    private var fallbackEvaluator: TfliteFlatBufferFallbackEvaluator? = null

    @Volatile
    private var initialized = false

    override fun metadata(): CycleMlModelMetadata? {
        ensureInitialized()
        return cachedMetadata
    }

    override fun predict(features: CycleTfliteFeatures): CycleMlRawPrediction? {
        ensureInitialized()
        val meta = cachedMetadata ?: return null
        val raw = features.toFloatArray()
        if (raw.size != meta.featureMeans.size || raw.size != meta.featureStds.size) {
            return null
        }

        val normalized = FloatArray(raw.size) { idx ->
            val std = meta.featureStds[idx].coerceAtLeast(1e-4f)
            (raw[idx] - meta.featureMeans[idx]) / std
        }

        val activeInterpreter = interpreter
        if (activeInterpreter != null) {
            val output = Array(1) { FloatArray(4) }
            synchronized(lock) {
                activeInterpreter.run(arrayOf(normalized), output)
            }
            val preds = output[0]
            return CycleMlRawPrediction(
                predictedCycleLengthDays = preds[0],
                predictedOvulationDay = preds[1],
                predictedFertileStartDay = preds[2],
                predictedFertileDurationDays = preds[3],
                executionBackend = "TensorFlow Lite Interpreter",
                metadata = meta,
            )
        }

        val activeFallback = fallbackEvaluator ?: return null
        val preds = activeFallback.run(normalized)
        return CycleMlRawPrediction(
            predictedCycleLengthDays = preds[0],
            predictedOvulationDay = preds[1],
            predictedFertileStartDay = preds[2],
            predictedFertileDurationDays = preds[3],
            executionBackend = "TensorFlow Lite FlatBuffer (JVM)",
            metadata = meta,
        )
    }

    private fun ensureInitialized() {
        if (initialized) return
        synchronized(lock) {
            if (initialized) return
            runCatching {
                cachedMetadata = loadMetadata(appContext)
                val modelBuffer = loadModelBuffer(appContext)
                try {
                    val options = Interpreter.Options().apply { setNumThreads(2) }
                    interpreter = Interpreter(modelBuffer, options)
                } catch (_: UnsatisfiedLinkError) {
                    fallbackEvaluator = TfliteFlatBufferFallbackEvaluator(loadModelBytes(appContext))
                } catch (_: NoClassDefFoundError) {
                    fallbackEvaluator = TfliteFlatBufferFallbackEvaluator(loadModelBytes(appContext))
                } catch (_: ExceptionInInitializerError) {
                    fallbackEvaluator = TfliteFlatBufferFallbackEvaluator(loadModelBytes(appContext))
                }
            }
            initialized = true
        }
    }

    private fun loadMetadata(context: Context): CycleMlModelMetadata {
        val rawJson = context.assets.open(metadataAssetName).bufferedReader().use { it.readText() }
        val json = JSONObject(rawJson)
        val mae = json.getJSONObject("validationMaeDays")
        val meansJson = json.getJSONArray("featureMeans")
        val stdsJson = json.getJSONArray("featureStds")
        return CycleMlModelMetadata(
            modelVersion = json.getString("modelVersion"),
            datasetName = json.getString("datasetName"),
            datasetSource = json.getString("datasetSource"),
            totalCyclesInDataset = json.getInt("totalCyclesInDataset"),
            uniqueParticipantsInDataset = json.getInt("uniqueParticipantsInDataset"),
            trainingSamples = json.getInt("trainingSamples"),
            validationSamples = json.getInt("validationSamples"),
            architecture = json.getString("architecture"),
            cycleLengthMaeDays = mae.getDouble("cycleLength").toFloat(),
            ovulationDayMaeDays = mae.getDouble("ovulationDay").toFloat(),
            fertileStartMaeDays = mae.getDouble("fertileStartDay").toFloat(),
            fertileDurationMaeDays = mae.getDouble("fertileDurationDays").toFloat(),
            featureMeans = FloatArray(meansJson.length()) { meansJson.getDouble(it).toFloat() },
            featureStds = FloatArray(stdsJson.length()) { stdsJson.getDouble(it).toFloat() },
        )
    }

    private fun loadModelBuffer(context: Context): ByteBuffer {
        return try {
            val afd = context.assets.openFd(modelAssetName)
            FileInputStream(afd.fileDescriptor).use { inputStream ->
                val channel = inputStream.channel
                val mapped: MappedByteBuffer = channel.map(
                    FileChannel.MapMode.READ_ONLY,
                    afd.startOffset,
                    afd.declaredLength,
                )
                afd.close()
                mapped
            }
        } catch (_: Exception) {
            val bytes = loadModelBytes(context)
            ByteBuffer.allocateDirect(bytes.size).order(ByteOrder.nativeOrder()).apply {
                put(bytes)
                rewind()
            }
        }
    }

    private fun loadModelBytes(context: Context): ByteArray {
        return context.assets.open(modelAssetName).use { it.readBytes() }
    }

    override fun close() {
        synchronized(lock) {
            runCatching { interpreter?.close() }
            interpreter = null
        }
    }

    companion object {
        const val DEFAULT_MODEL_ASSET = "cycle_predictor.tflite"
        const val DEFAULT_METADATA_ASSET = "cycle_predictor_metadata.json"
    }
}
