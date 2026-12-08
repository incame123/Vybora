package com.example.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.AiAspectOption
import com.example.ai.AiImagePreset
import com.example.ai.AiStudioRepository
import com.example.ai.AiVisionInsightResult
import com.example.ai.AiVisionMode
import com.example.data.local.UserPreferencesRepository
import com.example.data.local.VyboraRepository
import com.example.data.model.CreationType
import com.example.media.MediaStoreHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "AiStudioViewModel"

enum class AiStudioTab(val label: String) {
    IMAGE_STUDIO("AI Image Studio"),
    VISION_INSIGHTS("Vision Insights"),
}

sealed interface AiTaskState {
    data object Idle : AiTaskState
    data class Loading(val label: String) : AiTaskState
    data class VisionSuccess(val result: AiVisionInsightResult) : AiTaskState
    data class ImageSuccess(val resultBitmap: Bitmap, val promptUsed: String) : AiTaskState
    data class Error(val message: String) : AiTaskState
}

data class AiStudioUiState(
    val activeTab: AiStudioTab = AiStudioTab.IMAGE_STUDIO,
    val selectedPhotoUri: Uri? = null,
    val selectedPhotoBitmap: Bitmap? = null,
    val selectedVisionMode: AiVisionMode = AiVisionMode.SUGGEST_FILTERS,
    val selectedPreset: AiImagePreset = AiImagePreset.CINEMA_TRANSFORM,
    val selectedAspect: AiAspectOption = AiAspectOption.SQUARE,
    val promptText: String = "",
    val hasConsentedForCurrentPhoto: Boolean = false,
    val showConsentDialog: Boolean = false,
    val taskState: AiTaskState = AiTaskState.Idle,
    val isSavingResult: Boolean = false,
    val savedMessage: String? = null,
    val isOnline: Boolean = true,
)

class AiStudioViewModel(
    private val appContext: Context,
    private val aiRepository: AiStudioRepository,
    private val preferencesRepo: UserPreferencesRepository,
    private val vyboraRepository: VyboraRepository,
) : ViewModel() {

    private var pendingConsentedAction: (() -> Unit)? = null

    private val _uiState = MutableStateFlow(
        AiStudioUiState(isOnline = aiRepository.isOnline()),
    )
    val uiState: StateFlow<AiStudioUiState> = _uiState.asStateFlow()

    fun refreshConnectivity() {
        _uiState.update { it.copy(isOnline = aiRepository.isOnline()) }
    }

    fun selectTab(tab: AiStudioTab) {
        _uiState.update { it.copy(activeTab = tab, savedMessage = null) }
    }

    fun selectVisionMode(mode: AiVisionMode) {
        _uiState.update { it.copy(selectedVisionMode = mode) }
    }

    fun selectImagePreset(preset: AiImagePreset) {
        _uiState.update { it.copy(selectedPreset = preset) }
    }

    fun selectAspect(aspect: AiAspectOption) {
        _uiState.update { it.copy(selectedAspect = aspect) }
    }

    fun updatePrompt(text: String) {
        _uiState.update { it.copy(promptText = text) }
    }

    fun loadSelectedPhoto(uri: Uri) {
        viewModelScope.launch {
            val res = MediaStoreHelper.loadOrientedBitmap(appContext, uri, maxDimension = 1280)
            res.onSuccess { bmp ->
                _uiState.update {
                    it.copy(
                        selectedPhotoUri = uri,
                        selectedPhotoBitmap = bmp,
                        hasConsentedForCurrentPhoto = false,
                        savedMessage = null,
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(taskState = AiTaskState.Error(err.localizedMessage ?: "Failed to load selected photo."))
                }
            }
        }
    }

    fun clearSelectedPhoto() {
        _uiState.update {
            it.copy(
                selectedPhotoUri = null,
                selectedPhotoBitmap = null,
                hasConsentedForCurrentPhoto = false,
            )
        }
    }

    fun requestRunVisionInsight() {
        val state = _uiState.value
        if (state.selectedPhotoBitmap == null && state.promptText.isBlank()) {
            _uiState.update {
                it.copy(taskState = AiTaskState.Error("Select a photo or enter a description first."))
            }
            return
        }
        runWithPhotoConsentIfNeeded { executeVisionInsight() }
    }

    fun requestRunImageGenerationOrEdit() {
        val state = _uiState.value
        val hasPhoto = state.selectedPhotoBitmap != null
        val effectivePrompt = if (state.promptText.isNotBlank()) {
            state.promptText.trim()
        } else if (hasPhoto) {
            state.selectedPreset.instruction
        } else {
            ""
        }
        if (effectivePrompt.isBlank()) {
            _uiState.update {
                it.copy(taskState = AiTaskState.Error("Enter a creative prompt or upload a photo to transform."))
            }
            return
        }
        runWithPhotoConsentIfNeeded { executeImageTransform(effectivePrompt) }
    }

    private fun runWithPhotoConsentIfNeeded(action: () -> Unit) {
        val state = _uiState.value
        if (state.selectedPhotoBitmap != null && !state.hasConsentedForCurrentPhoto) {
            pendingConsentedAction = action
            _uiState.update { it.copy(showConsentDialog = true) }
        } else {
            action()
        }
    }

    fun confirmConsentAndProceed() {
        _uiState.update { it.copy(showConsentDialog = false, hasConsentedForCurrentPhoto = true) }
        val action = pendingConsentedAction
        pendingConsentedAction = null
        action?.invoke()
    }

    fun dismissConsentDialog() {
        pendingConsentedAction = null
        _uiState.update { it.copy(showConsentDialog = false) }
    }

    private fun executeVisionInsight() {
        val state = _uiState.value
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isOnline = aiRepository.isOnline(),
                    savedMessage = null,
                    taskState = AiTaskState.Loading("Analyzing with Gemini AI..."),
                )
            }
            try {
                val insight = aiRepository.analyzePhoto(
                    sourceBitmap = state.selectedPhotoBitmap,
                    userNote = state.promptText,
                    mode = state.selectedVisionMode,
                )
                _uiState.update { it.copy(taskState = AiTaskState.VisionSuccess(insight)) }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Vision insight timed out", e)
                _uiState.update {
                    it.copy(taskState = AiTaskState.Error("AI request timed out. Please retry."))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Vision insight failed", e)
                _uiState.update {
                    it.copy(taskState = AiTaskState.Error(e.localizedMessage ?: "AI analysis failed."))
                }
            }
        }
    }

    private fun executeImageTransform(effectivePrompt: String) {
        val state = _uiState.value
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isOnline = aiRepository.isOnline(),
                    savedMessage = null,
                    taskState = AiTaskState.Loading("Synthesizing image with Gemini (may take 30–60s)..."),
                )
            }
            try {
                val bitmap = aiRepository.generateOrTransformImage(
                    sourceBitmap = state.selectedPhotoBitmap,
                    promptInstruction = effectivePrompt,
                    aspectOption = state.selectedAspect,
                )
                _uiState.update {
                    it.copy(taskState = AiTaskState.ImageSuccess(bitmap, effectivePrompt))
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI image generation timed out", e)
                _uiState.update {
                    it.copy(taskState = AiTaskState.Error("Image synthesis timed out after 60s. Please retry."))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI image generation failed", e)
                _uiState.update {
                    it.copy(taskState = AiTaskState.Error(e.localizedMessage ?: "AI image synthesis failed."))
                }
            }
        }
    }

    fun saveGeneratedImage(onSaved: (Uri) -> Unit = {}) {
        val success = _uiState.value.taskState as? AiTaskState.ImageSuccess ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isSavingResult = true, savedMessage = null) }
            val quality = preferencesRepo.preferencesFlow.first().photoJpegQuality
            val res = MediaStoreHelper.saveBitmapToGallery(
                context = appContext,
                bitmap = success.resultBitmap,
                prefix = "VYBORA_AI",
                jpegQuality = quality,
            )
            res.onSuccess { saved ->
                vyboraRepository.recordCreation(
                    uri = saved.uri,
                    displayName = saved.displayName,
                    type = CreationType.AI,
                    filterName = "AI Studio",
                    notes = success.promptUsed.take(120),
                )
                _uiState.update {
                    it.copy(
                        isSavingResult = false,
                        savedMessage = "Saved AI creation to Pictures/VYBORA/${saved.displayName}",
                    )
                }
                onSaved(saved.uri)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isSavingResult = false,
                        savedMessage = "Save failed: ${err.localizedMessage ?: "storage error"}",
                    )
                }
            }
        }
    }

    companion object {
        fun factory(context: Context, container: VyboraAppContainer): ViewModelProvider.Factory =
            viewModelFactory {
                initializer {
                    AiStudioViewModel(
                        appContext = context.applicationContext,
                        aiRepository = container.aiStudioRepository,
                        preferencesRepo = container.preferencesRepository,
                        vyboraRepository = container.vyboraRepository,
                    )
                }
            }
    }
}
