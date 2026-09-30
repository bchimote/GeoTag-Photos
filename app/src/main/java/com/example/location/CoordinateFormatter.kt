package com.example.location

import com.example.data.CoordinateFormat
import com.example.data.UnitSystem
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

object CoordinateFormatter {

    fun formatLatitude(lat: Double, format: CoordinateFormat): String {
        val direction = if (lat >= 0) "N" else "S"
        val absLat = abs(lat)
        return when (format) {
            CoordinateFormat.DECIMAL -> {
                String.format(Locale.US, "%.6f° %s", absLat, direction)
            }
            CoordinateFormat.DMS -> {
                val d = absLat.toInt()
                val remM = (absLat - d) * 60.0
                val m = remM.toInt()
                val s = (remM - m) * 60.0
                String.format(Locale.US, "%d°%02d'%04.1f\" %s", d, m, s, direction)
            }
        }
    }

    fun formatLongitude(lon: Double, format: CoordinateFormat): String {
        val direction = if (lon >= 0) "E" else "W"
        val absLon = abs(lon)
        return when (format) {
            CoordinateFormat.DECIMAL -> {
                String.format(Locale.US, "%.6f° %s", absLon, direction)
            }
            CoordinateFormat.DMS -> {
                val d = absLon.toInt()
                val remM = (absLon - d) * 60.0
                val m = remM.toInt()
                val s = (remM - m) * 60.0
                String.format(Locale.US, "%d°%02d'%04.1f\" %s", d, m, s, direction)
            }
        }
    }

    fun formatCoordinates(lat: Double, lon: Double, format: CoordinateFormat): String {
        return "${formatLatitude(lat, format)}, ${formatLongitude(lon, format)}"
    }

    fun formatAltitude(altitudeMeters: Double?, unitSystem: UnitSystem): String {
        if (altitudeMeters == null) return "Alt: --"
        return when (unitSystem) {
            UnitSystem.METRIC -> String.format(Locale.US, "Alt: %.1f m", altitudeMeters)
            UnitSystem.IMPERIAL -> {
                val feet = altitudeMeters * 3.28084
                String.format(Locale.US, "Alt: %.0f ft", feet)
            }
        }
    }

    fun formatAccuracy(accuracyMeters: Float?, unitSystem: UnitSystem): String {
        if (accuracyMeters == null) return "Acc: --"
        return when (unitSystem) {
            UnitSystem.METRIC -> String.format(Locale.US, "Acc: ±%.1f m", accuracyMeters)
            UnitSystem.IMPERIAL -> {
                val feet = accuracyMeters * 3.28084f
                String.format(Locale.US, "Acc: ±%.0f ft", feet)
            }
        }
    }

    fun formatDateTime(timestamp: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
        return sdf.format(Date(timestamp))
    }

    fun formatShortDate(timestamp: Long): String {
        val sdf = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())
        return sdf.format(Date(timestamp))
    }

    fun formatHeading(azimuth: Float?, cardinal: String?, isTrueNorth: Boolean = true): String {
        if (azimuth == null) return "Heading: --"
        val card = cardinal ?: getCardinalDirection(azimuth)
        val type = if (isTrueNorth) "T" else "M"
        return String.format(Locale.US, "%d° %s (%s)", azimuth.toInt() % 360, card, type)
    }

    fun formatHeadingSimple(azimuth: Float?, cardinal: String?): String {
        if (azimuth == null) return "Heading: --"
        val card = cardinal ?: getCardinalDirection(azimuth)
        return String.format(Locale.US, "%d° %s", azimuth.toInt() % 360, card)
    }

    fun getCardinalDirection(azimuth: Float): String {
        val normalized = ((azimuth % 360) + 360) % 360
        val directions = arrayOf(
            "N", "NNE", "NE", "ENE",
            "E", "ESE", "SE", "SSE",
            "S", "SSW", "SW", "WSW",
            "W", "WNW", "NW", "NNW"
        )
        val index = ((normalized + 11.25f) / 22.5f).toInt() % 16
        return directions[index]
    }
}
