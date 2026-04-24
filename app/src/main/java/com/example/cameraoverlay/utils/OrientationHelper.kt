package com.example.cameraoverlay.utils

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.util.Log
import kotlin.math.abs

data class DeviceOrientation(
    val azimuth: Float,  // 0-360° (compass direction)
    val pitch: Float,    // -180 to 180° (forward/backward tilt)
    val roll: Float      // -90 to 90° (left/right tilt)
)

class OrientationHelper(context: Context) : SensorEventListener {

    private val sensorManager: SensorManager =
        context.getSystemService(Context.SENSOR_SERVICE) as SensorManager

    private val accelerometer: Sensor? =
        sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private val magnetometer: Sensor? =
        sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

    private val gravity = FloatArray(3)
    private val geomagnetic = FloatArray(3)
    private var currentOrientation: DeviceOrientation? = null
    private var orientationListener: ((DeviceOrientation) -> Unit)? = null

    private var lastUpdateTime = 0L
    private val UPDATE_INTERVAL_MS = 100L // Update every 100ms

    companion object {
        private const val TAG = "OrientationHelper"
        const val ORIENTATION_TOLERANCE = 5f // Degrees tolerance for matching
    }

    fun start() {
        accelerometer?.let {
            sensorManager.registerListener(
                this, it, SensorManager.SENSOR_DELAY_UI
            )
        }
        magnetometer?.let {
            sensorManager.registerListener(
                this, it, SensorManager.SENSOR_DELAY_UI
            )
        }
        Log.d(TAG, "Orientation tracking started")
    }

    fun stop() {
        sensorManager.unregisterListener(this)
        Log.d(TAG, "Orientation tracking stopped")
    }

    fun setOrientationListener(listener: (DeviceOrientation) -> Unit) {
        orientationListener = listener
    }

    fun getCurrentOrientation(): DeviceOrientation? = currentOrientation

    override fun onSensorChanged(event: SensorEvent?) {
        event ?: return

        when (event.sensor.type) {
            Sensor.TYPE_ACCELEROMETER -> {
                System.arraycopy(event.values, 0, gravity, 0, gravity.size)
            }
            Sensor.TYPE_MAGNETIC_FIELD -> {
                System.arraycopy(event.values, 0, geomagnetic, 0, geomagnetic.size)
            }
        }

        // Throttle updates
        val currentTime = System.currentTimeMillis()
        if (currentTime - lastUpdateTime < UPDATE_INTERVAL_MS) {
            return
        }
        lastUpdateTime = currentTime

        val R = FloatArray(9)
        val I = FloatArray(9)

        if (SensorManager.getRotationMatrix(R, I, gravity, geomagnetic)) {
            val orientation = FloatArray(3)
            SensorManager.getOrientation(R, orientation)

            // Convert radians to degrees
            val azimuth = Math.toDegrees(orientation[0].toDouble()).toFloat()
            val pitch = Math.toDegrees(orientation[1].toDouble()).toFloat()
            val roll = Math.toDegrees(orientation[2].toDouble()).toFloat()

            // Normalize azimuth to 0-360
            val normalizedAzimuth = if (azimuth < 0) azimuth + 360 else azimuth

            currentOrientation = DeviceOrientation(
                azimuth = normalizedAzimuth,
                pitch = pitch,
                roll = roll
            )

            currentOrientation?.let { orientationListener?.invoke(it) }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        // Not needed for this implementation
    }

    /**
     * Check if current orientation matches reference orientation within tolerance
     */
    fun isOrientationMatching(
        reference: DeviceOrientation,
        current: DeviceOrientation,
        tolerance: Float = ORIENTATION_TOLERANCE
    ): Boolean {
        val azimuthDiff = calculateAzimuthDifference(reference.azimuth, current.azimuth)
        val pitchDiff = abs(reference.pitch - current.pitch)
        val rollDiff = abs(reference.roll - current.roll)

        return azimuthDiff <= tolerance &&
                pitchDiff <= tolerance &&
                rollDiff <= tolerance
    }

    /**
     * Calculate shortest angular difference between two azimuth values
     */
    private fun calculateAzimuthDifference(angle1: Float, angle2: Float): Float {
        var diff = abs(angle1 - angle2)
        if (diff > 180) {
            diff = 360 - diff
        }
        return diff
    }

    /**
     * Get orientation difference string for display
     */
    fun getOrientationDifference(
        reference: DeviceOrientation,
        current: DeviceOrientation
    ): String {
        val azimuthDiff = calculateAzimuthDifference(reference.azimuth, current.azimuth)
        val pitchDiff = reference.pitch - current.pitch
        val rollDiff = reference.roll - current.roll

        return "Δ Azimuth: ${String.format("%.1f", azimuthDiff)}° | " +
                "Δ Pitch: ${String.format("%.1f", pitchDiff)}° | " +
                "Δ Roll: ${String.format("%.1f", rollDiff)}°"
    }
}