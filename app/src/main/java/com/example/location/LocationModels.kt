package com.example.location

enum class GpsAccuracyLevel {
    EXCELLENT, // < 4m error
    GOOD,      // 4m - 10m error
    MODERATE,  // 10m - 25m error
    COARSE,    // > 25m error
    UNKNOWN;

    companion object {
        fun fromAccuracy(accuracyMeters: Float?): GpsAccuracyLevel {
            if (accuracyMeters == null || accuracyMeters <= 0f) return UNKNOWN
            return when {
                accuracyMeters <= 4.0f -> EXCELLENT
                accuracyMeters <= 10.0f -> GOOD
                accuracyMeters <= 25.0f -> MODERATE
                else -> COARSE
            }
        }
    }
}

data class GeoLocationData(
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val altitude: Double? = null,
    val accuracy: Float? = null,
    val speed: Float? = null,
    val time: Long = 0L,
    val isGpsEnabled: Boolean = false,
    val hasPermission: Boolean = false,
    val isFixAcquired: Boolean = false,
    val accuracyLevel: GpsAccuracyLevel = GpsAccuracyLevel.UNKNOWN,
    val isRefining: Boolean = false,
    val provider: String? = null,
    val satellitesUsed: Int? = null,
    val addressLine: String? = null,
    val locality: String? = null,
    val adminArea: String? = null,
    val countryName: String? = null,
    val postalCode: String? = null,
    val isGeocoding: Boolean = false,
    val geocodingError: String? = null
)

data class CompassData(
    val azimuthDegrees: Float = 0f,          // Currently active (True or Magnetic based on preference)
    val trueAzimuthDegrees: Float = 0f,      // Calculated True Geodetic North
    val magneticAzimuthDegrees: Float = 0f,  // Raw Magnetic North
    val declination: Float = 0f,             // Magnetic declination angle
    val cardinalDirection: String = "N",
    val pitchDegrees: Float = 0f,            // Device vertical tilt
    val rollDegrees: Float = 0f,             // Device lateral roll
    val isSensorAvailable: Boolean = true,
    val accuracy: Int = 3,                   // SensorManager accuracy
    val isUsingTrueNorth: Boolean = true
)
