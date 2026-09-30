package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CenterFocusWeak
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.camera.CameraController
import com.example.ui.AppScreen
import com.example.ui.GeoStampViewModel
import com.example.ui.components.CameraBottomBar
import com.example.ui.components.CameraGridOverlay
import com.example.ui.components.CameraPermissionGate
import com.example.ui.components.CameraTopBar
import com.example.ui.components.LiveStampOverlay
import com.example.ui.components.LocationStatusBar
import com.example.ui.components.ViewfinderGpsBadge
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun CameraScreen(
    viewModel: GeoStampViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val locationData by viewModel.locationData.collectAsStateWithLifecycle()
    val compassData by viewModel.compassData.collectAsStateWithLifecycle()
    val settings by viewModel.userSettings.collectAsStateWithLifecycle()
    val savedPhotos by viewModel.savedPhotos.collectAsStateWithLifecycle()
    val isCapturing by viewModel.isCapturing.collectAsStateWithLifecycle()
    val captureMessage by viewModel.captureMessage.collectAsStateWithLifecycle()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        viewModel.onPermissionsResult()
    }

    // Camera controller instance
    val cameraController = remember { CameraController(context) }
    var previewViewRef by remember { mutableStateOf<PreviewView?>(null) }

    // Clean up camera streaming when navigating away to other screens
    DisposableEffect(lifecycleOwner) {
        onDispose {
            cameraController.unbindCamera()
            previewViewRef = null
        }
    }

    // Tap to focus UI animation state
    var focusPoint by remember { mutableStateOf<Offset?>(null) }

    // Quick Note Dialog
    var showNoteDialog by remember { mutableStateOf(false) }
    var noteInput by remember { mutableStateOf(settings.customNote) }

    LaunchedEffect(captureMessage) {
        captureMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearCaptureMessage()
        }
    }

    // Quick Note dialog
    if (showNoteDialog) {
        AlertDialog(
            onDismissRequest = { showNoteDialog = false },
            title = { Text("Stamp Note / Project Tag", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text(
                        "Add a note to stamp on photos (e.g. Site #4, Inspection, Survey):",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = noteInput,
                        onValueChange = { noteInput = it },
                        placeholder = { Text("e.g. Bridge Survey North Pillar") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("note_input_field")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.settingsManager.setCustomNote(noteInput.trim())
                        showNoteDialog = false
                    },
                    modifier = Modifier.testTag("save_note_button")
                ) {
                    Text("Apply")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNoteDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        CameraPermissionGate(
            hasCameraPermission = hasCameraPermission,
            onRequestPermission = {
                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
            }
        ) {
            // Camera Preview & Tap to focus gestures
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            val pv = previewViewRef ?: return@detectTapGestures
                            focusPoint = offset
                            cameraController.focusOnPoint(offset.x, offset.y, size.width.toFloat(), size.height.toFloat())
                            scope.launch {
                                delay(1200L)
                                focusPoint = null
                            }
                        }
                    }
            ) {
                AndroidView(
                    factory = { ctx ->
                        PreviewView(ctx).apply {
                            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                            previewViewRef = this
                            scope.launch {
                                cameraController.bindCamera(lifecycleOwner, this@apply)
                            }
                        }
                    },
                    onRelease = {
                        cameraController.unbindCamera()
                        previewViewRef = null
                    },
                    modifier = Modifier.fillMaxSize()
                )

                // Camera Grid
                CameraGridOverlay(gridMode = settings.gridMode)

                // Tap-to-focus ring indicator
                focusPoint?.let { pos ->
                    Icon(
                        imageVector = Icons.Default.CenterFocusWeak,
                        contentDescription = "Focus",
                        tint = Color(0xFF38BDF8),
                        modifier = Modifier
                            .size(64.dp)
                            .padding(start = (pos.x - 32).coerceAtLeast(0f).dp, top = (pos.y - 32).coerceAtLeast(0f).dp)
                    )
                }

                // Live Watermark Stamp Overlay
                LiveStampOverlay(
                    locationData = locationData,
                    compassData = compassData,
                    settings = settings,
                    modifier = Modifier
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(bottom = 120.dp, top = 80.dp)
                )

                // Top Controls Container safely padded below Notification / Status Bar
                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Top Controls (Flash, Grid, Flip, Map, Settings)
                    CameraTopBar(
                        flashMode = cameraController.currentFlashMode,
                        gridMode = settings.gridMode,
                        onCycleFlash = { cameraController.cycleFlashMode() },
                        onToggleGrid = { viewModel.settingsManager.toggleGridMode() },
                        onFlipCamera = {
                            previewViewRef?.let { cameraController.toggleCamera(lifecycleOwner, it) }
                        },
                        onOpenMap = { viewModel.navigateTo(AppScreen.SurveyMap) },
                        onOpenSettings = { viewModel.navigateTo(AppScreen.Settings) },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    // Viewfinder GPS & Compass badge
                    ViewfinderGpsBadge(
                        locationData = locationData,
                        compassData = compassData,
                        onRefineGps = { viewModel.refineGpsLocation() }
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    // Location Status Bar (Permission / GPS off warning)
                    LocationStatusBar(
                        hasLocationPermission = locationData.hasPermission,
                        isGpsEnabled = locationData.isGpsEnabled,
                        onRequestLocationPermission = {
                            locationPermissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                        }
                    )
                }

                // Bottom Controls (Gallery, Shutter, Note) safely padded above Navigation Bar
                CameraBottomBar(
                    isCapturing = isCapturing,
                    recentPhoto = savedPhotos.firstOrNull(),
                    customNote = settings.customNote,
                    onCaptureClick = { viewModel.capturePhoto(cameraController) },
                    onGalleryClick = { viewModel.navigateTo(AppScreen.Gallery) },
                    onEditNoteClick = {
                        noteInput = settings.customNote
                        showNoteDialog = true
                    },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                )
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 120.dp)
        )
    }
}
