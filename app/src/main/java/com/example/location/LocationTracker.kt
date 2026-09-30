package com.example.location

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Looper
import androidx.core.content.ContextCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.Granularity
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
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
    private var bestLocation: Location? = null
    private var refineCancellationTokenSource: CancellationTokenSource? = null

    // Fused location callback
    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            for (location in result.locations) {
                evaluateAndApplyLocation(location)
            }
        }
    }

    // Direct hardware GPS listener for lowest latency & highest raw satellite accuracy
    private val rawGpsListener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            evaluateAndApplyLocation(location)
        }

        @Deprecated("Deprecated in Java")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
        override fun onProviderEnabled(provider: String) {
            refreshGpsStatus()
        }
        override fun onProviderDisabled(provider: String) {
            refreshGpsStatus()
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

        // 1. Request last known location as initial immediate estimate
        fusedLocationClient.lastLocation.addOnSuccessListener { loc: Location? ->
            if (loc != null) {
                evaluateAndApplyLocation(loc)
            }
        }

        // 2. High-precision continuous request using FINE granularity and fastest interval
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 800L)
            .setMinUpdateIntervalMillis(400L)
            .setMinUpdateDistanceMeters(0.0f) // Keep evaluating precision even when standing still
            .setGranularity(Granularity.GRANULARITY_FINE)
            .setMaxUpdateDelayMillis(800L)
            .build()

        try {
            fusedLocationClient.requestLocationUpdates(
                request,
                locationCallback,
                Looper.getMainLooper()
            )
        } catch (_: SecurityException) {
            _locationData.value = _locationData.value.copy(hasPermission = false)
        }

        // 3. Simultaneously register raw GPS Provider if available for lowest error satellite fixes
        try {
            if (locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                locationManager.requestLocationUpdates(
                    LocationManager.GPS_PROVIDER,
                    500L,
                    0.0f,
                    rawGpsListener,
                    Looper.getMainLooper()
                )
            }
        } catch (_: Exception) {
        }

        // 4. Force an active current high accuracy satellite ping
        refineLocation()
    }

    fun stopTracking() {
        if (!isTracking) return
        isTracking = false
        geocodeJob?.cancel()
        refineCancellationTokenSource?.cancel()
        try {
            fusedLocationClient.removeLocationUpdates(locationCallback)
        } catch (_: Exception) {
        }
        try {
            locationManager.removeUpdates(rawGpsListener)
        } catch (_: Exception) {
        }
    }

    @SuppressLint("MissingPermission")
    fun refineLocation() {
        if (!hasLocationPermission()) return
        refineCancellationTokenSource?.cancel()
        val cts = CancellationTokenSource()
        refineCancellationTokenSource = cts

        _locationData.value = _locationData.value.copy(isRefining = true)

        try {
            fusedLocationClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.token)
                .addOnSuccessListener { loc: Location? ->
                    _locationData.value = _locationData.value.copy(isRefining = false)
                    if (loc != null) {
                        evaluateAndApplyLocation(loc, forceUpdate = true)
                    }
                }
                .addOnFailureListener {
                    _locationData.value = _locationData.value.copy(isRefining = false)
                }
        } catch (_: Exception) {
            _locationData.value = _locationData.value.copy(isRefining = false)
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

    /**
     * Determines whether one Location reading is better than the current Location fix.
     * Prevents low-accuracy cell tower or stale Wi-Fi updates from corrupting an accurate GPS fix.
     */
    private fun isBetterLocation(newLocation: Location, currentBest: Location?): Boolean {
        if (currentBest == null) return true

        val timeDelta = newLocation.time - currentBest.time
        val isSignificantlyNewer = timeDelta > 15000L // 15 seconds
        val isSignificantlyOlder = timeDelta < -15000L
        val isNewer = timeDelta > 0

        if (isSignificantlyNewer) return true
        if (isSignificantlyOlder) return false

        val accuracyDelta = (newLocation.accuracy - currentBest.accuracy).toInt()
        val isMoreAccurate = accuracyDelta < 0
        val isSignificantlyLessAccurate = accuracyDelta > 20

        if (isMoreAccurate) return true
        if (isNewer && !isSignificantlyLessAccurate) return true

        return false
    }

    private fun evaluateAndApplyLocation(location: Location, forceUpdate: Boolean = false) {
        val currentBest = bestLocation

        if (forceUpdate || isBetterLocation(location, currentBest)) {
            bestLocation = location
            handleNewLocation(location)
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
            accuracyLevel = GpsAccuracyLevel.fromAccuracy(accuracy),
            speed = speed,
            provider = location.provider,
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
