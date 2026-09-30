package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.ZoomOutMap
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.example.data.export.SurveyPoint
import com.example.location.CoordinateFormatter
import com.example.ui.AppScreen
import com.example.ui.GeoStampViewModel
import kotlinx.coroutines.launch
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

enum class MapLayerType {
    GOOGLE_EARTH,   // Google Earth / Satellite Hybrid
    GOOGLE_ROAD,    // Google Maps Standard Roads
    STREETS,        // OpenStreetMap
    SATELLITE,      // ESRI Satellite
    RADAR           // 100% Offline Tactical Radar Grid
}

object WebMercator {
    fun lonToTileX(lon: Double, zoom: Int): Double {
        return (lon + 180.0) / 360.0 * (1 shl zoom)
    }

    fun latToTileY(lat: Double, zoom: Int): Double {
        val latRad = Math.toRadians(lat.coerceIn(-85.05112878, 85.05112878))
        return (1.0 - Math.log(Math.tan(latRad) + 1.0 / Math.cos(latRad)) / Math.PI) / 2.0 * (1 shl zoom)
    }

    fun tileXToLon(x: Double, zoom: Int): Double {
        return x / (1 shl zoom) * 360.0 - 180.0
    }

    fun tileYToLat(y: Double, zoom: Int): Double {
        val n = Math.PI - 2.0 * Math.PI * y / (1 shl zoom)
        return Math.toDegrees(Math.atan(0.5 * (Math.exp(n) - Math.exp(-n))))
    }
}

data class VisibleWaypoint(
    val point: SurveyPoint,
    val screenX: Float,
    val screenY: Float
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SurveyMapScreen(
    viewModel: GeoStampViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val locationData by viewModel.locationData.collectAsStateWithLifecycle()
    val compassData by viewModel.compassData.collectAsStateWithLifecycle()
    val surveyPoints by viewModel.surveyPoints.collectAsStateWithLifecycle()
    val isImportingCsv by viewModel.isImportingCsv.collectAsStateWithLifecycle()
    val importProgress by viewModel.importProgress.collectAsStateWithLifecycle()

    var activeLayer by remember { mutableStateOf(MapLayerType.GOOGLE_EARTH) }
    var selectedPoint by remember { mutableStateOf<SurveyPoint?>(null) }

    // Map Center & Zoom Level (Default to current GPS if available)
    var mapCenterLat by remember { mutableDoubleStateOf(if (locationData.isFixAcquired) locationData.latitude else 37.7749) }
    var mapCenterLon by remember { mutableDoubleStateOf(if (locationData.isFixAcquired) locationData.longitude else -122.4194) }
    var zoomLevel by remember { mutableFloatStateOf(16f) }
    var radarRangeMeters by remember { mutableFloatStateOf(200f) }

    var hasCenteredUserOnce by remember { mutableStateOf(false) }

    // Auto-center on user GPS when fix is first acquired
    LaunchedEffect(locationData.isFixAcquired) {
        if (locationData.isFixAcquired && !hasCenteredUserOnce) {
            mapCenterLat = locationData.latitude
            mapCenterLon = locationData.longitude
            hasCenteredUserOnce = true
        }
    }

    BackHandler {
        viewModel.navigateTo(AppScreen.Camera)
    }

    // High-performance asynchronous CSV File Picker
    val csvPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val count = viewModel.importCsvFile(uri)
                snackbarHostState.showSnackbar(
                    if (count > 0) "Imported $count survey waypoints from CSV"
                    else "Could not find latitude/longitude columns in CSV"
                )
            }
        }
    }

    // Non-blocking CSV Loading Progress Modal
    if (isImportingCsv) {
        Dialog(onDismissRequest = {}) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(8.dp)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    Text("Importing Survey CSV...", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text(
                        text = if (importProgress > 0) "$importProgress points parsed..." else "Optimizing and indexing points...",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Survey Map & Earth", fontWeight = FontWeight.Bold)
                        Text(
                            text = if (surveyPoints.isNotEmpty()) "${surveyPoints.size} waypoints loaded (Optimized)" else "Google Maps & Google Earth View",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = { viewModel.navigateTo(AppScreen.Camera) },
                        modifier = Modifier.testTag("map_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    // Open in Google Earth 3D App / Web
                    IconButton(
                        onClick = {
                            val targetLat = selectedPoint?.latitude ?: locationData.latitude
                            val targetLon = selectedPoint?.longitude ?: locationData.longitude
                            viewModel.openInGoogleEarth(context, targetLat, targetLon)
                        },
                        modifier = Modifier.testTag("open_google_earth_action")
                    ) {
                        Icon(Icons.Default.Public, contentDescription = "Google Earth 3D", tint = Color(0xFF38BDF8))
                    }

                    // Open in Google Maps
                    IconButton(
                        onClick = {
                            val targetLat = selectedPoint?.latitude ?: locationData.latitude
                            val targetLon = selectedPoint?.longitude ?: locationData.longitude
                            val label = selectedPoint?.name ?: "Current Survey Location"
                            viewModel.openInMaps(context, targetLat, targetLon, label)
                        },
                        modifier = Modifier.testTag("open_google_maps_action")
                    ) {
                        Icon(Icons.Default.Map, contentDescription = "Google Maps", tint = MaterialTheme.colorScheme.primary)
                    }

                    // Upload CSV button
                    IconButton(
                        onClick = {
                            csvPickerLauncher.launch(
                                arrayOf(
                                    "text/*",
                                    "text/comma-separated-values",
                                    "text/csv",
                                    "application/vnd.ms-excel",
                                    "*/*"
                                )
                            )
                        },
                        modifier = Modifier.testTag("upload_csv_button")
                    ) {
                        Icon(Icons.Default.FileUpload, contentDescription = "Upload CSV", tint = MaterialTheme.colorScheme.primary)
                    }

                    // Delete / Clear Waypoints
                    if (surveyPoints.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                viewModel.clearSurveyPoints()
                                selectedPoint = null
                            },
                            modifier = Modifier.testTag("clear_waypoints_button")
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = "Clear Points", tint = MaterialTheme.colorScheme.outline)
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        floatingActionButton = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.End
            ) {
                // Zoom In Button (+)
                FloatingActionButton(
                    onClick = {
                        if (activeLayer == MapLayerType.RADAR) {
                            if (radarRangeMeters > 50f) radarRangeMeters /= 1.5f
                        } else {
                            if (zoomLevel < 19f) zoomLevel += 1f
                        }
                    },
                    modifier = Modifier.size(46.dp).testTag("map_zoom_in_fab"),
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Zoom In")
                }

                // Zoom Out Button (-)
                FloatingActionButton(
                    onClick = {
                        if (activeLayer == MapLayerType.RADAR) {
                            if (radarRangeMeters < 5000f) radarRangeMeters *= 1.5f
                        } else {
                            if (zoomLevel > 3f) zoomLevel -= 1f
                        }
                    },
                    modifier = Modifier.size(46.dp).testTag("map_zoom_out_fab"),
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Icon(Icons.Default.Remove, contentDescription = "Zoom Out")
                }

                // Fit / Center All Waypoints
                if (surveyPoints.isNotEmpty()) {
                    FloatingActionButton(
                        onClick = {
                            var minLat = surveyPoints.minOf { it.latitude }
                            var maxLat = surveyPoints.maxOf { it.latitude }
                            var minLon = surveyPoints.minOf { it.longitude }
                            var maxLon = surveyPoints.maxOf { it.longitude }
                            if (locationData.isFixAcquired) {
                                minLat = minOf(minLat, locationData.latitude)
                                maxLat = maxOf(maxLat, locationData.latitude)
                                minLon = minOf(minLon, locationData.longitude)
                                maxLon = maxOf(maxLon, locationData.longitude)
                            }
                            mapCenterLat = (minLat + maxLat) / 2.0
                            mapCenterLon = (minLon + maxLon) / 2.0
                            zoomLevel = 15f
                        },
                        modifier = Modifier
                            .size(46.dp)
                            .testTag("zoom_all_points_fab"),
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Icon(Icons.Default.ZoomOutMap, contentDescription = "Fit Waypoints", modifier = Modifier.size(20.dp))
                    }
                }

                // Center on Live Location
                FloatingActionButton(
                    onClick = {
                        if (locationData.isFixAcquired) {
                            mapCenterLat = locationData.latitude
                            mapCenterLon = locationData.longitude
                            scope.launch {
                                snackbarHostState.showSnackbar("Centered on GPS: ${CoordinateFormatter.formatCoordinates(locationData.latitude, locationData.longitude, com.example.data.CoordinateFormat.DECIMAL)}")
                            }
                        } else {
                            scope.launch {
                                snackbarHostState.showSnackbar("Acquiring GPS fix...")
                            }
                        }
                    },
                    modifier = Modifier.testTag("center_my_location_fab"),
                    containerColor = MaterialTheme.colorScheme.primary
                ) {
                    Icon(Icons.Default.MyLocation, contentDescription = "Center on My Location")
                }
            }
        },
        modifier = modifier
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // MAP DISPLAY: High-Performance Native Interactive Tile Map or Offline Tactical Radar
            if (activeLayer != MapLayerType.RADAR) {
                NativeInteractiveTileMap(
                    centerLat = mapCenterLat,
                    centerLon = mapCenterLon,
                    zoom = zoomLevel,
                    layerType = activeLayer,
                    userLat = locationData.latitude,
                    userLon = locationData.longitude,
                    isGpsAcquired = locationData.isFixAcquired,
                    compassHeading = compassData.azimuthDegrees,
                    waypoints = surveyPoints,
                    selectedPoint = selectedPoint,
                    onCenterChanged = { newLat, newLon ->
                        mapCenterLat = newLat
                        mapCenterLon = newLon
                    },
                    onZoomChanged = { newZoom ->
                        zoomLevel = newZoom
                    },
                    onSelectPoint = { selectedPoint = it },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                // 100% Offline Tactical Surveyor Radar Grid
                SurveyorRadarView(
                    userLat = locationData.latitude,
                    userLon = locationData.longitude,
                    isGpsAcquired = locationData.isFixAcquired,
                    compassHeading = compassData.azimuthDegrees,
                    rangeMeters = radarRangeMeters,
                    waypoints = surveyPoints,
                    selectedPoint = selectedPoint,
                    onSelectPoint = { selectedPoint = it },
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Top Map Controls Overlay: Layer Switcher & Sample Loader (Horizontal Scrollable)
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xF20F172A)),
                shape = RoundedCornerShape(12.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Google Earth Chip
                    FilterChip(
                        selected = activeLayer == MapLayerType.GOOGLE_EARTH,
                        onClick = { activeLayer = MapLayerType.GOOGLE_EARTH },
                        leadingIcon = {
                            Icon(Icons.Default.Public, contentDescription = null, modifier = Modifier.size(15.dp), tint = Color(0xFF38BDF8))
                        },
                        label = { Text("Google Earth", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold) },
                        modifier = Modifier.testTag("map_layer_google_earth")
                    )

                    // Google Maps Roads Chip
                    FilterChip(
                        selected = activeLayer == MapLayerType.GOOGLE_ROAD,
                        onClick = { activeLayer = MapLayerType.GOOGLE_ROAD },
                        leadingIcon = {
                            Icon(Icons.Default.Map, contentDescription = null, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.primary)
                        },
                        label = { Text("Google Maps", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold) },
                        modifier = Modifier.testTag("map_layer_google_maps")
                    )

                    // OpenStreetMap Streets Chip
                    FilterChip(
                        selected = activeLayer == MapLayerType.STREETS,
                        onClick = { activeLayer = MapLayerType.STREETS },
                        label = { Text("OSM Streets", fontSize = 11.5.sp) },
                        modifier = Modifier.testTag("map_layer_streets")
                    )

                    // ESRI Satellite Chip
                    FilterChip(
                        selected = activeLayer == MapLayerType.SATELLITE,
                        onClick = { activeLayer = MapLayerType.SATELLITE },
                        label = { Text("ESRI Satellite", fontSize = 11.5.sp) },
                        modifier = Modifier.testTag("map_layer_satellite")
                    )

                    // Offline Radar Grid Chip
                    FilterChip(
                        selected = activeLayer == MapLayerType.RADAR,
                        onClick = { activeLayer = MapLayerType.RADAR },
                        label = { Text("Radar Grid", fontSize = 11.5.sp) },
                        modifier = Modifier.testTag("map_layer_radar")
                    )

                    // Sample CSV Button
                    if (surveyPoints.isEmpty()) {
                        FilledTonalButton(
                            onClick = {
                                viewModel.loadSampleSurveyPoints()
                                scope.launch {
                                    snackbarHostState.showSnackbar("Sample survey points loaded near your location")
                                }
                            },
                            modifier = Modifier.testTag("load_sample_csv_button"),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                        ) {
                            Text("Sample CSV", fontSize = 11.sp)
                        }
                    }
                }
            }

            // Selected Waypoint Bottom Detail Card
            selectedPoint?.let { pt ->
                val distanceMeters = calculateDistance(
                    locationData.latitude, locationData.longitude,
                    pt.latitude, pt.longitude
                )
                val bearingDeg = calculateBearing(
                    locationData.latitude, locationData.longitude,
                    pt.latitude, pt.longitude
                )

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(16.dp)
                        .testTag("selected_waypoint_card")
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Place,
                                    contentDescription = null,
                                    tint = Color(0xFFF59E0B),
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = pt.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = { selectedPoint = null },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Close")
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        // Distance & Bearing from user's live GPS
                        if (locationData.isFixAcquired) {
                            val distStr = if (distanceMeters < 1000) {
                                String.format(java.util.Locale.US, "%.0f meters away", distanceMeters)
                            } else {
                                String.format(java.util.Locale.US, "%.2f km away", distanceMeters / 1000.0)
                            }
                            val cardinal = CoordinateFormatter.getCardinalDirection(bearingDeg.toFloat())
                            Text(
                                text = "📍 $distStr  •  Heading: ${bearingDeg.toInt()}° $cardinal",
                                color = MaterialTheme.colorScheme.primary,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        Text(
                            text = "${CoordinateFormatter.formatCoordinates(pt.latitude, pt.longitude, com.example.data.CoordinateFormat.DECIMAL)}",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (pt.description.isNotBlank()) {
                            Text(
                                text = pt.description,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Actions Row: Photograph, Google Maps, Google Earth 3D
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Take Photo At Point Action
                            Button(
                                onClick = {
                                    viewModel.settingsManager.setCustomNote(pt.name)
                                    viewModel.navigateTo(AppScreen.Camera)
                                },
                                modifier = Modifier
                                    .weight(1.2f)
                                    .testTag("photograph_point_button")
                            ) {
                                Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Photo Stamp", fontSize = 11.5.sp)
                            }

                            // View on Google Maps
                            OutlinedButton(
                                onClick = {
                                    viewModel.openInMaps(context, pt.latitude, pt.longitude, pt.name)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("open_point_maps_button")
                            ) {
                                Icon(Icons.Default.Map, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Maps", fontSize = 11.5.sp)
                            }

                            // View in Google Earth 3D
                            OutlinedButton(
                                onClick = {
                                    viewModel.openInGoogleEarth(context, pt.latitude, pt.longitude)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("open_point_earth_button")
                            ) {
                                Icon(Icons.Default.Public, contentDescription = null, modifier = Modifier.size(15.dp), tint = Color(0xFF38BDF8))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Earth", fontSize = 11.5.sp)
                            }
                        }
                    }
                }
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 80.dp)
            )
        }
    }
}

/**
 * 100% Native Jetpack Compose Interactive Tile Map (High Performance / Big Data Optimized):
 * - Viewport Spatial Culling: Only renders points that are inside the current screen bounds.
 * - Dual-Tier Rendering:
 *   - Under 60 points: Full interactive M3 pins with titles and ripples.
 *   - Over 60 points: Instant hardware-accelerated Canvas batch rendering for 10,000+ points at 60 FPS.
 * - Tap hit-testing for selecting points in high-density view.
 */
@Composable
fun NativeInteractiveTileMap(
    centerLat: Double,
    centerLon: Double,
    zoom: Float,
    layerType: MapLayerType,
    userLat: Double,
    userLon: Double,
    isGpsAcquired: Boolean,
    compassHeading: Float,
    waypoints: List<SurveyPoint>,
    selectedPoint: SurveyPoint?,
    onCenterChanged: (Double, Double) -> Unit,
    onZoomChanged: (Float) -> Unit,
    onSelectPoint: (SurveyPoint) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current.density
    val context = LocalContext.current
    val textMeasurer = rememberTextMeasurer()

    val currentCenterLat by rememberUpdatedState(centerLat)
    val currentCenterLon by rememberUpdatedState(centerLon)
    val currentZoom by rememberUpdatedState(zoom)
    val currentOnCenterChanged by rememberUpdatedState(onCenterChanged)
    val currentOnZoomChanged by rememberUpdatedState(onZoomChanged)
    val currentOnSelectPoint by rememberUpdatedState(onSelectPoint)

    BoxWithConstraints(
        modifier = modifier
            .background(Color(0xFF0F172A))
    ) {
        val widthPx = constraints.maxWidth.toFloat()
        val heightPx = constraints.maxHeight.toFloat()

        val intZ = zoom.toInt().coerceIn(1, 19)
        val scaleFactor = 2.0.pow((zoom - intZ).toDouble()).toFloat()
        val tileSizePx = 256f * density * scaleFactor
        val tileSizeDp = (256 * scaleFactor).dp

        val centerTileX = WebMercator.lonToTileX(centerLon, intZ)
        val centerTileY = WebMercator.latToTileY(centerLat, intZ)

        // Viewport Spatial Culling: filter waypoints visible on screen
        val marginPx = 48f
        val visibleWaypoints = remember(waypoints, centerTileX, centerTileY, intZ, tileSizePx, widthPx, heightPx) {
            if (waypoints.isEmpty()) emptyList<VisibleWaypoint>()
            else {
                val list = ArrayList<VisibleWaypoint>(minOf(waypoints.size, 1000))
                for (pt in waypoints) {
                    val wpTileX = WebMercator.lonToTileX(pt.longitude, intZ)
                    val wpTileY = WebMercator.latToTileY(pt.latitude, intZ)
                    val sx = (widthPx / 2f) + (wpTileX - centerTileX).toFloat() * tileSizePx
                    val sy = (heightPx / 2f) + (wpTileY - centerTileY).toFloat() * tileSizePx

                    if (sx in -marginPx..(widthPx + marginPx) && sy in -marginPx..(heightPx + marginPx)) {
                        list.add(VisibleWaypoint(pt, sx, sy))
                    }
                }
                list
            }
        }

        val isDenseMode = visibleWaypoints.size > 60

        // Continuous smooth gesture handling with zero touch dropouts!
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures(
                        onDoubleTap = {
                            val newZoom = (currentZoom + 1f).coerceAtMost(19f)
                            currentOnZoomChanged(newZoom)
                        },
                        onTap = { tapPos ->
                            val clicked = visibleWaypoints.minByOrNull { wp ->
                                val dx = tapPos.x - wp.screenX
                                val dy = tapPos.y - wp.screenY
                                dx * dx + dy * dy
                            }
                            if (clicked != null) {
                                val distSq = (tapPos.x - clicked.screenX).pow(2) + (tapPos.y - clicked.screenY).pow(2)
                                val maxTouchRadius = 40f * density
                                if (distSq <= maxTouchRadius * maxTouchRadius) {
                                    currentOnSelectPoint(clicked.point)
                                }
                            }
                        }
                    )
                }
                .pointerInput(Unit) {
                    detectTransformGestures(panZoomLock = false) { _, pan, zoomChange, _ ->
                        val oldZoom = currentZoom
                        // Calibrated gentle pinch-to-zoom sensitivity (damped by 0.65x to prevent rapid jumping)
                        val dampedZoomDelta = 1f + (zoomChange - 1f) * 0.65f
                        val newZoom = (oldZoom * dampedZoomDelta).coerceIn(3f, 19f)
                        if (kotlin.math.abs(newZoom - oldZoom) > 0.005f) {
                            currentOnZoomChanged(newZoom)
                        }

                        val curZ = newZoom.toInt().coerceIn(1, 19)
                        val curScale = 2.0.pow((newZoom - curZ).toDouble()).toFloat()
                        val curTileSizePx = 256f * density * curScale

                        // Calibrated gentle pan sensitivity (reduced to 0.82x so slight finger touch doesn't slip away)
                        val panSensitivity = 0.82f
                        val deltaTileX = (-pan.x * panSensitivity) / curTileSizePx
                        val deltaTileY = (-pan.y * panSensitivity) / curTileSizePx

                        val curCenterX = WebMercator.lonToTileX(currentCenterLon, curZ)
                        val curCenterY = WebMercator.latToTileY(currentCenterLat, curZ)

                        val newLon = WebMercator.tileXToLon(curCenterX + deltaTileX, curZ).coerceIn(-180.0, 180.0)
                        val newLat = WebMercator.tileYToLat(curCenterY + deltaTileY, curZ).coerceIn(-85.0, 85.0)

                        currentOnCenterChanged(newLat, newLon)
                    }
                }
        ) {
            val tilesHalfX = (widthPx / (2f * tileSizePx)).toInt() + 2
            val tilesHalfY = (heightPx / (2f * tileSizePx)).toInt() + 2

            val minTx = (floor(centerTileX).toInt() - tilesHalfX).coerceAtLeast(0)
            val maxTx = (floor(centerTileX).toInt() + tilesHalfX).coerceAtMost((1 shl intZ) - 1)
            val minTy = (floor(centerTileY).toInt() - tilesHalfY).coerceAtLeast(0)
            val maxTy = (floor(centerTileY).toInt() + tilesHalfY).coerceAtMost((1 shl intZ) - 1)

            // 1. Draw Map Tiles with unique keys for instant recycling
            for (ty in minTy..maxTy) {
                for (tx in minTx..maxTx) {
                    val screenX = (widthPx / 2f) + (tx - centerTileX).toFloat() * tileSizePx
                    val screenY = (heightPx / 2f) + (ty - centerTileY).toFloat() * tileSizePx

                    val tileUrl = when (layerType) {
                        MapLayerType.GOOGLE_EARTH -> {
                            val sub = (tx + ty) % 4
                            "https://mt$sub.google.com/vt/lyrs=y&x=$tx&y=$ty&z=$intZ"
                        }
                        MapLayerType.GOOGLE_ROAD -> {
                            val sub = (tx + ty) % 4
                            "https://mt$sub.google.com/vt/lyrs=m&x=$tx&y=$ty&z=$intZ"
                        }
                        MapLayerType.STREETS -> {
                            val sub = listOf("a", "b", "c")[(tx + ty) % 3]
                            "https://$sub.tile.openstreetmap.org/$intZ/$tx/$ty.png"
                        }
                        MapLayerType.SATELLITE -> {
                            "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/$intZ/$ty/$tx"
                        }
                        MapLayerType.RADAR -> ""
                    }

                    key("$tx-$ty-$intZ-$layerType") {
                        val imageRequest = remember(tileUrl) {
                            ImageRequest.Builder(context)
                                .data(tileUrl)
                                .crossfade(false)
                                .memoryCachePolicy(CachePolicy.ENABLED)
                                .diskCachePolicy(CachePolicy.ENABLED)
                                .build()
                        }

                        Box(
                            modifier = Modifier
                                .offset { IntOffset(screenX.toInt(), screenY.toInt()) }
                                .size(tileSizeDp)
                                .background(Color(0xFF1E293B))
                                .border(0.5.dp, Color(0x15FFFFFF))
                        ) {
                            AsyncImage(
                                model = imageRequest,
                                contentDescription = null,
                                contentScale = ContentScale.FillBounds,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }

            // 2. Center Crosshair Overlay
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                drawLine(
                    color = Color(0x6638BDF8),
                    start = Offset(center.x - 20f, center.y),
                    end = Offset(center.x + 20f, center.y),
                    strokeWidth = 1.5f
                )
                drawLine(
                    color = Color(0x6638BDF8),
                    start = Offset(center.x, center.y - 20f),
                    end = Offset(center.x, center.y + 20f),
                    strokeWidth = 1.5f
                )

                // High-Density GPU Batch rendering for visible waypoints
                if (isDenseMode) {
                    for (wp in visibleWaypoints) {
                        val isSelected = selectedPoint?.id == wp.point.id
                        val color = if (isSelected) Color(0xFFEF4444) else Color(0xFFF59E0B)
                        val radius = if (isSelected) 8f else 5.5f

                        drawCircle(
                            color = color,
                            radius = radius,
                            center = Offset(wp.screenX, wp.screenY)
                        )
                        drawCircle(
                            color = Color.White,
                            radius = if (isSelected) 3.5f else 2f,
                            center = Offset(wp.screenX, wp.screenY)
                        )
                    }
                }
            }

            // 3. User Live GPS Location Pin & Heading Beam
            if (isGpsAcquired) {
                val userPointTileX = WebMercator.lonToTileX(userLon, intZ)
                val userPointTileY = WebMercator.latToTileY(userLat, intZ)
                val userScreenX = (widthPx / 2f) + (userPointTileX - centerTileX).toFloat() * tileSizePx
                val userScreenY = (heightPx / 2f) + (userPointTileY - centerTileY).toFloat() * tileSizePx

                Box(
                    modifier = Modifier
                        .offset { IntOffset(userScreenX.toInt() - 24, userScreenY.toInt() - 24) }
                        .size(48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Navigation,
                        contentDescription = "User Heading",
                        tint = Color(0xFF38BDF8),
                        modifier = Modifier
                            .size(38.dp)
                            .rotate(compassHeading)
                    )

                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .background(Color(0xFF0284C7), CircleShape)
                            .border(2.5.dp, Color.White, CircleShape)
                    )
                }
            }

            // 4. Survey Waypoints: Low-Density Interactive Composable Pins (<= 60 points)
            if (!isDenseMode) {
                for (wp in visibleWaypoints) {
                    val pt = wp.point
                    val isSelected = selectedPoint?.id == pt.id
                    val pinColor = if (isSelected) Color(0xFFEF4444) else Color(0xFFF59E0B)

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .offset { IntOffset(wp.screenX.toInt() - 36, wp.screenY.toInt() - 40) }
                            .clickable { onSelectPoint(pt) }
                            .padding(4.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = Color(0xEE0F172A),
                            border = androidx.compose.foundation.BorderStroke(1.dp, pinColor)
                        ) {
                            Text(
                                text = pt.name,
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }

                        Icon(
                            imageVector = Icons.Default.Place,
                            contentDescription = pt.name,
                            tint = pinColor,
                            modifier = Modifier.size(if (isSelected) 32.dp else 24.dp)
                        )
                    }
                }
            } else {
                // If in high-density mode, display full callout pin for selectedPoint only
                selectedPoint?.let { sel ->
                    val selTileX = WebMercator.lonToTileX(sel.longitude, intZ)
                    val selTileY = WebMercator.latToTileY(sel.latitude, intZ)
                    val selScreenX = (widthPx / 2f) + (selTileX - centerTileX).toFloat() * tileSizePx
                    val selScreenY = (heightPx / 2f) + (selTileY - centerTileY).toFloat() * tileSizePx

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .offset { IntOffset(selScreenX.toInt() - 36, selScreenY.toInt() - 42) }
                            .padding(4.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = Color(0xFFEF4444)
                        ) {
                            Text(
                                text = sel.name,
                                color = Color.White,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.Place,
                            contentDescription = sel.name,
                            tint = Color(0xFFEF4444),
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }
            }

            // 5. Waypoints Performance Badge
            if (waypoints.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xCC0F172A),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0x4438BDF8)),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Speed,
                            contentDescription = null,
                            tint = Color(0xFF38BDF8),
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (isDenseMode) {
                                "⚡ Visible: ${visibleWaypoints.size} of ${waypoints.size} (Fast Mode)"
                            } else {
                                "📍 ${visibleWaypoints.size} of ${waypoints.size} waypoints"
                            },
                            color = Color(0xFFE2E8F0),
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

/**
 * 100% Offline Tactical Surveyor Radar Canvas:
 * Only processes waypoints within active range for maximum 60fps responsiveness.
 */
@Composable
fun SurveyorRadarView(
    userLat: Double,
    userLon: Double,
    isGpsAcquired: Boolean,
    compassHeading: Float,
    rangeMeters: Float,
    waypoints: List<SurveyPoint>,
    selectedPoint: SurveyPoint?,
    onSelectPoint: (SurveyPoint) -> Unit,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    var waypointHits by remember { mutableStateOf<List<Pair<SurveyPoint, Offset>>>(emptyList()) }

    // Spatial filter: only calculate points within 1.5x range
    val nearbyWaypoints = remember(waypoints, userLat, userLon, rangeMeters) {
        val maxDist = rangeMeters * 1.5f
        waypoints.filter { wp ->
            calculateDistance(userLat, userLon, wp.latitude, wp.longitude) <= maxDist
        }
    }

    Box(
        modifier = modifier
            .background(Color(0xFF090D16))
            .pointerInput(nearbyWaypoints, rangeMeters, userLat, userLon) {
                detectTapGestures { tapOffset ->
                    val clicked = waypointHits.firstOrNull { (_, offset) ->
                        val dx = tapOffset.x - offset.x
                        val dy = tapOffset.y - offset.y
                        sqrt(dx * dx + dy * dy) <= 36.dp.toPx()
                    }
                    if (clicked != null) {
                        onSelectPoint(clicked.first)
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val maxRadius = minOf(size.width, size.height) * 0.44f

            // 1. Draw Range Rings (25%, 50%, 75%, 100%)
            val ringFractions = listOf(0.25f, 0.5f, 0.75f, 1.0f)
            val gridColor = Color(0x3338BDF8)
            val axisColor = Color(0x6638BDF8)

            for (f in ringFractions) {
                val r = maxRadius * f
                drawCircle(
                    color = gridColor,
                    radius = r,
                    center = center,
                    style = Stroke(width = 1.5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f))
                )
                // Draw range label
                val labelMeters = (rangeMeters * f).toInt()
                val text = if (labelMeters >= 1000) "${labelMeters / 1000.0}km" else "${labelMeters}m"
                drawText(
                    textMeasurer = textMeasurer,
                    text = text,
                    topLeft = Offset(center.x + 8f, center.y - r - 18f),
                    style = TextStyle(color = Color(0x9938BDF8), fontSize = 10.sp)
                )
            }

            // 2. Crosshair Axes
            drawLine(
                color = axisColor,
                start = Offset(center.x - maxRadius, center.y),
                end = Offset(center.x + maxRadius, center.y),
                strokeWidth = 1f
            )
            drawLine(
                color = axisColor,
                start = Offset(center.x, center.y - maxRadius),
                end = Offset(center.x, center.y + maxRadius),
                strokeWidth = 1f
            )

            // 3. Cardinal Direction Labels (N, E, S, W)
            drawText(
                textMeasurer = textMeasurer,
                text = "N",
                topLeft = Offset(center.x - 6f, center.y - maxRadius - 26f),
                style = TextStyle(color = Color(0xFF38BDF8), fontSize = 12.sp, fontWeight = FontWeight.Bold)
            )
            drawText(
                textMeasurer = textMeasurer,
                text = "S",
                topLeft = Offset(center.x - 6f, center.y + maxRadius + 8f),
                style = TextStyle(color = Color(0x9938BDF8), fontSize = 11.sp)
            )
            drawText(
                textMeasurer = textMeasurer,
                text = "E",
                topLeft = Offset(center.x + maxRadius + 10f, center.y - 8f),
                style = TextStyle(color = Color(0x9938BDF8), fontSize = 11.sp)
            )
            drawText(
                textMeasurer = textMeasurer,
                text = "W",
                topLeft = Offset(center.x - maxRadius - 26f, center.y - 8f),
                style = TextStyle(color = Color(0x9938BDF8), fontSize = 11.sp)
            )

            // 4. Live Compass Azimuth Heading Beam
            rotate(degrees = compassHeading, pivot = center) {
                drawLine(
                    color = Color(0xAA0284C7),
                    start = center,
                    end = Offset(center.x, center.y - maxRadius),
                    strokeWidth = 3f,
                    cap = StrokeCap.Round
                )
            }

            // 5. Plot Nearby Waypoints
            val currentHits = mutableListOf<Pair<SurveyPoint, Offset>>()
            for (wp in nearbyWaypoints) {
                val dist = calculateDistance(userLat, userLon, wp.latitude, wp.longitude)
                val bearing = calculateBearing(userLat, userLon, wp.latitude, wp.longitude)

                val fraction = (dist / rangeMeters).coerceAtMost(1.05).toFloat()
                val r = maxRadius * fraction

                val angleRad = Math.toRadians(bearing - 90.0)
                val wpX = center.x + (r * cos(angleRad)).toFloat()
                val wpY = center.y + (r * sin(angleRad)).toFloat()
                val ptOffset = Offset(wpX, wpY)

                currentHits.add(wp to ptOffset)

                val isSelected = selectedPoint?.id == wp.id
                val pinColor = if (isSelected) Color(0xFFEF4444) else Color(0xFFF59E0B)

                drawLine(
                    color = pinColor.copy(alpha = 0.25f),
                    start = center,
                    end = ptOffset,
                    strokeWidth = 1f
                )

                drawCircle(
                    color = pinColor,
                    radius = if (isSelected) 10f else 7f,
                    center = ptOffset
                )
                drawCircle(
                    color = Color.White,
                    radius = if (isSelected) 4f else 3f,
                    center = ptOffset
                )

                // Label
                drawText(
                    textMeasurer = textMeasurer,
                    text = wp.name,
                    topLeft = Offset(wpX + 10f, wpY - 14f),
                    style = TextStyle(
                        color = if (isSelected) Color.White else Color(0xFFE2E8F0),
                        fontSize = 10.5.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                    )
                )
            }
            waypointHits = currentHits

            // 6. User Live Position in Center
            drawCircle(
                color = Color(0x3338BDF8),
                radius = 24f,
                center = center
            )
            drawCircle(
                color = Color(0xFF0284C7),
                radius = 8f,
                center = center
            )
            drawCircle(
                color = Color.White,
                radius = 3.5f,
                center = center
            )
        }

        // Radar Overlay Info Header
        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xCC0F172A)),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(16.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                Text(
                    text = "📡 Tactical Radar Mode: ${rangeMeters.toInt()}m range (${nearbyWaypoints.size} visible)",
                    color = Color(0xFF38BDF8),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (isGpsAcquired) "Heading: ${compassHeading.toInt()}° • GPS Active" else "Acquiring GPS fix...",
                    color = Color(0xFF94A3B8),
                    fontSize = 10.5.sp
                )
            }
        }
    }
}

private fun calculateDistance(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val r = 6371000.0
    val dLat = Math.toRadians(lat2 - lat1)
    val dLon = Math.toRadians(lon2 - lon1)
    val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLon / 2) * sin(dLon / 2)
    val c = 2 * atan2(sqrt(a), sqrt(1 - a))
    return r * c
}

private fun calculateBearing(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val phi1 = Math.toRadians(lat1)
    val phi2 = Math.toRadians(lat2)
    val deltaLambda = Math.toRadians(lon2 - lon1)
    val y = sin(deltaLambda) * cos(phi2)
    val x = cos(phi1) * sin(phi2) - sin(phi1) * cos(phi2) * cos(deltaLambda)
    var theta = Math.toDegrees(atan2(y, x))
    return (theta + 360) % 360
}
