package com.example.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class CoordinateFormat {
    DECIMAL,
    DMS
}

enum class UnitSystem {
    METRIC,
    IMPERIAL
}

enum class StampStyle {
    SURVEYOR,
    MINIMAL,
    TELEMETRY,
    CLASSIC_CORNER
}

enum class StampPosition {
    BOTTOM_LEFT,
    BOTTOM_RIGHT,
    TOP_LEFT,
    TOP_RIGHT,
    BOTTOM_BAR
}

enum class CameraGridMode {
    OFF,
    RULE_OF_THIRDS,
    CROSSHAIR
}

data class UserStampSettings(
    val coordinateFormat: CoordinateFormat = CoordinateFormat.DECIMAL,
    val unitSystem: UnitSystem = UnitSystem.METRIC,
    val stampStyle: StampStyle = StampStyle.SURVEYOR,
    val stampPosition: StampPosition = StampPosition.BOTTOM_LEFT,
    val showCoordinates: Boolean = true,
    val showAddress: Boolean = true,
    val showAltitude: Boolean = true,
    val showAccuracy: Boolean = true,
    val showCompass: Boolean = true,
    val showDateTime: Boolean = true,
    val showNote: Boolean = true,
    val showCompassRose: Boolean = true,
    val useTrueNorth: Boolean = true,
    val customNote: String = "",
    val saveToGallery: Boolean = true,
    val gridMode: CameraGridMode = CameraGridMode.RULE_OF_THIRDS
)

class SettingsManager(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("geostamp_settings", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<UserStampSettings> = _settings.asStateFlow()

    private fun loadSettings(): UserStampSettings {
        return UserStampSettings(
            coordinateFormat = CoordinateFormat.valueOf(
                prefs.getString("coordinateFormat", CoordinateFormat.DECIMAL.name) ?: CoordinateFormat.DECIMAL.name
            ),
            unitSystem = UnitSystem.valueOf(
                prefs.getString("unitSystem", UnitSystem.METRIC.name) ?: UnitSystem.METRIC.name
            ),
            stampStyle = StampStyle.valueOf(
                prefs.getString("stampStyle", StampStyle.SURVEYOR.name) ?: StampStyle.SURVEYOR.name
            ),
            stampPosition = StampPosition.valueOf(
                prefs.getString("stampPosition", StampPosition.BOTTOM_LEFT.name) ?: StampPosition.BOTTOM_LEFT.name
            ),
            showCoordinates = prefs.getBoolean("showCoordinates", true),
            showAddress = prefs.getBoolean("showAddress", true),
            showAltitude = prefs.getBoolean("showAltitude", true),
            showAccuracy = prefs.getBoolean("showAccuracy", true),
            showCompass = prefs.getBoolean("showCompass", true),
            showDateTime = prefs.getBoolean("showDateTime", true),
            showNote = prefs.getBoolean("showNote", true),
            showCompassRose = prefs.getBoolean("showCompassRose", true),
            useTrueNorth = prefs.getBoolean("useTrueNorth", true),
            customNote = prefs.getString("customNote", "") ?: "",
            saveToGallery = prefs.getBoolean("saveToGallery", true),
            gridMode = CameraGridMode.valueOf(
                prefs.getString("gridMode", CameraGridMode.RULE_OF_THIRDS.name) ?: CameraGridMode.RULE_OF_THIRDS.name
            )
        )
    }

    fun updateSettings(newSettings: UserStampSettings) {
        prefs.edit()
            .putString("coordinateFormat", newSettings.coordinateFormat.name)
            .putString("unitSystem", newSettings.unitSystem.name)
            .putString("stampStyle", newSettings.stampStyle.name)
            .putString("stampPosition", newSettings.stampPosition.name)
            .putBoolean("showCoordinates", newSettings.showCoordinates)
            .putBoolean("showAddress", newSettings.showAddress)
            .putBoolean("showAltitude", newSettings.showAltitude)
            .putBoolean("showAccuracy", newSettings.showAccuracy)
            .putBoolean("showCompass", newSettings.showCompass)
            .putBoolean("showDateTime", newSettings.showDateTime)
            .putBoolean("showNote", newSettings.showNote)
            .putBoolean("showCompassRose", newSettings.showCompassRose)
            .putBoolean("useTrueNorth", newSettings.useTrueNorth)
            .putString("customNote", newSettings.customNote)
            .putBoolean("saveToGallery", newSettings.saveToGallery)
            .putString("gridMode", newSettings.gridMode.name)
            .apply()
        _settings.value = newSettings
    }

    fun setCustomNote(note: String) {
        val updated = _settings.value.copy(customNote = note)
        updateSettings(updated)
    }

    fun setStampStyle(style: StampStyle) {
        val updated = _settings.value.copy(stampStyle = style)
        updateSettings(updated)
    }

    fun toggleGridMode() {
        val next = when (_settings.value.gridMode) {
            CameraGridMode.OFF -> CameraGridMode.RULE_OF_THIRDS
            CameraGridMode.RULE_OF_THIRDS -> CameraGridMode.CROSSHAIR
            CameraGridMode.CROSSHAIR -> CameraGridMode.OFF
        }
        val updated = _settings.value.copy(gridMode = next)
        updateSettings(updated)
    }
}
