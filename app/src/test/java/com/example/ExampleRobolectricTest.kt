package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.CoordinateFormat
import com.example.data.SettingsManager
import com.example.data.StampPosition
import com.example.data.StampStyle
import com.example.data.UnitSystem
import com.example.location.CoordinateFormatter
import com.example.location.GeoLocationData
import com.example.location.GpsAccuracyLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExampleRobolectricTest {

    @Test
    fun testAppNameString() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("GeoStamp Camera", appName)
    }

    @Test
    fun testCoordinateFormatterDecimal() {
        val lat = 37.774929
        val lon = -122.419416

        val latFormatted = CoordinateFormatter.formatLatitude(lat, CoordinateFormat.DECIMAL)
        val lonFormatted = CoordinateFormatter.formatLongitude(lon, CoordinateFormat.DECIMAL)
        val full = CoordinateFormatter.formatCoordinates(lat, lon, CoordinateFormat.DECIMAL)

        assertTrue(latFormatted.contains("37.774929° N"))
        assertTrue(lonFormatted.contains("122.419416° W"))
        assertTrue(full.contains("37.774929° N, 122.419416° W"))
    }

    @Test
    fun testCoordinateFormatterDms() {
        val lat = 37.774929
        val lon = -122.419416

        val latFormatted = CoordinateFormatter.formatLatitude(lat, CoordinateFormat.DMS)
        val lonFormatted = CoordinateFormatter.formatLongitude(lon, CoordinateFormat.DMS)

        assertTrue(latFormatted.contains("37°46'"))
        assertTrue(latFormatted.contains("N"))
        assertTrue(lonFormatted.contains("122°25'"))
        assertTrue(lonFormatted.contains("W"))
    }

    @Test
    fun testAltitudeAndAccuracyFormatting() {
        val altMetric = CoordinateFormatter.formatAltitude(150.0, UnitSystem.METRIC)
        val altImperial = CoordinateFormatter.formatAltitude(150.0, UnitSystem.IMPERIAL)
        val altNull = CoordinateFormatter.formatAltitude(null, UnitSystem.METRIC)

        assertTrue(altMetric.contains("150.0 m"))
        assertTrue(altImperial.contains("492 ft"))
        assertEquals("Alt: --", altNull)

        val accMetric = CoordinateFormatter.formatAccuracy(4.5f, UnitSystem.METRIC)
        val accImperial = CoordinateFormatter.formatAccuracy(4.5f, UnitSystem.IMPERIAL)
        val accNull = CoordinateFormatter.formatAccuracy(null, UnitSystem.METRIC)

        assertTrue(accMetric.contains("±4.5 m"))
        assertTrue(accImperial.contains("±15 ft"))
        assertEquals("Acc: --", accNull)
    }

    @Test
    fun testCompassCardinalDirections() {
        assertEquals("N", CoordinateFormatter.getCardinalDirection(0f))
        assertEquals("N", CoordinateFormatter.getCardinalDirection(359f))
        assertEquals("E", CoordinateFormatter.getCardinalDirection(90f))
        assertEquals("S", CoordinateFormatter.getCardinalDirection(180f))
        assertEquals("W", CoordinateFormatter.getCardinalDirection(270f))
        assertEquals("NE", CoordinateFormatter.getCardinalDirection(45f))
        assertEquals("NW", CoordinateFormatter.getCardinalDirection(315f))
    }

    @Test
    fun testHeadingFormattingWithNorthType() {
        val trueHeading = CoordinateFormatter.formatHeading(270f, "W", isTrueNorth = true)
        val magHeading = CoordinateFormatter.formatHeading(270f, "W", isTrueNorth = false)

        assertTrue(trueHeading.contains("270° W (T)"))
        assertTrue(magHeading.contains("270° W (M)"))
    }

    @Test
    fun testGpsAccuracyLevels() {
        assertEquals(GpsAccuracyLevel.EXCELLENT, GpsAccuracyLevel.fromAccuracy(2.1f))
        assertEquals(GpsAccuracyLevel.EXCELLENT, GpsAccuracyLevel.fromAccuracy(3.9f))
        assertEquals(GpsAccuracyLevel.GOOD, GpsAccuracyLevel.fromAccuracy(5.5f))
        assertEquals(GpsAccuracyLevel.GOOD, GpsAccuracyLevel.fromAccuracy(9.8f))
        assertEquals(GpsAccuracyLevel.MODERATE, GpsAccuracyLevel.fromAccuracy(14.0f))
        assertEquals(GpsAccuracyLevel.COARSE, GpsAccuracyLevel.fromAccuracy(35.0f))
        assertEquals(GpsAccuracyLevel.UNKNOWN, GpsAccuracyLevel.fromAccuracy(null))
    }

    @Test
    fun testSettingsPersistence() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val settingsManager = SettingsManager(context)

        val initial = settingsManager.settings.value
        assertEquals(CoordinateFormat.DECIMAL, initial.coordinateFormat)

        val updated = initial.copy(
            coordinateFormat = CoordinateFormat.DMS,
            unitSystem = UnitSystem.IMPERIAL,
            stampStyle = StampStyle.MINIMAL,
            stampPosition = StampPosition.TOP_RIGHT,
            useTrueNorth = true,
            customNote = "Robolectric Site 101"
        )
        settingsManager.updateSettings(updated)

        val reloaded = SettingsManager(context).settings.value
        assertEquals(CoordinateFormat.DMS, reloaded.coordinateFormat)
        assertEquals(UnitSystem.IMPERIAL, reloaded.unitSystem)
        assertEquals(StampStyle.MINIMAL, reloaded.stampStyle)
        assertEquals(StampPosition.TOP_RIGHT, reloaded.stampPosition)
        assertTrue(reloaded.useTrueNorth)
        assertEquals("Robolectric Site 101", reloaded.customNote)
    }

    @Test
    fun testGeoLocationDataDefaults() {
        val loc = GeoLocationData()
        assertFalse(loc.isFixAcquired)
        assertFalse(loc.hasPermission)
        assertFalse(loc.isGpsEnabled)
        assertEquals(GpsAccuracyLevel.UNKNOWN, loc.accuracyLevel)
        assertEquals(null, loc.altitude)
        assertEquals(null, loc.accuracy)
        assertEquals(null, loc.addressLine)
    }
}
