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
import com.example.data.model.VoxelBox
import com.example.data.model.VoxelLightingMood
import com.example.data.model.VoxelRenderMode
import com.example.data.model.VoxelStarterSample
import com.example.data.prefs.StudioSettings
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
    val mode: VoxelRenderMode = VoxelRenderMode.AI_DIORAMA,
    val promptInput: String = VOXEL_STARTER_SAMPLES.first().prompt,
    val useReferenceWithAi: Boolean = true,
    val selectedAspectRatio: VoxelAspectRatio = VoxelAspectRatio.SQUARE,
    val selectedStarterId: String? = VOXEL_STARTER_SAMPLES.first().id,
    val referenceBitmap: Bitmap? = null,
    val referenceSourceLabel: String = "Starter: ${VOXEL_STARTER_SAMPLES.first().title}",
    val sculptGridSize: Int = 18,
    val sculptDepth: Int = 6,
    val lightingMood: VoxelLightingMood = VoxelLightingMood.STUDIO,
    val explodeAmount: Float = 0f,
    val isSynthesizingScene: Boolean = false,
    val streamedChars: Int = 0,
    val boxes: List<VoxelBox> = emptyList(),
    val generatedHtml: String? = null,
    val sceneTitle: String = VOXEL_STARTER_SAMPLES.first().title,
    val sceneSummary: String? = null,
    val blockCount: Int = 0,
    val autoRotate: Boolean = true,
    val showWireframe: Boolean = true,
    val isExpandedPreview: Boolean = false,
    val showCodeSheet: Boolean = false,
    val errorMessage: String? = null,
    val statusMessage: String? = null,
    val cameraResetNonce: Int = 0
)

class VoxelViewModel(
    private val appContext: Context,
    private val aiService: FirebaseAiService,
    private val repository: StudioRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(VoxelUiState())
    val uiState: StateFlow<VoxelUiState> = _uiState.asStateFlow()

    private var appliedInitialDefaults = false

    init {
        selectStarterSample(VOXEL_STARTER_SAMPLES.first(), autoSculpt = true)
    }

    fun applySettingsDefaults(settings: StudioSettings) {
        if (appliedInitialDefaults) return
        appliedInitialDefaults = true
        _uiState.update {
            it.copy(
                lightingMood = settings.defaultVoxelMood,
                autoRotate = settings.voxelAutoRotateDefault,
                showWireframe = settings.voxelWireframeDefault
            )
        }
    }

    fun onModeSelected(mode: VoxelRenderMode) {
        _uiState.update { it.copy(mode = mode, errorMessage = null) }
        if (mode == VoxelRenderMode.PHOTO_SCULPT && _uiState.value.referenceBitmap != null) {
            sculptFromReference(silent = true)
        }
    }

    fun onPromptChange(value: String) {
        _uiState.update { it.copy(promptInput = value, errorMessage = null) }
    }

    fun onUseReferenceWithAiToggle(enabled: Boolean) {
        _uiState.update { it.copy(useReferenceWithAi = enabled) }
    }

    fun onLightingMoodSelected(mood: VoxelLightingMood) {
        _uiState.update { state ->
            val updatedHtml = if (state.boxes.isNotEmpty()) {
                VoxelSceneBuilder.buildInteractiveThreeJsHtml(
                    boxes = state.boxes,
                    mood = mood,
                    title = state.sceneTitle
                )
            } else {
                state.generatedHtml
            }
            state.copy(lightingMood = mood, generatedHtml = updatedHtml)
        }
    }

    fun onExplodeChange(amount: Float) {
        _uiState.update { it.copy(explodeAmount = amount.coerceIn(0f, 1f)) }
    }

    fun onSculptGridSizeChange(size: Int) {
        _uiState.update { it.copy(sculptGridSize = size.coerceIn(12, 24)) }
    }

    fun onSculptDepthChange(depth: Int) {
        _uiState.update { it.copy(sculptDepth = depth.coerceIn(3, 10)) }
    }

    fun selectStarterSample(sample: VoxelStarterSample, autoSculpt: Boolean = false) {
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
                if (autoSculpt || _uiState.value.mode == VoxelRenderMode.PHOTO_SCULPT) {
                    sculptFromReference(silent = autoSculpt)
                }
            }
        }
    }

    fun importMosaicPoster(bitmap: Bitmap, seed: String) {
        val scaled = scaleBitmap(bitmap, 768)
        _uiState.update {
            it.copy(
                mode = VoxelRenderMode.PHOTO_SCULPT,
                promptInput = "Mid-century geometric mosaic stamp poster sculpture ($seed)",
                selectedStarterId = null,
                referenceBitmap = scaled,
                referenceSourceLabel = "Mosaic Poster: $seed",
                sceneTitle = "Mosaic $seed",
                lightingMood = VoxelLightingMood.STUDIO,
                explodeAmount = 0f,
                errorMessage = null
            )
        }
        sculptFromReference(silent = false)
    }

    fun applySamplePrompt(prompt: String) {
        _uiState.update {
            it.copy(
                promptInput = prompt,
                selectedStarterId = null,
                useReferenceWithAi = false,
                mode = VoxelRenderMode.AI_DIORAMA,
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
                        scaleBitmap(raw, 768)
                    }
                } ?: error("Could not decode the selected photo.")
                _uiState.update {
                    it.copy(
                        referenceBitmap = decoded,
                        selectedStarterId = null,
                        useReferenceWithAi = true,
                        referenceSourceLabel = "Uploaded photo",
                        sceneTitle = "Photo Voxel",
                        errorMessage = null,
                        statusMessage = "Photo loaded & sculpted into 3D"
                    )
                }
                sculptFromReference(silent = true)
            } catch (e: Exception) {
                Log.e(TAG, "Failed loading picked photo", e)
                _uiState.update {
                    it.copy(errorMessage = e.localizedMessage ?: "Failed to load selected photo.")
                }
            }
        }
    }

    /** Instant on-device photo-to-3D voxel sculpture. */
    fun sculptFromReference(silent: Boolean = false) {
        val s = _uiState.value
        val bitmap = s.referenceBitmap ?: run {
            if (!silent) {
                _uiState.update { it.copy(errorMessage = "Upload a photo or pick a starter image first.") }
            }
            return
        }
        viewModelScope.launch {
            val (boxes, html) = withContext(Dispatchers.Default) {
                val voxels = VoxelSceneBuilder.buildPhotoSculptBoxes(
                    bitmap = bitmap,
                    gridSize = s.sculptGridSize,
                    maxReliefHeight = s.sculptDepth
                )
                val rendered = VoxelSceneBuilder.buildInteractiveThreeJsHtml(
                    boxes = voxels,
                    mood = s.lightingMood,
                    title = s.sceneTitle
                )
                voxels to rendered
            }
            _uiState.update {
                it.copy(
                    boxes = boxes,
                    generatedHtml = html,
                    blockCount = boxes.size,
                    sceneSummary = "On-device ${s.sculptGridSize}×${s.sculptGridSize} heightmap sculpture",
                    explodeAmount = 0f,
                    errorMessage = null,
                    statusMessage = if (silent) it.statusMessage else "Sculpted ${boxes.size} voxel blocks locally"
                )
            }
        }
    }

    /** Gemini structured JSON diorama blueprint rendered natively at 60fps. */
    fun buildAiDiorama() {
        val state = _uiState.value
        val prompt = state.promptInput.trim()
        if (prompt.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Enter a diorama description or tap a sample prompt.") }
            return
        }
        val refBitmap = if (state.useReferenceWithAi) state.referenceBitmap else null
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSynthesizingScene = true,
                    streamedChars = 0,
                    errorMessage = null,
                    statusMessage = null
                )
            }
            try {
                val blueprint = aiService.generateVoxelBlueprint(
                    prompt = prompt,
                    referenceBitmap = refBitmap,
                    onCharCount = { count ->
                        _uiState.update { it.copy(streamedChars = count) }
                    }
                )
                if (blueprint.boxes.isEmpty()) {
                    throw IllegalStateException("AI returned an empty scene blueprint. Try a different prompt.")
                }
                val html = withContext(Dispatchers.Default) {
                    VoxelSceneBuilder.buildInteractiveThreeJsHtml(
                        boxes = blueprint.boxes,
                        mood = blueprint.mood,
                        title = blueprint.title
                    )
                }
                _uiState.update {
                    it.copy(
                        boxes = blueprint.boxes,
                        generatedHtml = html,
                        sceneTitle = blueprint.title,
                        sceneSummary = blueprint.summary,
                        lightingMood = blueprint.mood,
                        blockCount = blueprint.boxes.size,
                        explodeAmount = 0f,
                        isSynthesizingScene = false,
                        cameraResetNonce = it.cameraResetNonce + 1,
                        statusMessage = "Built \"${blueprint.title}\" (${blueprint.boxes.size} blocks)"
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI voxel blueprint timed out", e)
                _uiState.update {
                    it.copy(
                        isSynthesizingScene = false,
                        errorMessage = "AI diorama timed out. Try again or switch to instant Photo Sculpt."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI voxel blueprint failed", e)
                val detail = e.localizedMessage?.takeIf { it.isNotBlank() } ?: "Unknown error"
                _uiState.update {
                    it.copy(
                        isSynthesizingScene = false,
                        errorMessage = detail
                    )
                }
            }
        }
    }

    fun toggleAutoRotate() {
        _uiState.update { it.copy(autoRotate = !it.autoRotate) }
    }

    fun toggleWireframe() {
        _uiState.update { it.copy(showWireframe = !it.showWireframe) }
    }

    fun triggerCameraReset() {
        _uiState.update { it.copy(cameraResetNonce = it.cameraResetNonce + 1, explodeAmount = 0f) }
    }

    fun toggleExpandedPreview() {
        _uiState.update { it.copy(isExpandedPreview = !it.isExpandedPreview) }
    }

    fun setCodeSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(showCodeSheet = visible) }
    }

    fun saveCurrentScene() {
        val s = _uiState.value
        val html = s.generatedHtml ?: return
        viewModelScope.launch {
            runCatching {
                repository.saveVoxelScene(
                    title = s.sceneTitle.ifBlank { "Voxel Diorama" },
                    prompt = s.promptInput,
                    aspectRatio = "${s.blockCount} blocks",
                    referenceBitmap = s.referenceBitmap,
                    voxelHtml = html
                )
            }.onSuccess {
                _uiState.update { it.copy(statusMessage = "Saved \"${s.sceneTitle}\" to Vault") }
            }.onFailure { e ->
                Log.e(TAG, "Failed saving voxel scene", e)
                _uiState.update { it.copy(errorMessage = e.localizedMessage ?: "Could not save voxel scene.") }
            }
        }
    }

    fun loadSavedScene(entity: VoxelSceneEntity) {
        viewModelScope.launch {
            val bmp = repository.loadVoxelBitmap(entity.referenceImagePath)
            val parsedBoxes = withContext(Dispatchers.Default) {
                VoxelSceneBuilder.parseBoxesFromHtml(entity.voxelHtml)
            }
            val finalBoxes = if (parsedBoxes.isNotEmpty()) {
                parsedBoxes
            } else if (bmp != null) {
                withContext(Dispatchers.Default) {
                    VoxelSceneBuilder.buildPhotoSculptBoxes(bmp, gridSize = 18, maxReliefHeight = 6)
                }
            } else {
                emptyList()
            }
            _uiState.update {
                it.copy(
                    promptInput = entity.prompt,
                    selectedStarterId = null,
                    referenceBitmap = bmp ?: it.referenceBitmap,
                    referenceSourceLabel = "Saved: ${entity.title}",
                    sceneTitle = entity.title,
                    sceneSummary = entity.prompt,
                    boxes = finalBoxes,
                    blockCount = finalBoxes.size,
                    generatedHtml = entity.voxelHtml,
                    explodeAmount = 0f,
                    cameraResetNonce = it.cameraResetNonce + 1,
                    errorMessage = null,
                    statusMessage = "Loaded \"${entity.title}\""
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
