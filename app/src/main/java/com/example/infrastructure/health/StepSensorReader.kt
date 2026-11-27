package com.example.infrastructure.health

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.domain.CycleCalculator
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import kotlin.math.roundToInt

sealed interface StepSensorAvailability {
    data object Available : StepSensorAvailability
    data object PermissionRequired : StepSensorAvailability
    data object SensorUnavailable : StepSensorAvailability
}

data class StepSensorReading(
    val availability: StepSensorAvailability,
    val stepsToday: Int? = null,
    val totalCounterSinceBoot: Int? = null,
    val message: String? = null,
)

class StepSensorReader(
    private val context: Context,
) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun checkAvailability(): StepSensorAvailability {
        val sensorManager = appContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val stepSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
        if (stepSensor == null) {
            return StepSensorAvailability.SensorUnavailable
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val granted = ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.ACTIVITY_RECOGNITION,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                return StepSensorAvailability.PermissionRequired
            }
        }
        return StepSensorAvailability.Available
    }

    suspend fun readTodayStepsFromHardware(
        todayIso: String = CycleCalculator.todayIsoLocal(),
        timeoutMillis: Long = 2500L,
    ): StepSensorReading {
        val availability = checkAvailability()
        if (availability != StepSensorAvailability.Available) {
            val msg = when (availability) {
                StepSensorAvailability.PermissionRequired ->
                    "Activity recognition permission is required to read the device step counter."
                StepSensorAvailability.SensorUnavailable ->
                    "No hardware step counter sensor (TYPE_STEP_COUNTER) reported by this device."
                StepSensorAvailability.Available -> null
            }
            return StepSensorReading(availability = availability, message = msg)
        }

        val sensorManager = appContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val stepSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
            ?: return StepSensorReading(
                availability = StepSensorAvailability.SensorUnavailable,
                message = "Hardware step counter sensor is unavailable.",
            )

        val totalBootSteps = withTimeoutOrNull(timeoutMillis) {
            suspendCancellableCoroutine<Int?> { continuation ->
                val listener = object : SensorEventListener {
                    override fun onSensorChanged(event: SensorEvent?) {
                        val value = event?.values?.firstOrNull()?.roundToInt()
                        sensorManager.unregisterListener(this)
                        if (continuation.isActive) {
                            continuation.resume(value)
                        }
                    }

                    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
                }
                val registered = sensorManager.registerListener(
                    listener,
                    stepSensor,
                    SensorManager.SENSOR_DELAY_NORMAL,
                )
                if (!registered && continuation.isActive) {
                    continuation.resume(null)
                }
                continuation.invokeOnCancellation {
                    sensorManager.unregisterListener(listener)
                }
            }
        }

        if (totalBootSteps == null) {
            return StepSensorReading(
                availability = StepSensorAvailability.Available,
                message = "Waiting for the step sensor's next movement batch—try taking a few steps or syncing Health Connect.",
            )
        }

        val stepsToday = computeDailyDelta(todayIso = todayIso, currentBootCounter = totalBootSteps)
        return StepSensorReading(
            availability = StepSensorAvailability.Available,
            stepsToday = stepsToday,
            totalCounterSinceBoot = totalBootSteps,
            message = "Read $stepsToday today-delta steps from device step counter ($totalBootSteps since boot).",
        )
    }

    internal fun computeDailyDelta(todayIso: String, currentBootCounter: Int): Int {
        val savedDate = prefs.getString(KEY_BASELINE_DATE, null)
        val savedBaseline = prefs.getInt(KEY_BASELINE_COUNTER, -1)
        val baseline = if (savedDate != todayIso || savedBaseline < 0 || currentBootCounter < savedBaseline) {
            prefs.edit()
                .putString(KEY_BASELINE_DATE, todayIso)
                .putInt(KEY_BASELINE_COUNTER, currentBootCounter)
                .apply()
            currentBootCounter
        } else {
            savedBaseline
        }
        return (currentBootCounter - baseline).coerceAtLeast(0)
    }

    fun clearBaseline() {
        prefs.edit().clear().apply()
    }

    companion object {
        private const val PREFS_NAME = "cyclecare_step_sensor"
        private const val KEY_BASELINE_DATE = "baseline_date"
        private const val KEY_BASELINE_COUNTER = "baseline_counter"
    }
}
