package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.CoordinateFormat
import com.example.data.GeoPhotoEntity
import com.example.data.SettingsManager
import com.example.data.StampPosition
import com.example.data.StampStyle
import com.example.data.UnitSystem
import com.example.data.export.CsvWaypointParser
import com.example.data.export.GeoDataExporter
import com.example.location.CoordinateFormatter
import com.example.location.GeoLocationData
import com.example.location.GpsAccuracyLevel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.util.zip.ZipFile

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

    @Test
    fun testCsvWaypointParser() {
        val csvData = """
            name,latitude,longitude,altitude,description
            Benchmark Point 1,37.774929,-122.419416,45.2,North Survey Point
            Boundary Marker 2,37.781200,-122.411000,48.0,Corner Property Mark
        """.trimIndent()

        val points = CsvWaypointParser.parse(ByteArrayInputStream(csvData.toByteArray()))
        assertEquals(2, points.size)

        val p1 = points[0]
        assertEquals("Benchmark Point 1", p1.name)
        assertEquals(37.774929, p1.latitude, 0.000001)
        assertEquals(-122.419416, p1.longitude, 0.000001)
        assertEquals(45.2, p1.altitude ?: 0.0, 0.01)
        assertEquals("North Survey Point", p1.description)

        val p2 = points[1]
        assertEquals("Boundary Marker 2", p2.name)
        assertEquals(37.781200, p2.latitude, 0.000001)
    }

    @Test
    fun testCsvWaypointParserSemicolonAndQuotes() {
        val csvData = """
            "station";"lat";"lon";"desc"
            "Station Alpha";34.0522;-118.2437;"Downtown inspection"
        """.trimIndent()

        val points = CsvWaypointParser.parse(ByteArrayInputStream(csvData.toByteArray()))
        assertEquals(1, points.size)
        assertEquals("Station Alpha", points[0].name)
        assertEquals(34.0522, points[0].latitude, 0.0001)
        assertEquals(-118.2437, points[0].longitude, 0.0001)
    }

    @Test
    fun testGeoDataExporterCsvAndKml() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dummyPhoto = GeoPhotoEntity(
            id = 1,
            filePath = context.filesDir.resolve("dummy.jpg").apply { writeText("fake image data") }.absolutePath,
            latitude = 37.7749,
            longitude = -122.4194,
            altitude = 120.5,
            accuracy = 3.2f,
            heading = 245f,
            cardinalDirection = "WSW",
            address = "742 Evergreen Terrace",
            locality = "Springfield",
            country = "USA",
            timestamp = 1700000000000L,
            note = "Site Tower #1"
        )

        // 1. Test CSV export
        val csvFile = GeoDataExporter.exportToCsv(context, listOf(dummyPhoto))
        assertTrue(csvFile.exists())
        val csvContent = csvFile.readText()
        assertTrue(csvContent.contains("Site Tower #1"))
        assertTrue(csvContent.contains("37.7749"))
        assertTrue(csvContent.contains("-122.4194"))
        assertTrue(csvContent.contains("742 Evergreen Terrace"))

        // 2. Test KML export
        val kmlFile = GeoDataExporter.exportToKml(context, listOf(dummyPhoto))
        assertTrue(kmlFile.exists())
        val kmlContent = kmlFile.readText()
        assertTrue(kmlContent.contains("<kml"))
        assertTrue(kmlContent.contains("<Placemark>"))
        assertTrue(kmlContent.contains("Site Tower #1"))
        assertTrue(kmlContent.contains("-122.4194,37.7749,120.5"))

        // 3. Test KMZ export
        val kmzFile = GeoDataExporter.exportToKmz(context, listOf(dummyPhoto))
        assertTrue(kmzFile.exists())
        val zip = ZipFile(kmzFile)
        assertNotNull(zip.getEntry("doc.kml"))
        assertNotNull(zip.getEntry("photos/dummy.jpg"))
        zip.close()
    }
}
