package com.example.data.export

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.data.CoordinateFormat
import com.example.data.GeoPhotoEntity
import com.example.location.CoordinateFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object GeoDataExporter {

    private fun getExportDir(context: Context): File {
        val dir = File(context.cacheDir, "exports")
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    suspend fun exportToCsv(context: Context, photos: List<GeoPhotoEntity>): File = withContext(Dispatchers.IO) {
        val exportDir = getExportDir(context)
        val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val file = File(exportDir, "GeoStamp_Export_${timeStamp}.csv")

        file.printWriter().use { writer ->
            // CSV Header
            writer.println(
                "ID,File_Name,Timestamp,Date_Time,Latitude_Dec,Longitude_Dec,Latitude_DMS,Longitude_DMS,Altitude_m,Altitude_ft,Accuracy_m,Heading_deg,Cardinal,Address,Locality,Country,Note,Stamp_Style"
            )

            for (p in photos) {
                val fileName = File(p.filePath).name
                val dateTimeStr = CoordinateFormatter.formatDateTime(p.timestamp)
                val latDms = CoordinateFormatter.formatLatitude(p.latitude, CoordinateFormat.DMS)
                val lonDms = CoordinateFormatter.formatLongitude(p.longitude, CoordinateFormat.DMS)
                val altMeters = p.altitude?.let { String.format(Locale.US, "%.1f", it) } ?: ""
                val altFeet = p.altitude?.let { String.format(Locale.US, "%.0f", it * 3.28084) } ?: ""
                val accuracyM = p.accuracy?.let { String.format(Locale.US, "%.1f", it) } ?: ""
                val headingStr = p.heading?.let { String.format(Locale.US, "%.1f", it) } ?: ""
                val cardinalStr = p.cardinalDirection ?: ""
                val cleanAddress = escapeCsv(p.address ?: "")
                val cleanLocality = escapeCsv(p.locality ?: "")
                val cleanCountry = escapeCsv(p.country ?: "")
                val cleanNote = escapeCsv(p.note)

                writer.println(
                    "${p.id},\"$fileName\",${p.timestamp},\"$dateTimeStr\",${p.latitude},${p.longitude},\"$latDms\",\"$lonDms\",$altMeters,$altFeet,$accuracyM,$headingStr,\"$cardinalStr\",$cleanAddress,$cleanLocality,$cleanCountry,$cleanNote,\"${p.stampStyle}\""
                )
            }
        }

        file
    }

    suspend fun exportToKml(context: Context, photos: List<GeoPhotoEntity>): File = withContext(Dispatchers.IO) {
        val exportDir = getExportDir(context)
        val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val file = File(exportDir, "GeoStamp_Points_${timeStamp}.kml")

        file.printWriter().use { writer ->
            writer.println(buildKmlContent(photos, isKmz = false))
        }

        file
    }

    suspend fun exportToKmz(context: Context, photos: List<GeoPhotoEntity>): File = withContext(Dispatchers.IO) {
        val exportDir = getExportDir(context)
        val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val kmzFile = File(exportDir, "GeoStamp_Bundle_${timeStamp}.kmz")

        ZipOutputStream(FileOutputStream(kmzFile)).use { zos ->
            // 1. Write doc.kml entry
            val kmlContent = buildKmlContent(photos, isKmz = true)
            zos.putNextEntry(ZipEntry("doc.kml"))
            zos.write(kmlContent.toByteArray(Charsets.UTF_8))
            zos.closeEntry()

            // 2. Write each photo into photos/
            val buffer = ByteArray(8192)
            for (p in photos) {
                val photoFile = File(p.filePath)
                if (photoFile.exists()) {
                    val entryName = "photos/${photoFile.name}"
                    zos.putNextEntry(ZipEntry(entryName))
                    FileInputStream(photoFile).use { fis ->
                        var bytesRead: Int
                        while (fis.read(buffer).also { bytesRead = it } != -1) {
                            zos.write(buffer, 0, bytesRead)
                        }
                    }
                    zos.closeEntry()
                }
            }
        }

        kmzFile
    }

    private fun buildKmlContent(photos: List<GeoPhotoEntity>, isKmz: Boolean): String {
        val sb = StringBuilder()
        sb.appendLine("<?xml version=\"1.0\" encoding=\"UTF-8\"?>")
        sb.appendLine("<kml xmlns=\"http://www.opengis.net/kml/2.2\">")
        sb.appendLine("  <Document>")
        sb.appendLine("    <name>GeoStamp Camera Field Photos</name>")
        sb.appendLine("    <description>Exported GPS geocoded photo placemarks with complete telemetry.</description>")

        // Style for photo placemark pin
        sb.appendLine("    <Style id=\"cameraPin\">")
        sb.appendLine("      <IconStyle>")
        sb.appendLine("        <scale>1.2</scale>")
        sb.appendLine("        <Icon>")
        sb.appendLine("          <href>http://maps.google.com/mapfiles/kml/shapes/camera.png</href>")
        sb.appendLine("        </Icon>")
        sb.appendLine("      </IconStyle>")
        sb.appendLine("    </Style>")

        for (p in photos) {
            val photoFileName = File(p.filePath).name
            val title = if (p.note.isNotBlank()) p.note else photoFileName
            val dateStr = CoordinateFormatter.formatDateTime(p.timestamp)
            val alt = p.altitude ?: 0.0

            sb.appendLine("    <Placemark>")
            sb.appendLine("      <name>${escapeXml(title)}</name>")
            sb.appendLine("      <styleUrl>#cameraPin</styleUrl>")
            sb.appendLine("      <description><![CDATA[")
            sb.appendLine("        <div style=\"font-family: sans-serif; max-width: 320px;\">")
            sb.appendLine("          <h3>${escapeXml(title)}</h3>")
            if (isKmz) {
                sb.appendLine("          <p><img src=\"photos/$photoFileName\" width=\"300\" style=\"border-radius: 8px;\" /></p>")
            }
            sb.appendLine("          <table border=\"0\" style=\"font-size: 13px; line-height: 1.5;\">")
            sb.appendLine("            <tr><td><b>Captured:</b></td><td>$dateStr</td></tr>")
            sb.appendLine("            <tr><td><b>Coordinates:</b></td><td>${p.latitude}, ${p.longitude}</td></tr>")
            if (p.altitude != null) {
                sb.appendLine("            <tr><td><b>Altitude:</b></td><td>${String.format(Locale.US, "%.1f m", p.altitude)}</td></tr>")
            }
            if (p.accuracy != null) {
                sb.appendLine("            <tr><td><b>Accuracy:</b></td><td>±${String.format(Locale.US, "%.1f m", p.accuracy)}</td></tr>")
            }
            if (p.heading != null) {
                sb.appendLine("            <tr><td><b>Heading:</b></td><td>${p.heading.toInt()}° ${p.cardinalDirection ?: ""}</td></tr>")
            }
            if (!p.address.isNullOrBlank()) {
                sb.appendLine("            <tr><td><b>Location:</b></td><td>${escapeXml(p.address)}</td></tr>")
            }
            if (p.note.isNotBlank()) {
                sb.appendLine("            <tr><td><b>Site Note:</b></td><td>${escapeXml(p.note)}</td></tr>")
            }
            sb.appendLine("          </table>")
            sb.appendLine("        </div>")
            sb.appendLine("      ]]></description>")
            sb.appendLine("      <Point>")
            sb.appendLine("        <altitudeMode>clampToGround</altitudeMode>")
            sb.appendLine("        <coordinates>${p.longitude},${p.latitude},$alt</coordinates>")
            sb.appendLine("      </Point>")
            sb.appendLine("    </Placemark>")
        }

        sb.appendLine("  </Document>")
        sb.appendLine("</kml>")
        return sb.toString()
    }

    fun shareExportedFile(context: Context, file: File, mimeType: String, title: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )

        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        val chooser = Intent.createChooser(intent, "Share $title").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    private fun escapeCsv(value: String): String {
        val clean = value.replace("\"", "\"\"").replace("\n", " ").replace("\r", "")
        return "\"$clean\""
    }

    private fun escapeXml(value: String): String {
        return value.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
    }
}
