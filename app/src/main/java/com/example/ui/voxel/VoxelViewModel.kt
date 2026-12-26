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
import com.example.data.model.VOXEL_EDITOR_SWATCHES
import com.example.data.model.VOXEL_STARTER_SAMPLES
import com.example.data.model.VoxelAspectRatio
import com.example.data.model.VoxelBox
import com.example.data.model.VoxelEditTool
import com.example.data.model.VoxelLightingMood
import com.example.data.model.VoxelPromptMode
import com.example.data.model.VoxelRenderMode
import com.example.data.model.VoxelStarterModel
import com.example.data.model.VoxelStarterSample
import com.example.data.prefs.StudioSettings
import com.example.media.Mp4LoopRecorder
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
private const val MAX_HISTORY = 30

data class VoxelUiState(
    val mode: VoxelRenderMode = VoxelRenderMode.AI_DIORAMA,
    val promptInput: String = VOXEL_STARTER_SAMPLES.first().prompt,
    val useReferenceWithAi: Boolean = false,
    val selectedAspectRatio: VoxelAspectRatio = VoxelAspectRatio.SQUARE,
    val selectedBuiltInId: String? = VoxelBuiltIns.all.first().id,
    val selectedStarterId: String? = null,
    val referenceBitmap: Bitmap? = null,
    val referenceSourceLabel: String = "Starter model: ${VoxelBuiltIns.all.first().title}",
    val sculptGridSize: Int = 18,
    val sculptDepth: Int = 6,
    val lightingMood: VoxelLightingMood = VoxelBuiltIns.all.first().mood,
    val explodeAmount: Float = 0f,
    val isSynthesizingScene: Boolean = false,
    val synthesisLabel: String = "Architecting 3D Sculpture...",
    val streamedChars: Int = 0,
    val boxes: List<VoxelBox> = VoxelBuiltIns.all.first().boxes,
    val generatedHtml: String? = null,
    val exportedJson: String = "",
    val exportedObj: String = "",
    val sceneTitle: String = VoxelBuiltIns.all.first().title,
    val sceneSummary: String? = VoxelBuiltIns.all.first().subtitle,
    val blockCount: Int = VoxelBuiltIns.all.first().boxes.size,
    val autoRotate: Boolean = true,
    val showWireframe: Boolean = true,
    val showWelcomeBanner: Boolean = true,
    val isExpandedPreview: Boolean = false,
    // Interactive 3D Builder state
    val editTool: VoxelEditTool = VoxelEditTool.VIEW,
    val brushColorHex: String = VOXEL_EDITOR_SWATCHES.first(),
    val brushGlow: Boolean = false,
    val mirrorX: Boolean = false,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    // Audio Reactor state
    val audioReactorEnabled: Boolean = false,
    val reactorIntensity: Float = 0.72f,
    // Modals
    val showPromptModal: Boolean = false,
    val promptModalMode: VoxelPromptMode = VoxelPromptMode.NEW_SCULPTURE,
    val modalPromptText: String = "",
    val showJsonModal: Boolean = false,
    val jsonModalTab: Int = 0, // 0 = JSON, 1 = Import, 2 = Three.js HTML, 3 = OBJ Mesh
    val importJsonText: String = "",
    val jsonErrorMessage: String? = null,
    val isRecordingVideo: Boolean = false,
    val videoProgress: Float = 0f,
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

    private val undoStack = ArrayDeque<List<VoxelBox>>()
    private val redoStack = ArrayDeque<List<VoxelBox>>()
    private var appliedInitialDefaults = false

    init {
        loadBuiltInStarter(VoxelBuiltIns.all.first(), announce = false)
    }

    fun applySettingsDefaults(settings: StudioSettings) {
        if (appliedInitialDefaults) return
        appliedInitialDefaults = true
        _uiState.update {
            it.copy(
                autoRotate = settings.voxelAutoRotateDefault,
                showWireframe = settings.voxelWireframeDefault
            )
        }
    }

    private fun pushHistory(previous: List<VoxelBox>) {
        if (previous.isEmpty()) return
        undoStack.addLast(previous)
        while (undoStack.size > MAX_HISTORY) undoStack.removeFirst()
        redoStack.clear()
    }

    private fun syncExports(state: VoxelUiState): VoxelUiState {
        val html = VoxelSceneBuilder.buildInteractiveThreeJsHtml(state.boxes, state.lightingMood, state.sceneTitle)
        val json = VoxelSceneBuilder.exportSculptureJson(state.sceneTitle, state.sceneSummary, state.lightingMood, state.boxes)
        val obj = VoxelSceneBuilder.exportSculptureObj(state.sceneTitle, state.boxes)
        return state.copy(
            generatedHtml = html,
            exportedJson = json,
            exportedObj = obj,
            blockCount = state.boxes.size,
            canUndo = undoStack.isNotEmpty(),
            canRedo = redoStack.isNotEmpty()
        )
    }

    // Audio Reactor Controls
    fun toggleAudioReactor() {
        _uiState.update {
            val next = !it.audioReactorEnabled
            it.copy(
                audioReactorEnabled = next,
                statusMessage = if (next) "Audio Reactor ON — tap pads or start Beats loop!" else "Audio Reactor paused"
            )
        }
    }

    fun onReactorIntensityChange(intensity: Float) {
        _uiState.update { it.copy(reactorIntensity = intensity.coerceIn(0.2f, 1f)) }
    }

    // Interactive 3D Builder Controls
    fun selectEditTool(tool: VoxelEditTool) {
        _uiState.update {
            it.copy(
                editTool = tool,
                showWelcomeBanner = false,
                autoRotate = if (tool != VoxelEditTool.VIEW) false else it.autoRotate
            )
        }
    }

    fun selectBrushColor(hex: String) {
        _uiState.update { it.copy(brushColorHex = hex) }
    }

    fun toggleBrushGlow() {
        _uiState.update { it.copy(brushGlow = !it.brushGlow) }
    }

    fun toggleMirrorX() {
        _uiState.update { it.copy(mirrorX = !it.mirrorX) }
    }

    fun undo() {
        if (undoStack.isEmpty()) return
        val current = _uiState.value.boxes
        val previous = undoStack.removeLast()
        redoStack.addLast(current)
        _uiState.update { syncExports(it.copy(boxes = previous)) }
    }

    fun redo() {
        if (redoStack.isEmpty()) return
        val current = _uiState.value.boxes
        val next = redoStack.removeLast()
        undoStack.addLast(current)
        _uiState.update { syncExports(it.copy(boxes = next)) }
    }

    fun onFaceTapped(boxIndex: Int, nx: Int, ny: Int, nz: Int) {
        val state = _uiState.value
        val tool = state.editTool
        if (tool == VoxelEditTool.VIEW) return
        val list = state.boxes.toMutableList()
        if (boxIndex !in list.indices) return
        val target = list[boxIndex]

        pushHistory(state.boxes)

        when (tool) {
            VoxelEditTool.PAINT -> {
                list[boxIndex] = target.copy(colorHex = state.brushColorHex, glow = state.brushGlow)
                if (state.mirrorX && target.x != 0) {
                    val mIdx = list.indexOfFirst { it.x == -target.x && it.y == target.y && it.z == target.z }
                    if (mIdx >= 0) {
                        list[mIdx] = list[mIdx].copy(colorHex = state.brushColorHex, glow = state.brushGlow)
                    }
                }
            }
            VoxelEditTool.ADD -> {
                // Place new 1x1x1 block flush against tapped face
                val offsetX = if (nx != 0) nx * ((target.w + 1) / 2).coerceAtLeast(1) else 0
                val offsetY = if (ny != 0) ny * ((target.h + 1) / 2).coerceAtLeast(1) else 0
                val offsetZ = if (nz != 0) nz * ((target.d + 1) / 2).coerceAtLeast(1) else 0
                val newX = (target.x + offsetX).coerceIn(-14, 14)
                val newY = (target.y + offsetY).coerceIn(0, 22)
                val newZ = (target.z + offsetZ).coerceIn(-14, 14)
                list.add(VoxelBox(newX, newY, newZ, 1, 1, 1, state.brushColorHex, state.brushGlow))
                if (state.mirrorX && newX != 0) {
                    list.add(VoxelBox(-newX, newY, newZ, 1, 1, 1, state.brushColorHex, state.brushGlow))
                }
            }
            VoxelEditTool.ERASE -> {
                if (list.size <= 1) {
                    undoStack.removeLastOrNull()
                    _uiState.update { it.copy(statusMessage = "Keep at least 1 block in the scene") }
                    return
                }
                list.removeAt(boxIndex)
                if (state.mirrorX && target.x != 0 && list.size > 1) {
                    val mIdx = list.indexOfFirst { it.x == -target.x && it.y == target.y && it.z == target.z }
                    if (mIdx >= 0) list.removeAt(mIdx)
                }
            }
            VoxelEditTool.VIEW -> return
        }

        _uiState.update {
            syncExports(
                it.copy(
                    boxes = list,
                    selectedBuiltInId = null,
                    errorMessage = null
                )
            )
        }
    }

    fun dismissWelcomeBanner() {
        _uiState.update { it.copy(showWelcomeBanner = false) }
    }

    fun loadBuiltInStarter(model: VoxelStarterModel, announce: Boolean = true) {
        viewModelScope.launch {
            val (html, json, obj) = withContext(Dispatchers.Default) {
                Triple(
                    VoxelSceneBuilder.buildInteractiveThreeJsHtml(model.boxes, model.mood, model.title),
                    VoxelSceneBuilder.exportSculptureJson(model.title, model.subtitle, model.mood, model.boxes),
                    VoxelSceneBuilder.exportSculptureObj(model.title, model.boxes)
                )
            }
            if (announce) pushHistory(_uiState.value.boxes)
            _uiState.update {
                it.copy(
                    boxes = model.boxes,
                    blockCount = model.boxes.size,
                    sceneTitle = model.title,
                    sceneSummary = model.subtitle,
                    lightingMood = model.mood,
                    selectedBuiltInId = model.id,
                    selectedStarterId = null,
                    referenceSourceLabel = "Starter model: ${model.title}",
                    generatedHtml = html,
                    exportedJson = json,
                    exportedObj = obj,
                    canUndo = undoStack.isNotEmpty(),
                    canRedo = redoStack.isNotEmpty(),
                    explodeAmount = 0f,
                    errorMessage = null,
                    cameraResetNonce = it.cameraResetNonce + 1,
                    statusMessage = if (announce) "Loaded \"${model.title}\" (${model.boxes.size} blocks)" else it.statusMessage
                )
            }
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
            syncExports(state.copy(lightingMood = mood))
        }
    }

    fun onExplodeChange(amount: Float) {
        _uiState.update { it.copy(explodeAmount = amount.coerceIn(0f, 1f)) }
    }

    fun onSculptGridSizeChange(size: Int) {
        _uiState.update { it.copy(sculptGridSize = size.coerceIn(10, 24)) }
    }

    fun onSculptDepthChange(depth: Int) {
        _uiState.update { it.copy(sculptDepth = depth.coerceIn(3, 10)) }
    }

    // Prompt Modal
    fun openPromptModal(mode: VoxelPromptMode) {
        _uiState.update {
            it.copy(
                showWelcomeBanner = false,
                showPromptModal = true,
                promptModalMode = mode,
                modalPromptText = if (mode == VoxelPromptMode.REBUILD_SAME_BLOCKS) "" else it.promptInput,
                errorMessage = null
            )
        }
    }

    fun closePromptModal() {
        _uiState.update { it.copy(showPromptModal = false) }
    }

    fun onPromptModalModeChange(mode: VoxelPromptMode) {
        _uiState.update { it.copy(promptModalMode = mode) }
    }

    fun onModalPromptTextChange(text: String) {
        _uiState.update { it.copy(modalPromptText = text) }
    }

    fun submitPromptModal() {
        val state = _uiState.value
        val text = state.modalPromptText.trim()
        if (text.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Enter a sculpture idea first.") }
            return
        }
        _uiState.update { it.copy(showPromptModal = false, showWelcomeBanner = false, editTool = VoxelEditTool.VIEW) }
        if (state.promptModalMode == VoxelPromptMode.REBUILD_SAME_BLOCKS) {
            rebuildWithSameBlocks(text)
        } else {
            _uiState.update { it.copy(promptInput = text, useReferenceWithAi = false) }
            buildAiDiorama(overridePrompt = text, ignoreReference = true)
        }
    }

    // Export / JSON / OBJ Modal
    fun openJsonModal(initialTab: Int = 0) {
        val s = _uiState.value
        _uiState.update {
            syncExports(
                it.copy(
                    showWelcomeBanner = false,
                    showJsonModal = true,
                    jsonModalTab = initialTab,
                    jsonErrorMessage = null
                )
            )
        }
    }

    fun closeJsonModal() {
        _uiState.update { it.copy(showJsonModal = false, jsonErrorMessage = null) }
    }

    fun onJsonModalTabChange(tab: Int) {
        _uiState.update { it.copy(jsonModalTab = tab, jsonErrorMessage = null) }
    }

    fun onImportJsonTextChange(text: String) {
        _uiState.update { it.copy(importJsonText = text, jsonErrorMessage = null) }
    }

    fun importFromJson() {
        val raw = _uiState.value.importJsonText
        VoxelSceneBuilder.importSculptureJson(raw)
            .onSuccess { bp ->
                viewModelScope.launch {
                    pushHistory(_uiState.value.boxes)
                    val (html, pretty, obj) = withContext(Dispatchers.Default) {
                        Triple(
                            VoxelSceneBuilder.buildInteractiveThreeJsHtml(bp.boxes, bp.mood, bp.title),
                            VoxelSceneBuilder.exportSculptureJson(bp.title, bp.summary, bp.mood, bp.boxes),
                            VoxelSceneBuilder.exportSculptureObj(bp.title, bp.boxes)
                        )
                    }
                    _uiState.update {
                        it.copy(
                            boxes = bp.boxes,
                            blockCount = bp.boxes.size,
                            sceneTitle = bp.title,
                            sceneSummary = bp.summary,
                            lightingMood = bp.mood,
                            selectedBuiltInId = null,
                            selectedStarterId = null,
                            generatedHtml = html,
                            exportedJson = pretty,
                            exportedObj = obj,
                            canUndo = undoStack.isNotEmpty(),
                            canRedo = redoStack.isNotEmpty(),
                            showJsonModal = false,
                            importJsonText = "",
                            jsonErrorMessage = null,
                            explodeAmount = 0f,
                            cameraResetNonce = it.cameraResetNonce + 1,
                            statusMessage = "Imported \"${bp.title}\" (${bp.boxes.size} blocks)"
                        )
                    }
                }
            }
            .onFailure { e ->
                _uiState.update { it.copy(jsonErrorMessage = e.localizedMessage ?: "Invalid JSON format.") }
            }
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
                        selectedBuiltInId = null,
                        referenceBitmap = bmp,
                        referenceSourceLabel = "Photo ref: ${sample.title}",
                        sceneTitle = sample.title,
                        showWelcomeBanner = false,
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
                selectedBuiltInId = null,
                referenceBitmap = scaled,
                referenceSourceLabel = "Mosaic Poster: $seed",
                sceneTitle = "Mosaic $seed",
                lightingMood = VoxelLightingMood.STUDIO,
                explodeAmount = 0f,
                showWelcomeBanner = false,
                editTool = VoxelEditTool.VIEW,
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
                selectedBuiltInId = null,
                useReferenceWithAi = false,
                mode = VoxelRenderMode.AI_DIORAMA,
                showWelcomeBanner = false,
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
                        selectedBuiltInId = null,
                        useReferenceWithAi = true,
                        referenceSourceLabel = "Uploaded photo",
                        sceneTitle = "Photo Voxel",
                        showWelcomeBanner = false,
                        errorMessage = null,
                        statusMessage = "Photo loaded & sculpted into 3D"
                    )
                }
                sculptFromReference(silent = true)
            } catch (e: Exception) {
                Log.e(TAG, "Failed loading picked photo", e)
                _uiState.update { it.copy(errorMessage = e.localizedMessage ?: "Failed to load selected photo.") }
            }
        }
    }

    fun sculptFromReference(silent: Boolean = false) {
        val s = _uiState.value
        val bitmap = s.referenceBitmap ?: run {
            if (!silent) {
                _uiState.update { it.copy(errorMessage = "Upload a photo or pick a starter image first.") }
            }
            return
        }
        viewModelScope.launch {
            val (boxes, html, json) = withContext(Dispatchers.Default) {
                val voxels = VoxelSceneBuilder.buildPhotoSculptBoxes(bitmap, s.sculptGridSize, s.sculptDepth)
                Triple(
                    voxels,
                    VoxelSceneBuilder.buildInteractiveThreeJsHtml(voxels, s.lightingMood, s.sceneTitle),
                    VoxelSceneBuilder.exportSculptureJson(s.sceneTitle, "Heightmap sculpture", s.lightingMood, voxels)
                )
            }
            if (!silent) pushHistory(s.boxes)
            _uiState.update {
                it.copy(
                    boxes = boxes,
                    generatedHtml = html,
                    exportedJson = json,
                    exportedObj = VoxelSceneBuilder.exportSculptureObj(it.sceneTitle, boxes),
                    blockCount = boxes.size,
                    sceneSummary = "On-device ${s.sculptGridSize}×${s.sculptGridSize} heightmap sculpture",
                    explodeAmount = 0f,
                    selectedBuiltInId = null,
                    canUndo = undoStack.isNotEmpty(),
                    canRedo = redoStack.isNotEmpty(),
                    errorMessage = null,
                    statusMessage = if (silent) it.statusMessage else "Sculpted ${boxes.size} voxel blocks locally"
                )
            }
        }
    }

    fun buildAiDiorama(overridePrompt: String? = null, ignoreReference: Boolean = false) {
        val state = _uiState.value
        val prompt = (overridePrompt ?: state.promptInput).trim()
        if (prompt.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Enter a sculpture description or tap a sample prompt.") }
            return
        }
        val refBitmap = if (!ignoreReference && state.useReferenceWithAi) state.referenceBitmap else null
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSynthesizingScene = true,
                    synthesisLabel = "Architecting 3D Sculpture...",
                    streamedChars = 0,
                    errorMessage = null,
                    statusMessage = null
                )
            }
            try {
                val blueprint = aiService.generateVoxelBlueprint(
                    prompt = prompt,
                    referenceBitmap = refBitmap,
                    onCharCount = { count -> _uiState.update { it.copy(streamedChars = count) } }
                )
                if (blueprint.boxes.isEmpty()) {
                    throw IllegalStateException("AI returned an empty sculpture. Try another prompt.")
                }
                pushHistory(state.boxes)
                val (html, json, obj) = withContext(Dispatchers.Default) {
                    Triple(
                        VoxelSceneBuilder.buildInteractiveThreeJsHtml(blueprint.boxes, blueprint.mood, blueprint.title),
                        VoxelSceneBuilder.exportSculptureJson(blueprint.title, blueprint.summary, blueprint.mood, blueprint.boxes),
                        VoxelSceneBuilder.exportSculptureObj(blueprint.title, blueprint.boxes)
                    )
                }
                _uiState.update {
                    it.copy(
                        boxes = blueprint.boxes,
                        generatedHtml = html,
                        exportedJson = json,
                        exportedObj = obj,
                        sceneTitle = blueprint.title,
                        sceneSummary = blueprint.summary,
                        lightingMood = blueprint.mood,
                        blockCount = blueprint.boxes.size,
                        selectedBuiltInId = null,
                        selectedStarterId = null,
                        canUndo = undoStack.isNotEmpty(),
                        canRedo = redoStack.isNotEmpty(),
                        explodeAmount = 0f,
                        isSynthesizingScene = false,
                        cameraResetNonce = it.cameraResetNonce + 1,
                        statusMessage = "Built \"${blueprint.title}\" (${blueprint.boxes.size} blocks)"
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI voxel blueprint timed out", e)
                _uiState.update {
                    it.copy(isSynthesizingScene = false, errorMessage = "AI sculpture timed out. Try again or pick a starter model.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI voxel blueprint failed", e)
                _uiState.update {
                    it.copy(isSynthesizingScene = false, errorMessage = e.localizedMessage?.ifBlank { "Unknown error" } ?: "Unknown error")
                }
            }
        }
    }

    fun rebuildWithSameBlocks(targetPrompt: String) {
        val state = _uiState.value
        val prompt = targetPrompt.trim()
        if (prompt.isEmpty() || state.boxes.isEmpty()) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSynthesizingScene = true,
                    synthesisLabel = "Rebuilding exact ${state.boxes.size.coerceAtMost(96)} blocks...",
                    streamedChars = 0,
                    editTool = VoxelEditTool.VIEW,
                    errorMessage = null,
                    statusMessage = null
                )
            }
            try {
                val blueprint = aiService.rebuildVoxelBlueprintWithSameBlocks(
                    currentTitle = state.sceneTitle,
                    currentBoxes = state.boxes,
                    targetPrompt = prompt,
                    onCharCount = { count -> _uiState.update { it.copy(streamedChars = count) } }
                )
                pushHistory(state.boxes)
                val (html, json, obj) = withContext(Dispatchers.Default) {
                    Triple(
                        VoxelSceneBuilder.buildInteractiveThreeJsHtml(blueprint.boxes, blueprint.mood, blueprint.title),
                        VoxelSceneBuilder.exportSculptureJson(blueprint.title, blueprint.summary, blueprint.mood, blueprint.boxes),
                        VoxelSceneBuilder.exportSculptureObj(blueprint.title, blueprint.boxes)
                    )
                }
                _uiState.update {
                    it.copy(
                        boxes = blueprint.boxes,
                        generatedHtml = html,
                        exportedJson = json,
                        exportedObj = obj,
                        sceneTitle = blueprint.title,
                        sceneSummary = blueprint.summary,
                        lightingMood = blueprint.mood,
                        blockCount = blueprint.boxes.size,
                        selectedBuiltInId = null,
                        canUndo = undoStack.isNotEmpty(),
                        canRedo = redoStack.isNotEmpty(),
                        explodeAmount = 0f,
                        isSynthesizingScene = false,
                        statusMessage = "Rebuilt into \"${blueprint.title}\" with exact ${blueprint.boxes.size} blocks!"
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Voxel rebuild timed out", e)
                _uiState.update {
                    it.copy(isSynthesizingScene = false, errorMessage = "Rebuild timed out. Try a shorter description.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Voxel rebuild failed", e)
                _uiState.update {
                    it.copy(isSynthesizingScene = false, errorMessage = e.localizedMessage ?: "Rebuild failed. Try again.")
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

    fun exportTurntableVideo(
        context: Context,
        fps: Int = 24,
        audioPcm: ShortArray? = null
    ) {
        val s = _uiState.value
        if (s.isRecordingVideo || s.boxes.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isRecordingVideo = true, videoProgress = 0f, errorMessage = null) }
            val result = Mp4LoopRecorder.recordCanvasLoopToMovies(
                context = context,
                title = "voxel_${s.sceneTitle}",
                width = 512,
                height = 512,
                fps = fps,
                durationSeconds = 4f,
                audioPcmMono = audioPcm,
                onProgress = { prog -> _uiState.update { it.copy(videoProgress = prog) } }
            ) { canvas, w, h, progress, _ ->
                val yaw = 0.68f + (progress * 2f * Math.PI).toFloat()
                VoxelCanvasRenderer.drawFrame(
                    canvas = canvas,
                    width = w,
                    height = h,
                    boxes = s.boxes,
                    mood = s.lightingMood,
                    yaw = yaw,
                    pitch = 0.44f,
                    explodeAmount = s.explodeAmount,
                    showWireframe = s.showWireframe,
                    zoom = 1f,
                    pulseScale = 1f
                )
            }
            result.onSuccess { fileName ->
                val audioTag = if (audioPcm != null) " (with audio)" else ""
                _uiState.update {
                    it.copy(
                        isRecordingVideo = false,
                        videoProgress = 1f,
                        statusMessage = "3D turntable MP4$audioTag saved to Movies/PixelDeck/$fileName"
                    )
                }
            }.onFailure { err ->
                Log.e(TAG, "Voxel MP4 export failed", err)
                _uiState.update {
                    it.copy(
                        isRecordingVideo = false,
                        videoProgress = 0f,
                        errorMessage = err.localizedMessage ?: "Video export failed on this device."
                    )
                }
            }
        }
    }

    fun saveCurrentScene() {
        val s = _uiState.value
        val html = s.generatedHtml ?: VoxelSceneBuilder.buildInteractiveThreeJsHtml(s.boxes, s.lightingMood, s.sceneTitle)
        viewModelScope.launch {
            runCatching {
                val thumb = withContext(Dispatchers.Default) {
                    VoxelCanvasRenderer.renderThumbnail(s.boxes, s.lightingMood, 224)
                }
                repository.saveVoxelScene(
                    title = s.sceneTitle.ifBlank { "Voxel Sculpture" },
                    prompt = s.sceneSummary ?: s.promptInput,
                    aspectRatio = "${s.blockCount} blocks",
                    referenceBitmap = s.referenceBitmap,
                    voxelHtml = html,
                    thumbnail = thumb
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
            val finalBoxes = when {
                parsedBoxes.isNotEmpty() -> parsedBoxes
                bmp != null -> withContext(Dispatchers.Default) {
                    VoxelSceneBuilder.buildPhotoSculptBoxes(bmp, gridSize = 18, maxReliefHeight = 6)
                }
                else -> VoxelBuiltIns.all.first().boxes
            }
            pushHistory(_uiState.value.boxes)
            val (json, obj) = withContext(Dispatchers.Default) {
                VoxelSceneBuilder.exportSculptureJson(entity.title, entity.prompt, VoxelLightingMood.STUDIO, finalBoxes) to
                    VoxelSceneBuilder.exportSculptureObj(entity.title, finalBoxes)
            }
            _uiState.update {
                it.copy(
                    promptInput = entity.prompt,
                    selectedStarterId = null,
                    selectedBuiltInId = null,
                    referenceBitmap = bmp ?: it.referenceBitmap,
                    referenceSourceLabel = "Saved: ${entity.title}",
                    sceneTitle = entity.title,
                    sceneSummary = entity.prompt,
                    boxes = finalBoxes,
                    blockCount = finalBoxes.size,
                    generatedHtml = entity.voxelHtml,
                    exportedJson = json,
                    exportedObj = obj,
                    canUndo = undoStack.isNotEmpty(),
                    canRedo = redoStack.isNotEmpty(),
                    explodeAmount = 0f,
                    showWelcomeBanner = false,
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
