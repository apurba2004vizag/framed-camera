package com.framed.camera.camera

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs

data class SpiritLevelReading(
    val rollDegrees: Float = 0f,
    val pitchDegrees: Float = 0f,
    val isLevel: Boolean = true
)

/**
 * Pure math helpers for spirit level smoothing and horizon threshold checks.
 */
object SpiritLevelMath {
    const val LEVEL_THRESHOLD_DEGREES = 1.5f
    private const val ALPHA = 0.15f

    fun lowPass(previous: FloatArray?, current: FloatArray): FloatArray {
        if (previous == null) return current.copyOf()
        val out = FloatArray(current.size)
        for (i in current.indices) {
            out[i] = previous[i] + ALPHA * (current[i] - previous[i])
        }
        return out
    }

    fun isHorizonLevel(rollDegrees: Float, threshold: Float = LEVEL_THRESHOLD_DEGREES): Boolean =
        abs(rollDegrees) <= threshold
}

/**
 * Streams real-time horizon roll and pitch using Accelerometer + Magnetometer.
 */
class SpiritLevelSensor(context: Context) : SensorEventListener {
    private val sensorManager =
        context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val magnetometer = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

    private var gravity: FloatArray? = null
    private var geomagnetic: FloatArray? = null
    private val rotationMatrix = FloatArray(9)
    private val orientationAngles = FloatArray(3)

    private val _reading = MutableStateFlow(SpiritLevelReading())
    val reading: StateFlow<SpiritLevelReading> = _reading.asStateFlow()

    fun start() {
        accelerometer?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
        }
        magnetometer?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
        }
    }

    fun stop() {
        sensorManager.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent) {
        when (event.sensor.type) {
            Sensor.TYPE_ACCELEROMETER -> gravity = SpiritLevelMath.lowPass(gravity, event.values)
            Sensor.TYPE_MAGNETIC_FIELD -> geomagnetic = SpiritLevelMath.lowPass(geomagnetic, event.values)
            else -> return
        }
        val g = gravity ?: return
        val m = geomagnetic ?: return
        if (SensorManager.getRotationMatrix(rotationMatrix, null, g, m)) {
            SensorManager.getOrientation(rotationMatrix, orientationAngles)
            val pitchDeg = Math.toDegrees(orientationAngles[1].toDouble()).toFloat()
            val rollDeg = Math.toDegrees(orientationAngles[2].toDouble()).toFloat()
            _reading.value = SpiritLevelReading(
                rollDegrees = rollDeg,
                pitchDegrees = pitchDeg,
                isLevel = SpiritLevelMath.isHorizonLevel(rollDeg)
            )
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
