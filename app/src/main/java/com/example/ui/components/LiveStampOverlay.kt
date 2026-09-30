package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.StampPosition
import com.example.data.StampStyle
import com.example.data.UserStampSettings
import com.example.location.CompassData
import com.example.location.CoordinateFormatter
import com.example.location.GeoLocationData
import kotlinx.coroutines.delay

@Composable
fun LiveStampOverlay(
    locationData: GeoLocationData,
    compassData: CompassData,
    settings: UserStampSettings,
    modifier: Modifier = Modifier
) {
    var currentTime by remember { mutableLongStateOf(System.currentTimeMillis()) }

    // Live clock ticking
    LaunchedEffect(Unit) {
        while (true) {
            currentTime = System.currentTimeMillis()
            delay(1000L)
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        val alignment = when (settings.stampPosition) {
            StampPosition.BOTTOM_LEFT -> Alignment.BottomStart
            StampPosition.BOTTOM_RIGHT -> Alignment.BottomEnd
            StampPosition.TOP_LEFT -> Alignment.TopStart
            StampPosition.TOP_RIGHT -> Alignment.TopEnd
            StampPosition.BOTTOM_BAR -> Alignment.BottomCenter
        }

        Box(
            modifier = Modifier
                .align(alignment)
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    bottom = if (settings.stampPosition == StampPosition.BOTTOM_BAR) 0.dp else 16.dp,
                    top = 16.dp
                )
        ) {
            when (settings.stampStyle) {
                StampStyle.SURVEYOR -> SurveyorStampCard(
                    location = locationData,
                    compass = compassData,
                    settings = settings,
                    time = currentTime
                )
                StampStyle.MINIMAL -> MinimalStampCard(
                    location = locationData,
                    compass = compassData,
                    settings = settings,
                    time = currentTime
                )
                StampStyle.TELEMETRY -> TelemetryBanner(
                    location = locationData,
                    compass = compassData,
                    settings = settings,
                    time = currentTime
                )
                StampStyle.CLASSIC_CORNER -> ClassicCornerStamp(
                    location = locationData,
                    compass = compassData,
                    settings = settings,
                    time = currentTime
                )
            }
        }
    }
}

@Composable
fun SurveyorStampCard(
    location: GeoLocationData,
    compass: CompassData,
    settings: UserStampSettings,
    time: Long
) {
    Box(
        modifier = Modifier
            .widthIn(max = 340.dp)
            .background(Color(0xD90F172A), RoundedCornerShape(12.dp))
            .border(1.5.dp, Color(0x9938BDF8), RoundedCornerShape(12.dp))
            .padding(12.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            // Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = null,
                        tint = Color(0xFFEF4444),
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "GeoStamp Telemetry",
                        color = Color(0xFF38BDF8),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (settings.showCompassRose && compass.isSensorAvailable) {
                    val animatedRotation by animateFloatAsState(
                        targetValue = -compass.azimuthDegrees,
                        label = "compass_rot"
                    )
                    Icon(
                        imageVector = Icons.Default.Navigation,
                        contentDescription = "Compass pointing North",
                        tint = Color(0xFFEF4444),
                        modifier = Modifier
                            .size(16.dp)
                            .rotate(animatedRotation)
                    )
                }
            }

            // Time
            if (settings.showDateTime) {
                Text(
                    text = "Time: ${CoordinateFormatter.formatDateTime(time)}",
                    color = Color(0xFFCBD5E1),
                    fontSize = 10.sp
                )
            }

            // Coordinates
            if (settings.showCoordinates) {
                val coords = if (location.isFixAcquired) {
                    CoordinateFormatter.formatCoordinates(
                        location.latitude,
                        location.longitude,
                        settings.coordinateFormat
                    )
                } else if (!location.hasPermission) {
                    "GPS: Permission required"
                } else if (!location.isGpsEnabled) {
                    "GPS: Disabled on device"
                } else {
                    "GPS: Searching for satellite fix..."
                }
                Text(
                    text = coords,
                    color = Color(0xFF38BDF8),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            // Address
            if (settings.showAddress && !location.addressLine.isNullOrBlank()) {
                Text(
                    text = location.addressLine,
                    color = Color.White,
                    fontSize = 10.5.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Telemetry line (Alt, Acc, Heading)
            val telemetry = mutableListOf<String>()
            if (settings.showAltitude && location.altitude != null) {
                telemetry.add(CoordinateFormatter.formatAltitude(location.altitude, settings.unitSystem))
            }
            if (settings.showAccuracy && location.accuracy != null) {
                telemetry.add(CoordinateFormatter.formatAccuracy(location.accuracy, settings.unitSystem))
            }
            if (settings.showCompass && compass.isSensorAvailable) {
                telemetry.add(CoordinateFormatter.formatHeading(compass.azimuthDegrees, compass.cardinalDirection, compass.isUsingTrueNorth))
            }
            if (telemetry.isNotEmpty()) {
                Text(
                    text = telemetry.joinToString(" | "),
                    color = Color(0xFFCBD5E1),
                    fontSize = 10.sp
                )
            }

            // Note
            if (settings.showNote && settings.customNote.isNotBlank()) {
                Text(
                    text = "Note: ${settings.customNote}",
                    color = Color(0xFFFBBF24),
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun MinimalStampCard(
    location: GeoLocationData,
    compass: CompassData,
    settings: UserStampSettings,
    time: Long
) {
    Box(
        modifier = Modifier
            .widthIn(max = 320.dp)
            .background(Color(0xB3000000), RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (settings.showCoordinates && location.isFixAcquired) {
                Text(
                    text = CoordinateFormatter.formatCoordinates(location.latitude, location.longitude, settings.coordinateFormat),
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            if (settings.showAddress && !location.addressLine.isNullOrBlank()) {
                Text(
                    text = location.addressLine,
                    color = Color(0xFFE2E8F0),
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (settings.showAltitude && location.altitude != null) {
                    Text(
                        text = CoordinateFormatter.formatAltitude(location.altitude, settings.unitSystem),
                        color = Color(0xFF94A3B8),
                        fontSize = 9.5.sp
                    )
                }
                if (settings.showCompass && compass.isSensorAvailable) {
                    Text(
                        text = CoordinateFormatter.formatHeading(compass.azimuthDegrees, compass.cardinalDirection, compass.isUsingTrueNorth),
                        color = Color(0xFF94A3B8),
                        fontSize = 9.5.sp
                    )
                }
                if (settings.showDateTime) {
                    Text(
                        text = CoordinateFormatter.formatDateTime(time),
                        color = Color(0xFF94A3B8),
                        fontSize = 9.5.sp
                    )
                }
            }
        }
    }
}

@Composable
fun TelemetryBanner(
    location: GeoLocationData,
    compass: CompassData,
    settings: UserStampSettings,
    time: Long
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xEB0B132B))
            .border(
                width = 1.dp,
                color = Color(0xFFF59E0B),
                shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp)
            )
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                val coords = if (location.isFixAcquired) {
                    CoordinateFormatter.formatCoordinates(location.latitude, location.longitude, settings.coordinateFormat)
                } else {
                    "GPS: Acquiring..."
                }
                Text(
                    text = coords,
                    color = Color.White,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold
                )
                val locText = location.addressLine ?: (if (location.isFixAcquired) "Coordinates verified" else "GPS Signal...")
                Text(
                    text = locText,
                    color = Color(0xFF94A3B8),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = CoordinateFormatter.formatDateTime(time),
                    color = Color.White,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
                val rightPart = mutableListOf<String>()
                if (location.altitude != null) rightPart.add(CoordinateFormatter.formatAltitude(location.altitude, settings.unitSystem))
                if (compass.isSensorAvailable) {
                    rightPart.add(CoordinateFormatter.formatHeading(compass.azimuthDegrees, compass.cardinalDirection, compass.isUsingTrueNorth))
                }
                Text(
                    text = rightPart.joinToString(" | "),
                    color = Color(0xFFF59E0B),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.sp
                )
            }
        }
    }
}

@Composable
fun ClassicCornerStamp(
    location: GeoLocationData,
    compass: CompassData,
    settings: UserStampSettings,
    time: Long
) {
    Column(
        modifier = Modifier.padding(4.dp),
        verticalArrangement = Arrangement.spacedBy(1.dp)
    ) {
        Text(
            text = CoordinateFormatter.formatDateTime(time),
            color = Color(0xFFFDE047),
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
        if (location.isFixAcquired) {
            Text(
                text = CoordinateFormatter.formatCoordinates(location.latitude, location.longitude, settings.coordinateFormat),
                color = Color(0xFFFDE047),
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
        }
        if (!location.addressLine.isNullOrBlank()) {
            Text(
                text = location.addressLine.take(35),
                color = Color(0xFFFDE047),
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
        }
        if (compass.isSensorAvailable) {
            Text(
                text = "DIR: ${compass.azimuthDegrees.toInt()}° ${compass.cardinalDirection}",
                color = Color(0xFFFDE047),
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
