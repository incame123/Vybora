package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.MediaActionSound
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.ImageCapture
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FlashAuto
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.FlipCameraAndroid
import androidx.compose.material.icons.filled.GridOff
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.camera.CameraAspectMode
import com.example.camera.CameraControllerManager
import com.example.data.model.AppPreferences
import com.example.data.model.CreationItem
import com.example.data.model.FilterCatalog
import com.example.data.model.FilterSpec
import com.example.data.model.FlashPreference
import com.example.data.model.LensEffect
import com.example.data.model.MembershipState
import com.example.data.model.VintageCameraProfile
import com.example.gpu.OffscreenPhotoRenderer
import com.example.ui.components.CameraRotaryZoomControl
import com.example.ui.components.VyboraGradientButton
import com.example.ui.theme.VyboraRecordRed
import com.example.ui.theme.VyboraWarningAmber
import com.example.viewmodel.ActiveCameraFilterState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

private enum class CameraMode(val label: String) {
    PHOTO("Photo"),
    VIDEO("Video"),
}

private enum class CameraEffectTray(val label: String) {
    FILTERS("Filters"),
    VINTAGE("Vintage"),
    LENS("Lens FX"),
}

@Composable
fun CameraScreen(
    preferences: AppPreferences,
    filterState: ActiveCameraFilterState,
    membershipState: MembershipState,
    latestCreation: CreationItem?,
    onSelectFilter: (FilterSpec) -> Unit,
    onSelectVintageCamera: (VintageCameraProfile) -> Unit,
    onSelectLens: (LensEffect) -> Unit,
    onUpdateIntensity: (Float) -> Unit,
    onSetCompareOriginal: (Boolean) -> Unit,
    onToggleGrid: () -> Unit,
    onCycleTimer: () -> Unit,
    onSavePhoto: (Bitmap, Bitmap?, String, (Result<Uri>) -> Unit) -> Unit,
    onVideoSaved: (Uri, String, String) -> Unit,
    onPhotoCaptureMilestone: () -> Unit = {},
    onVideoRecordedMilestone: () -> Unit = {},
    onRequestRewardedUnlock: (String, String, () -> Unit) -> Unit,
    onOpenGallery: () -> Unit,
    onOpenPhotoEditor: (Uri) -> Unit,
    onOpenProMembership: () -> Unit,
    onOpenSettings: () -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED,
        )
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasCameraPermission = granted
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { /* Audio optional; video proceeds with or without mic */ }

    val cameraManager = remember(context) { CameraControllerManager(context, scope) }
    val hwState by cameraManager.state.collectAsStateWithLifecycle()
    val shutterSound = remember { runCatching { MediaActionSound() }.getOrNull() }

    var previewViewRef by remember { mutableStateOf<PreviewView?>(null) }
    var activeMode by remember { mutableStateOf(CameraMode.PHOTO) }
    var activeTray by remember { mutableStateOf(CameraEffectTray.FILTERS) }
    var aspectMode by remember { mutableStateOf(CameraAspectMode.RATIO_9_16) }
    var showAspectPicker by remember { mutableStateOf(false) }
    var countdownSeconds by remember { mutableIntStateOf(0) }
    var isCapturing by remember { mutableStateOf(false) }
    var showShutterFlash by remember { mutableStateOf(false) }
    var showExposureControls by remember { mutableStateOf(false) }
    var thumbnailPopActive by remember { mutableStateOf(false) }
    var lastSavedPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var captureFeedback by remember { mutableStateOf<String?>(null) }
    var focusRingPoint by remember { mutableStateOf<Offset?>(null) }

    val thumbnailScale by animateFloatAsState(
        targetValue = if (thumbnailPopActive) 1.16f else 1f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = 500f),
        label = "camera_thumb_pop",
    )

    DisposableEffect(Unit) {
        onDispose {
            cameraManager.release()
            runCatching { shutterSound?.release() }
        }
    }

    LaunchedEffect(
        filterState.selectedFilter.id,
        filterState.intensity,
        filterState.selectedLens,
        filterState.lensStrength,
        filterState.compareOriginal,
    ) {
        cameraManager.updateLiveFilter(
            filter = filterState.selectedFilter,
            intensity = filterState.intensity,
            lensEffect = filterState.selectedLens,
            lensStrength = filterState.lensStrength,
            compareOriginal = filterState.compareOriginal,
        )
    }

    // Apply persisted default flash mode once camera binds
    LaunchedEffect(hwState.isBound, preferences.defaultFlashMode) {
        if (hwState.isBound) {
            val targetFlash = when (preferences.defaultFlashMode) {
                FlashPreference.OFF -> ImageCapture.FLASH_MODE_OFF
                FlashPreference.AUTO -> ImageCapture.FLASH_MODE_AUTO
                FlashPreference.ON -> ImageCapture.FLASH_MODE_ON
            }
            cameraManager.setFlashMode(targetFlash)
        }
    }

    LaunchedEffect(activeMode, hasCameraPermission) {
        if (hasCameraPermission && previewViewRef != null) {
            cameraManager.setVideoModeEnabled(
                enabled = activeMode == CameraMode.VIDEO,
                filter = filterState.selectedFilter,
                intensity = filterState.intensity,
            )
        }
    }

    LaunchedEffect(aspectMode) {
        cameraManager.setAspectMode(aspectMode)
    }

    LaunchedEffect(hwState.isRecording) {
        if (hwState.isRecording) {
            showAspectPicker = false
        }
    }

    LaunchedEffect(focusRingPoint) {
        if (focusRingPoint != null) {
            delay(1100L)
            focusRingPoint = null
        }
    }

    LaunchedEffect(showExposureControls, hwState.exposureIndex) {
        if (showExposureControls) {
            delay(2800L)
            showExposureControls = false
        }
    }

    LaunchedEffect(thumbnailPopActive) {
        if (thumbnailPopActive) {
            delay(220L)
            thumbnailPopActive = false
        }
    }

    LaunchedEffect(showShutterFlash) {
        if (showShutterFlash) {
            delay(120L)
            showShutterFlash = false
        }
    }

    LaunchedEffect(captureFeedback) {
        if (captureFeedback != null) {
            delay(2600L)
            captureFeedback = null
            lastSavedPhotoUri = null
        }
    }

    if (!hasCameraPermission) {
        CameraPermissionDeniedView(
            onRequestPermission = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
            onOpenSettings = {
                context.startActivity(
                    Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", context.packageName, null),
                    ),
                )
            },
            onClose = onClose,
        )
        return
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        // 1. Live GPU Camera Preview (Full Priority)
        AndroidView(
            factory = { ctx ->
                PreviewView(ctx).apply {
                    implementationMode = PreviewView.ImplementationMode.PERFORMANCE
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                    previewViewRef = this
                    cameraManager.bindCamera(
                        lifecycleOwner = lifecycleOwner,
                        previewView = this,
                        isFront = preferences.defaultFrontCamera,
                        videoQuality = preferences.videoQuality,
                        bindVideoCapture = activeMode == CameraMode.VIDEO,
                        initialFilter = filterState.selectedFilter,
                        initialIntensity = filterState.intensity,
                    )
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(hwState.minExposureIndex, hwState.maxExposureIndex) {
                    detectTapGestures { offset ->
                        focusRingPoint = offset
                        if (hwState.minExposureIndex < hwState.maxExposureIndex) {
                            showExposureControls = true
                        }
                        previewViewRef?.let { pv -> cameraManager.tapToFocus(pv, offset.x, offset.y) }
                    }
                }
                .pointerInput(hwState.minZoomRatio, hwState.maxZoomRatio) {
                    detectTransformGestures { _, _, zoom, _ ->
                        if (zoom != 1f) {
                            cameraManager.setZoomRatio(hwState.zoomRatio * zoom)
                        }
                    }
                },
        )

        // 1b. Aspect-Ratio Framing Letterbox Overlay + Active Frame Bounds (9:16, 16:9, 4:5, 3:4, 1:1, Full)
        if (aspectMode != CameraAspectMode.FULL || preferences.cameraGridEnabled) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val targetRatio = aspectMode.portraitWidthOverHeight
                var frameLeft = 0f
                var frameTop = 0f
                var frameW = size.width
                var frameH = size.height

                if (targetRatio != null) {
                    val currentRatio = size.width / size.height.coerceAtLeast(1f)
                    val maskColor = Color.Black.copy(alpha = 0.68f)
                    val borderColor = Color.White.copy(alpha = 0.32f)
                    if (currentRatio < targetRatio) {
                        frameH = size.width / targetRatio
                        val barH = ((size.height - frameH) / 2f).coerceAtLeast(0f)
                        frameTop = barH
                        drawRect(maskColor, Offset.Zero, Size(size.width, barH))
                        drawRect(maskColor, Offset(0f, size.height - barH), Size(size.width, barH))
                        drawLine(borderColor, Offset(0f, barH), Offset(size.width, barH), 1.dp.toPx())
                        drawLine(borderColor, Offset(0f, size.height - barH), Offset(size.width, size.height - barH), 1.dp.toPx())
                    } else {
                        frameW = size.height * targetRatio
                        val barW = ((size.width - frameW) / 2f).coerceAtLeast(0f)
                        frameLeft = barW
                        drawRect(maskColor, Offset.Zero, Size(barW, size.height))
                        drawRect(maskColor, Offset(size.width - barW, 0f), Size(barW, size.height))
                        drawLine(borderColor, Offset(barW, 0f), Offset(barW, size.height), 1.dp.toPx())
                        drawLine(borderColor, Offset(size.width - barW, 0f), Offset(size.width - barW, size.height), 1.dp.toPx())
                    }
                }

                // 2. 3x3 Rule-of-Thirds Grid fitted cleanly inside the selected aspect frame
                if (preferences.cameraGridEnabled) {
                    val c = Color.White.copy(alpha = 0.32f)
                    val sw = 1.dp.toPx()
                    drawLine(c, Offset(frameLeft + frameW / 3f, frameTop), Offset(frameLeft + frameW / 3f, frameTop + frameH), sw)
                    drawLine(c, Offset(frameLeft + frameW * 2f / 3f, frameTop), Offset(frameLeft + frameW * 2f / 3f, frameTop + frameH), sw)
                    drawLine(c, Offset(frameLeft, frameTop + frameH / 3f), Offset(frameLeft + frameW, frameTop + frameH / 3f), sw)
                    drawLine(c, Offset(frameLeft, frameTop + frameH * 2f / 3f), Offset(frameLeft + frameW, frameTop + frameH * 2f / 3f), sw)
                }
            }
        }

        // 3. Tap-to-Focus Ring
        focusRingPoint?.let { pt ->
            Box(
                modifier = Modifier
                    .offset { IntOffset((pt.x - 32.dp.toPx()).roundToInt(), (pt.y - 32.dp.toPx()).roundToInt()) }
                    .size(64.dp)
                    .border(1.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(10.dp)),
            )
        }

        // 3b. Tap-to-Focus Exposure Compensation Control (appears on tap when supported)
        AnimatedVisibility(
            visible = showExposureControls && hwState.minExposureIndex < hwState.maxExposureIndex,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 14.dp),
        ) {
            Surface(
                color = Color.Black.copy(alpha = 0.65f),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                modifier = Modifier
                    .width(170.dp)
                    .testTag("camera_exposure_panel"),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.WbSunny,
                                contentDescription = "Exposure",
                                tint = VyboraWarningAmber,
                                modifier = Modifier.size(14.dp),
                            )
                            Text("EV", style = MaterialTheme.typography.labelSmall, color = Color.White)
                        }
                        Text(
                            text = if (hwState.exposureIndex > 0) "+${hwState.exposureIndex}" else "${hwState.exposureIndex}",
                            style = MaterialTheme.typography.labelSmall,
                            color = VyboraWarningAmber,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Slider(
                        value = hwState.exposureIndex.toFloat(),
                        onValueChange = { cameraManager.setExposureIndex(it.roundToInt()) },
                        valueRange = hwState.minExposureIndex.toFloat()..hwState.maxExposureIndex.toFloat(),
                        colors = SliderDefaults.colors(
                            thumbColor = VyboraWarningAmber,
                            activeTrackColor = VyboraWarningAmber,
                            inactiveTrackColor = Color.White.copy(alpha = 0.25f),
                        ),
                        modifier = Modifier.height(26.dp),
                    )
                }
            }
        }

        // 4. Clean Top Controls (Close, Flash, Grid, Timer, Settings)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CameraHudIconButton(
                    icon = Icons.Filled.Close,
                    contentDescription = "Close camera",
                    onClick = onClose,
                    testTag = "camera_close_button",
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CameraHudIconButton(
                        icon = when (hwState.flashMode) {
                            ImageCapture.FLASH_MODE_ON -> Icons.Filled.FlashOn
                            ImageCapture.FLASH_MODE_AUTO -> Icons.Filled.FlashAuto
                            else -> Icons.Filled.FlashOff
                        },
                        contentDescription = "Flash",
                        tint = if (hwState.flashMode != ImageCapture.FLASH_MODE_OFF) VyboraWarningAmber else Color.White,
                        enabled = hwState.hasFlash,
                        onClick = { cameraManager.cycleFlashMode() },
                        testTag = "camera_flash_button",
                    )

                    CameraHudIconButton(
                        icon = if (preferences.cameraGridEnabled) Icons.Filled.GridOn else Icons.Filled.GridOff,
                        contentDescription = "Grid lines",
                        tint = if (preferences.cameraGridEnabled) MaterialTheme.colorScheme.primary else Color.White,
                        onClick = onToggleGrid,
                        testTag = "camera_grid_button",
                    )

                    Surface(
                        onClick = {
                            if (!hwState.isRecording) {
                                showAspectPicker = !showAspectPicker
                            }
                        },
                        color = if (showAspectPicker || aspectMode != CameraAspectMode.FULL) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.88f)
                        } else {
                            Color.Black.copy(alpha = 0.50f)
                        },
                        shape = CircleShape,
                        modifier = Modifier
                            .height(40.dp)
                            .testTag("camera_aspect_button"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 11.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AspectRatio,
                                contentDescription = "Aspect ratio",
                                tint = Color.White,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = aspectMode.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }

                    Surface(
                        onClick = onCycleTimer,
                        color = Color.Black.copy(alpha = 0.50f),
                        shape = CircleShape,
                        modifier = Modifier
                            .height(40.dp)
                            .testTag("camera_timer_button"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Timer,
                                contentDescription = "Timer",
                                tint = if (preferences.cameraTimerSeconds > 0) MaterialTheme.colorScheme.primary else Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                            if (preferences.cameraTimerSeconds > 0) {
                                Text(
                                    text = "${preferences.cameraTimerSeconds}s",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                )
                            }
                        }
                    }

                    CameraHudIconButton(
                        icon = Icons.Filled.Settings,
                        contentDescription = "Camera settings",
                        onClick = onOpenSettings,
                        testTag = "camera_settings_button",
                    )
                }
            }

            // Expandable Top Popular Aspect Ratio Strip (Photo & Video modes)
            AnimatedVisibility(visible = showAspectPicker && !hwState.isRecording) {
                Surface(
                    color = Color.Black.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("camera_aspect_picker_bar"),
                ) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(CameraAspectMode.entries, key = { it.name }) { mode ->
                            val selected = aspectMode == mode
                            Surface(
                                onClick = {
                                    aspectMode = mode
                                    if (preferences.hapticFeedbackEnabled) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    showAspectPicker = false
                                },
                                color = if (selected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) Color.White else Color.White.copy(alpha = 0.18f),
                                ),
                                modifier = Modifier.testTag("camera_ratio_${mode.name.lowercase()}"),
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Text(
                                        text = mode.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = mode.subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = if (selected) 0.92f else 0.70f),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Active status pills (Recording timer / active Vintage Camera or Lens pill)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (hwState.isRecording) {
                    Surface(
                        color = VyboraRecordRed.copy(alpha = 0.90f),
                        shape = RoundedCornerShape(999.dp),
                    ) {
                        Text(
                            text = "● REC ${formatDuration(hwState.recordingDurationMs)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        )
                    }
                } else {
                    val activeLabel = buildString {
                        append(filterState.activeVintageCamera?.name ?: filterState.selectedFilter.name)
                        if (filterState.selectedLens != LensEffect.NONE) {
                            append(" • ${filterState.selectedLens.label}")
                        }
                    }
                    Surface(
                        color = Color.Black.copy(alpha = 0.48f),
                        shape = RoundedCornerShape(999.dp),
                    ) {
                        Text(
                            text = activeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        )
                    }
                }
            }

            hwState.thermalWarning?.let { warning ->
                Surface(
                    color = VyboraWarningAmber.copy(alpha = 0.88f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Filled.Warning, contentDescription = null, tint = Color.Black, modifier = Modifier.size(15.dp))
                        Text(warning, style = MaterialTheme.typography.labelSmall, color = Color.Black)
                    }
                }
            }

            (hwState.errorMessage ?: captureFeedback)?.let { msg ->
                val savedUri = if (hwState.errorMessage == null) lastSavedPhotoUri else null
                Surface(
                    color = Color.Black.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                        )
                        if (savedUri != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(MaterialTheme.colorScheme.primary)
                                    .clickable {
                                        captureFeedback = null
                                        lastSavedPhotoUri = null
                                        onOpenPhotoEditor(savedUri)
                                    }
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                                    .testTag("camera_quick_edit_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Edit,
                                    contentDescription = "Edit saved photo",
                                    tint = Color.White,
                                    modifier = Modifier.size(12.dp),
                                )
                                Text(
                                    text = "Edit",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Brief crisp shutter flash when photo is captured
        if (showShutterFlash) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White.copy(alpha = 0.45f)),
            )
        }

        // Countdown Overlay
        if (countdownSeconds > 0) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.25f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = countdownSeconds.toString(),
                    style = MaterialTheme.typography.displayLarge,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        // 5. Clean Grouped Bottom Controls Dock with Floating iPhone/Samsung Rotary Zoom Wheel
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Interactive Curved Rotary Zoom Wheel (floats right above bottom dock)
            CameraRotaryZoomControl(
                zoomRatio = hwState.zoomRatio,
                minZoomRatio = hwState.minZoomRatio,
                maxZoomRatio = hwState.maxZoomRatio,
                hapticEnabled = preferences.hapticFeedbackEnabled,
                onZoomChanged = { cameraManager.setZoomRatio(it) },
                modifier = Modifier.padding(bottom = 10.dp),
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.64f))
                    .navigationBarsPadding()
                    .padding(top = 8.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Tray switcher (Filters / Vintage / Lens FX) + Before/After Compare
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Spacer(modifier = Modifier.size(32.dp))

                    // Tray Switcher: Filters / Vintage / Lens FX
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CameraEffectTray.entries.forEach { tray ->
                            val selected = activeTray == tray
                            Surface(
                                onClick = { activeTray = tray },
                                color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.9f) else Color.White.copy(alpha = 0.10f),
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier.testTag("camera_tray_${tray.name.lowercase()}"),
                            ) {
                                Text(
                                    text = tray.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                )
                            }
                        }
                    }

                    Surface(
                        onClick = { onSetCompareOriginal(!filterState.compareOriginal) },
                        color = if (filterState.compareOriginal) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.14f),
                        shape = CircleShape,
                        modifier = Modifier
                            .size(32.dp)
                            .testTag("camera_compare_button"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Compare,
                                contentDescription = "Compare original",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }

            // Intensity slider (when a filter or vintage profile is active)
            AnimatedVisibility(visible = activeTray != CameraEffectTray.LENS && filterState.selectedFilter.id != "original") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "${(filterState.intensity * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.width(34.dp),
                    )
                    Slider(
                        value = filterState.intensity,
                        onValueChange = onUpdateIntensity,
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = MaterialTheme.colorScheme.primary,
                            inactiveTrackColor = Color.White.copy(alpha = 0.25f),
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(26.dp),
                    )
                }
            }

            // Active Tray Strip (Filters OR Vintage Cameras OR Lens Effects)
            when (activeTray) {
                CameraEffectTray.FILTERS -> {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(FilterCatalog.filters, key = { it.id }) { filter ->
                            val isSelected = filterState.activeVintageCamera == null && filterState.selectedFilter.id == filter.id
                            val unlocked = membershipState.isFilterUnlocked(filter)
                            val colorMatrix = remember(filter.id) { OffscreenPhotoRenderer.buildComposeColorMatrix(filter) }

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .width(56.dp)
                                    .clickable {
                                        if (unlocked) {
                                            onSelectFilter(filter)
                                        } else {
                                            onRequestRewardedUnlock(filter.id, filter.name) {
                                                onSelectFilter(filter)
                                            }
                                        }
                                    },
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .border(
                                            width = if (isSelected) 2.dp else 1.dp,
                                            color = if (isSelected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.25f),
                                            shape = RoundedCornerShape(12.dp),
                                        ),
                                ) {
                                    Image(
                                        painter = painterResource(id = filter.previewRes),
                                        contentDescription = filter.name,
                                        contentScale = ContentScale.Crop,
                                        colorFilter = if (filter.id == "original") null else ColorFilter.colorMatrix(colorMatrix),
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                    if (!unlocked) {
                                        Icon(
                                            Icons.Filled.Lock,
                                            contentDescription = "Locked",
                                            tint = Color.White,
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(3.dp)
                                                .size(11.dp),
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = filter.name,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.85f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                CameraEffectTray.VINTAGE -> {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(FilterCatalog.vintageCameras, key = { it.id }) { profile ->
                            val isSelected = filterState.activeVintageCamera?.id == profile.id
                            val unlocked = membershipState.isVintageCameraUnlocked(profile)
                            val matrix = remember(profile.id) {
                                OffscreenPhotoRenderer.buildComposeColorMatrix(profile.toFilterSpec(), profile.defaultIntensity)
                            }
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .width(66.dp)
                                    .clickable {
                                        if (unlocked) {
                                            onSelectVintageCamera(profile)
                                        } else {
                                            onRequestRewardedUnlock(profile.unlockKey, profile.name) {
                                                onSelectVintageCamera(profile)
                                            }
                                        }
                                    },
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .border(
                                            width = if (isSelected) 2.dp else 1.dp,
                                            color = if (isSelected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.25f),
                                            shape = RoundedCornerShape(12.dp),
                                        ),
                                ) {
                                    Image(
                                        painter = painterResource(id = profile.previewRes),
                                        contentDescription = profile.name,
                                        contentScale = ContentScale.Crop,
                                        colorFilter = ColorFilter.colorMatrix(matrix),
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                    if (!unlocked) {
                                        Icon(
                                            Icons.Filled.Lock,
                                            contentDescription = "PRO camera locked",
                                            tint = Color.White,
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(3.dp)
                                                .size(11.dp),
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = profile.name,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.85f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                CameraEffectTray.LENS -> {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(LensEffect.entries, key = { it.id }) { lens ->
                            val isSelected = filterState.selectedLens == lens
                            val unlocked = membershipState.isLensUnlocked(lens)
                            Surface(
                                onClick = {
                                    if (unlocked) {
                                        onSelectLens(lens)
                                    } else {
                                        onRequestRewardedUnlock(lens.unlockKey, "${lens.label} Lens") {
                                            onSelectLens(lens)
                                        }
                                    }
                                },
                                color = if (isSelected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) Color.White else Color.White.copy(alpha = 0.2f),
                                ),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                ) {
                                    if (!unlocked) {
                                        Icon(
                                            Icons.Filled.Lock,
                                            contentDescription = "PRO lens locked",
                                            tint = Color.White,
                                            modifier = Modifier.size(12.dp),
                                        )
                                    }
                                    Text(
                                        text = lens.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Camera Mode Selector (only supported modes: Photo & Video)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CameraMode.entries.forEach { mode ->
                    val selected = activeMode == mode
                    Surface(
                        onClick = {
                            if (!hwState.isRecording) {
                                activeMode = mode
                                if (mode == CameraMode.VIDEO &&
                                    ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED
                                ) {
                                    audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }
                        },
                        color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.padding(horizontal = 6.dp),
                    ) {
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) Color.White else Color.White.copy(alpha = 0.72f),
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                        )
                    }
                }
            }

            // Main Shutter Row (Latest Photo Thumbnail, Shutter Button, Switch Camera)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 28.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (hwState.isRecording) {
                    CameraHudIconButton(
                        icon = if (hwState.isRecordingPaused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                        contentDescription = if (hwState.isRecordingPaused) "Resume recording" else "Pause recording",
                        onClick = { cameraManager.togglePauseResumeRecording() },
                        testTag = "camera_pause_video",
                    )
                } else {
                    Surface(
                        onClick = onOpenGallery,
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .size(48.dp)
                            .scale(thumbnailScale)
                            .testTag("camera_gallery_button"),
                    ) {
                        if (latestCreation != null) {
                            AsyncImage(
                                model = latestCreation.uriString,
                                contentDescription = "Latest creation",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Filled.PhotoLibrary, contentDescription = "Gallery", tint = Color.White, modifier = Modifier.size(22.dp))
                            }
                        }
                    }
                }

                // Shutter / Record Trigger
                Box(
                    modifier = Modifier
                        .size(74.dp)
                        .clip(CircleShape)
                        .border(3.5.dp, Color.White, CircleShape)
                        .clickable(enabled = !isCapturing && countdownSeconds == 0) {
                            if (preferences.hapticFeedbackEnabled) {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                            if (activeMode == CameraMode.VIDEO) {
                                if (hwState.isRecording) {
                                    cameraManager.stopRecordingIfActive()
                                } else {
                                    captureFeedback = null
                                    cameraManager.startVideoRecording(
                                        onVideoSaved = { uri, name ->
                                            onVideoSaved(uri, name, filterState.activeVintageCamera?.name ?: filterState.selectedFilter.name)
                                            thumbnailPopActive = true
                                            lastSavedPhotoUri = null
                                            captureFeedback = "Video saved to Movies/VYBORA"
                                            onVideoRecordedMilestone()
                                        },
                                        onError = { captureFeedback = it },
                                    )
                                }
                            } else {
                                scope.launch {
                                    captureFeedback = null
                                    if (preferences.cameraTimerSeconds > 0) {
                                        for (t in preferences.cameraTimerSeconds downTo 1) {
                                            countdownSeconds = t
                                            delay(1000L)
                                        }
                                        countdownSeconds = 0
                                    }
                                    if (preferences.shutterSoundEnabled) {
                                        runCatching { shutterSound?.play(MediaActionSound.SHUTTER_CLICK) }
                                    }
                                    isCapturing = true
                                    showShutterFlash = true
                                    val activeFilterLabel = filterState.activeVintageCamera?.name ?: filterState.selectedFilter.name
                                    val dateStampOn = filterState.activeVintageCamera?.dateStampEnabled == true
                                    cameraManager.captureFilteredPhoto(
                                        filter = filterState.selectedFilter,
                                        intensity = filterState.intensity,
                                        lensEffect = filterState.selectedLens,
                                        lensStrength = filterState.lensStrength,
                                        mirrorFront = preferences.mirrorFrontPhoto,
                                        keepOriginalBitmap = preferences.saveOriginalPhoto,
                                        dateStampEnabled = dateStampOn,
                                        aspectMode = aspectMode,
                                        onCaptured = { filteredBmp, origBmp ->
                                            onSavePhoto(filteredBmp, origBmp, activeFilterLabel) { res ->
                                                if (!filteredBmp.isRecycled) filteredBmp.recycle()
                                                if (origBmp != null && !origBmp.isRecycled) origBmp.recycle()
                                                isCapturing = false
                                                res.onSuccess { uri ->
                                                    thumbnailPopActive = true
                                                    lastSavedPhotoUri = uri
                                                    captureFeedback = "Saved to Gallery"
                                                    onPhotoCaptureMilestone()
                                                }.onFailure { err ->
                                                    lastSavedPhotoUri = null
                                                    captureFeedback = err.localizedMessage ?: "Failed to save photo."
                                                }
                                            }
                                        },
                                        onError = { err ->
                                            isCapturing = false
                                            captureFeedback = err
                                        },
                                    )
                                }
                            }
                        }
                        .testTag("camera_shutter_button"),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isCapturing) {
                        CircularProgressIndicator(color = Color.White, modifier = Modifier.size(30.dp), strokeWidth = 3.dp)
                    } else if (activeMode == CameraMode.VIDEO) {
                        Box(
                            modifier = Modifier
                                .size(if (hwState.isRecording) 26.dp else 56.dp)
                                .clip(if (hwState.isRecording) RoundedCornerShape(6.dp) else CircleShape)
                                .background(VyboraRecordRed),
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(58.dp)
                                .clip(CircleShape)
                                .background(Color.White),
                        )
                    }
                }

                CameraHudIconButton(
                    icon = Icons.Filled.FlipCameraAndroid,
                    contentDescription = "Switch front and rear camera",
                    enabled = !hwState.isRecording,
                    onClick = {
                        cameraManager.switchCamera(filterState.selectedFilter, filterState.intensity)
                    },
                    testTag = "camera_switch_lens_button",
                )
            }
            }
        }
    }
}

@Composable
private fun CameraHudIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    tint: Color = Color.White,
    enabled: Boolean = true,
    testTag: String,
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.48f))
            .testTag(testTag),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (enabled) tint else Color.White.copy(alpha = 0.35f),
            modifier = Modifier.size(21.dp),
        )
    }
}

@Composable
private fun CameraPermissionDeniedView(
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit,
    onClose: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = Icons.Filled.CameraAlt,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(56.dp),
        )
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = "Camera Access Needed",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Allow Camera access to preview real-time filters, vintage camera profiles, and lens effects.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(22.dp))
        VyboraGradientButton(
            text = "Allow Camera Access",
            onClick = onRequestPermission,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedButton(
            onClick = onOpenSettings,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(48.dp),
        ) {
            Text("Open App Settings")
        }
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedButton(
            onClick = onClose,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(48.dp),
        ) {
            Text("Go Back")
        }
    }
}

private fun formatDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return String.format(Locale.US, "%02d:%02d", mins, secs)
}
