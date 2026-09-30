package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FormatPaint
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PhotoAlbum
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.CoordinateFormat
import com.example.data.StampPosition
import com.example.data.StampStyle
import com.example.data.UnitSystem
import com.example.data.UserStampSettings
import com.example.ui.AppScreen
import com.example.ui.GeoStampViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: GeoStampViewModel,
    modifier: Modifier = Modifier
) {
    val settings by viewModel.userSettings.collectAsStateWithLifecycle()
    var noteInput by remember(settings.customNote) { mutableStateOf(settings.customNote) }

    BackHandler {
        viewModel.navigateTo(AppScreen.Camera)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Stamp Settings", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(
                        onClick = { viewModel.navigateTo(AppScreen.Camera) },
                        modifier = Modifier.testTag("settings_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        modifier = modifier
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Coordinate Format Card
            SettingsSectionCard(title = "Coordinate Format", icon = Icons.Default.LocationOn) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = settings.coordinateFormat == CoordinateFormat.DECIMAL,
                        onClick = {
                            viewModel.settingsManager.updateSettings(settings.copy(coordinateFormat = CoordinateFormat.DECIMAL))
                        },
                        label = { Text("Decimal (37.7749° N)") },
                        modifier = Modifier.testTag("chip_format_decimal")
                    )
                    FilterChip(
                        selected = settings.coordinateFormat == CoordinateFormat.DMS,
                        onClick = {
                            viewModel.settingsManager.updateSettings(settings.copy(coordinateFormat = CoordinateFormat.DMS))
                        },
                        label = { Text("DMS (37°46'29\" N)") },
                        modifier = Modifier.testTag("chip_format_dms")
                    )
                }
            }

            // Units Card
            SettingsSectionCard(title = "Measurement Units", icon = Icons.Default.Straighten) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = settings.unitSystem == UnitSystem.METRIC,
                        onClick = {
                            viewModel.settingsManager.updateSettings(settings.copy(unitSystem = UnitSystem.METRIC))
                        },
                        label = { Text("Metric (m, km)") },
                        modifier = Modifier.testTag("chip_unit_metric")
                    )
                    FilterChip(
                        selected = settings.unitSystem == UnitSystem.IMPERIAL,
                        onClick = {
                            viewModel.settingsManager.updateSettings(settings.copy(unitSystem = UnitSystem.IMPERIAL))
                        },
                        label = { Text("Imperial (ft, mi)") },
                        modifier = Modifier.testTag("chip_unit_imperial")
                    )
                }
            }

            // Watermark Theme / Style
            SettingsSectionCard(title = "Watermark Stamp Style", icon = Icons.Default.FormatPaint) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = settings.stampStyle == StampStyle.SURVEYOR,
                            onClick = {
                                viewModel.settingsManager.updateSettings(settings.copy(stampStyle = StampStyle.SURVEYOR))
                            },
                            label = { Text("Surveyor Card") },
                            modifier = Modifier.testTag("chip_style_surveyor")
                        )
                        FilterChip(
                            selected = settings.stampStyle == StampStyle.MINIMAL,
                            onClick = {
                                viewModel.settingsManager.updateSettings(settings.copy(stampStyle = StampStyle.MINIMAL))
                            },
                            label = { Text("Minimal HUD") },
                            modifier = Modifier.testTag("chip_style_minimal")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = settings.stampStyle == StampStyle.TELEMETRY,
                            onClick = {
                                viewModel.settingsManager.updateSettings(settings.copy(stampStyle = StampStyle.TELEMETRY))
                            },
                            label = { Text("Telemetry Banner") },
                            modifier = Modifier.testTag("chip_style_telemetry")
                        )
                        FilterChip(
                            selected = settings.stampStyle == StampStyle.CLASSIC_CORNER,
                            onClick = {
                                viewModel.settingsManager.updateSettings(settings.copy(stampStyle = StampStyle.CLASSIC_CORNER))
                            },
                            label = { Text("Classic GPS") },
                            modifier = Modifier.testTag("chip_style_classic")
                        )
                    }
                }
            }

            // Stamp Position
            SettingsSectionCard(title = "Stamp Position", icon = Icons.Default.AspectRatio) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = settings.stampPosition == StampPosition.BOTTOM_LEFT,
                        onClick = {
                            viewModel.settingsManager.updateSettings(settings.copy(stampPosition = StampPosition.BOTTOM_LEFT))
                        },
                        label = { Text("Bottom-L") },
                        modifier = Modifier.testTag("chip_pos_bl")
                    )
                    FilterChip(
                        selected = settings.stampPosition == StampPosition.BOTTOM_RIGHT,
                        onClick = {
                            viewModel.settingsManager.updateSettings(settings.copy(stampPosition = StampPosition.BOTTOM_RIGHT))
                        },
                        label = { Text("Bottom-R") },
                        modifier = Modifier.testTag("chip_pos_br")
                    )
                    FilterChip(
                        selected = settings.stampPosition == StampPosition.TOP_LEFT,
                        onClick = {
                            viewModel.settingsManager.updateSettings(settings.copy(stampPosition = StampPosition.TOP_LEFT))
                        },
                        label = { Text("Top-L") },
                        modifier = Modifier.testTag("chip_pos_tl")
                    )
                    FilterChip(
                        selected = settings.stampPosition == StampPosition.TOP_RIGHT,
                        onClick = {
                            viewModel.settingsManager.updateSettings(settings.copy(stampPosition = StampPosition.TOP_RIGHT))
                        },
                        label = { Text("Top-R") },
                        modifier = Modifier.testTag("chip_pos_tr")
                    )
                }
            }

            // Elements to Include
            SettingsSectionCard(title = "Stamp Elements", icon = Icons.Default.Tune) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SettingToggleRow(
                        title = "GPS Coordinates",
                        subtitle = "Latitude and Longitude",
                        checked = settings.showCoordinates,
                        onCheckedChange = { viewModel.settingsManager.updateSettings(settings.copy(showCoordinates = it)) },
                        testTag = "toggle_show_coordinates"
                    )
                    SettingToggleRow(
                        title = "Location Address",
                        subtitle = "Reverse geocoded street & city",
                        checked = settings.showAddress,
                        onCheckedChange = { viewModel.settingsManager.updateSettings(settings.copy(showAddress = it)) },
                        testTag = "toggle_show_address"
                    )
                    SettingToggleRow(
                        title = "Altitude",
                        subtitle = "Elevation above sea level (MSL)",
                        checked = settings.showAltitude,
                        onCheckedChange = { viewModel.settingsManager.updateSettings(settings.copy(showAltitude = it)) },
                        testTag = "toggle_show_altitude"
                    )
                    SettingToggleRow(
                        title = "GPS Accuracy",
                        subtitle = "Estimated horizontal error",
                        checked = settings.showAccuracy,
                        onCheckedChange = { viewModel.settingsManager.updateSettings(settings.copy(showAccuracy = it)) },
                        testTag = "toggle_show_accuracy"
                    )
                    SettingToggleRow(
                        title = "Compass Heading",
                        subtitle = "Azimuth degrees and cardinal direction",
                        checked = settings.showCompass,
                        onCheckedChange = { viewModel.settingsManager.updateSettings(settings.copy(showCompass = it)) },
                        testTag = "toggle_show_compass"
                    )
                    SettingToggleRow(
                        title = "Use True North",
                        subtitle = "Corrects for magnetic declination using GPS",
                        checked = settings.useTrueNorth,
                        onCheckedChange = { viewModel.settingsManager.updateSettings(settings.copy(useTrueNorth = it)) },
                        testTag = "toggle_use_true_north"
                    )
                    SettingToggleRow(
                        title = "Date & Time",
                        subtitle = "Timestamp of photo capture",
                        checked = settings.showDateTime,
                        onCheckedChange = { viewModel.settingsManager.updateSettings(settings.copy(showDateTime = it)) },
                        testTag = "toggle_show_datetime"
                    )
                    SettingToggleRow(
                        title = "Site Note / Project Tag",
                        subtitle = "Custom user notes stamped on photo",
                        checked = settings.showNote,
                        onCheckedChange = { viewModel.settingsManager.updateSettings(settings.copy(showNote = it)) },
                        testTag = "toggle_show_note"
                    )
                    SettingToggleRow(
                        title = "Mini Compass Dial",
                        subtitle = "Visual rotating compass needle graphic",
                        checked = settings.showCompassRose,
                        onCheckedChange = { viewModel.settingsManager.updateSettings(settings.copy(showCompassRose = it)) },
                        testTag = "toggle_show_compass_rose"
                    )
                }
            }

            // Storage Options
            SettingsSectionCard(title = "Storage & Gallery", icon = Icons.Default.PhotoAlbum) {
                SettingToggleRow(
                    title = "Export to Device Gallery",
                    subtitle = "Saves copy to Pictures/GeoStampCamera album",
                    checked = settings.saveToGallery,
                    onCheckedChange = { viewModel.settingsManager.updateSettings(settings.copy(saveToGallery = it)) },
                    testTag = "toggle_save_to_gallery"
                )
            }

            // Default Project Note
            SettingsSectionCard(title = "Default Project / Inspection Tag", icon = Icons.Default.Info) {
                Column {
                    Text(
                        "Set a tag that will automatically apply to new photos (you can change it at any time):",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = noteInput,
                        onValueChange = {
                            noteInput = it
                            viewModel.settingsManager.setCustomNote(it)
                        },
                        placeholder = { Text("e.g. Project Skyline Phase 2") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_default_note_input")
                    )
                }
            }

            // About Card
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("GeoStamp Camera v1.0", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "Accurate field photography with GPS coordinates, altitude, compass bearing, and customizable watermark overlays.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun SettingsSectionCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    content: @Composable () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            content()
        }
    }
}

@Composable
fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(text = subtitle, fontSize = 11.sp, color = MaterialTheme.colorScheme.outline)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}
