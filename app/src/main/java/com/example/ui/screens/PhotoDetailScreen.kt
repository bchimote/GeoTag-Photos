package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.CoordinateFormat
import com.example.location.CoordinateFormatter
import com.example.ui.AppScreen
import com.example.ui.GeoStampViewModel
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhotoDetailScreen(
    photoId: Long,
    viewModel: GeoStampViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val savedPhotos by viewModel.savedPhotos.collectAsStateWithLifecycle()
    val settings by viewModel.userSettings.collectAsStateWithLifecycle()
    val photo = savedPhotos.find { it.id == photoId }

    var showDeleteConfirm by remember { mutableStateOf(false) }
    var isEditingNote by remember { mutableStateOf(false) }
    var noteInput by remember { mutableStateOf(photo?.note ?: "") }

    BackHandler {
        viewModel.navigateTo(AppScreen.Gallery)
    }

    if (photo == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Photo not found")
        }
        return
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Photo") },
            text = { Text("Are you sure you want to delete this stamped photo? This cannot be undone.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        viewModel.deletePhoto(photo)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_delete_button")
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Photo Details", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(
                        onClick = { viewModel.navigateTo(AppScreen.Gallery) },
                        modifier = Modifier.testTag("detail_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { viewModel.sharePhoto(context, photo) },
                        modifier = Modifier.testTag("detail_share_button")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = "Share")
                    }
                    IconButton(
                        onClick = { showDeleteConfirm = true },
                        modifier = Modifier.testTag("detail_delete_button")
                    ) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = "Delete",
                            tint = MaterialTheme.colorScheme.error
                        )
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
            // Full stamped photo
            Card(
                shape = RoundedCornerShape(16.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp)
            ) {
                AsyncImage(
                    model = File(photo.filePath),
                    contentDescription = "Stamped GeoPhoto",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black)
                        .testTag("detail_photo_view")
                )
            }

            // Note Section
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Site Note / Tag",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleSmall
                        )
                        IconButton(
                            onClick = {
                                if (isEditingNote) {
                                    viewModel.updatePhotoNote(photo, noteInput)
                                }
                                isEditingNote = !isEditingNote
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Edit note",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    if (isEditingNote) {
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = noteInput,
                            onValueChange = { noteInput = it },
                            placeholder = { Text("Add inspection tag or note") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("detail_edit_note_input")
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = {
                                viewModel.updatePhotoNote(photo, noteInput)
                                isEditingNote = false
                            },
                            modifier = Modifier.align(Alignment.End)
                        ) {
                            Text("Save Note")
                        }
                    } else {
                        Text(
                            text = if (photo.note.isNotBlank()) photo.note else "No note recorded",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (photo.note.isNotBlank()) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline
                        )
                    }
                }
            }

            // Location & Telemetry Breakdown
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Geographic Telemetry",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleSmall
                    )

                    // Decimal Coordinates
                    TelemetryRow(
                        icon = Icons.Default.LocationOn,
                        label = "Decimal Coordinates",
                        value = CoordinateFormatter.formatCoordinates(photo.latitude, photo.longitude, CoordinateFormat.DECIMAL)
                    )

                    // DMS Coordinates
                    TelemetryRow(
                        icon = Icons.Default.LocationOn,
                        label = "DMS (Degrees Minutes Seconds)",
                        value = CoordinateFormatter.formatCoordinates(photo.latitude, photo.longitude, CoordinateFormat.DMS)
                    )

                    // Address
                    if (!photo.address.isNullOrBlank()) {
                        TelemetryRow(
                            icon = Icons.Default.Map,
                            label = "Reverse Geocoded Address",
                            value = photo.address
                        )
                    }

                    // Altitude & Accuracy
                    val alt = photo.altitude?.let { CoordinateFormatter.formatAltitude(it, settings.unitSystem) } ?: "Alt: Unavailable"
                    val acc = photo.accuracy?.let { CoordinateFormatter.formatAccuracy(it, settings.unitSystem) } ?: "Acc: Unavailable"
                    TelemetryRow(
                        icon = Icons.Default.Explore,
                        label = "Altitude & Accuracy",
                        value = "$alt | $acc"
                    )

                    // Compass Heading
                    if (photo.heading != null) {
                        TelemetryRow(
                            icon = Icons.Default.Navigation,
                            label = "Compass Azimuth & Cardinal",
                            value = CoordinateFormatter.formatHeading(photo.heading, photo.cardinalDirection)
                        )
                    }

                    // Timestamp
                    TelemetryRow(
                        icon = Icons.Default.CalendarToday,
                        label = "Captured Date & Time",
                        value = CoordinateFormatter.formatDateTime(photo.timestamp)
                    )

                    // Action Buttons Row: Survey Map & Google Maps
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = {
                                viewModel.navigateTo(AppScreen.SurveyMap)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("detail_survey_map_button")
                        ) {
                            Icon(Icons.Default.Map, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Survey Map", fontSize = 12.sp)
                        }

                        FilledTonalButton(
                            onClick = {
                                viewModel.openInMaps(
                                    context,
                                    photo.latitude,
                                    photo.longitude,
                                    photo.note.ifBlank { "GeoStamp Photo" }
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("detail_open_maps_button")
                        ) {
                            Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Google Maps", fontSize = 12.sp)
                        }
                    }

                    // Export Single Photo KML Placemark
                    androidx.compose.material3.OutlinedButton(
                        onClick = {
                            viewModel.exportPhotosKml(context)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("detail_export_kml_button")
                    ) {
                        Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Export GIS KML / KMZ", fontSize = 12.sp)
                    }
                }
            }
        }
    }
}
