package com.example.infrastructure.ml

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.max

/**
 * Pure-Kotlin evaluator for TensorFlow Lite FlatBuffer (`TFL3`) models containing
 * `FULLY_CONNECTED` (opcode 9) float32 layers.
 *
 * Used strictly as a fallback when Android native JNI (`libtensorflowlite_jni.so`)
 * is unavailable in desktop JVM / Robolectric unit tests. On Android devices,
 * [TfliteCyclePredictor] executes directly via `org.tensorflow.lite.Interpreter`.
 */
internal class TfliteFlatBufferFallbackEvaluator(
    modelBytes: ByteArray,
) {
    private val buf: ByteBuffer = ByteBuffer.wrap(modelBytes).order(ByteOrder.LITTLE_ENDIAN)

    private data class LayerOp(
        val inIndex: Int,
        val outIndex: Int,
        val weights: FloatArray,
        val biases: FloatArray,
        val outDim: Int,
        val inDim: Int,
        val relu: Boolean,
    )

    private val inputTensorIndex: Int
    private val outputTensorIndex: Int
    private val tensorCount: Int
    private val layers: List<LayerOp>

    init {
        require(modelBytes.size >= 8) { "Invalid TFLite model buffer" }
        val magic = String(modelBytes, 4, 4, Charsets.US_ASCII)
        require(magic == "TFL3") { "Expected TFL3 magic header, got $magic" }

        val rootPos = buf.getInt(0)
        val buffersPos = fieldOffset(rootPos, 4)
        require(buffersPos >= 0) { "Missing buffers vector in TFLite model" }
        val buffers = readOffsetVector(buffersPos)

        val subgraphsPos = fieldOffset(rootPos, 2)
        require(subgraphsPos >= 0) { "Missing subgraphs in TFLite model" }
        val mainSubgraph = readOffsetVector(subgraphsPos).first()

        val tensors = readOffsetVector(fieldOffset(mainSubgraph, 0))
        tensorCount = tensors.size
        inputTensorIndex = readIntVector(fieldOffset(mainSubgraph, 1)).first()
        outputTensorIndex = readIntVector(fieldOffset(mainSubgraph, 2)).first()

        val operators = readOffsetVector(fieldOffset(mainSubgraph, 3))
        layers = operators.map { opPos ->
            val ins = readIntVector(fieldOffset(opPos, 1))
            val outs = readIntVector(fieldOffset(opPos, 2))
            val optsPos = fieldOffset(opPos, 4)
            val activation = if (optsPos >= 0) fieldByte(optsPos, 0, 0).toInt() else 0

            val wTensor = tensors[ins[1]]
            val bTensor = tensors[ins[2]]
            val wShape = readIntVector(fieldOffset(wTensor, 0))
            val wBufIdx = fieldInt(wTensor, 2, 0)
            val bBufIdx = fieldInt(bTensor, 2, 0)

            LayerOp(
                inIndex = ins[0],
                outIndex = outs[0],
                weights = readFloatBuffer(buffers[wBufIdx]),
                biases = readFloatBuffer(buffers[bBufIdx]),
                outDim = wShape[0],
                inDim = wShape[1],
                relu = activation == 1,
            )
        }
    }

    fun run(normalizedInput: FloatArray): FloatArray {
        val activations = arrayOfNulls<FloatArray>(tensorCount)
        activations[inputTensorIndex] = normalizedInput

        for (layer in layers) {
            val inp = activations[layer.inIndex] ?: error("Missing activation tensor ${layer.inIndex}")
            val out = FloatArray(layer.outDim)
            val w = layer.weights
            val b = layer.biases
            val inDim = layer.inDim
            for (o in 0 until layer.outDim) {
                var sum = b[o]
                val rowOffset = o * inDim
                for (i in 0 until inDim) {
                    sum += w[rowOffset + i] * inp[i]
                }
                out[o] = if (layer.relu) max(0f, sum) else sum
            }
            activations[layer.outIndex] = out
        }

        return activations[outputTensorIndex] ?: error("Missing output tensor $outputTensorIndex")
    }

    private fun vtablePos(tablePos: Int): Int = tablePos - buf.getInt(tablePos)

    private fun slotOffset(tablePos: Int, slotIndex: Int): Int {
        val vt = vtablePos(tablePos)
        val vtableSize = buf.getShort(vt).toInt() and 0xFFFF
        val byteOffset = 4 + slotIndex * 2
        if (byteOffset >= vtableSize) return 0
        return buf.getShort(vt + byteOffset).toInt() and 0xFFFF
    }

    private fun fieldOffset(tablePos: Int, slotIndex: Int): Int {
        val off = slotOffset(tablePos, slotIndex)
        if (off == 0) return -1
        val pos = tablePos + off
        return pos + buf.getInt(pos)
    }

    private fun fieldInt(tablePos: Int, slotIndex: Int, default: Int): Int {
        val off = slotOffset(tablePos, slotIndex)
        return if (off == 0) default else buf.getInt(tablePos + off)
    }

    private fun fieldByte(tablePos: Int, slotIndex: Int, default: Byte): Byte {
        val off = slotOffset(tablePos, slotIndex)
        return if (off == 0) default else buf.get(tablePos + off)
    }

    private fun readIntVector(vecPos: Int): IntArray {
        val len = buf.getInt(vecPos)
        return IntArray(len) { idx -> buf.getInt(vecPos + 4 + idx * 4) }
    }

    private fun readOffsetVector(vecPos: Int): IntArray {
        val len = buf.getInt(vecPos)
        return IntArray(len) { idx ->
            val elemPos = vecPos + 4 + idx * 4
            elemPos + buf.getInt(elemPos)
        }
    }

    private fun readFloatBuffer(bufferTablePos: Int): FloatArray {
        val dataVecPos = fieldOffset(bufferTablePos, 0)
        if (dataVecPos < 0) return FloatArray(0)
        val byteLen = buf.getInt(dataVecPos)
        val floatCount = byteLen / 4
        return FloatArray(floatCount) { idx -> buf.getFloat(dataVecPos + 4 + idx * 4) }
    }
}
