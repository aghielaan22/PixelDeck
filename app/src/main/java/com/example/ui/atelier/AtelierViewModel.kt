package com.example.ui.atelier

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.ai.FirebaseAiService
import com.example.data.local.SavedAtelierArtwork
import com.example.data.local.StudioRepository
import com.example.data.model.AtelierBrush
import com.example.data.model.AtelierBuiltIns
import com.example.data.model.AtelierLayer
import com.example.data.model.AtelierMotionMode
import com.example.data.model.AtelierPresetArtwork
import com.example.data.model.AtelierStroke
import com.example.data.model.AtelierStyle
import com.example.data.model.VecPoint
import com.example.media.Mp4LoopRecorder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "AtelierViewModel"
private const val MAX_HISTORY = 40

data class AtelierUiState(
    val title: String = AtelierBuiltIns.all.first().title,
    val artistNote: String = AtelierBuiltIns.all.first().subtitle,
    val bgHex: String = AtelierBuiltIns.all.first().style.bgHex,
    val activeStyle: AtelierStyle = AtelierBuiltIns.all.first().style,
    val selectedPresetId: String? = AtelierBuiltIns.all.first().id,
    val strokes: List<AtelierStroke> = AtelierBuiltIns.all.first().strokes,
    val layers: List<AtelierLayer> = listOf(
        AtelierLayer(0, "Backdrop", true),
        AtelierLayer(1, "Subject", true),
        AtelierLayer(2, "Highlights", true)
    ),
    val activeLayerIndex: Int = 2,
    // Brush & Illustrator tools
    val activeBrush: AtelierBrush = AtelierStyle.VAN_GOGH.defaultBrush,
    val activeColorHex: String = AtelierStyle.VAN_GOGH.paletteHex.first(),
    val brushWidthFrac: Float = 0.02f,
    val smartShapeSnap: Boolean = true,
    val showVectorNodes: Boolean = false,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    // AI Master Art Director
    val promptInput: String = "Starry night lighthouse over swirling ocean waves",
    val useSketchAsReference: Boolean = true,
    val isGenerating: Boolean = false,
    val streamedChars: Int = 0,
    // After Effects-style Motion Timeline
    val motionMode: AtelierMotionMode = AtelierMotionMode.DRAW_ON,
    val isTimelinePlaying: Boolean = false,
    val timelineProgress: Float = 1f,
    val timelineSpeed: Float = 0.45f,
    // Export / SVG modal
    val isExporting: Boolean = false,
    val isRecordingVideo: Boolean = false,
    val videoProgress: Float = 0f,
    val showSvgModal: Boolean = false,
    val exportedSvg: String = "",
    val errorMessage: String? = null,
    val statusMessage: String? = null
)

class AtelierViewModel(
    private val aiService: FirebaseAiService,
    private val repository: StudioRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(AtelierUiState())
    val uiState: StateFlow<AtelierUiState> = _uiState.asStateFlow()

    private val undoStack = ArrayDeque<List<AtelierStroke>>()
    private val redoStack = ArrayDeque<List<AtelierStroke>>()

    private fun pushHistory(previous: List<AtelierStroke>) {
        undoStack.addLast(previous)
        while (undoStack.size > MAX_HISTORY) undoStack.removeFirst()
        redoStack.clear()
    }

    fun loadPreset(preset: AtelierPresetArtwork) {
        pushHistory(_uiState.value.strokes)
        _uiState.update {
            it.copy(
                title = preset.title,
                artistNote = preset.subtitle,
                bgHex = preset.style.bgHex,
                activeStyle = preset.style,
                selectedPresetId = preset.id,
                strokes = preset.strokes,
                activeBrush = preset.style.defaultBrush,
                activeColorHex = preset.style.paletteHex.first(),
                timelineProgress = 1f,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                errorMessage = null,
                statusMessage = "Loaded \"${preset.title}\" (${preset.style.label})"
            )
        }
    }

    fun onStyleSelected(style: AtelierStyle) {
        _uiState.update {
            it.copy(
                activeStyle = style,
                bgHex = style.bgHex,
                activeBrush = style.defaultBrush,
                activeColorHex = style.paletteHex.first(),
                selectedPresetId = null
            )
        }
    }

    fun onBrushSelected(brush: AtelierBrush) {
        _uiState.update { it.copy(activeBrush = brush) }
    }

    fun onColorSelected(hex: String) {
        _uiState.update { it.copy(activeColorHex = hex) }
    }

    fun onBrushWidthChange(width: Float) {
        _uiState.update { it.copy(brushWidthFrac = width.coerceIn(0.007f, 0.05f)) }
    }

    fun toggleSmartShapeSnap() {
        _uiState.update {
            val next = !it.smartShapeSnap
            it.copy(
                smartShapeSnap = next,
                statusMessage = if (next) "Smart Shape snap ON (lines, circles, boxes)" else "Freehand brush mode"
            )
        }
    }

    fun toggleVectorNodes() {
        _uiState.update { it.copy(showVectorNodes = !it.showVectorNodes) }
    }

    fun selectLayer(index: Int) {
        _uiState.update { it.copy(activeLayerIndex = index.coerceIn(0, 2)) }
    }

    fun toggleLayerVisibility(index: Int) {
        _uiState.update { s ->
            val updated = s.layers.map { if (it.index == index) it.copy(visible = !it.visible) else it }
            s.copy(layers = updated)
        }
    }

    fun addUserStroke(points: List<VecPoint>) {
        if (points.isEmpty()) return
        val s = _uiState.value
        val raw = AtelierStroke(
            id = System.nanoTime(),
            layerIndex = s.activeLayerIndex,
            brush = s.activeBrush,
            colorHex = s.activeColorHex,
            widthFrac = s.brushWidthFrac,
            points = points
        )
        val finalStroke = if (s.smartShapeSnap) AtelierRenderer.snapToSmartShape(raw) else raw
        pushHistory(s.strokes)
        _uiState.update {
            it.copy(
                strokes = it.strokes + finalStroke,
                selectedPresetId = null,
                timelineProgress = 1f,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                statusMessage = if (finalStroke.isSmartSnapped) "Smart-snapped to ${finalStroke.kind.name.lowercase()}" else it.statusMessage
            )
        }
    }

    fun undo() {
        if (undoStack.isEmpty()) return
        val current = _uiState.value.strokes
        val prev = undoStack.removeLast()
        redoStack.addLast(current)
        _uiState.update {
            it.copy(
                strokes = prev,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
    }

    fun redo() {
        if (redoStack.isEmpty()) return
        val current = _uiState.value.strokes
        val next = redoStack.removeLast()
        undoStack.addLast(current)
        _uiState.update {
            it.copy(
                strokes = next,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
    }

    fun clearActiveLayer() {
        val s = _uiState.value
        val remaining = s.strokes.filter { it.layerIndex != s.activeLayerIndex }
        if (remaining.size == s.strokes.size) return
        pushHistory(s.strokes)
        _uiState.update {
            it.copy(
                strokes = remaining,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                statusMessage = "Cleared ${s.layers[s.activeLayerIndex].name} layer"
            )
        }
    }

    fun clearAllCanvas() {
        val s = _uiState.value
        if (s.strokes.isEmpty()) return
        pushHistory(s.strokes)
        _uiState.update {
            it.copy(
                strokes = emptyList(),
                title = "Untitled Canvas",
                artistNote = "Sketch or generate in ${it.activeStyle.label} style",
                selectedPresetId = null,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
    }

    fun onPromptChange(value: String) {
        _uiState.update { it.copy(promptInput = value, errorMessage = null) }
    }

    fun toggleUseSketchAsRef() {
        _uiState.update { it.copy(useSketchAsReference = !it.useSketchAsReference) }
    }

    fun generateMasterpiece() {
        val s = _uiState.value
        val prompt = s.promptInput.trim()
        if (prompt.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Describe what you want to paint first.") }
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isGenerating = true,
                    streamedChars = 0,
                    errorMessage = null,
                    statusMessage = null
                )
            }
            try {
                val refBitmap = if (s.useSketchAsReference && s.strokes.isNotEmpty()) {
                    withContext(Dispatchers.Default) {
                        AtelierRenderer.renderBitmap(512, s.bgHex, s.strokes, s.layers)
                    }
                } else null

                val result = aiService.generateAtelierArtwork(
                    prompt = prompt,
                    style = s.activeStyle,
                    sketchBitmap = refBitmap,
                    onCharCount = { count -> _uiState.update { it.copy(streamedChars = count) } }
                )
                pushHistory(s.strokes)
                _uiState.update {
                    it.copy(
                        title = result.title,
                        artistNote = result.artistNote,
                        bgHex = result.bgHex,
                        strokes = result.strokes,
                        selectedPresetId = null,
                        isGenerating = false,
                        motionMode = AtelierMotionMode.DRAW_ON,
                        timelineProgress = 0f,
                        isTimelinePlaying = true,
                        canUndo = undoStack.isNotEmpty(),
                        canRedo = redoStack.isNotEmpty(),
                        statusMessage = "Painted \"${result.title}\" in ${s.activeStyle.label} style!"
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI artwork generation failed", e)
                _uiState.update {
                    it.copy(
                        isGenerating = false,
                        errorMessage = e.localizedMessage ?: "Could not generate artwork."
                    )
                }
            }
        }
    }

    // Motion / After Effects Timeline Controls
    fun onMotionModeSelected(mode: AtelierMotionMode) {
        _uiState.update {
            it.copy(
                motionMode = mode,
                isTimelinePlaying = mode != AtelierMotionMode.STILL,
                timelineProgress = if (mode == AtelierMotionMode.DRAW_ON) 0f else 1f
            )
        }
    }

    fun toggleTimelinePlay() {
        _uiState.update {
            val next = !it.isTimelinePlaying
            val restart = next && it.motionMode == AtelierMotionMode.DRAW_ON && it.timelineProgress >= 0.99f
            it.copy(
                isTimelinePlaying = next,
                timelineProgress = if (restart) 0f else it.timelineProgress
            )
        }
    }

    fun onTimelineScrub(progress: Float) {
        _uiState.update { it.copy(timelineProgress = progress.coerceIn(0f, 1f), isTimelinePlaying = false) }
    }

    fun onTimelineTick(progress: Float) {
        _uiState.update { it.copy(timelineProgress = progress) }
    }

    fun onTimelineSpeedChange(speed: Float) {
        _uiState.update { it.copy(timelineSpeed = speed.coerceIn(0.15f, 1.4f)) }
    }

    // Exports & SVG inspection
    fun exportPng(context: Context) {
        val s = _uiState.value
        if (s.isExporting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true, errorMessage = null) }
            val bmp = withContext(Dispatchers.Default) {
                AtelierRenderer.renderBitmap(1080, s.bgHex, s.strokes, s.layers)
            }
            AtelierRenderer.savePngToPictures(context, bmp, s.title)
                .onSuccess { fileName ->
                    _uiState.update {
                        it.copy(isExporting = false, statusMessage = "Saved PNG to Pictures/PixelDeck/$fileName")
                    }
                }
                .onFailure { e ->
                    _uiState.update {
                        it.copy(isExporting = false, errorMessage = e.localizedMessage ?: "PNG export failed.")
                    }
                }
        }
    }

    fun exportSvgFile(context: Context) {
        val s = _uiState.value
        if (s.isExporting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true, errorMessage = null) }
            val svg = withContext(Dispatchers.Default) {
                AtelierRenderer.buildSvg(s.title, s.bgHex, s.strokes, s.layers)
            }
            AtelierRenderer.saveSvgToDocuments(context, svg, s.title)
                .onSuccess { fileName ->
                    _uiState.update {
                        it.copy(isExporting = false, statusMessage = "Saved vector SVG to Documents/PixelDeck/$fileName")
                    }
                }
                .onFailure { e ->
                    _uiState.update {
                        it.copy(isExporting = false, errorMessage = e.localizedMessage ?: "SVG export failed.")
                    }
                }
        }
    }

    fun openSvgModal() {
        val s = _uiState.value
        val svg = AtelierRenderer.buildSvg(s.title, s.bgHex, s.strokes, s.layers)
        _uiState.update { it.copy(showSvgModal = true, exportedSvg = svg) }
    }

    fun closeSvgModal() {
        _uiState.update { it.copy(showSvgModal = false) }
    }

    fun saveToVault() {
        val s = _uiState.value
        if (s.strokes.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Draw or generate something before saving to the Vault.") }
            return
        }
        viewModelScope.launch {
            runCatching {
                val thumb = withContext(Dispatchers.Default) {
                    AtelierRenderer.renderBitmap(256, s.bgHex, s.strokes, s.layers)
                }
                val artwork = SavedAtelierArtwork(
                    id = "${System.currentTimeMillis()}",
                    title = s.title.ifBlank { "Untitled Canvas" },
                    artistNote = s.artistNote,
                    style = s.activeStyle,
                    bgHex = s.bgHex,
                    motionMode = s.motionMode,
                    layers = s.layers,
                    strokes = s.strokes,
                    createdAt = System.currentTimeMillis(),
                    thumbnailPath = ""
                )
                repository.saveAtelierArtwork(artwork, thumb)
            }.onSuccess { saved ->
                _uiState.update { it.copy(statusMessage = "Saved \"${saved.title}\" (${saved.style.label}) to Vault!") }
            }.onFailure { e ->
                Log.e(TAG, "Failed saving Atelier artwork", e)
                _uiState.update { it.copy(errorMessage = e.localizedMessage ?: "Could not save artwork.") }
            }
        }
    }

    fun loadSavedArtwork(saved: SavedAtelierArtwork) {
        pushHistory(_uiState.value.strokes)
        _uiState.update {
            it.copy(
                title = saved.title,
                artistNote = saved.artistNote,
                bgHex = saved.bgHex,
                activeStyle = saved.style,
                selectedPresetId = null,
                strokes = saved.strokes,
                layers = saved.layers,
                motionMode = saved.motionMode,
                timelineProgress = 1f,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                errorMessage = null,
                statusMessage = "Loaded \"${saved.title}\" from Vault"
            )
        }
    }

    fun exportLoopVideo(
        context: Context,
        fps: Int = 24,
        audioPcm: ShortArray? = null
    ) {
        val s = _uiState.value
        if (s.isRecordingVideo || s.strokes.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isRecordingVideo = true, videoProgress = 0f, errorMessage = null) }
            val result = Mp4LoopRecorder.recordCanvasLoopToMovies(
                context = context,
                title = "atelier_${s.title}",
                width = 512,
                height = 512,
                fps = fps,
                durationSeconds = 4f,
                audioPcmMono = audioPcm,
                onProgress = { prog -> _uiState.update { it.copy(videoProgress = prog) } }
            ) { canvas, w, h, progress, _ ->
                val phase = (progress * 2f * Math.PI).toFloat()
                val trim = if (s.motionMode == AtelierMotionMode.DRAW_ON) {
                    (progress * 1.18f).coerceIn(0f, 1f)
                } else 1f
                val pulse = when (s.motionMode) {
                    AtelierMotionMode.BREATHE -> 1f + 0.045f * kotlin.math.sin(phase)
                    AtelierMotionMode.BEAT_PULSE -> 1f + 0.06f * kotlin.math.abs(kotlin.math.sin(phase * 2f))
                    else -> 1f
                }
                val angle = if (s.motionMode == AtelierMotionMode.ORBIT) progress * 360f else 0f
                AtelierRenderer.drawArtwork(
                    canvas = canvas,
                    width = w.toFloat(),
                    height = h.toFloat(),
                    bgHex = s.bgHex,
                    strokes = s.strokes,
                    layers = s.layers,
                    trimProgress = trim,
                    showVectorNodes = false,
                    pulseScale = pulse,
                    vortexAngleDeg = angle
                )
            }
            result.onSuccess { fileName ->
                val audioTag = if (audioPcm != null) " (with audio)" else ""
                _uiState.update {
                    it.copy(
                        isRecordingVideo = false,
                        videoProgress = 1f,
                        statusMessage = "Looping MP4$audioTag saved to Movies/PixelDeck/$fileName"
                    )
                }
            }.onFailure { err ->
                Log.e(TAG, "Atelier MP4 export failed", err)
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

    fun renderForVoxelBridge(): android.graphics.Bitmap {
        val s = _uiState.value
        return AtelierRenderer.renderBitmap(512, s.bgHex, s.strokes, s.layers)
    }

    fun consumeMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun dismissError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    companion object {
        fun provideFactory(
            aiService: FirebaseAiService,
            repository: StudioRepository
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { AtelierViewModel(aiService, repository) }
        }
    }
}
