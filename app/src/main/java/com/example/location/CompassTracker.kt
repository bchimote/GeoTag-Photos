package com.example.location

import android.content.Context
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.asin
import kotlin.math.atan2

class CompassTracker(context: Context) : SensorEventListener {

    private val sensorManager =
        context.getSystemService(Context.SENSOR_SERVICE) as SensorManager

    private val rotationVectorSensor: Sensor? =
        sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
    private val accelerometerSensor: Sensor? =
        sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val magneticSensor: Sensor? =
        sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

    private val _compassData = MutableStateFlow(
        CompassData(
            isSensorAvailable = rotationVectorSensor != null || (accelerometerSensor != null && magneticSensor != null)
        )
    )
    val compassData: StateFlow<CompassData> = _compassData.asStateFlow()

    private val rotationMatrix = FloatArray(9)
    private val accelerometerReading = FloatArray(3)
    private val magnetometerReading = FloatArray(3)
    private var hasAccelerometer = false
    private var hasMagnetometer = false

    private var smoothedMagneticAzimuth = 0f
    private var magneticDeclination = 0f
    private var useTrueNorth = true
    private var isTracking = false

    fun setUseTrueNorth(enabled: Boolean) {
        useTrueNorth = enabled
        updateCompassOutput(smoothedMagneticAzimuth, _compassData.value.pitchDegrees, _compassData.value.rollDegrees, _compassData.value.accuracy)
    }

    fun updateLocationForDeclination(latitude: Double, longitude: Double, altitude: Double?) {
        try {
            val geoField = GeomagneticField(
                latitude.toFloat(),
                longitude.toFloat(),
                altitude?.toFloat() ?: 0f,
                System.currentTimeMillis()
            )
            magneticDeclination = geoField.declination
            updateCompassOutput(smoothedMagneticAzimuth, _compassData.value.pitchDegrees, _compassData.value.rollDegrees, _compassData.value.accuracy)
        } catch (_: Exception) {
        }
    }

    fun start() {
        if (isTracking) return
        isTracking = true

        val registered = if (rotationVectorSensor != null) {
            sensorManager.registerListener(
                this,
                rotationVectorSensor,
                SensorManager.SENSOR_DELAY_GAME
            )
        } else false

        if (!registered && accelerometerSensor != null && magneticSensor != null) {
            sensorManager.registerListener(
                this,
                accelerometerSensor,
                SensorManager.SENSOR_DELAY_GAME
            )
            sensorManager.registerListener(
                this,
                magneticSensor,
                SensorManager.SENSOR_DELAY_GAME
            )
        }

        if (rotationVectorSensor == null && (accelerometerSensor == null || magneticSensor == null)) {
            _compassData.value = _compassData.value.copy(isSensorAvailable = false)
        }
    }

    fun stop() {
        if (!isTracking) return
        isTracking = false
        sensorManager.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event == null) return

        var hasMatrix = false

        if (event.sensor.type == Sensor.TYPE_ROTATION_VECTOR) {
            SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
            hasMatrix = true
        } else if (event.sensor.type == Sensor.TYPE_ACCELEROMETER) {
            System.arraycopy(event.values, 0, accelerometerReading, 0, accelerometerReading.size)
            hasAccelerometer = true
            if (hasMagnetometer) {
                hasMatrix = SensorManager.getRotationMatrix(
                    rotationMatrix,
                    null,
                    accelerometerReading,
                    magnetometerReading
                )
            }
        } else if (event.sensor.type == Sensor.TYPE_MAGNETIC_FIELD) {
            System.arraycopy(event.values, 0, magnetometerReading, 0, magnetometerReading.size)
            hasMagnetometer = true
            if (hasAccelerometer) {
                hasMatrix = SensorManager.getRotationMatrix(
                    rotationMatrix,
                    null,
                    accelerometerReading,
                    magnetometerReading
                )
            }
        }

        if (hasMatrix) {
            calculateProperHeading(rotationMatrix, event.accuracy)
        }
    }

    private fun calculateProperHeading(r: FloatArray, sensorAccuracy: Int) {
        // Calculate pitch (tilt along device Y) and roll (tilt along device X)
        // In Android rotation matrix:
        // r[0] r[1] r[2]  (East)
        // r[3] r[4] r[5]  (North)
        // r[6] r[7] r[8]  (Up)
        val pitch = Math.toDegrees(asin(r[7].toDouble().coerceIn(-1.0, 1.0))).toFloat()
        val roll = Math.toDegrees(atan2(-r[6].toDouble(), r[8].toDouble())).toFloat()

        // 1. Camera Line-of-Sight Azimuth (for camera upright in portrait):
        // Back camera points along -Z in device coordinates: V_cam_dev = [0, 0, -1]
        // World coordinates of camera forward vector: V_cam_world = R * [0, 0, -1] = [-r[2], -r[5], -r[8]]
        // Horizontal bearing from North clockwise to East: atan2(-r[2], -r[5])
        var camAzimuth = Math.toDegrees(atan2(-r[2].toDouble(), -r[5].toDouble())).toFloat()
        if (camAzimuth < 0) camAzimuth += 360f

        // 2. Flat Azimuth (when phone is laid flat on table):
        // Device top points along +Y: V_top_world = [r[1], r[4], r[7]]
        // Horizontal bearing from North clockwise to East: atan2(r[1], r[4])
        var flatAzimuth = Math.toDegrees(atan2(r[1].toDouble(), r[4].toDouble())).toFloat()
        if (flatAzimuth < 0) flatAzimuth += 360f

        // Determine if phone is vertical (held upright taking photos) or flat
        // r[8] is the vertical component of the screen normal.
        // If abs(r[8]) < 0.75 (tilt > ~41 degrees from horizontal table), camera is pointing toward horizon:
        val rawAzimuth = if (kotlin.math.abs(r[8]) < 0.85f) {
            camAzimuth
        } else {
            flatAzimuth
        }

        // Circular low-pass filter
        val diff = ((rawAzimuth - smoothedMagneticAzimuth + 540f) % 360f) - 180f
        smoothedMagneticAzimuth = (smoothedMagneticAzimuth + diff * 0.22f + 360f) % 360f

        updateCompassOutput(smoothedMagneticAzimuth, pitch, roll, sensorAccuracy)
    }

    private fun updateCompassOutput(
        magneticAzimuth: Float,
        pitch: Float,
        roll: Float,
        accuracy: Int
    ) {
        val trueAzimuth = ((magneticAzimuth + magneticDeclination + 360f) % 360f)
        val activeAzimuth = if (useTrueNorth && magneticDeclination != 0f) trueAzimuth else magneticAzimuth
        val cardinal = CoordinateFormatter.getCardinalDirection(activeAzimuth)

        _compassData.value = CompassData(
            azimuthDegrees = activeAzimuth,
            trueAzimuthDegrees = trueAzimuth,
            magneticAzimuthDegrees = magneticAzimuth,
            declination = magneticDeclination,
            cardinalDirection = cardinal,
            pitchDegrees = pitch,
            rollDegrees = roll,
            isSensorAvailable = true,
            accuracy = accuracy,
            isUsingTrueNorth = useTrueNorth
        )
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        _compassData.value = _compassData.value.copy(accuracy = accuracy)
    }
}
