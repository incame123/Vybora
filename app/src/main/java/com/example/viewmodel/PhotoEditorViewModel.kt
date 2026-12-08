package com.example.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.local.UserPreferencesRepository
import com.example.data.local.VyboraRepository
import com.example.data.model.AdjustmentParams
import com.example.data.model.CreationType
import com.example.data.model.CropAspectPreset
import com.example.data.model.DateStampStyle
import com.example.data.model.FilterCatalog
import com.example.data.model.HslBand
import com.example.data.model.HslShift
import com.example.data.model.LensEffect
import com.example.data.model.PhotoEditState
import com.example.data.model.PhotoFrameStyle
import com.example.data.model.StickerOverlayItem
import com.example.data.model.TextOverlayItem
import com.example.gpu.OffscreenPhotoRenderer
import com.example.media.MediaStoreHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PhotoEditorUiState(
    val sourceUri: Uri? = null,
    val previewBitmap: Bitmap? = null,
    val editState: PhotoEditState = PhotoEditState(),
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val isComparingOriginal: Boolean = false,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val savedUri: Uri? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
)

class PhotoEditorViewModel(
    private val appContext: Context,
    private val preferencesRepo: UserPreferencesRepository,
    private val repository: VyboraRepository,
) : ViewModel() {

    private var workingSourceBitmap: Bitmap? = null
    private var fullResSourceUri: Uri? = null
    private val undoStack = ArrayDeque<PhotoEditState>()
    private val redoStack = ArrayDeque<PhotoEditState>()
    private var renderJob: Job? = null
    private var overlayIdCounter = 1L

    private val _uiState = MutableStateFlow(PhotoEditorUiState())
    val uiState: StateFlow<PhotoEditorUiState> = _uiState.asStateFlow()

    fun loadImage(uri: Uri, initialFilterId: String? = null, initialLensId: String? = null) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    errorMessage = null,
                    statusMessage = null,
                    savedUri = null,
                )
            }
            val result = MediaStoreHelper.loadOrientedBitmap(appContext, uri, maxDimension = 1280)
            result.onSuccess { bmp ->
                workingSourceBitmap = bmp
                fullResSourceUri = uri
                undoStack.clear()
                redoStack.clear()
                val startFilter = initialFilterId?.let { FilterCatalog.byId(it) }
                val startLens = initialLensId?.let { LensEffect.byId(it) } ?: LensEffect.NONE
                val initialEdit = PhotoEditState(
                    filterId = if (startFilter != null && startFilter.id != "original") startFilter.id else "original",
                    filterIntensity = if (startFilter != null && startFilter.id != "original") startFilter.defaultIntensity else 0f,
                    lensEffect = startLens,
                    lensStrength = startLens.defaultStrength,
                )
                _uiState.update {
                    it.copy(
                        sourceUri = uri,
                        editState = initialEdit,
                        canUndo = false,
                        canRedo = false,
                        isLoading = false,
                    )
                }
                schedulePreviewRender()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = err.localizedMessage ?: "Unsupported or unreadable photo.",
                    )
                }
            }
        }
    }

    fun loadBitmapDirectly(bitmap: Bitmap, initialFilterId: String = "original") {
        workingSourceBitmap = bitmap.copy(Bitmap.Config.ARGB_8888, false)
        fullResSourceUri = null
        undoStack.clear()
        redoStack.clear()
        val filter = FilterCatalog.byId(initialFilterId)
        _uiState.value = PhotoEditorUiState(
            editState = PhotoEditState(
                filterId = filter.id,
                filterIntensity = filter.defaultIntensity,
            ),
        )
        schedulePreviewRender()
    }

    private fun commitEdit(transform: (PhotoEditState) -> PhotoEditState) {
        val prev = _uiState.value.editState
        val next = transform(prev)
        if (next == prev) return
        if (undoStack.size >= 40) undoStack.removeFirst()
        undoStack.addLast(prev)
        redoStack.clear()
        _uiState.update {
            it.copy(
                editState = next,
                canUndo = undoStack.isNotEmpty(),
                canRedo = false,
                savedUri = null,
            )
        }
        schedulePreviewRender()
    }

    fun snapshotBeforeSliderDrag() {
        val current = _uiState.value.editState
        if (undoStack.lastOrNull() != current) {
            if (undoStack.size >= 40) undoStack.removeFirst()
            undoStack.addLast(current)
            redoStack.clear()
            _uiState.update { it.copy(canUndo = true, canRedo = false) }
        }
    }

    // Filters & Lens Effects
    fun selectFilter(filterId: String) {
        val spec = FilterCatalog.byId(filterId)
        commitEdit {
            it.copy(
                filterId = spec.id,
                filterIntensity = if (spec.id == "original") 0f else spec.defaultIntensity,
            )
        }
        viewModelScope.launch { preferencesRepo.recordRecentFilter(spec.id) }
    }

    fun updateFilterIntensity(intensity: Float) {
        _uiState.update { it.copy(editState = it.editState.copy(filterIntensity = intensity.coerceIn(0f, 1f))) }
        schedulePreviewRender(debounceMs = 24L)
    }

    fun selectLensEffect(lens: LensEffect) {
        commitEdit {
            it.copy(
                lensEffect = lens,
                lensStrength = if (lens == LensEffect.NONE) 0f else lens.defaultStrength,
            )
        }
    }

    fun updateLensStrength(strength: Float) {
        _uiState.update { it.copy(editState = it.editState.copy(lensStrength = strength.coerceIn(0f, 1f))) }
        schedulePreviewRender(debounceMs = 24L)
    }

    // Light, Color, Detail, Film FX, HSL
    fun updateAdjustments(adjustments: AdjustmentParams, recordHistory: Boolean = false) {
        if (recordHistory) {
            commitEdit { it.copy(adjustments = adjustments) }
        } else {
            _uiState.update { it.copy(editState = it.editState.copy(adjustments = adjustments)) }
            schedulePreviewRender(debounceMs = 24L)
        }
    }

    fun updateHslBand(band: HslBand, shift: HslShift) {
        _uiState.update { state ->
            val updatedMap = state.editState.adjustments.hslShifts.toMutableMap().apply {
                if (shift.isNeutral) remove(band) else put(band, shift)
            }
            state.copy(
                editState = state.editState.copy(
                    adjustments = state.editState.adjustments.copy(hslShifts = updatedMap),
                ),
            )
        }
        schedulePreviewRender(debounceMs = 24L)
    }

    // Basic Geometry
    fun rotate90() = commitEdit { it.copy(rotationDegrees = (it.rotationDegrees + 90) % 360) }

    fun updateStraighten(degrees: Float) {
        _uiState.update {
            it.copy(editState = it.editState.copy(straightenDegrees = degrees.coerceIn(-45f, 45f)))
        }
        schedulePreviewRender(debounceMs = 30L)
    }

    fun toggleFlipHorizontal() = commitEdit { it.copy(flipHorizontal = !it.flipHorizontal) }

    fun toggleFlipVertical() = commitEdit { it.copy(flipVertical = !it.flipVertical) }

    fun selectCropPreset(preset: CropAspectPreset) = commitEdit { it.copy(cropPreset = preset) }

    // Design: Frames, Borders, Date Stamps, Text, Stickers
    fun selectFrameStyle(style: PhotoFrameStyle) = commitEdit { it.copy(frameStyle = style) }

    fun updateBorderWidth(fraction: Float) {
        _uiState.update { it.copy(editState = it.editState.copy(borderWidthFraction = fraction.coerceIn(0.02f, 0.12f))) }
        schedulePreviewRender(debounceMs = 30L)
    }

    fun updateBorderColor(colorArgb: Long) = commitEdit { it.copy(borderColorArgb = colorArgb) }

    fun selectDateStamp(style: DateStampStyle) = commitEdit { it.copy(dateStampStyle = style) }

    fun addTextOverlay(text: String, colorArgb: Long = 0xFFFFFFFF, isMonospace: Boolean = false) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        commitEdit {
            val offsetY = (0.78f - (it.textOverlays.size % 3) * 0.14f).coerceIn(0.18f, 0.88f)
            it.copy(
                textOverlays = it.textOverlays + TextOverlayItem(
                    id = overlayIdCounter++,
                    text = clean,
                    colorArgb = colorArgb,
                    yFraction = offsetY,
                    isMonospace = isMonospace,
                ),
            )
        }
    }

    fun updateTextOverlay(id: Long, transform: (TextOverlayItem) -> TextOverlayItem) {
        _uiState.update { state ->
            state.copy(
                editState = state.editState.copy(
                    textOverlays = state.editState.textOverlays.map { if (it.id == id) transform(it) else it },
                ),
            )
        }
        schedulePreviewRender(debounceMs = 24L)
    }

    fun removeTextOverlay(id: Long) = commitEdit {
        it.copy(textOverlays = it.textOverlays.filterNot { item -> item.id == id })
    }

    fun addStickerOverlay(symbol: String, label: String, colorArgb: Long = 0xFFFFFFFF) {
        commitEdit {
            val idx = it.stickerOverlays.size
            val x = (0.5f + ((idx % 3) - 1) * 0.22f).coerceIn(0.18f, 0.82f)
            val y = (0.28f + ((idx / 3) % 3) * 0.20f).coerceIn(0.18f, 0.80f)
            it.copy(
                stickerOverlays = it.stickerOverlays + StickerOverlayItem(
                    id = overlayIdCounter++,
                    symbol = symbol,
                    label = label,
                    colorArgb = colorArgb,
                    xFraction = x,
                    yFraction = y,
                ),
            )
        }
    }

    fun updateStickerOverlay(id: Long, transform: (StickerOverlayItem) -> StickerOverlayItem) {
        _uiState.update { state ->
            state.copy(
                editState = state.editState.copy(
                    stickerOverlays = state.editState.stickerOverlays.map { if (it.id == id) transform(it) else it },
                ),
            )
        }
        schedulePreviewRender(debounceMs = 24L)
    }

    fun removeStickerOverlay(id: Long) = commitEdit {
        it.copy(stickerOverlays = it.stickerOverlays.filterNot { item -> item.id == id })
    }

    fun resetAdjustments() = commitEdit { it.copy(adjustments = AdjustmentParams()) }

    fun resetAll() = commitEdit { PhotoEditState() }

    fun undo() {
        if (undoStack.isEmpty()) return
        val current = _uiState.value.editState
        val previous = undoStack.removeLast()
        redoStack.addLast(current)
        _uiState.update {
            it.copy(
                editState = previous,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
            )
        }
        schedulePreviewRender()
    }

    fun redo() {
        if (redoStack.isEmpty()) return
        val current = _uiState.value.editState
        val next = redoStack.removeLast()
        undoStack.addLast(current)
        _uiState.update {
            it.copy(
                editState = next,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
            )
        }
        schedulePreviewRender()
    }

    fun setCompareOriginal(comparing: Boolean) {
        _uiState.update { it.copy(isComparingOriginal = comparing) }
        schedulePreviewRender()
    }

    private fun schedulePreviewRender(debounceMs: Long = 0L) {
        val src = workingSourceBitmap ?: return
        renderJob?.cancel()
        renderJob = viewModelScope.launch {
            if (debounceMs > 0L) delay(debounceMs)
            try {
                val state = _uiState.value
                val rendered = OffscreenPhotoRenderer.renderPhoto(
                    source = src,
                    editState = state.editState,
                    compareOriginal = state.isComparingOriginal,
                    includeExportDecorations = true,
                )
                _uiState.update { it.copy(previewBitmap = rendered) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = e.localizedMessage ?: "Preview render failed.") }
            }
        }
    }

    fun exportNewCopy(onExported: (Uri) -> Unit = {}) {
        if (_uiState.value.isSaving) return
        viewModelScope.launch {
            val state = _uiState.value
            val fallbackSrc = workingSourceBitmap
            if (fallbackSrc == null && fullResSourceUri == null) {
                _uiState.update { it.copy(errorMessage = "Select a photo before saving.") }
                return@launch
            }
            _uiState.update { it.copy(isSaving = true, errorMessage = null, statusMessage = null) }
            try {
                val highResBitmap = fullResSourceUri?.let { uri ->
                    MediaStoreHelper.loadOrientedBitmap(appContext, uri, maxDimension = 2560).getOrNull()
                } ?: fallbackSrc!!

                val rendered = OffscreenPhotoRenderer.renderPhoto(
                    source = highResBitmap,
                    editState = state.editState,
                    compareOriginal = false,
                    includeExportDecorations = true,
                )
                val jpegQuality = preferencesRepo.preferencesFlow.first().photoJpegQuality
                val savedResult = MediaStoreHelper.saveBitmapToGallery(
                    context = appContext,
                    bitmap = rendered,
                    prefix = "VYBORA_EDIT",
                    jpegQuality = jpegQuality,
                )
                if (rendered !== highResBitmap) rendered.recycle()
                if (highResBitmap !== fallbackSrc) highResBitmap.recycle()

                savedResult.onSuccess { saved ->
                    val filter = FilterCatalog.byId(state.editState.filterId)
                    repository.recordCreation(
                        uri = saved.uri,
                        displayName = saved.displayName,
                        type = CreationType.EDITED,
                        filterName = filter.name,
                    )
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            savedUri = saved.uri,
                            statusMessage = "Saved edited copy to Pictures/VYBORA/${saved.displayName}",
                        )
                    }
                    onExported(saved.uri)
                }.onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            errorMessage = err.localizedMessage ?: "Failed to save edited photo.",
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        errorMessage = e.localizedMessage ?: "Export failed.",
                    )
                }
            }
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(statusMessage = null, errorMessage = null) }
    }

    companion object {
        fun factory(context: Context, container: VyboraAppContainer): ViewModelProvider.Factory =
            viewModelFactory {
                initializer {
                    PhotoEditorViewModel(
                        appContext = context.applicationContext,
                        preferencesRepo = container.preferencesRepository,
                        repository = container.vyboraRepository,
                    )
                }
            }
    }
}
