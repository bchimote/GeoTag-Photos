package com.example.camera

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.data.StampPosition
import com.example.data.StampStyle
import com.example.data.UserStampSettings
import com.example.location.CompassData
import com.example.location.CoordinateFormatter
import com.example.location.GeoLocationData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

data class StampedPhotoResult(
    val file: File,
    val mediaStoreUri: Uri?,
    val timestamp: Long
)

object WatermarkProcessor {

    suspend fun processAndStampPhoto(
        context: Context,
        rawPhotoFile: File,
        locationData: GeoLocationData,
        compassData: CompassData,
        settings: UserStampSettings,
        captureTime: Long = System.currentTimeMillis()
    ): StampedPhotoResult = withContext(Dispatchers.IO) {
        // 1. Decode bitmap with correct orientation
        val rawBitmap = decodeBitmapWithOrientation(rawPhotoFile.absolutePath)

        // 2. Make mutable copy for canvas drawing
        val stampedBitmap = rawBitmap.copy(Bitmap.Config.ARGB_8888, true)
        rawBitmap.recycle()

        // 3. Render watermark on canvas
        val canvas = Canvas(stampedBitmap)
        drawWatermark(canvas, stampedBitmap.width, stampedBitmap.height, locationData, compassData, settings, captureTime)

        // 4. Save to app-specific internal storage
        val outputDir = File(context.filesDir, "stamped_photos")
        if (!outputDir.exists()) {
            outputDir.mkdirs()
        }
        val timeStampStr = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(captureTime))
        val fileName = "GEO_${timeStampStr}.jpg"
        val outputFile = File(outputDir, fileName)

        FileOutputStream(outputFile).use { out ->
            stampedBitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
        }

        // 5. Optionally export to device MediaStore (Gallery)
        var mediaStoreUri: Uri? = null
        if (settings.saveToGallery) {
            mediaStoreUri = saveToMediaStore(context, stampedBitmap, fileName)
        }

        // Clean up
        stampedBitmap.recycle()
        try {
            rawPhotoFile.delete()
        } catch (_: Exception) {
        }

        StampedPhotoResult(
            file = outputFile,
            mediaStoreUri = mediaStoreUri,
            timestamp = captureTime
        )
    }

    private fun decodeBitmapWithOrientation(path: String): Bitmap {
        val exif = try {
            ExifInterface(path)
        } catch (_: Exception) {
            null
        }

        val orientation = exif?.getAttributeInt(
            ExifInterface.TAG_ORIENTATION,
            ExifInterface.ORIENTATION_NORMAL
        ) ?: ExifInterface.ORIENTATION_NORMAL

        val bitmap = BitmapFactory.decodeFile(path) ?: throw IllegalStateException("Failed to decode photo")

        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
        }

        return if (!matrix.isIdentity) {
            val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
            bitmap.recycle()
            rotated
        } else {
            bitmap
        }
    }

    private fun drawWatermark(
        canvas: Canvas,
        width: Int,
        height: Int,
        location: GeoLocationData,
        compass: CompassData,
        settings: UserStampSettings,
        timestamp: Long
    ) {
        // Base scale calculated relative to standard 1080p width
        val baseScale = max(0.9f, width / 1080f)

        when (settings.stampStyle) {
            StampStyle.SURVEYOR -> drawSurveyorCard(canvas, width, height, location, compass, settings, timestamp, baseScale)
            StampStyle.MINIMAL -> drawMinimalHud(canvas, width, height, location, compass, settings, timestamp, baseScale)
            StampStyle.TELEMETRY -> drawTelemetryBanner(canvas, width, height, location, compass, settings, timestamp, baseScale)
            StampStyle.CLASSIC_CORNER -> drawClassicCorner(canvas, width, height, location, compass, settings, timestamp, baseScale)
        }
    }

    private fun drawSurveyorCard(
        canvas: Canvas,
        width: Int,
        height: Int,
        location: GeoLocationData,
        compass: CompassData,
        settings: UserStampSettings,
        timestamp: Long,
        scale: Float
    ) {
        val margin = 32f * scale
        val padding = 24f * scale
        val cardWidth = min(width - (margin * 2), 650f * scale)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 20f * scale
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 17f * scale
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }

        val secondaryPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(203, 213, 225) // Slate-300
            textSize = 15f * scale
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }

        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(56, 189, 248) // Sky-400
            textSize = 16f * scale
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        // Build lines of text
        val lines = mutableListOf<Pair<String, Paint>>()

        if (settings.showDateTime) {
            val dateStr = CoordinateFormatter.formatDateTime(timestamp)
            lines.add("Time: $dateStr" to secondaryPaint)
        }

        if (settings.showCoordinates) {
            if (location.hasPermission && location.isFixAcquired) {
                val coords = CoordinateFormatter.formatCoordinates(
                    location.latitude,
                    location.longitude,
                    settings.coordinateFormat
                )
                lines.add(coords to accentPaint)
            } else if (!location.hasPermission) {
                lines.add("GPS: Permission Required" to secondaryPaint)
            } else if (!location.isGpsEnabled) {
                lines.add("GPS: Disabled on device" to secondaryPaint)
            } else {
                lines.add("GPS: Searching for satellite fix..." to secondaryPaint)
            }
        }

        if (settings.showAddress && !location.addressLine.isNullOrBlank()) {
            val addr = location.addressLine
            // Wrap address if longer than 36 chars
            if (addr.length > 40) {
                val splitIdx = addr.lastIndexOf(',', 38).let { if (it > 15) it + 1 else 38 }
                lines.add(addr.substring(0, min(addr.length, splitIdx)).trim() to textPaint)
                if (splitIdx < addr.length) {
                    lines.add(addr.substring(splitIdx).trim() to textPaint)
                }
            } else {
                lines.add(addr to textPaint)
            }
        }

        val telemetryParts = mutableListOf<String>()
        if (settings.showAltitude && location.altitude != null) {
            telemetryParts.add(CoordinateFormatter.formatAltitude(location.altitude, settings.unitSystem))
        }
        if (settings.showAccuracy && location.accuracy != null) {
            telemetryParts.add(CoordinateFormatter.formatAccuracy(location.accuracy, settings.unitSystem))
        }
        if (settings.showCompass && compass.isSensorAvailable) {
            telemetryParts.add(CoordinateFormatter.formatHeading(compass.azimuthDegrees, compass.cardinalDirection))
        }
        if (telemetryParts.isNotEmpty()) {
            lines.add(telemetryParts.joinToString(" | ") to secondaryPaint)
        }

        if (settings.showNote && settings.customNote.isNotBlank()) {
            lines.add("Note: ${settings.customNote}" to titlePaint)
        }

        // Calculate card height
        val lineHeight = 26f * scale
        val headerHeight = 36f * scale
        val cardHeight = padding * 2 + headerHeight + (lines.size * lineHeight)

        // Compute position
        val left: Float
        val top: Float
        when (settings.stampPosition) {
            StampPosition.BOTTOM_LEFT -> {
                left = margin
                top = height - margin - cardHeight
            }
            StampPosition.BOTTOM_RIGHT -> {
                left = width - margin - cardWidth
                top = height - margin - cardHeight
            }
            StampPosition.TOP_LEFT -> {
                left = margin
                top = margin
            }
            StampPosition.TOP_RIGHT -> {
                left = width - margin - cardWidth
                top = margin
            }
            StampPosition.BOTTOM_BAR -> {
                left = margin
                top = height - margin - cardHeight
            }
        }

        val cardRect = RectF(left, top, left + cardWidth, top + cardHeight)

        // Draw translucent dark card background
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(205, 15, 23, 42) // Dark Navy Translucent
            style = Paint.Style.FILL
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(180, 56, 189, 248) // Sky Blue
            style = Paint.Style.STROKE
            strokeWidth = 2.5f * scale
        }
        val cornerRadius = 14f * scale
        canvas.drawRoundRect(cardRect, cornerRadius, cornerRadius, bgPaint)
        canvas.drawRoundRect(cardRect, cornerRadius, cornerRadius, borderPaint)

        // Draw Header: App Name badge + mini pin
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(56, 189, 248)
            textSize = 18f * scale
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        drawGpsPinIcon(canvas, left + padding, top + padding + 12f * scale, 10f * scale)
        canvas.drawText("GeoStamp Telemetry", left + padding + 26f * scale, top + padding + 16f * scale, headerPaint)

        // Draw mini compass rose on top right if enabled
        if (settings.showCompassRose && compass.isSensorAvailable) {
            drawMiniCompass(
                canvas,
                cardRect.right - padding - 20f * scale,
                top + padding + 12f * scale,
                compass.azimuthDegrees,
                16f * scale
            )
        }

        // Draw lines
        var currentY = top + padding + headerHeight + (16f * scale)
        for ((text, paint) in lines) {
            canvas.drawText(text, left + padding, currentY, paint)
            currentY += lineHeight
        }
    }

    private fun drawMinimalHud(
        canvas: Canvas,
        width: Int,
        height: Int,
        location: GeoLocationData,
        compass: CompassData,
        settings: UserStampSettings,
        timestamp: Long,
        scale: Float
    ) {
        val margin = 28f * scale
        val padding = 18f * scale

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 17f * scale
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            setShadowLayer(4f * scale, 0f, 2f * scale, Color.BLACK)
        }

        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(241, 245, 249)
            textSize = 15f * scale
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            setShadowLayer(3f * scale, 0f, 1f * scale, Color.BLACK)
        }

        val lines = mutableListOf<String>()
        if (settings.showCoordinates && location.isFixAcquired) {
            lines.add(CoordinateFormatter.formatCoordinates(location.latitude, location.longitude, settings.coordinateFormat))
        }
        if (settings.showAddress && !location.addressLine.isNullOrBlank()) {
            lines.add(location.addressLine)
        }
        val meta = mutableListOf<String>()
        if (settings.showAltitude && location.altitude != null) {
            meta.add(CoordinateFormatter.formatAltitude(location.altitude, settings.unitSystem))
        }
        if (settings.showCompass && compass.isSensorAvailable) {
            meta.add(CoordinateFormatter.formatHeading(compass.azimuthDegrees, compass.cardinalDirection))
        }
        if (meta.isNotEmpty()) {
            lines.add(meta.joinToString("  •  "))
        }
        if (settings.showDateTime) {
            lines.add(CoordinateFormatter.formatDateTime(timestamp))
        }

        val lineHeight = 24f * scale
        val cardHeight = padding * 2 + (lines.size * lineHeight)
        val cardWidth = min(width - (margin * 2), 600f * scale)

        val left = margin
        val top = height - margin - cardHeight

        val pillRect = RectF(left, top, left + cardWidth, top + cardHeight)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(160, 0, 0, 0)
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(pillRect, 10f * scale, 10f * scale, bgPaint)

        var y = top + padding + 16f * scale
        lines.forEachIndexed { idx, line ->
            canvas.drawText(line, left + padding, y, if (idx == 0) textPaint else subPaint)
            y += lineHeight
        }
    }

    private fun drawTelemetryBanner(
        canvas: Canvas,
        width: Int,
        height: Int,
        location: GeoLocationData,
        compass: CompassData,
        settings: UserStampSettings,
        timestamp: Long,
        scale: Float
    ) {
        val bannerHeight = 90f * scale
        val top = height - bannerHeight

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(225, 11, 19, 43)
            style = Paint.Style.FILL
        }
        canvas.drawRect(0f, top, width.toFloat(), height.toFloat(), bgPaint)

        // Accent top line
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(245, 158, 11) // Amber
            strokeWidth = 3f * scale
        }
        canvas.drawLine(0f, top, width.toFloat(), top, linePaint)

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 16f * scale
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(203, 213, 225)
            textSize = 14f * scale
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
        }

        val padding = 20f * scale
        val row1Y = top + 32f * scale
        val row2Y = top + 64f * scale

        // Left column: Coordinates & Location
        val coordStr = if (location.isFixAcquired) {
            CoordinateFormatter.formatCoordinates(location.latitude, location.longitude, settings.coordinateFormat)
        } else {
            "GPS: NO FIX"
        }
        canvas.drawText(coordStr, padding, row1Y, textPaint)

        val locStr = location.addressLine ?: (if (location.isFixAcquired) "Coordinates locked" else "Acquiring GPS...")
        val cleanLoc = if (locStr.length > 45) locStr.substring(0, 42) + "..." else locStr
        canvas.drawText(cleanLoc, padding, row2Y, subPaint)

        // Right column: Time + Heading + Altitude
        val rightTextPaint = Paint(textPaint).apply {
            textAlign = Paint.Align.RIGHT
        }
        val rightSubPaint = Paint(subPaint).apply {
            textAlign = Paint.Align.RIGHT
        }

        val rightX = width - padding
        val timeStr = CoordinateFormatter.formatDateTime(timestamp)
        canvas.drawText(timeStr, rightX, row1Y, rightTextPaint)

        val altHead = mutableListOf<String>()
        if (location.altitude != null) {
            altHead.add(CoordinateFormatter.formatAltitude(location.altitude, settings.unitSystem))
        }
        if (compass.isSensorAvailable) {
            altHead.add(CoordinateFormatter.formatHeading(compass.azimuthDegrees, compass.cardinalDirection))
        }
        canvas.drawText(altHead.joinToString(" | "), rightX, row2Y, rightSubPaint)
    }

    private fun drawClassicCorner(
        canvas: Canvas,
        width: Int,
        height: Int,
        location: GeoLocationData,
        compass: CompassData,
        settings: UserStampSettings,
        timestamp: Long,
        scale: Float
    ) {
        val margin = 28f * scale
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(253, 224, 71) // Bright Yellow classic stamp
            textSize = 18f * scale
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setShadowLayer(4f * scale, 2f * scale, 2f * scale, Color.BLACK)
        }

        val lines = mutableListOf<String>()
        lines.add(CoordinateFormatter.formatDateTime(timestamp))
        if (location.isFixAcquired) {
            lines.add(CoordinateFormatter.formatCoordinates(location.latitude, location.longitude, settings.coordinateFormat))
        }
        if (!location.addressLine.isNullOrBlank()) {
            lines.add(location.addressLine.take(45))
        }
        if (compass.isSensorAvailable) {
            lines.add("DIR: ${compass.azimuthDegrees.toInt()}° ${compass.cardinalDirection}")
        }

        val lineHeight = 26f * scale
        var currentY = height - margin - (lines.size * lineHeight)
        for (line in lines) {
            canvas.drawText(line, margin, currentY, textPaint)
            currentY += lineHeight
        }
    }

    private fun drawGpsPinIcon(canvas: Canvas, cx: Float, cy: Float, radius: Float) {
        val pinPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(239, 68, 68) // Red-500
            style = Paint.Style.FILL
        }
        val centerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }

        val path = Path().apply {
            moveTo(cx, cy + radius * 1.5f)
            lineTo(cx - radius * 0.9f, cy)
            arcTo(RectF(cx - radius, cy - radius, cx + radius, cy + radius), 180f, 180f)
            lineTo(cx, cy + radius * 1.5f)
            close()
        }
        canvas.drawPath(path, pinPaint)
        canvas.drawCircle(cx, cy, radius * 0.4f, centerPaint)
    }

    private fun drawMiniCompass(canvas: Canvas, cx: Float, cy: Float, azimuth: Float, radius: Float) {
        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = radius * 0.12f
        }
        canvas.drawCircle(cx, cy, radius, ringPaint)

        // Cardinal ticks
        val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(180, 255, 255, 255)
            strokeWidth = radius * 0.08f
        }
        canvas.drawLine(cx, cy - radius, cx, cy - radius * 0.75f, tickPaint) // N mark at top
        canvas.drawLine(cx + radius, cy, cx + radius * 0.75f, cy, tickPaint) // E mark
        canvas.drawLine(cx, cy + radius, cx, cy + radius * 0.75f, tickPaint) // S mark
        canvas.drawLine(cx - radius, cy, cx - radius * 0.75f, cy, tickPaint) // W mark

        val northPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(239, 68, 68) // Red needle (points toward North)
            style = Paint.Style.FILL
        }
        val southPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(203, 213, 225) // Light gray needle (points South)
            style = Paint.Style.FILL
        }

        // Relative to the phone top (heading), North is at angle -azimuth
        val rad = Math.toRadians(-azimuth.toDouble() - 90.0)
        val nx = (cx + radius * 0.72f * cos(rad)).toFloat()
        val ny = (cy + radius * 0.72f * sin(rad)).toFloat()
        val sx = (cx - radius * 0.72f * cos(rad)).toFloat()
        val sy = (cy - radius * 0.72f * sin(rad)).toFloat()

        val perpRad = rad + Math.PI / 2.0
        val wx = (radius * 0.22f * cos(perpRad)).toFloat()
        val wy = (radius * 0.22f * sin(perpRad)).toFloat()

        // North pointer
        val nPath = Path().apply {
            moveTo(nx, ny)
            lineTo(cx + wx, cy + wy)
            lineTo(cx - wx, cy - wy)
            close()
        }
        canvas.drawPath(nPath, northPaint)

        // South pointer
        val sPath = Path().apply {
            moveTo(sx, sy)
            lineTo(cx + wx, cy + wy)
            lineTo(cx - wx, cy - wy)
            close()
        }
        canvas.drawPath(sPath, southPaint)

        // Center pivot pin
        val pivotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        canvas.drawCircle(cx, cy, radius * 0.18f, pivotPaint)
    }

    private fun saveToMediaStore(context: Context, bitmap: Bitmap, fileName: String): Uri? {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/GeoStampCamera")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }

        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return null

        try {
            resolver.openOutputStream(uri)?.use { out: OutputStream ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            return uri
        } catch (_: Exception) {
            return null
        }
    }
}
