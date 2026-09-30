package com.example.data.export

import java.io.InputStream
import java.util.Locale

object CsvWaypointParser {

    data class ParseResult(
        val points: List<SurveyPoint>,
        val errorMessage: String? = null
    )

    fun parse(inputStream: InputStream): List<SurveyPoint> {
        return parseStreaming(inputStream)
    }

    fun parseStreaming(
        inputStream: InputStream,
        maxPoints: Int = 50000,
        onProgress: ((Int) -> Unit)? = null
    ): List<SurveyPoint> {
        val reader = inputStream.bufferedReader()
        val firstLine = reader.readLine()?.replace("\uFEFF", "")?.trim() ?: return emptyList()
        if (firstLine.isBlank()) return emptyList()

        val delimiter = detectDelimiter(firstLine)
        val firstRowTokens = splitCsvLine(firstLine, delimiter)

        val headerMap = mutableMapOf<String, Int>()
        firstRowTokens.forEachIndexed { index, token ->
            headerMap[cleanHeader(token)] = index
        }

        val latIndex = findLatColumn(headerMap, firstRowTokens)
        val lonIndex = findLonColumn(headerMap, firstRowTokens)
        val nameIndex = findNameColumn(headerMap)
        val altIndex = findAltColumn(headerMap)
        val descIndex = findDescColumn(headerMap)

        val isHeaderPresent = latIndex != null && lonIndex != null && latIndex != lonIndex
        val finalLatIdx: Int
        val finalLonIdx: Int
        val finalNameIdx: Int?
        val finalAltIdx: Int?
        val finalDescIdx: Int?

        val points = ArrayList<SurveyPoint>(1024)

        if (isHeaderPresent) {
            finalLatIdx = latIndex
            finalLonIdx = lonIndex
            finalNameIdx = nameIndex
            finalAltIdx = altIndex
            finalDescIdx = descIndex
        } else {
            val firstLat = parseFlexibleCoordinate(firstRowTokens.getOrNull(0) ?: "")
            val firstLon = parseFlexibleCoordinate(firstRowTokens.getOrNull(1) ?: "")
            if (firstLat != null && firstLon != null) {
                finalLatIdx = 0
                finalLonIdx = 1
                finalNameIdx = if (firstRowTokens.size > 2 && parseFlexibleCoordinate(firstRowTokens[2]) == null) 2 else null
                finalAltIdx = if (firstRowTokens.size > 2 && parseFlexibleCoordinate(firstRowTokens[2]) != null) 2 else null
                finalDescIdx = if (firstRowTokens.size > 3) 3 else null

                points.add(
                    SurveyPoint(
                        id = "WP_1",
                        name = finalNameIdx?.let { firstRowTokens.getOrNull(it) }?.cleanCell()?.ifBlank { null } ?: "Waypoint #1",
                        latitude = firstLat,
                        longitude = firstLon,
                        altitude = finalAltIdx?.let { firstRowTokens.getOrNull(it)?.cleanCell()?.toDoubleOrNull() },
                        description = finalDescIdx?.let { firstRowTokens.getOrNull(it)?.cleanCell() } ?: ""
                    )
                )
            } else {
                return emptyList()
            }
        }

        var line = reader.readLine()
        var rowCount = points.size
        while (line != null && points.size < maxPoints) {
            val trimmed = line.trim()
            if (trimmed.isNotEmpty()) {
                val tokens = splitCsvLine(trimmed, delimiter)
                val rawLat = tokens.getOrNull(finalLatIdx) ?: ""
                val rawLon = tokens.getOrNull(finalLonIdx) ?: ""

                var lat = parseFlexibleCoordinate(rawLat)
                var lon = parseFlexibleCoordinate(rawLon)

                if (lat != null && lon != null) {
                    if ((lat > 90.0 || lat < -90.0) && (lon >= -90.0 && lon <= 90.0)) {
                        val temp = lat
                        lat = lon
                        lon = temp
                    }

                    if (lat in -90.0..90.0 && lon in -180.0..180.0) {
                        val name = finalNameIdx?.let { tokens.getOrNull(it) }?.cleanCell()?.ifBlank { null }
                            ?: "Waypoint #${points.size + 1}"
                        val alt = finalAltIdx?.let { tokens.getOrNull(it)?.cleanCell()?.toDoubleOrNull() }
                        val desc = finalDescIdx?.let { tokens.getOrNull(it)?.cleanCell() } ?: ""

                        points.add(
                            SurveyPoint(
                                id = "WP_${points.size + 1}",
                                name = name,
                                latitude = lat,
                                longitude = lon,
                                altitude = alt,
                                description = desc
                            )
                        )

                        rowCount++
                        if (rowCount % 250 == 0) {
                            onProgress?.invoke(rowCount)
                        }
                    }
                }
            }
            line = reader.readLine()
        }

        return points
    }

    fun parseWithDiagnostics(inputStream: InputStream): ParseResult {
        val rawLines = try {
            inputStream.bufferedReader().readLines()
                .map { it.replace("\uFEFF", "").trim() } // Strip UTF-8 BOM
                .filter { it.isNotBlank() }
        } catch (e: Exception) {
            return ParseResult(emptyList(), "Failed to read CSV file: ${e.localizedMessage}")
        }

        if (rawLines.isEmpty()) {
            return ParseResult(emptyList(), "CSV file is empty")
        }

        val delimiter = detectDelimiter(rawLines.first())
        val firstRowTokens = splitCsvLine(rawLines.first(), delimiter)

        val headerMap = mutableMapOf<String, Int>()
        firstRowTokens.forEachIndexed { index, token ->
            val clean = cleanHeader(token)
            headerMap[clean] = index
        }

        val latIndex = findLatColumn(headerMap, firstRowTokens)
        val lonIndex = findLonColumn(headerMap, firstRowTokens)
        val nameIndex = findNameColumn(headerMap)
        val altIndex = findAltColumn(headerMap)
        val descIndex = findDescColumn(headerMap)

        val startIndex: Int
        val finalLatIdx: Int
        val finalLonIdx: Int
        val finalNameIdx: Int?
        val finalAltIdx: Int?
        val finalDescIdx: Int?

        if (latIndex != null && lonIndex != null && latIndex != lonIndex) {
            // First row was identified as a valid header
            startIndex = 1
            finalLatIdx = latIndex
            finalLonIdx = lonIndex
            finalNameIdx = nameIndex
            finalAltIdx = altIndex
            finalDescIdx = descIndex
        } else {
            // Check if first row is raw numbers without header
            val firstLat = parseFlexibleCoordinate(firstRowTokens.getOrNull(0) ?: "")
            val firstLon = parseFlexibleCoordinate(firstRowTokens.getOrNull(1) ?: "")
            if (firstLat != null && firstLon != null) {
                startIndex = 0
                finalLatIdx = 0
                finalLonIdx = 1
                finalNameIdx = if (firstRowTokens.size > 2 && parseFlexibleCoordinate(firstRowTokens[2]) == null) 2 else null
                finalAltIdx = if (firstRowTokens.size > 2 && parseFlexibleCoordinate(firstRowTokens[2]) != null) 2 else null
                finalDescIdx = if (firstRowTokens.size > 3) 3 else null
            } else {
                return ParseResult(
                    emptyList(),
                    "Could not find Latitude & Longitude columns in header: [${firstRowTokens.joinToString(", ")}]"
                )
            }
        }

        val points = mutableListOf<SurveyPoint>()

        for (i in startIndex until rawLines.size) {
            val line = rawLines[i]
            val tokens = splitCsvLine(line, delimiter)
            if (tokens.isEmpty()) continue

            val rawLat = tokens.getOrNull(finalLatIdx) ?: ""
            val rawLon = tokens.getOrNull(finalLonIdx) ?: ""

            var lat = parseFlexibleCoordinate(rawLat)
            var lon = parseFlexibleCoordinate(rawLon)

            if (lat != null && lon != null) {
                // Sanity check: Latitude must be between -90 and 90, Longitude between -180 and 180
                // If inverted (lat > 90 and lon <= 90), swap them
                if ((lat > 90.0 || lat < -90.0) && (lon >= -90.0 && lon <= 90.0)) {
                    val temp = lat
                    lat = lon
                    lon = temp
                }

                if (lat in -90.0..90.0 && lon in -180.0..180.0) {
                    val name = finalNameIdx?.let { tokens.getOrNull(it) }?.cleanCell()?.ifBlank { null }
                        ?: "Waypoint #${points.size + 1}"
                    val alt = finalAltIdx?.let { tokens.getOrNull(it)?.cleanCell()?.toDoubleOrNull() }
                    val desc = finalDescIdx?.let { tokens.getOrNull(it)?.cleanCell() } ?: ""

                    points.add(
                        SurveyPoint(
                            id = "WP_${points.size + 1}",
                            name = name,
                            latitude = lat,
                            longitude = lon,
                            altitude = alt,
                            description = desc
                        )
                    )
                }
            }
        }

        return if (points.isEmpty()) {
            ParseResult(emptyList(), "Found valid columns, but no valid coordinate rows could be parsed")
        } else {
            ParseResult(points, null)
        }
    }

    private fun cleanHeader(token: String): String {
        return token.lowercase(Locale.ROOT)
            .replace("\"", "")
            .replace("\'", "")
            .replace(" ", "_")
            .replace("-", "_")
            .replace(".", "")
            .replace("(", "")
            .replace(")", "")
            .trim()
    }

    private fun String.cleanCell(): String {
        return this.replace("\"", "").trim()
    }

    private fun detectDelimiter(line: String): Char {
        val commaCount = line.count { it == ',' }
        val semiCount = line.count { it == ';' }
        val tabCount = line.count { it == '\t' }
        val pipeCount = line.count { it == '|' }

        return when {
            semiCount > commaCount && semiCount > tabCount && semiCount > pipeCount -> ';'
            tabCount > commaCount && tabCount > semiCount && tabCount > pipeCount -> '\t'
            pipeCount > commaCount && pipeCount > semiCount && pipeCount > tabCount -> '|'
            else -> ','
        }
    }

    private fun splitCsvLine(line: String, delimiter: Char): List<String> {
        val tokens = mutableListOf<String>()
        val sb = StringBuilder()
        var inQuotes = false

        for (ch in line) {
            when {
                ch == '\"' -> inQuotes = !inQuotes
                ch == delimiter && !inQuotes -> {
                    tokens.add(sb.toString().trim())
                    sb.clear()
                }
                else -> sb.append(ch)
            }
        }
        tokens.add(sb.toString().trim())
        return tokens
    }

    private fun findLatColumn(headerMap: Map<String, Int>, rawTokens: List<String>): Int? {
        val exactLatNames = listOf(
            "latitude", "lat", "lat_dd", "latitude_dd", "latitude_deg", "lat_deg",
            "gps_latitude", "gps_lat", "point_latitude", "point_lat", "northing",
            "y", "point_y", "coord_y", "y_coord", "y_coordinate", "geo_latitude", "geo_lat"
        )

        for (target in exactLatNames) {
            headerMap[target]?.let { return it }
        }

        // Fuzzy match: starts with lat
        for ((key, index) in headerMap) {
            if (key.startsWith("lat") && !key.contains("long") && !key.contains("lng")) {
                return index
            }
        }

        return null
    }

    private fun findLonColumn(headerMap: Map<String, Int>, rawTokens: List<String>): Int? {
        val exactLonNames = listOf(
            "longitude", "long", "lon", "lng", "lon_dd", "longitude_dd", "longitude_deg", "lon_deg",
            "gps_longitude", "gps_lon", "gps_lng", "point_longitude", "point_lon", "point_lng", "easting",
            "x", "point_x", "coord_x", "x_coord", "x_coordinate", "geo_longitude", "geo_lon"
        )

        for (target in exactLonNames) {
            headerMap[target]?.let { return it }
        }

        // Fuzzy match: starts with lon or lng
        for ((key, index) in headerMap) {
            if ((key.startsWith("lon") || key.startsWith("lng") || key.startsWith("long")) && !key.contains("lat")) {
                return index
            }
        }

        return null
    }

    private fun findNameColumn(headerMap: Map<String, Int>): Int? {
        val exactNames = listOf(
            "name", "point_name", "pt_name", "point_id", "station", "waypoint", "title", "label",
            "site", "marker", "code", "benchmark", "id", "tag"
        )
        for (target in exactNames) {
            headerMap[target]?.let { return it }
        }
        for ((key, index) in headerMap) {
            if (key.contains("name") || key.contains("station") || key.contains("point")) {
                return index
            }
        }
        return null
    }

    private fun findAltColumn(headerMap: Map<String, Int>): Int? {
        val exactNames = listOf(
            "altitude", "alt", "elevation", "elev", "height", "z", "z_coord", "altitude_m", "elevation_m"
        )
        for (target in exactNames) {
            headerMap[target]?.let { return it }
        }
        for ((key, index) in headerMap) {
            if (key.startsWith("alt") || key.startsWith("elev") || key.startsWith("height")) {
                return index
            }
        }
        return null
    }

    private fun findDescColumn(headerMap: Map<String, Int>): Int? {
        val exactNames = listOf(
            "description", "desc", "note", "notes", "remarks", "comment", "details", "memo"
        )
        for (target in exactNames) {
            headerMap[target]?.let { return it }
        }
        for ((key, index) in headerMap) {
            if (key.contains("desc") || key.contains("note") || key.contains("remark")) {
                return index
            }
        }
        return null
    }

    /**
     * Parses standard decimal numbers (37.7749), signed numbers (-122.4194),
     * numbers with cardinal letters ("37.7749 N", "122.4194 W"),
     * and degrees-minutes-seconds (37°46'29"N).
     */
    fun parseFlexibleCoordinate(raw: String): Double? {
        val clean = raw.replace("\"", "").replace("\'", "'").trim()
        if (clean.isBlank()) return null

        // 1. Direct double parse
        clean.toDoubleOrNull()?.let { return it }

        // 2. Cardinal suffix or prefix: e.g. "37.7749 N" or "N37.7749" or "122.4194 W"
        val upper = clean.uppercase(Locale.ROOT)
        val isNegative = upper.contains("S") || upper.contains("W") || upper.startsWith("-")

        // 3. DMS parse: contains degree symbol '°'
        if (upper.contains("°")) {
            val dmsMatch = Regex("""([+-]?\d+)[°\s]+(\d+)?['\s]*([\d.]+)?["\s]*([NSEW])?""").find(upper)
            if (dmsMatch != null) {
                val deg = dmsMatch.groupValues[1].toDoubleOrNull() ?: 0.0
                val min = dmsMatch.groupValues.getOrNull(2)?.toDoubleOrNull() ?: 0.0
                val sec = dmsMatch.groupValues.getOrNull(3)?.toDoubleOrNull() ?: 0.0
                val hemisphere = dmsMatch.groupValues.getOrNull(4)?.uppercase(Locale.ROOT) ?: ""

                var decimal = Math.abs(deg) + (min / 60.0) + (sec / 3600.0)
                if (deg < 0 || hemisphere == "S" || hemisphere == "W" || isNegative) {
                    decimal = -decimal
                }
                return decimal
            }
        }

        // 4. Strip everything except digits, decimal point, minus
        val numericOnly = upper.replace("[^0-9.-]".toRegex(), "")
        numericOnly.toDoubleOrNull()?.let { value ->
            return if (isNegative && value > 0) -value else value
        }

        return null
    }

    fun getSampleWaypoints(userLat: Double, userLon: Double): List<SurveyPoint> {
        val baseLat = if (userLat != 0.0) userLat else 37.7749
        val baseLon = if (userLon != 0.0) userLon else -122.4194

        return listOf(
            SurveyPoint(
                id = "SP_01",
                name = "Benchmark Monument A-1",
                latitude = baseLat + 0.0015,
                longitude = baseLon + 0.0012,
                altitude = 48.5,
                description = "Primary geodetic elevation control point"
            ),
            SurveyPoint(
                id = "SP_02",
                name = "Boundary Iron Pin #4",
                latitude = baseLat - 0.0018,
                longitude = baseLon + 0.0024,
                altitude = 51.0,
                description = "Northeast property parcel corner monument"
            ),
            SurveyPoint(
                id = "SP_03",
                name = "Drainage Invert West",
                latitude = baseLat + 0.0010,
                longitude = baseLon - 0.0021,
                altitude = 42.3,
                description = "Culvert pipe invert inspection station"
            ),
            SurveyPoint(
                id = "SP_04",
                name = "Structure Pier Baseline",
                latitude = baseLat - 0.0012,
                longitude = baseLon - 0.0016,
                altitude = 46.8,
                description = "Foundation pier alignment benchmark"
            ),
            SurveyPoint(
                id = "SP_05",
                name = "Utility Vault Access",
                latitude = baseLat + 0.0025,
                longitude = baseLon - 0.0005,
                altitude = 44.0,
                description = "Subsurface utility line marker"
            )
        )
    }
}
