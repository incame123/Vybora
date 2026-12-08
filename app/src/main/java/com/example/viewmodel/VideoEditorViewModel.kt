package com.example.viewmodel

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.example.data.local.VyboraRepository
import com.example.data.model.CreationType
import com.example.data.model.FilterCatalog
import com.example.data.model.FilterSpec
import com.example.data.model.VideoQualityPreset
import com.example.gpu.VyboraMedia3GlEffect
import com.example.media.MediaStoreHelper
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

data class VideoEditorUiState(
    val sourceUri: Uri? = null,
    val selectedFilter: FilterSpec = FilterCatalog.byId("original"),
    val intensity: Float = 0.85f,
    val exportQuality: VideoQualityPreset = VideoQualityPreset.FHD_1080P,
    val isExporting: Boolean = false,
    val exportProgress: Float = 0f,
    val exportedUri: Uri? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
)

@OptIn(UnstableApi::class)
class VideoEditorViewModel(
    private val appContext: Context,
    private val repository: VyboraRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(VideoEditorUiState())
    val uiState: StateFlow<VideoEditorUiState> = _uiState.asStateFlow()

    private var activeTransformer: Transformer? = null
    private var progressJob: Job? = null
    private var tempOutputFile: File? = null

    fun setSourceVideo(uri: Uri) {
        cancelExport()
        _uiState.update {
            it.copy(
                sourceUri = uri,
                exportedUri = null,
                statusMessage = null,
                errorMessage = null,
            )
        }
    }

    fun selectFilter(filter: FilterSpec) {
        _uiState.update {
            it.copy(
                selectedFilter = filter,
                intensity = if (filter.id == "original") 0f else filter.defaultIntensity,
                exportedUri = null,
            )
        }
    }

    fun updateIntensity(value: Float) {
        _uiState.update { it.copy(intensity = value.coerceIn(0f, 1f)) }
    }

    fun selectExportQuality(preset: VideoQualityPreset) {
        _uiState.update { it.copy(exportQuality = preset) }
    }

    fun startExport(onExportSuccess: (Uri) -> Unit = {}) {
        val state = _uiState.value
        val uri = state.sourceUri ?: run {
            _uiState.update { it.copy(errorMessage = "Import a video clip before exporting.") }
            return
        }
        if (!MediaStoreHelper.hasSufficientStorage(appContext)) {
            _uiState.update { it.copy(errorMessage = "Low storage space. Free up space before exporting video.") }
            return
        }

        cancelExport()
        val outFile = File(appContext.cacheDir, "vybora_export_${System.currentTimeMillis()}.mp4")
        tempOutputFile = outFile

        val videoEffects = buildList<Effect> {
            val targetHeight = when (state.exportQuality) {
                VideoQualityPreset.HD_720P -> 720
                VideoQualityPreset.FHD_1080P -> 1080
            }
            add(Presentation.createForHeight(targetHeight))
            if (state.selectedFilter.id != "original" && state.intensity > 0.01f) {
                add(VyboraMedia3GlEffect(state.selectedFilter, state.intensity))
            }
        }

        val editedMediaItem = EditedMediaItem.Builder(MediaItem.fromUri(uri))
            .setEffects(Effects(emptyList(), videoEffects))
            .build()

        val transformer = Transformer.Builder(appContext)
            .addListener(
                object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                        progressJob?.cancel()
                        activeTransformer = null
                        viewModelScope.launch {
                            val saveResult = MediaStoreHelper.saveVideoFileToGallery(
                                context = appContext,
                                sourceFile = outFile,
                                prefix = "VYBORA_FX",
                            )
                            runCatching { outFile.delete() }
                            tempOutputFile = null
                            saveResult.onSuccess { saved ->
                                repository.recordCreation(
                                    uri = saved.uri,
                                    displayName = saved.displayName,
                                    type = CreationType.VIDEO,
                                    filterName = state.selectedFilter.name,
                                    notes = "Exported ${state.exportQuality.label}",
                                )
                                _uiState.update {
                                    it.copy(
                                        isExporting = false,
                                        exportProgress = 1f,
                                        exportedUri = saved.uri,
                                        statusMessage = "Exported filtered video to Movies/VYBORA/${saved.displayName}",
                                    )
                                }
                                onExportSuccess(saved.uri)
                            }.onFailure { err ->
                                _uiState.update {
                                    it.copy(
                                        isExporting = false,
                                        errorMessage = err.localizedMessage ?: "Failed to save exported video.",
                                    )
                                }
                            }
                        }
                    }

                    override fun onError(
                        composition: Composition,
                        exportResult: ExportResult,
                        exportException: ExportException,
                    ) {
                        progressJob?.cancel()
                        activeTransformer = null
                        runCatching { outFile.delete() }
                        tempOutputFile = null
                        _uiState.update {
                            it.copy(
                                isExporting = false,
                                exportProgress = 0f,
                                errorMessage = "Video export failed: ${exportException.localizedMessage ?: "codec/format unsupported"}",
                            )
                        }
                    }
                },
            )
            .build()

        activeTransformer = transformer
        _uiState.update {
            it.copy(
                isExporting = true,
                exportProgress = 0f,
                exportedUri = null,
                statusMessage = null,
                errorMessage = null,
            )
        }
        transformer.start(editedMediaItem, outFile.absolutePath)

        val holder = ProgressHolder()
        progressJob = viewModelScope.launch {
            while (isActive && activeTransformer != null) {
                val stateCode = transformer.getProgress(holder)
                if (stateCode == Transformer.PROGRESS_STATE_AVAILABLE) {
                    _uiState.update { it.copy(exportProgress = (holder.progress / 100f).coerceIn(0f, 1f)) }
                }
                delay(150L)
            }
        }
    }

    fun cancelExport() {
        progressJob?.cancel()
        progressJob = null
        activeTransformer?.cancel()
        activeTransformer = null
        tempOutputFile?.let { runCatching { it.delete() } }
        tempOutputFile = null
        _uiState.update { it.copy(isExporting = false, exportProgress = 0f) }
    }

    fun clearMessages() {
        _uiState.update { it.copy(statusMessage = null, errorMessage = null) }
    }

    override fun onCleared() {
        cancelExport()
        super.onCleared()
    }

    companion object {
        fun factory(context: Context, container: VyboraAppContainer): ViewModelProvider.Factory =
            viewModelFactory {
                initializer {
                    VideoEditorViewModel(
                        appContext = context.applicationContext,
                        repository = container.vyboraRepository,
                    )
                }
            }
    }
}
