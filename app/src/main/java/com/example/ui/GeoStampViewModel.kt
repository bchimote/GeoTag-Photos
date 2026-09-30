package com.example.ui

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.camera.CameraController
import com.example.camera.WatermarkProcessor
import com.example.data.GeoPhotoDatabase
import com.example.data.GeoPhotoEntity
import com.example.data.GeoPhotoRepository
import com.example.data.SettingsManager
import com.example.data.UserStampSettings
import com.example.data.export.CsvWaypointParser
import com.example.data.export.GeoDataExporter
import com.example.data.export.SurveyPoint
import com.example.location.CompassData
import com.example.location.CompassTracker
import com.example.location.GeoLocationData
import com.example.location.LocationTracker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

sealed interface AppScreen {
    data object Camera : AppScreen
    data class Review(val photo: GeoPhotoEntity) : AppScreen
    data object Gallery : AppScreen
    data class PhotoDetail(val photoId: Long) : AppScreen
    data object Settings : AppScreen
    data object SurveyMap : AppScreen
}

class GeoStampViewModel(application: Application) : AndroidViewModel(application) {

    private val db = GeoPhotoDatabase.getDatabase(application)
    val repository = GeoPhotoRepository(db.geoPhotoDao())
    val settingsManager = SettingsManager(application)

    val locationTracker = LocationTracker(application, viewModelScope)
    val compassTracker = CompassTracker(application)

    val locationData: StateFlow<GeoLocationData> = locationTracker.locationData
    val compassData: StateFlow<CompassData> = compassTracker.compassData
    val userSettings: StateFlow<UserStampSettings> = settingsManager.settings

    val savedPhotos: StateFlow<List<GeoPhotoEntity>> = repository.allPhotos
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _surveyPoints = MutableStateFlow<List<SurveyPoint>>(emptyList())
    val surveyPoints: StateFlow<List<SurveyPoint>> = _surveyPoints.asStateFlow()

    private val _isImportingCsv = MutableStateFlow(false)
    val isImportingCsv: StateFlow<Boolean> = _isImportingCsv.asStateFlow()

    private val _importProgress = MutableStateFlow(0)
    val importProgress: StateFlow<Int> = _importProgress.asStateFlow()

    private val _currentScreen = MutableStateFlow<AppScreen>(AppScreen.Camera)
    val currentScreen: StateFlow<AppScreen> = _currentScreen.asStateFlow()

    private val _isCapturing = MutableStateFlow(false)
    val isCapturing: StateFlow<Boolean> = _isCapturing.asStateFlow()

    private val _captureMessage = MutableStateFlow<String?>(null)
    val captureMessage: StateFlow<String?> = _captureMessage.asStateFlow()

    init {
        compassTracker.start()
        locationTracker.startTracking()

        viewModelScope.launch {
            locationData.collect { loc ->
                if (loc.isFixAcquired) {
                    compassTracker.updateLocationForDeclination(loc.latitude, loc.longitude, loc.altitude)
                }
            }
        }

        viewModelScope.launch {
            userSettings.collect { s ->
                compassTracker.setUseTrueNorth(s.useTrueNorth)
            }
        }
    }

    fun refineGpsLocation() {
        locationTracker.refineLocation()
    }

    override fun onCleared() {
        super.onCleared()
        compassTracker.stop()
        locationTracker.stopTracking()
    }

    fun navigateTo(screen: AppScreen) {
        _currentScreen.value = screen
    }

    fun onPermissionsResult() {
        locationTracker.refreshGpsStatus()
    }

    fun capturePhoto(cameraController: CameraController) {
        if (_isCapturing.value) return
        _isCapturing.value = true
        _captureMessage.value = "Stamping telemetry..."

        viewModelScope.launch {
            try {
                // 1. Take raw photo from camera
                val rawFile = cameraController.takePhoto()

                // 2. Read live data snapshot
                val locSnapshot = locationData.value
                val compSnapshot = compassData.value
                val settingsSnapshot = userSettings.value
                val now = System.currentTimeMillis()

                // 3. Process watermark onto bitmap and save
                val result = WatermarkProcessor.processAndStampPhoto(
                    context = getApplication(),
                    rawPhotoFile = rawFile,
                    locationData = locSnapshot,
                    compassData = compSnapshot,
                    settings = settingsSnapshot,
                    captureTime = now
                )

                // 4. Record into Room database
                val entity = GeoPhotoEntity(
                    filePath = result.file.absolutePath,
                    mediaStoreUri = result.mediaStoreUri?.toString(),
                    latitude = locSnapshot.latitude,
                    longitude = locSnapshot.longitude,
                    altitude = locSnapshot.altitude,
                    accuracy = locSnapshot.accuracy,
                    heading = if (compSnapshot.isSensorAvailable) compSnapshot.azimuthDegrees else null,
                    cardinalDirection = if (compSnapshot.isSensorAvailable) compSnapshot.cardinalDirection else null,
                    address = locSnapshot.addressLine,
                    locality = locSnapshot.locality,
                    country = locSnapshot.countryName,
                    timestamp = now,
                    note = settingsSnapshot.customNote,
                    stampStyle = settingsSnapshot.stampStyle.name,
                    stampPosition = settingsSnapshot.stampPosition.name
                )
                val id = repository.insert(entity)
                val savedEntity = entity.copy(id = id)

                _isCapturing.value = false
                _captureMessage.value = null
                // Open post-capture review
                _currentScreen.value = AppScreen.Review(savedEntity)
            } catch (e: Exception) {
                _isCapturing.value = false
                _captureMessage.value = "Capture failed: ${e.localizedMessage}"
            }
        }
    }

    fun retakePhoto(photo: GeoPhotoEntity) {
        viewModelScope.launch {
            repository.delete(photo)
            _currentScreen.value = AppScreen.Camera
        }
    }

    fun keepAndReturnToCamera() {
        _currentScreen.value = AppScreen.Camera
    }

    fun deletePhoto(photo: GeoPhotoEntity) {
        viewModelScope.launch {
            repository.delete(photo)
            if (_currentScreen.value is AppScreen.PhotoDetail) {
                _currentScreen.value = AppScreen.Gallery
            }
        }
    }

    fun updatePhotoNote(photo: GeoPhotoEntity, newNote: String) {
        viewModelScope.launch {
            repository.update(photo.copy(note = newNote))
        }
    }

    fun sharePhoto(context: Context, photo: GeoPhotoEntity) {
        try {
            val file = File(photo.filePath)
            if (!file.exists()) return

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/jpeg"
                putExtra(Intent.EXTRA_STREAM, uri)
                val textBuilder = StringBuilder()
                textBuilder.append("GeoStamp Photo\n")
                if (photo.address != null) textBuilder.append("${photo.address}\n")
                textBuilder.append("Lat/Lon: ${photo.latitude}, ${photo.longitude}\n")
                if (photo.note.isNotBlank()) textBuilder.append("Note: ${photo.note}\n")
                putExtra(Intent.EXTRA_TEXT, textBuilder.toString())
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            val chooser = Intent.createChooser(shareIntent, "Share GeoStamp Photo").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun openInMaps(context: Context, latitude: Double, longitude: Double, label: String = "GeoStamp") {
        try {
            val uri = Uri.parse("geo:$latitude,$longitude?q=$latitude,$longitude($label)")
            val mapIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(mapIntent)
        } catch (_: Exception) {
            val webUri = Uri.parse("https://www.google.com/maps/search/?api=1&query=$latitude,$longitude")
            val webIntent = Intent(Intent.ACTION_VIEW, webUri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(webIntent)
        }
    }

    fun openInGoogleEarth(context: Context, latitude: Double, longitude: Double) {
        val earthWebUrl = "https://earth.google.com/web/@$latitude,$longitude,300a,800d,35y,0h,45t,0r"
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(earthWebUrl)).apply {
                setPackage("com.google.earth")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse(earthWebUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(browserIntent)
        }
    }

    suspend fun importCsvFile(uri: Uri): Int = withContext(Dispatchers.IO) {
        _isImportingCsv.value = true
        _importProgress.value = 0
        try {
            val contentResolver = getApplication<Application>().contentResolver
            val inputStream = contentResolver.openInputStream(uri) ?: return@withContext 0
            val parsed = CsvWaypointParser.parseStreaming(inputStream) { count ->
                _importProgress.value = count
            }
            inputStream.close()
            withContext(Dispatchers.Main) {
                _surveyPoints.value = parsed
            }
            parsed.size
        } catch (e: Exception) {
            e.printStackTrace()
            0
        } finally {
            _isImportingCsv.value = false
        }
    }

    fun loadSampleSurveyPoints() {
        val loc = locationData.value
        val samples = CsvWaypointParser.getSampleWaypoints(loc.latitude, loc.longitude)
        _surveyPoints.value = samples
    }

    fun clearSurveyPoints() {
        _surveyPoints.value = emptyList()
    }

    fun exportPhotosCsv(context: Context) {
        viewModelScope.launch {
            val photos = savedPhotos.value
            if (photos.isEmpty()) {
                _captureMessage.value = "No photos to export"
                return@launch
            }
            try {
                val file = GeoDataExporter.exportToCsv(context, photos)
                GeoDataExporter.shareExportedFile(context, file, "text/csv", "GeoStamp Photos CSV")
            } catch (e: Exception) {
                _captureMessage.value = "CSV Export failed: ${e.localizedMessage}"
            }
        }
    }

    fun exportPhotosKml(context: Context) {
        viewModelScope.launch {
            val photos = savedPhotos.value
            if (photos.isEmpty()) {
                _captureMessage.value = "No photos to export"
                return@launch
            }
            try {
                val file = GeoDataExporter.exportToKml(context, photos)
                GeoDataExporter.shareExportedFile(context, file, "application/vnd.google-earth.kml+xml", "GeoStamp Points KML")
            } catch (e: Exception) {
                _captureMessage.value = "KML Export failed: ${e.localizedMessage}"
            }
        }
    }

    fun exportPhotosKmz(context: Context) {
        viewModelScope.launch {
            val photos = savedPhotos.value
            if (photos.isEmpty()) {
                _captureMessage.value = "No photos to export"
                return@launch
            }
            try {
                val file = GeoDataExporter.exportToKmz(context, photos)
                GeoDataExporter.shareExportedFile(context, file, "application/vnd.google-earth.kmz", "GeoStamp Field Photos KMZ")
            } catch (e: Exception) {
                _captureMessage.value = "KMZ Export failed: ${e.localizedMessage}"
            }
        }
    }

    fun clearCaptureMessage() {
        _captureMessage.value = null
    }

    class Factory(private val app: Application) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return GeoStampViewModel(app) as T
        }
    }
}
