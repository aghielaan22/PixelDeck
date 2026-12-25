package com.example.ui.voxel

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.ai.FirebaseAiService
import com.example.data.local.StudioRepository
import com.example.data.local.VoxelSceneEntity
import com.example.data.model.VOXEL_STARTER_SAMPLES
import com.example.data.model.VoxelAspectRatio
import com.example.data.model.VoxelStarterSample
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max

private const val TAG = "VoxelViewModel"

data class VoxelUiState(
    val promptInput: String = VOXEL_STARTER_SAMPLES.first().prompt,
    val selectedAspectRatio: VoxelAspectRatio = VoxelAspectRatio.SQUARE,
    val selectedStarterId: String? = VOXEL_STARTER_SAMPLES.first().id,
    val referenceBitmap: Bitmap? = null,
    val referenceSourceLabel: String = "Starter: ${VOXEL_STARTER_SAMPLES.first().title}",
    val isGeneratingImage: Boolean = false,
    val isSynthesizingScene: Boolean = false,
    val streamedChars: Int = 0,
    val generatedHtml: String? = null,
    val sceneTitle: String = VOXEL_STARTER_SAMPLES.first().title,
    val autoRotate: Boolean = true,
    val isExpandedPreview: Boolean = false,
    val showCodeSheet: Boolean = false,
    val errorMessage: String? = null,
    val statusMessage: String? = null,
    val webViewError: String? = null,
    val cameraResetNonce: Int = 0
)

class VoxelViewModel(
    private val appContext: Context,
    private val aiService: FirebaseAiService,
    private val repository: StudioRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(VoxelUiState())
    val uiState: StateFlow<VoxelUiState> = _uiState.asStateFlow()

    init {
        selectStarterSample(VOXEL_STARTER_SAMPLES.first())
    }

    fun onPromptChange(value: String) {
        _uiState.update { it.copy(promptInput = value, errorMessage = null) }
    }

    fun onAspectRatioSelected(ratio: VoxelAspectRatio) {
        _uiState.update { it.copy(selectedAspectRatio = ratio) }
    }

    fun selectStarterSample(sample: VoxelStarterSample) {
        viewModelScope.launch {
            val bmp = withContext(Dispatchers.IO) {
                BitmapFactory.decodeResource(appContext.resources, sample.drawableRes)
            }
            if (bmp != null) {
                _uiState.update {
                    it.copy(
                        promptInput = sample.prompt,
                        selectedAspectRatio = sample.aspectRatio,
                        selectedStarterId = sample.id,
                        referenceBitmap = bmp,
                        referenceSourceLabel = "Starter: ${sample.title}",
                        sceneTitle = sample.title,
                        errorMessage = null
                    )
                }
            }
        }
    }

    fun applySamplePrompt(prompt: String) {
        _uiState.update {
            it.copy(
                promptInput = prompt,
                selectedStarterId = null,
                errorMessage = null
            )
        }
    }

    fun onPhotoPicked(uri: Uri) {
        viewModelScope.launch {
            try {
                val decoded = withContext(Dispatchers.IO) {
                    appContext.contentResolver.openInputStream(uri)?.use { stream ->
                        val raw = BitmapFactory.decodeStream(stream) ?: return@use null
                        scaleBitmap(raw, 1024)
                    }
                } ?: error("Could not decode the selected photo.")
                _uiState.update {
                    it.copy(
                        referenceBitmap = decoded,
                        selectedStarterId = null,
                        referenceSourceLabel = "Uploaded photo",
                        sceneTitle = "Custom Photo Voxel",
                        errorMessage = null,
                        statusMessage = "Photo loaded — tap Build 3D Voxel Scene!"
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed loading picked photo", e)
                _uiState.update {
                    it.copy(errorMessage = e.localizedMessage ?: "Failed to load selected photo.")
                }
            }
        }
    }

    fun generateReferenceImage() {
        val prompt = _uiState.value.promptInput.trim()
        if (prompt.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Enter a scene prompt first.") }
            return
        }
        val ratio = _uiState.value.selectedAspectRatio
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isGeneratingImage = true,
                    errorMessage = null,
                    statusMessage = null
                )
            }
            try {
                val bmp = aiService.generateVoxelReferenceImage(prompt, ratio)
                val shortTitle = prompt.split(" ").take(4).joinToString(" ").replaceFirstChar { it.uppercase() }
                _uiState.update {
                    it.copy(
                        referenceBitmap = bmp,
                        selectedStarterId = null,
                        referenceSourceLabel = "AI Reference (${ratio.label})",
                        sceneTitle = shortTitle,
                        isGeneratingImage = false,
                        statusMessage = "Reference image generated — ready to voxelize!"
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Reference image generation timed out", e)
                _uiState.update {
                    it.copy(
                        isGeneratingImage = false,
                        errorMessage = "Reference image generation timed out after 60s. You can retry or pick a starter image/photo."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Reference image generation failed", e)
                _uiState.update {
                    it.copy(
                        isGeneratingImage = false,
                        errorMessage = e.localizedMessage ?: "Image generation failed."
                    )
                }
            }
        }
    }

    fun buildVoxelScene() {
        val state = _uiState.value
        val bitmap = state.referenceBitmap
        if (bitmap == null) {
            _uiState.update { it.copy(errorMessage = "Choose a starter art image, upload a photo, or generate a reference first.") }
            return
        }
        val prompt = state.promptInput.trim().ifEmpty { "Interactive voxel miniature diorama" }
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSynthesizingScene = true,
                    streamedChars = 0,
                    errorMessage = null,
                    webViewError = null,
                    statusMessage = null
                )
            }
            try {
                val html = aiService.generateVoxelSceneHtml(
                    referenceBitmap = bitmap,
                    prompt = prompt,
                    aspectRatioLabel = state.selectedAspectRatio.label,
                    onCharCount = { count ->
                        _uiState.update { it.copy(streamedChars = count) }
                    }
                )
                _uiState.update {
                    it.copy(
                        generatedHtml = html,
                        isSynthesizingScene = false,
                        autoRotate = true,
                        statusMessage = "3D voxel scene live! Drag to orbit & pinch to zoom."
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Voxel scene synthesis timed out", e)
                _uiState.update {
                    it.copy(
                        isSynthesizingScene = false,
                        errorMessage = "3D voxel scene synthesis timed out. Please try again."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Voxel scene synthesis failed", e)
                _uiState.update {
                    it.copy(
                        isSynthesizingScene = false,
                        errorMessage = e.localizedMessage ?: "Failed to synthesize voxel scene."
                    )
                }
            }
        }
    }

    fun toggleAutoRotate() {
        _uiState.update { it.copy(autoRotate = !it.autoRotate) }
    }

    fun triggerCameraReset() {
        _uiState.update { it.copy(cameraResetNonce = it.cameraResetNonce + 1) }
    }

    fun toggleExpandedPreview() {
        _uiState.update { it.copy(isExpandedPreview = !it.isExpandedPreview) }
    }

    fun setCodeSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(showCodeSheet = visible) }
    }

    fun onWebViewError(message: String?) {
        _uiState.update { it.copy(webViewError = message) }
    }

    fun saveCurrentScene() {
        val s = _uiState.value
        val html = s.generatedHtml ?: return
        viewModelScope.launch {
            runCatching {
                repository.saveVoxelScene(
                    title = s.sceneTitle.ifBlank { "Voxel Diorama" },
                    prompt = s.promptInput,
                    aspectRatio = s.selectedAspectRatio.label,
                    referenceBitmap = s.referenceBitmap,
                    voxelHtml = html
                )
            }.onSuccess {
                _uiState.update { it.copy(statusMessage = "Saved \"${s.sceneTitle}\" to local vault") }
            }.onFailure { e ->
                Log.e(TAG, "Failed saving voxel scene", e)
                _uiState.update { it.copy(errorMessage = e.localizedMessage ?: "Could not save voxel scene.") }
            }
        }
    }

    fun loadSavedScene(entity: VoxelSceneEntity) {
        viewModelScope.launch {
            val bmp = repository.loadVoxelBitmap(entity.referenceImagePath)
            val ratio = VoxelAspectRatio.entries.firstOrNull { it.label == entity.aspectRatio }
                ?: VoxelAspectRatio.SQUARE
            _uiState.update {
                it.copy(
                    promptInput = entity.prompt,
                    selectedAspectRatio = ratio,
                    selectedStarterId = null,
                    referenceBitmap = bmp ?: it.referenceBitmap,
                    referenceSourceLabel = "Saved: ${entity.title}",
                    sceneTitle = entity.title,
                    generatedHtml = entity.voxelHtml,
                    autoRotate = true,
                    errorMessage = null,
                    webViewError = null,
                    statusMessage = "Loaded voxel scene \"${entity.title}\""
                )
            }
        }
    }

    fun consumeMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun dismissError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    private fun scaleBitmap(src: Bitmap, maxDim: Int): Bitmap {
        val largest = max(src.width, src.height)
        if (largest <= maxDim) return src
        val scale = maxDim.toFloat() / largest.toFloat()
        return Bitmap.createScaledBitmap(
            src,
            (src.width * scale).toInt().coerceAtLeast(1),
            (src.height * scale).toInt().coerceAtLeast(1),
            true
        )
    }

    companion object {
        fun provideFactory(
            appContext: Context,
            aiService: FirebaseAiService,
            repository: StudioRepository
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { VoxelViewModel(appContext.applicationContext, aiService, repository) }
        }
    }
}
