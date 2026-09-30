package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.filled.Cached
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CompassCalibration
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FlashAuto
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.FlipCameraAndroid
import androidx.compose.material.icons.filled.Grid3x3
import androidx.compose.material.icons.filled.GridOff
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.GpsNotFixed
import androidx.compose.material.icons.filled.LocationSearching
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.camera.FlashMode
import com.example.data.CameraGridMode
import com.example.data.GeoPhotoEntity
import com.example.location.CompassData
import com.example.location.CoordinateFormatter
import com.example.location.GeoLocationData
import java.io.File

@Composable
fun CameraTopBar(
    flashMode: FlashMode,
    gridMode: CameraGridMode,
    onCycleFlash: () -> Unit,
    onToggleGrid: () -> Unit,
    onFlipCamera: () -> Unit,
    onOpenMap: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Flash Button
        IconButton(
            onClick = onCycleFlash,
            modifier = Modifier
                .background(Color(0x66000000), CircleShape)
                .size(42.dp)
                .testTag("flash_toggle_button")
        ) {
            val icon = when (flashMode) {
                FlashMode.OFF -> Icons.Default.FlashOff
                FlashMode.AUTO -> Icons.Default.FlashAuto
                FlashMode.ON -> Icons.Default.FlashOn
            }
            Icon(
                imageVector = icon,
                contentDescription = "Flash mode: $flashMode",
                tint = if (flashMode == FlashMode.OFF) Color.White else Color(0xFFFBBF24),
                modifier = Modifier.size(20.dp)
            )
        }

        // Grid Button
        IconButton(
            onClick = onToggleGrid,
            modifier = Modifier
                .background(Color(0x66000000), CircleShape)
                .size(42.dp)
                .testTag("grid_toggle_button")
        ) {
            val icon = when (gridMode) {
                CameraGridMode.OFF -> Icons.Default.GridOff
                CameraGridMode.RULE_OF_THIRDS -> Icons.Default.Grid3x3
                CameraGridMode.CROSSHAIR -> Icons.Default.GridOn
            }
            Icon(
                imageVector = icon,
                contentDescription = "Grid mode: $gridMode",
                tint = if (gridMode == CameraGridMode.OFF) Color.White else Color(0xFF38BDF8),
                modifier = Modifier.size(20.dp)
            )
        }

        // Survey Map Button
        IconButton(
            onClick = onOpenMap,
            modifier = Modifier
                .background(Color(0x66000000), CircleShape)
                .size(42.dp)
                .testTag("survey_map_button")
        ) {
            Icon(
                imageVector = Icons.Default.Map,
                contentDescription = "Survey Map",
                tint = Color(0xFF38BDF8),
                modifier = Modifier.size(20.dp)
            )
        }

        // Camera Flip Button
        IconButton(
            onClick = onFlipCamera,
            modifier = Modifier
                .background(Color(0x66000000), CircleShape)
                .size(42.dp)
                .testTag("camera_flip_button")
        ) {
            Icon(
                imageVector = Icons.Default.FlipCameraAndroid,
                contentDescription = "Flip Camera",
                tint = Color.White,
                modifier = Modifier.size(20.dp)
            )
        }

        // Settings Button
        IconButton(
            onClick = onOpenSettings,
            modifier = Modifier
                .background(Color(0x66000000), CircleShape)
                .size(42.dp)
                .testTag("settings_button")
        ) {
            Icon(
                imageVector = Icons.Default.Settings,
                contentDescription = "Settings",
                tint = Color.White,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
fun CameraBottomBar(
    isCapturing: Boolean,
    recentPhoto: GeoPhotoEntity?,
    customNote: String,
    onCaptureClick: () -> Unit,
    onGalleryClick: () -> Unit,
    onEditNoteClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Gallery Button with Thumbnail
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(Color(0x66000000))
                .border(2.dp, Color.White.copy(alpha = 0.7f), CircleShape)
                .clickable { onGalleryClick() }
                .testTag("gallery_shortcut_button"),
            contentAlignment = Alignment.Center
        ) {
            if (recentPhoto != null && File(recentPhoto.filePath).exists()) {
                AsyncImage(
                    model = File(recentPhoto.filePath),
                    contentDescription = "Recent photo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Default.PhotoLibrary,
                    contentDescription = "Gallery",
                    tint = Color.White,
                    modifier = Modifier.size(26.dp)
                )
            }
        }

        // Shutter Button
        Box(
            modifier = Modifier
                .size(80.dp)
                .border(4.dp, Color.White, CircleShape)
                .padding(6.dp)
                .clip(CircleShape)
                .background(if (isCapturing) Color.Gray else Color.White)
                .clickable(enabled = !isCapturing) { onCaptureClick() }
                .testTag("shutter_button"),
            contentAlignment = Alignment.Center
        ) {
            if (isCapturing) {
                CircularProgressIndicator(
                    color = Color(0xFF0284C7),
                    strokeWidth = 3.dp,
                    modifier = Modifier.size(36.dp)
                )
            }
        }

        // Custom Note / Tag Shortcut
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(if (customNote.isNotBlank()) Color(0xCC0284C7) else Color(0x66000000))
                .border(2.dp, if (customNote.isNotBlank()) Color(0xFF38BDF8) else Color.White.copy(alpha = 0.7f), CircleShape)
                .clickable { onEditNoteClick() }
                .testTag("quick_note_button"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Edit,
                contentDescription = "Add / Edit Note",
                tint = Color.White,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@Composable
fun ViewfinderGpsBadge(
    locationData: GeoLocationData,
    compassData: CompassData,
    onRefineGps: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0xD90F172A))
            .border(1.dp, Color(0x6638BDF8), RoundedCornerShape(20.dp))
            .clickable { onRefineGps() }
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // GPS fix indicator & accuracy level
        val gpsColor = when (locationData.accuracyLevel) {
            com.example.location.GpsAccuracyLevel.EXCELLENT -> Color(0xFF10B981) // Emerald Green
            com.example.location.GpsAccuracyLevel.GOOD -> Color(0xFF22C55E) // Green
            com.example.location.GpsAccuracyLevel.MODERATE -> Color(0xFFFBBF24) // Amber
            com.example.location.GpsAccuracyLevel.COARSE -> Color(0xFFF97316) // Orange
            com.example.location.GpsAccuracyLevel.UNKNOWN -> {
                if (locationData.hasPermission && locationData.isGpsEnabled) Color(0xFFFBBF24) else Color(0xFFEF4444)
            }
        }

        Box(
            modifier = Modifier
                .size(9.dp)
                .background(gpsColor, CircleShape)
        )

        val lockText = when {
            locationData.isRefining -> "Refining GPS..."
            locationData.isFixAcquired -> {
                val acc = locationData.accuracy?.let {
                    if (it < 10) String.format(java.util.Locale.US, "±%.1fm", it)
                    else "±${it.toInt()}m"
                } ?: ""
                "GPS Lock $acc"
            }
            !locationData.hasPermission -> "GPS Permission Needed"
            !locationData.isGpsEnabled -> "GPS Disabled"
            else -> "Acquiring Satellites..."
        }
        Text(
            text = lockText,
            color = Color.White,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold
        )

        // Divider
        Box(
            modifier = Modifier
                .width(1.dp)
                .height(12.dp)
                .background(Color.White.copy(alpha = 0.3f))
        )

        // Compass heading with True North indicator & needle pointing to North
        if (compassData.isSensorAvailable) {
            val rot by animateFloatAsState(targetValue = -compassData.azimuthDegrees, label = "needle")
            Icon(
                imageVector = Icons.Default.Navigation,
                contentDescription = "Compass Needle Pointing North",
                tint = Color(0xFFEF4444), // Red needle pointing towards North
                modifier = Modifier
                    .size(13.dp)
                    .rotate(rot)
            )
            val northLabel = if (compassData.isUsingTrueNorth) "T" else "M"
            Text(
                text = "${compassData.azimuthDegrees.toInt()}° ${compassData.cardinalDirection} ($northLabel)",
                color = Color(0xFF38BDF8),
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold
            )
        } else {
            Text(
                text = "No Compass",
                color = Color.White.copy(alpha = 0.6f),
                fontSize = 10.sp
            )
        }
    }
}

@Composable
fun CameraGridOverlay(
    gridMode: CameraGridMode,
    modifier: Modifier = Modifier
) {
    if (gridMode == CameraGridMode.OFF) return

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        when (gridMode) {
            CameraGridMode.RULE_OF_THIRDS -> {
                val lineColor = Color.White.copy(alpha = 0.3f)
                val stroke = 1.dp.toPx()

                // 2 Vertical lines
                drawLine(lineColor, Offset(w / 3f, 0f), Offset(w / 3f, h), stroke)
                drawLine(lineColor, Offset(w * 2f / 3f, 0f), Offset(w * 2f / 3f, h), stroke)

                // 2 Horizontal lines
                drawLine(lineColor, Offset(0f, h / 3f), Offset(w, h / 3f), stroke)
                drawLine(lineColor, Offset(0f, h * 2f / 3f), Offset(w, h * 2f / 3f), stroke)
            }
            CameraGridMode.CROSSHAIR -> {
                val lineColor = Color(0x6638BDF8)
                val stroke = 1.5.dp.toPx()
                val cx = w / 2f
                val cy = h / 2f
                val crossSize = 32.dp.toPx()

                // Center crosshair
                drawLine(lineColor, Offset(cx - crossSize, cy), Offset(cx + crossSize, cy), stroke)
                drawLine(lineColor, Offset(cx, cy - crossSize), Offset(cx, cy + crossSize), stroke)
            }
            CameraGridMode.OFF -> {}
        }
    }
}
