package com.example.camera

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.CamcorderProfile
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.provider.MediaStore
import android.util.Log
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.Camera
import androidx.camera.core.CameraEffect
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.UseCaseGroup
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.MediaStoreOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.example.data.model.DateStampStyle
import com.example.data.model.FilterCatalog
import com.example.data.model.FilterSpec
import com.example.data.model.LensEffect
import com.example.data.model.PhotoEditState
import com.example.data.model.VideoQualityPreset
import com.example.gpu.OffscreenPhotoRenderer
import com.example.gpu.VyboraSurfaceProcessor
import com.example.media.MediaStoreHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

private const val TAG = "VyboraCameraMgr"

enum class CameraAspectMode(
    val label: String,
    val subtitle: String,
    val portraitWidthOverHeight: Float?,
) {
    RATIO_9_16("9:16", "Reels", 9f / 16f),
    RATIO_16_9("16:9", "Cinema", 16f / 9f),
    RATIO_4_5("4:5", "Insta", 4f / 5f),
    RATIO_3_4("3:4", "Classic", 3f / 4f),
    SQUARE("1:1", "Square", 1f),
    FULL("Full", "Screen", null),
}

data class CameraHardwareState(
    val isBound: Boolean = false,
    val isFrontCamera: Boolean = false,
    val hasFlash: Boolean = false,
    val flashMode: Int = ImageCapture.FLASH_MODE_OFF,
    val zoomRatio: Float = 1f,
    val minZoomRatio: Float = 1f,
    val maxZoomRatio: Float = 1f,
    val exposureIndex: Int = 0,
    val minExposureIndex: Int = 0,
    val maxExposureIndex: Int = 0,
    val isRecording: Boolean = false,
    val isRecordingPaused: Boolean = false,
    val recordingDurationMs: Long = 0L,
    val isVideoSupported: Boolean = true,
    val thermalWarning: String? = null,
    val errorMessage: String? = null,
)

class CameraControllerManager(
    private val context: Context,
    private val scope: CoroutineScope,
) {
    private val mainExecutor = ContextCompat.getMainExecutor(context)
    private var cameraProvider: ProcessCameraProvider? = null
    private var camera: Camera? = null
    private var imageCapture: ImageCapture? = null
    private var videoCapture: VideoCapture<Recorder>? = null
    private var activeRecording: Recording? = null
    private var surfaceProcessor: VyboraSurfaceProcessor? = null
    private var lastLifecycleOwner: LifecycleOwner? = null
    private var lastPreviewView: PreviewView? = null
    private var currentQualityPreset: VideoQualityPreset = VideoQualityPreset.FHD_1080P
    private var currentBindVideo: Boolean = false
    private var activeFilterSpec: FilterSpec = FilterCatalog.byId("original")
    private var activeFilterIntensity: Float = 0.85f
    private var activeLensEffect: LensEffect = LensEffect.NONE
    private var activeLensStrength: Float = 0.65f
    private var activeCompareOriginal: Boolean = false
    private var activeAspectMode: CameraAspectMode = CameraAspectMode.FULL

    private val _state = MutableStateFlow(CameraHardwareState())
    val state: StateFlow<CameraHardwareState> = _state.asStateFlow()

    fun bindCamera(
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView,
        isFront: Boolean = _state.value.isFrontCamera,
        videoQuality: VideoQualityPreset = currentQualityPreset,
        bindVideoCapture: Boolean = currentBindVideo,
        initialFilter: FilterSpec,
        initialIntensity: Float,
    ) {
        lastLifecycleOwner = lifecycleOwner
        lastPreviewView = previewView
        currentQualityPreset = videoQuality
        currentBindVideo = bindVideoCapture

        checkThermalStatus()

        val future = ProcessCameraProvider.getInstance(context)
        future.addListener(
            {
                try {
                    val provider = future.get()
                    cameraProvider = provider
                    bindUseCases(
                        provider = provider,
                        lifecycleOwner = lifecycleOwner,
                        previewView = previewView,
                        isFront = isFront,
                        videoQuality = videoQuality,
                        bindVideoCapture = bindVideoCapture,
                        initialFilter = initialFilter,
                        initialIntensity = initialIntensity,
                    )
                } catch (e: Exception) {
                    Log.e(TAG, "Camera provider failed to initialize", e)
                    _state.update {
                        it.copy(
                            isBound = false,
                            errorMessage = "Camera unavailable: ${e.localizedMessage ?: "hardware busy"}",
                        )
                    }
                }
            },
            mainExecutor,
        )
    }

    private fun bindUseCases(
        provider: ProcessCameraProvider,
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView,
        isFront: Boolean,
        videoQuality: VideoQualityPreset,
        bindVideoCapture: Boolean,
        initialFilter: FilterSpec,
        initialIntensity: Float,
    ) {
        stopRecordingIfActive()
        provider.unbindAll()

        val desiredSelector = if (isFront) {
            CameraSelector.DEFAULT_FRONT_CAMERA
        } else {
            CameraSelector.DEFAULT_BACK_CAMERA
        }
        val selector = when {
            provider.hasCamera(desiredSelector) -> desiredSelector
            provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) -> CameraSelector.DEFAULT_BACK_CAMERA
            provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) -> CameraSelector.DEFAULT_FRONT_CAMERA
            else -> {
                _state.update { it.copy(isBound = false, errorMessage = "No camera hardware detected on this device.") }
                return
            }
        }
        val actualIsFront = selector == CameraSelector.DEFAULT_FRONT_CAMERA

        val preview = Preview.Builder().build().also {
            it.surfaceProvider = previewView.surfaceProvider
        }

        val imgCapture = ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .setFlashMode(_state.value.flashMode)
            .build()
        imageCapture = imgCapture

        val supportedVideoQualities = if (bindVideoCapture) {
            detectSupportedVideoQualities(provider, selector)
        } else {
            emptyList()
        }

        val vidCapture: VideoCapture<Recorder>? = if (bindVideoCapture && supportedVideoQualities.isNotEmpty()) {
            val preferredOrder = when (videoQuality) {
                VideoQualityPreset.HD_720P -> listOf(Quality.HD, Quality.SD, Quality.FHD, Quality.LOWEST)
                VideoQualityPreset.FHD_1080P -> listOf(Quality.FHD, Quality.HD, Quality.SD, Quality.LOWEST)
            }
            val orderedSupported = preferredOrder.filter { it in supportedVideoQualities }
                .ifEmpty { supportedVideoQualities }
            val qualitySelector = QualitySelector.fromOrderedList(
                orderedSupported,
                FallbackStrategy.lowerQualityOrHigherThan(Quality.LOWEST),
            )
            val recorder = Recorder.Builder()
                .setQualitySelector(qualitySelector)
                .build()
            VideoCapture.withOutput(recorder)
        } else {
            null
        }
        videoCapture = vidCapture
        val videoHardwareAvailable = !bindVideoCapture || vidCapture != null

        // Attach unified OpenGL ES SurfaceProcessor targeting Preview (and VideoCapture when active)
        activeFilterSpec = initialFilter
        activeFilterIntensity = initialIntensity
        surfaceProcessor?.release()
        val processor = VyboraSurfaceProcessor(enableRecordable = vidCapture != null).apply {
            updateFilter(
                filter = activeFilterSpec,
                intensity = activeFilterIntensity,
                lensEffect = activeLensEffect,
                lensStrength = activeLensStrength,
                compareOriginal = activeCompareOriginal,
            )
            updateAspectRatio(activeAspectMode.portraitWidthOverHeight)
        }
        surfaceProcessor = processor

        val effectTargets = if (vidCapture != null) {
            CameraEffect.PREVIEW or CameraEffect.VIDEO_CAPTURE
        } else {
            CameraEffect.PREVIEW
        }
        val gpuEffect = object : CameraEffect(
            effectTargets,
            processor.glExecutor,
            processor,
            { err -> Log.e(TAG, "CameraEffect GPU error", err) },
        ) {}

        val useCaseGroupBuilder = UseCaseGroup.Builder()
            .addUseCase(preview)
            .addUseCase(imgCapture)
            .addEffect(gpuEffect)
            .apply {
                if (vidCapture != null) addUseCase(vidCapture)
                previewView.viewPort?.let { setViewPort(it) }
            }

        try {
            val boundCamera = provider.bindToLifecycle(lifecycleOwner, selector, useCaseGroupBuilder.build())
            camera = boundCamera
            val info = boundCamera.cameraInfo
            val zoom = info.zoomState.value
            val exp = info.exposureState

            _state.update {
                it.copy(
                    isBound = true,
                    isFrontCamera = actualIsFront,
                    hasFlash = info.hasFlashUnit(),
                    flashMode = if (info.hasFlashUnit()) it.flashMode else ImageCapture.FLASH_MODE_OFF,
                    zoomRatio = zoom?.zoomRatio ?: 1f,
                    minZoomRatio = zoom?.minZoomRatio ?: 1f,
                    maxZoomRatio = zoom?.maxZoomRatio ?: 1f,
                    exposureIndex = exp.exposureCompensationIndex,
                    minExposureIndex = exp.exposureCompensationRange.lower,
                    maxExposureIndex = exp.exposureCompensationRange.upper,
                    isVideoSupported = videoHardwareAvailable,
                    errorMessage = null,
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed binding GPU effect use cases, falling back to direct preview", e)
            try {
                surfaceProcessor?.release()
                surfaceProcessor = null
                provider.unbindAll()
                val fallbackCamera = if (vidCapture != null) {
                    provider.bindToLifecycle(lifecycleOwner, selector, preview, imgCapture, vidCapture)
                } else {
                    provider.bindToLifecycle(lifecycleOwner, selector, preview, imgCapture)
                }
                camera = fallbackCamera
                val info = fallbackCamera.cameraInfo
                val zoom = info.zoomState.value
                val exp = info.exposureState
                _state.update {
                    it.copy(
                        isBound = true,
                        isFrontCamera = actualIsFront,
                        hasFlash = info.hasFlashUnit(),
                        zoomRatio = zoom?.zoomRatio ?: 1f,
                        minZoomRatio = zoom?.minZoomRatio ?: 1f,
                        maxZoomRatio = zoom?.maxZoomRatio ?: 1f,
                        exposureIndex = exp.exposureCompensationIndex,
                        minExposureIndex = exp.exposureCompensationRange.lower,
                        maxExposureIndex = exp.exposureCompensationRange.upper,
                        isVideoSupported = videoHardwareAvailable,
                        errorMessage = null,
                    )
                }
            } catch (fallbackErr: Exception) {
                Log.e(TAG, "Camera bind failed completely", fallbackErr)
                _state.update {
                    it.copy(
                        isBound = false,
                        errorMessage = "Could not open camera. Close other camera apps and retry.",
                    )
                }
            }
        }
    }

    /**
     * Checks hardware CamcorderProfile / EncoderProfiles before instantiating CameraX Recorder,
     * preventing CameraX CapabilitiesByQuality from logging "No supported EncoderProfiles" on
     * emulators or camera modules without hardware video encoder profiles.
     */
    @OptIn(ExperimentalCamera2Interop::class)
    private fun detectSupportedVideoQualities(
        provider: ProcessCameraProvider,
        selector: CameraSelector,
    ): List<Quality> {
        return runCatching {
            val cameraInfo = provider.getCameraInfo(selector)
            val cameraXQualities = runCatching { QualitySelector.getSupportedQualities(cameraInfo) }.getOrDefault(emptyList())
            if (cameraXQualities.isNotEmpty()) {
                return@runCatching cameraXQualities.distinct()
            }

            val cameraIdStr = Camera2CameraInfo.from(cameraInfo).cameraId
            val cameraIdInt = cameraIdStr.toIntOrNull()

            val checks = listOf(
                CamcorderProfile.QUALITY_1080P to Quality.FHD,
                CamcorderProfile.QUALITY_720P to Quality.HD,
                CamcorderProfile.QUALITY_480P to Quality.SD,
                CamcorderProfile.QUALITY_LOW to Quality.LOWEST,
            )

            val supported = mutableListOf<Quality>()
            for ((profileCode, quality) in checks) {
                val hasValidVideoProfile = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val profiles = runCatching { CamcorderProfile.getAll(cameraIdStr, profileCode) }.getOrNull()
                    profiles?.videoProfiles?.isNotEmpty() == true
                } else {
                    @Suppress("DEPRECATION")
                    if (cameraIdInt != null) {
                        CamcorderProfile.hasProfile(cameraIdInt, profileCode)
                    } else {
                        CamcorderProfile.hasProfile(profileCode)
                    }
                }
                if (hasValidVideoProfile) {
                    supported.add(quality)
                }
            }
            supported.distinct()
        }.getOrDefault(emptyList())
    }

    fun setVideoModeEnabled(enabled: Boolean, filter: FilterSpec, intensity: Float) {
        if (currentBindVideo == enabled && _state.value.isBound) return
        val owner = lastLifecycleOwner ?: return
        val pv = lastPreviewView ?: return
        bindCamera(
            lifecycleOwner = owner,
            previewView = pv,
            isFront = _state.value.isFrontCamera,
            videoQuality = currentQualityPreset,
            bindVideoCapture = enabled,
            initialFilter = filter,
            initialIntensity = intensity,
        )
    }

    fun setFlashMode(mode: Int) {
        if (!_state.value.hasFlash && mode != ImageCapture.FLASH_MODE_OFF) {
            _state.update { it.copy(flashMode = ImageCapture.FLASH_MODE_OFF) }
            return
        }
        imageCapture?.flashMode = mode
        _state.update { it.copy(flashMode = mode) }
    }

    fun updateLiveFilter(
        filter: FilterSpec,
        intensity: Float,
        lensEffect: LensEffect = LensEffect.NONE,
        lensStrength: Float = 0.65f,
        compareOriginal: Boolean = false,
    ) {
        activeFilterSpec = filter
        activeFilterIntensity = intensity
        activeLensEffect = lensEffect
        activeLensStrength = lensStrength
        activeCompareOriginal = compareOriginal
        surfaceProcessor?.updateFilter(filter, intensity, lensEffect, lensStrength, compareOriginal)
    }

    fun setAspectMode(mode: CameraAspectMode) {
        activeAspectMode = mode
        surfaceProcessor?.updateAspectRatio(mode.portraitWidthOverHeight)
    }

    fun switchCamera(filter: FilterSpec, intensity: Float) {
        val owner = lastLifecycleOwner ?: return
        val pv = lastPreviewView ?: return
        bindCamera(
            lifecycleOwner = owner,
            previewView = pv,
            isFront = !_state.value.isFrontCamera,
            videoQuality = currentQualityPreset,
            initialFilter = filter,
            initialIntensity = intensity,
        )
    }

    fun cycleFlashMode() {
        if (!_state.value.hasFlash) return
        val next = when (_state.value.flashMode) {
            ImageCapture.FLASH_MODE_OFF -> ImageCapture.FLASH_MODE_ON
            ImageCapture.FLASH_MODE_ON -> ImageCapture.FLASH_MODE_AUTO
            else -> ImageCapture.FLASH_MODE_OFF
        }
        imageCapture?.flashMode = next
        _state.update { it.copy(flashMode = next) }
    }

    fun setZoomRatio(ratio: Float) {
        val current = _state.value
        val clamped = ratio.coerceIn(current.minZoomRatio, current.maxZoomRatio)
        camera?.cameraControl?.setZoomRatio(clamped)
        _state.update { it.copy(zoomRatio = clamped) }
    }

    fun setExposureIndex(index: Int) {
        val current = _state.value
        val clamped = index.coerceIn(current.minExposureIndex, current.maxExposureIndex)
        camera?.cameraControl?.setExposureCompensationIndex(clamped)
        _state.update { it.copy(exposureIndex = clamped) }
    }

    fun tapToFocus(previewView: PreviewView, x: Float, y: Float) {
        val cam = camera ?: return
        val point = previewView.meteringPointFactory.createPoint(x, y)
        val action = FocusMeteringAction.Builder(point, FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE)
            .setAutoCancelDuration(3, TimeUnit.SECONDS)
            .build()
        cam.cameraControl.startFocusAndMetering(action)
    }

    fun captureFilteredPhoto(
        filter: FilterSpec,
        intensity: Float,
        lensEffect: LensEffect = LensEffect.NONE,
        lensStrength: Float = 0.65f,
        mirrorFront: Boolean,
        keepOriginalBitmap: Boolean = false,
        dateStampEnabled: Boolean = false,
        aspectMode: CameraAspectMode = CameraAspectMode.FULL,
        onCaptured: (filtered: Bitmap, original: Bitmap?) -> Unit,
        onError: (String) -> Unit,
    ) {
        val capture = imageCapture
        if (capture == null) {
            onError("Camera is not ready yet.")
            return
        }
        if (!MediaStoreHelper.hasSufficientStorage(context)) {
            onError("Low storage space. Free up at least 20 MB to capture photos.")
            return
        }

        val isFront = _state.value.isFrontCamera
        capture.takePicture(
            mainExecutor,
            object : ImageCapture.OnImageCapturedCallback() {
                override fun onCaptureSuccess(image: ImageProxy) {
                    scope.launch {
                        try {
                            val rawBitmap = withContext(Dispatchers.Default) {
                                val oriented = imageProxyToBitmap(image, isFront && mirrorFront)
                                oriented?.let { cropToAspectMode(it, aspectMode) }
                            }
                            image.close()
                            if (rawBitmap == null) {
                                onError("Failed to decode captured sensor frame.")
                                return@launch
                            }
                            val resolvedDateStamp = when {
                                !dateStampEnabled -> DateStampStyle.NONE
                                filter.shader.scanlines > 0.1f -> DateStampStyle.VHS_RED
                                else -> DateStampStyle.RETRO_ORANGE
                            }
                            val rendered = OffscreenPhotoRenderer.renderPhoto(
                                source = rawBitmap,
                                editState = PhotoEditState(
                                    filterId = filter.id,
                                    filterIntensity = intensity,
                                    lensEffect = lensEffect,
                                    lensStrength = lensStrength,
                                    dateStampStyle = resolvedDateStamp,
                                ),
                                includeExportDecorations = true,
                            )
                            val originalOut = if (keepOriginalBitmap && rendered !== rawBitmap) {
                                rawBitmap
                            } else {
                                if (rendered !== rawBitmap) rawBitmap.recycle()
                                null
                            }
                            onCaptured(rendered, originalOut)
                        } catch (e: Exception) {
                            runCatching { image.close() }
                            Log.e(TAG, "Filtered photo processing error", e)
                            onError(e.localizedMessage ?: "Failed to process captured photo.")
                        }
                    }
                }

                override fun onError(exception: ImageCaptureException) {
                    Log.e(TAG, "ImageCapture failed", exception)
                    onError(exception.localizedMessage ?: "Photo capture failed.")
                }
            },
        )
    }

    private fun cropToAspectMode(source: Bitmap, aspectMode: CameraAspectMode): Bitmap {
        val targetRatio = aspectMode.portraitWidthOverHeight ?: return source
        val srcW = source.width
        val srcH = source.height
        if (srcW <= 0 || srcH <= 0) return source
        val currentRatio = srcW.toFloat() / srcH.toFloat()
        if (kotlin.math.abs(currentRatio - targetRatio) < 0.02f) return source

        val cropW: Int
        val cropH: Int
        if (currentRatio > targetRatio) {
            cropH = srcH
            cropW = (srcH * targetRatio).toInt().coerceIn(1, srcW)
        } else {
            cropW = srcW
            cropH = (srcW / targetRatio).toInt().coerceIn(1, srcH)
        }
        val x = ((srcW - cropW) / 2).coerceAtLeast(0)
        val y = ((srcH - cropH) / 2).coerceAtLeast(0)
        val cropped = Bitmap.createBitmap(source, x, y, cropW, cropH)
        if (cropped !== source) source.recycle()
        return cropped
    }

    private fun imageProxyToBitmap(image: ImageProxy, flipHorizontal: Boolean): Bitmap? {
        val buffer = image.planes.firstOrNull()?.buffer ?: return null
        val bytes = ByteArray(buffer.remaining())
        buffer.get(bytes)
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
        val rotation = image.imageInfo.rotationDegrees
        if (rotation == 0 && !flipHorizontal) return decoded
        val matrix = Matrix().apply {
            if (rotation != 0) postRotate(rotation.toFloat())
            if (flipHorizontal) postScale(-1f, 1f)
        }
        val oriented = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
        if (oriented !== decoded) decoded.recycle()
        return oriented
    }

    fun startVideoRecording(
        onVideoSaved: (Uri, String) -> Unit,
        onError: (String) -> Unit,
    ) {
        val vc = videoCapture
        if (vc == null) {
            onError(
                if (!_state.value.isVideoSupported) {
                    "Video recording is unavailable because this camera does not report supported video encoder profiles."
                } else {
                    "Video pipeline is not ready yet."
                },
            )
            return
        }
        if (!MediaStoreHelper.hasSufficientStorage(context)) {
            onError("Low storage space. Free up at least 20 MB before recording.")
            return
        }
        checkThermalStatus()

        val displayName = MediaStoreHelper.timestampName("VYBORA_VID", "mp4")
        val contentValues = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/VYBORA")
            }
        }
        val outputOptions = MediaStoreOutputOptions.Builder(
            context.contentResolver,
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
        ).setContentValues(contentValues).build()

        val hasAudioPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED

        var pending = vc.output.prepareRecording(context, outputOptions)
        if (hasAudioPermission) {
            pending = pending.withAudioEnabled()
        }

        activeRecording = pending.start(mainExecutor) { event ->
            when (event) {
                is VideoRecordEvent.Start -> {
                    _state.update {
                        it.copy(
                            isRecording = true,
                            isRecordingPaused = false,
                            recordingDurationMs = 0L,
                            errorMessage = null,
                        )
                    }
                }
                is VideoRecordEvent.Pause -> {
                    _state.update { it.copy(isRecordingPaused = true) }
                }
                is VideoRecordEvent.Resume -> {
                    _state.update { it.copy(isRecordingPaused = false) }
                }
                is VideoRecordEvent.Status -> {
                    val ms = event.recordingStats.recordedDurationNanos / 1_000_000L
                    _state.update { it.copy(recordingDurationMs = ms) }
                }
                is VideoRecordEvent.Finalize -> {
                    activeRecording = null
                    _state.update {
                        it.copy(
                            isRecording = false,
                            isRecordingPaused = false,
                            recordingDurationMs = 0L,
                        )
                    }
                    if (!event.hasError()) {
                        val savedUri = event.outputResults.outputUri
                        if (savedUri != Uri.EMPTY) {
                            onVideoSaved(savedUri, displayName)
                        } else {
                            onError("Video finalized with an empty output URI.")
                        }
                    } else {
                        Log.e(TAG, "Video recording finalize error: ${event.error}", event.cause)
                        onError("Recording stopped with error (${event.error}).")
                    }
                }
            }
        }
    }

    fun togglePauseResumeRecording() {
        val rec = activeRecording ?: return
        if (_state.value.isRecordingPaused) {
            rec.resume()
        } else {
            rec.pause()
        }
    }

    fun stopRecordingIfActive() {
        activeRecording?.let { rec ->
            runCatching { rec.stop() }
        }
        activeRecording = null
        _state.update { it.copy(isRecording = false, isRecordingPaused = false, recordingDurationMs = 0L) }
    }

    private fun checkThermalStatus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            val thermal = pm?.currentThermalStatus ?: PowerManager.THERMAL_STATUS_NONE
            val warning = if (thermal >= PowerManager.THERMAL_STATUS_SEVERE) {
                "Device temperature is elevated. Consider switching to 720p or lighter filters."
            } else {
                null
            }
            _state.update { it.copy(thermalWarning = warning) }
        }
    }

    fun release() {
        stopRecordingIfActive()
        cameraProvider?.unbindAll()
        camera = null
        imageCapture = null
        videoCapture = null
        surfaceProcessor?.release()
        surfaceProcessor = null
        _state.update { it.copy(isBound = false) }
    }
}
