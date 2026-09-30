package com.example.location

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.Looper
import androidx.core.content.ContextCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.Locale

class LocationTracker(
    private val context: Context,
    private val coroutineScope: CoroutineScope
) {
    private val fusedLocationClient: FusedLocationProviderClient =
        LocationServices.getFusedLocationProviderClient(context)

    private val locationManager: LocationManager =
        context.getSystemService(Context.LOCATION_SERVICE) as LocationManager

    private val _locationData = MutableStateFlow(GeoLocationData())
    val locationData: StateFlow<GeoLocationData> = _locationData.asStateFlow()

    private var geocodeJob: Job? = null
    private var lastGeocodedLat: Double = 0.0
    private var lastGeocodedLon: Double = 0.0
    private var isTracking = false

    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            val location = result.lastLocation ?: return
            handleNewLocation(location)
        }
    }

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    fun isGpsEnabled(): Boolean {
        return try {
            locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                    locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
        } catch (_: Exception) {
            false
        }
    }

    @SuppressLint("MissingPermission")
    fun startTracking() {
        val hasPerm = hasLocationPermission()
        val gpsEnabled = isGpsEnabled()

        _locationData.value = _locationData.value.copy(
            hasPermission = hasPerm,
            isGpsEnabled = gpsEnabled
        )

        if (!hasPerm) return
        if (isTracking) return
        isTracking = true

        // Request current last location first for fast start
        fusedLocationClient.lastLocation.addOnSuccessListener { loc: Location? ->
            if (loc != null) {
                handleNewLocation(loc)
            }
        }

        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1500L)
            .setMinUpdateIntervalMillis(800L)
            .setMinUpdateDistanceMeters(1.0f)
            .build()

        try {
            fusedLocationClient.requestLocationUpdates(
                request,
                locationCallback,
                Looper.getMainLooper()
            )
        } catch (e: SecurityException) {
            _locationData.value = _locationData.value.copy(hasPermission = false)
        }
    }

    fun stopTracking() {
        if (!isTracking) return
        isTracking = false
        geocodeJob?.cancel()
        try {
            fusedLocationClient.removeLocationUpdates(locationCallback)
        } catch (_: Exception) {
        }
    }

    fun refreshGpsStatus() {
        val hasPerm = hasLocationPermission()
        val gpsEnabled = isGpsEnabled()
        _locationData.value = _locationData.value.copy(
            hasPermission = hasPerm,
            isGpsEnabled = gpsEnabled
        )
        if (hasPerm && !isTracking) {
            startTracking()
        }
    }

    private fun handleNewLocation(location: Location) {
        val altitude = if (location.hasAltitude()) location.altitude else null
        val accuracy = if (location.hasAccuracy()) location.accuracy else null
        val speed = if (location.hasSpeed()) location.speed else null

        val current = _locationData.value
        _locationData.value = current.copy(
            latitude = location.latitude,
            longitude = location.longitude,
            altitude = altitude,
            accuracy = accuracy,
            speed = speed,
            time = if (location.time > 0) location.time else System.currentTimeMillis(),
            isFixAcquired = true,
            hasPermission = true,
            isGpsEnabled = isGpsEnabled()
        )

        // Trigger reverse geocode if moved by more than 15 meters or first time
        val distance = FloatArray(1)
        Location.distanceBetween(
            lastGeocodedLat,
            lastGeocodedLon,
            location.latitude,
            location.longitude,
            distance
        )

        if (distance[0] > 15f || current.addressLine == null) {
            triggerReverseGeocode(location.latitude, location.longitude)
        }
    }

    private fun triggerReverseGeocode(lat: Double, lon: Double) {
        geocodeJob?.cancel()
        geocodeJob = coroutineScope.launch {
            _locationData.value = _locationData.value.copy(isGeocoding = true)
            try {
                val address = withContext(Dispatchers.IO) {
                    if (Geocoder.isPresent()) {
                        val geocoder = Geocoder(context, Locale.getDefault())
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            var resolvedAddress: Address? = null
                            val latch = java.util.concurrent.CountDownLatch(1)
                            try {
                                geocoder.getFromLocation(lat, lon, 1) { addresses ->
                                    if (addresses.isNotEmpty()) {
                                        resolvedAddress = addresses[0]
                                    }
                                    latch.countDown()
                                }
                                latch.await(3500, java.util.concurrent.TimeUnit.MILLISECONDS)
                            } catch (_: Exception) {
                            }
                            resolvedAddress
                        } else {
                            @Suppress("DEPRECATION")
                            val addresses = geocoder.getFromLocation(lat, lon, 1)
                            addresses?.firstOrNull()
                        }
                    } else null
                }

                if (address != null) {
                    lastGeocodedLat = lat
                    lastGeocodedLon = lon

                    val fullLine = address.getAddressLine(0)
                        ?: listOfNotNull(
                            address.subThoroughfare,
                            address.thoroughfare,
                            address.locality,
                            address.adminArea,
                            address.countryName
                        ).joinToString(", ")

                    _locationData.value = _locationData.value.copy(
                        addressLine = fullLine.ifBlank { null },
                        locality = address.locality ?: address.subAdminArea,
                        adminArea = address.adminArea,
                        countryName = address.countryName,
                        postalCode = address.postalCode,
                        isGeocoding = false,
                        geocodingError = null
                    )
                } else {
                    _locationData.value = _locationData.value.copy(
                        isGeocoding = false,
                        geocodingError = "Reverse geocoding unavailable"
                    )
                }
            } catch (e: IOException) {
                _locationData.value = _locationData.value.copy(
                    isGeocoding = false,
                    geocodingError = "Network error during geocoding"
                )
            } catch (e: Exception) {
                _locationData.value = _locationData.value.copy(
                    isGeocoding = false,
                    geocodingError = e.localizedMessage
                )
            }
        }
    }
}
