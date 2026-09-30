package com.example.location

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
    val addressLine: String? = null,
    val locality: String? = null,
    val adminArea: String? = null,
    val countryName: String? = null,
    val postalCode: String? = null,
    val isGeocoding: Boolean = false,
    val geocodingError: String? = null
)

data class CompassData(
    val azimuthDegrees: Float = 0f,
    val cardinalDirection: String = "N",
    val isSensorAvailable: Boolean = true,
    val accuracy: Int = 3
)
