package com.example.ui.mosaic

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.ai.FirebaseAiService
import com.example.data.local.MosaicPresetEntity
import com.example.data.local.StudioRepository
import com.example.data.model.CURATED_PALETTES
import com.example.data.model.KineticMotionStyle
import com.example.data.model.MosaicCollectionTheme
import com.example.data.model.MosaicExportFormat
import com.example.data.model.PostmarkStyle
import com.example.data.model.StampMotifFamily
import com.example.data.model.StampPalette
import com.example.data.model.StampTile
import com.example.data.model.decodeLockedTiles
import com.example.data.model.encodeLockedTiles
import com.example.data.model.extractPaletteFromBitmap
import com.example.data.model.generateStampGrid
import com.example.media.Mp4LoopRecorder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.random.Random

private const val TAG = "MosaicViewModel"

data class MosaicUiState(
    val masterSeed: String = "BAUHAUS-1968",
    val rows: Int = 4,
    val cols: Int = 3,
    val paletteId: String = CURATED_PALETTES.first().id,
    val customPalette: StampPalette? = null,
    val organicWeight: Float = 0.55f,
    val perforatedBorders: Boolean = true,
    val postmarkStyle: PostmarkStyle = PostmarkStyle.CIRCULAR,
    val paperGrain: Float = 0.35f,
    // Kinetic Motion Posters
    val kineticEnabled: Boolean = false,
    val motionStyle: KineticMotionStyle = KineticMotionStyle.PULSE,
    // AI Theme & Photo-to-Collection
    val themePrompt: String = "",
    val isGeneratingTheme: Boolean = false,
    val isExtractingPhoto: Boolean = false,
    val activeThemeId: String? = null,
    // Multi-Format Export Studio
    val selectedExportFormat: MosaicExportFormat = MosaicExportFormat.POSTER,
    val isExporting: Boolean = false,
    val isRecordingVideo: Boolean = false,
    val videoProgress: Float = 0f,
    // Tile state
    val lockedTiles: Map<String, StampTile> = emptyMap(),
    val tiles: List<StampTile> = emptyList(),
    val inspectedTile: StampTile? = null,
    val errorMessage: String? = null,
    val statusMessage: String? = null
) {
    val activePalette: StampPalette
        get() = if (customPalette != null && paletteId == customPalette.id) {
            customPalette
        } else {
            CURATED_PALETTES.firstOrNull { it.id == paletteId } ?: CURATED_PALETTES.first()
        }
}

class MosaicViewModel(
    private val repository: StudioRepository,
    private val aiService: FirebaseAiService
) : ViewModel() {

    private val _uiState = MutableStateFlow(MosaicUiState())
    val uiState: StateFlow<MosaicUiState> = _uiState.asStateFlow()

    private var appliedInitialDefaults = false

    init {
        regenerate()
    }

    fun applyDefaultPerforated(enabled: Boolean) {
        if (appliedInitialDefaults) return
        appliedInitialDefaults = true
        _uiState.update { it.copy(perforatedBorders = enabled) }
    }

    private fun regenerate(state: MosaicUiState = _uiState.value) {
        val prunedLocks = state.lockedTiles.filterValues { it.row < state.rows && it.col < state.cols }
        val grid = generateStampGrid(
            masterSeed = state.masterSeed,
            rows = state.rows,
            cols = state.cols,
            paletteId = state.paletteId,
            organicWeight = state.organicWeight,
            lockedTiles = prunedLocks,
            customPalette = state.customPalette
        )
        _uiState.value = state.copy(lockedTiles = prunedLocks, tiles = grid)
    }

    fun onSeedChange(newSeed: String) {
        regenerate(_uiState.value.copy(masterSeed = newSeed.take(24)))
    }

    fun shuffleSeed() {
        val prefixes = listOf("SOLAR", "KYOTO", "TERRA", "STAMP", "ATOM", "MODULAR", "NOVA", "ATELIER")
        val next = "${prefixes.random()}-${Random.nextInt(1000, 9999)}"
        regenerate(_uiState.value.copy(masterSeed = next))
    }

    fun onRowsChange(rows: Int) {
        regenerate(_uiState.value.copy(rows = rows.coerceIn(2, 8)))
    }

    fun onColsChange(cols: Int) {
        regenerate(_uiState.value.copy(cols = cols.coerceIn(2, 6)))
    }

    fun onPaletteSelected(paletteId: String) {
        val current = _uiState.value
        val activeCustom = current.customPalette
        val nextId = if (activeCustom != null && paletteId == activeCustom.id) activeCustom.id else paletteId
        regenerate(current.copy(paletteId = nextId, activeThemeId = null))
    }

    fun onOrganicWeightChange(weight: Float) {
        regenerate(_uiState.value.copy(organicWeight = weight.coerceIn(0f, 1f)))
    }

    fun onPerforatedToggle(enabled: Boolean) {
        _uiState.update { it.copy(perforatedBorders = enabled) }
    }

    fun onPostmarkStyleSelected(style: PostmarkStyle) {
        _uiState.update { it.copy(postmarkStyle = style) }
    }

    fun onPaperGrainChange(grain: Float) {
        _uiState.update { it.copy(paperGrain = grain.coerceIn(0f, 1f)) }
    }

    // Kinetic Motion Controls
    fun toggleKineticMode() {
        _uiState.update {
            val next = !it.kineticEnabled
            it.copy(
                kineticEnabled = next,
                statusMessage = if (next) "Kinetic mode ON — tap Beat or pads to drive motion!" else "Static print view"
            )
        }
    }

    fun onMotionStyleSelected(style: KineticMotionStyle) {
        _uiState.update { it.copy(motionStyle = style, kineticEnabled = true) }
    }

    // Collection Theme Presets & AI Art Direction
    fun applyCollectionTheme(theme: MosaicCollectionTheme) {
        val nextSeed = "${theme.seedPrefix}-${Random.nextInt(100, 999)}"
        regenerate(
            _uiState.value.copy(
                masterSeed = nextSeed,
                paletteId = theme.paletteId,
                organicWeight = theme.organicWeight,
                postmarkStyle = theme.postmarkStyle,
                paperGrain = theme.paperGrain,
                perforatedBorders = theme.perforated,
                activeThemeId = theme.id,
                errorMessage = null,
                statusMessage = "Applied \"${theme.label}\" collection"
            )
        )
    }

    fun onThemePromptChange(value: String) {
        _uiState.update { it.copy(themePrompt = value, errorMessage = null) }
    }

    fun generateAiTheme() {
        val prompt = _uiState.value.themePrompt.trim()
        if (prompt.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Enter a collection theme first (e.g. Retro Kyoto).") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isGeneratingTheme = true, errorMessage = null) }
            try {
                val spec = aiService.generateMosaicCollectionTheme(prompt)
                val palette = spec.toPalette()
                val nextSeed = "${spec.seedPrefix}-${Random.nextInt(100, 999)}"
                regenerate(
                    _uiState.value.copy(
                        masterSeed = nextSeed,
                        paletteId = palette.id,
                        customPalette = palette,
                        organicWeight = spec.organicWeight,
                        postmarkStyle = spec.postmarkStyle,
                        paperGrain = spec.paperGrain,
                        perforatedBorders = spec.perforated,
                        activeThemeId = null,
                        isGeneratingTheme = false,
                        statusMessage = "AI created \"${spec.name}\" stamp collection!"
                    )
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI mosaic theme generation failed", e)
                _uiState.update {
                    it.copy(
                        isGeneratingTheme = false,
                        errorMessage = e.localizedMessage ?: "Could not generate collection theme."
                    )
                }
            }
        }
    }

    // Photo-to-Collection Palette Extraction (Zero-permission Photo Picker URI)
    fun extractPaletteFromPhoto(context: Context, uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isExtractingPhoto = true, errorMessage = null) }
            runCatching {
                val palette = withContext(Dispatchers.IO) {
                    val bmp = context.contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream)
                    } ?: error("Could not decode the selected photo.")
                    val extracted = extractPaletteFromBitmap(bmp, label = "Photo")
                    bmp.recycle()
                    extracted
                }
                palette
            }.onSuccess { palette ->
                val nextSeed = "PHOTO-${Random.nextInt(1000, 9999)}"
                regenerate(
                    _uiState.value.copy(
                        masterSeed = nextSeed,
                        paletteId = palette.id,
                        customPalette = palette,
                        activeThemeId = null,
                        isExtractingPhoto = false,
                        statusMessage = "Extracted 5-color collection palette from your photo!"
                    )
                )
            }.onFailure { e ->
                Log.e(TAG, "Failed extracting photo palette", e)
                _uiState.update {
                    it.copy(
                        isExtractingPhoto = false,
                        errorMessage = e.localizedMessage ?: "Could not read photo colors."
                    )
                }
            }
        }
    }

    fun applyPaletteFromBitmap(bitmap: android.graphics.Bitmap, label: String = "Camera") {
        viewModelScope.launch {
            _uiState.update { it.copy(isExtractingPhoto = true, errorMessage = null) }
            runCatching {
                withContext(Dispatchers.Default) {
                    extractPaletteFromBitmap(bitmap, label = label)
                }
            }.onSuccess { palette ->
                val nextSeed = "CAM-${Random.nextInt(1000, 9999)}"
                regenerate(
                    _uiState.value.copy(
                        masterSeed = nextSeed,
                        paletteId = palette.id,
                        customPalette = palette,
                        activeThemeId = null,
                        isExtractingPhoto = false,
                        statusMessage = "Applied 5-color palette from $label!"
                    )
                )
            }.onFailure { e ->
                _uiState.update {
                    it.copy(
                        isExtractingPhoto = false,
                        errorMessage = e.localizedMessage ?: "Could not read colors from $label."
                    )
                }
            }
        }
    }

    fun applyRemixRecipe(paletteId: String, seed: String, postmark: com.example.data.model.PostmarkStyle) {
        regenerate(
            _uiState.value.copy(
                masterSeed = seed,
                paletteId = paletteId,
                customPalette = null,
                postmarkStyle = postmark,
                activeThemeId = null,
                statusMessage = "Applied remix style \"$seed\" to Mosaic!"
            )
        )
    }

    // Layered Tile Remixing (auto-locks modified tile so shuffles preserve your work)
    private fun updateAndLockTile(tile: StampTile, transform: (StampTile) -> StampTile) {
        val current = _uiState.value
        val updatedTile = transform(tile).copy(isLocked = true)
        val nextLocks = current.lockedTiles.toMutableMap().apply {
            put(updatedTile.key, updatedTile)
        }
        regenerate(
            current.copy(
                lockedTiles = nextLocks,
                inspectedTile = updatedTile
            )
        )
    }

    fun remixTileMotif(tile: StampTile, motif: StampMotifFamily) {
        updateAndLockTile(tile) { it.copy(motif = motif) }
    }

    fun rotateTile(tile: StampTile) {
        updateAndLockTile(tile) { it.copy(rotationQuarter = (it.rotationQuarter + 1) % 4) }
    }

    fun cycleTileColorway(tile: StampTile) {
        val colorCount = _uiState.value.activePalette.colorsHex.size.coerceAtLeast(3)
        updateAndLockTile(tile) {
            it.copy(
                bgIndex = (it.bgIndex + 1) % colorCount,
                primaryIndex = (it.primaryIndex + 1) % colorCount,
                secondaryIndex = (it.secondaryIndex + 1) % colorCount,
                accentIndex = (it.accentIndex + 1) % colorCount
            )
        }
    }

    fun overrideTilePostmark(tile: StampTile, style: PostmarkStyle?) {
        updateAndLockTile(tile) { it.copy(postmarkOverride = style) }
    }

    fun toggleTileLock(tile: StampTile) {
        val current = _uiState.value
        val nextLocks = current.lockedTiles.toMutableMap()
        val locking = !nextLocks.containsKey(tile.key)
        if (locking) {
            nextLocks[tile.key] = tile.copy(isLocked = true)
        } else {
            nextLocks.remove(tile.key)
        }
        val updatedState = current.copy(
            lockedTiles = nextLocks,
            inspectedTile = current.inspectedTile?.let {
                if (it.key == tile.key) it.copy(isLocked = locking) else it
            }
        )
        regenerate(updatedState)
    }

    fun inspectTile(tile: StampTile?) {
        _uiState.update { it.copy(inspectedTile = tile) }
    }

    fun unlockAll() {
        regenerate(_uiState.value.copy(lockedTiles = emptyMap()))
    }

    // Export Format Selector & Dispatcher
    fun onExportFormatSelected(format: MosaicExportFormat) {
        _uiState.update { it.copy(selectedExportFormat = format) }
    }

    fun exportSelectedFormat(context: Context) {
        val s = _uiState.value
        if (s.isExporting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true, errorMessage = null) }
            val result = when (s.selectedExportFormat) {
                MosaicExportFormat.POSTER -> {
                    val bmp = withContext(Dispatchers.Default) {
                        StampCanvasRenderer.renderPosterBitmap(
                            tiles = s.tiles,
                            rows = s.rows,
                            cols = s.cols,
                            perforated = s.perforatedBorders,
                            paletteId = s.paletteId,
                            masterSeed = s.masterSeed,
                            customPalette = s.customPalette,
                            postmarkStyle = s.postmarkStyle,
                            paperGrain = s.paperGrain
                        )
                    }
                    StampCanvasRenderer.saveBitmapToPictures(context, bmp, "poster_${s.masterSeed}")
                        .map { "Poster saved to Pictures/PixelDeck/$it" }
                }
                MosaicExportFormat.WALLPAPER -> {
                    val bmp = withContext(Dispatchers.Default) {
                        StampCanvasRenderer.renderWallpaperBitmap(
                            tiles = s.tiles,
                            rows = s.rows,
                            cols = s.cols,
                            width = 1080,
                            height = 2400,
                            perforated = s.perforatedBorders,
                            paletteId = s.paletteId,
                            customPalette = s.customPalette,
                            postmarkStyle = s.postmarkStyle,
                            paperGrain = s.paperGrain
                        )
                    }
                    StampCanvasRenderer.saveBitmapToPictures(context, bmp, "wallpaper_${s.masterSeed}")
                        .map { "Phone wallpaper saved to Pictures/PixelDeck/$it" }
                }
                MosaicExportFormat.TABLET -> {
                    val bmp = withContext(Dispatchers.Default) {
                        StampCanvasRenderer.renderWallpaperBitmap(
                            tiles = s.tiles,
                            rows = s.rows,
                            cols = s.cols,
                            width = 1920,
                            height = 1200,
                            perforated = s.perforatedBorders,
                            paletteId = s.paletteId,
                            customPalette = s.customPalette,
                            postmarkStyle = s.postmarkStyle,
                            paperGrain = s.paperGrain
                        )
                    }
                    StampCanvasRenderer.saveBitmapToPictures(context, bmp, "wide_${s.masterSeed}")
                        .map { "Wide 16:10 saved to Pictures/PixelDeck/$it" }
                }
                MosaicExportFormat.SEAMLESS -> {
                    val bmp = withContext(Dispatchers.Default) {
                        StampCanvasRenderer.renderSeamlessTileBitmap(
                            tiles = s.tiles,
                            rows = s.rows,
                            cols = s.cols,
                            paletteId = s.paletteId,
                            customPalette = s.customPalette,
                            paperGrain = s.paperGrain
                        )
                    }
                    StampCanvasRenderer.saveBitmapToPictures(context, bmp, "tile_${s.masterSeed}")
                        .map { "Seamless tile saved to Pictures/PixelDeck/$it" }
                }
                MosaicExportFormat.STAMP_SHEET_PDF -> {
                    StampCanvasRenderer.saveStampSheetPdf(
                        context = context,
                        tiles = s.tiles,
                        rows = s.rows,
                        cols = s.cols,
                        perforated = s.perforatedBorders,
                        paletteId = s.paletteId,
                        masterSeed = s.masterSeed,
                        customPalette = s.customPalette,
                        postmarkStyle = s.postmarkStyle,
                        paperGrain = s.paperGrain
                    ).map { "Print Sheet PDF saved to Documents/PixelDeck/$it" }
                }
            }

            result.onSuccess { msg ->
                _uiState.update { it.copy(isExporting = false, statusMessage = msg) }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isExporting = false,
                        errorMessage = err.localizedMessage ?: "Export failed."
                    )
                }
            }
        }
    }

    fun exportSingleStamp(context: Context, tile: StampTile) {
        val s = _uiState.value
        viewModelScope.launch {
            val bitmap = withContext(Dispatchers.Default) {
                StampCanvasRenderer.renderSingleStampBitmap(
                    tile = tile,
                    perforated = s.perforatedBorders,
                    customPalette = s.customPalette,
                    postmarkStyle = s.postmarkStyle,
                    paperGrain = s.paperGrain
                )
            }
            val result = StampCanvasRenderer.saveBitmapToPictures(context, bitmap, "stamp_${tile.tileSeed}")
            result.onSuccess { fileName ->
                _uiState.update { it.copy(statusMessage = "720×720 icon stamp saved to Pictures/PixelDeck/$fileName") }
            }.onFailure { err ->
                _uiState.update { it.copy(errorMessage = "Export failed: ${err.localizedMessage}") }
            }
        }
    }

    fun exportLoopVideo(
        context: Context,
        fps: Int = 24,
        audioPcm: ShortArray? = null
    ) {
        val s = _uiState.value
        if (s.isRecordingVideo) return
        viewModelScope.launch {
            _uiState.update { it.copy(isRecordingVideo = true, videoProgress = 0f, errorMessage = null) }
            val result = Mp4LoopRecorder.recordCanvasLoopToMovies(
                context = context,
                title = "mosaic_${s.masterSeed}",
                width = 512,
                height = 512,
                fps = fps,
                durationSeconds = 3.5f,
                audioPcmMono = audioPcm,
                onProgress = { prog -> _uiState.update { it.copy(videoProgress = prog) } }
            ) { canvas, w, h, progress, _ ->
                val phase = (progress * 2f * Math.PI).toFloat()
                StampCanvasRenderer.drawKineticFrame(
                    canvas = canvas,
                    width = w,
                    height = h,
                    tiles = s.tiles,
                    rows = s.rows,
                    cols = s.cols,
                    perforated = s.perforatedBorders,
                    paletteId = s.paletteId,
                    customPalette = s.customPalette,
                    postmarkStyle = s.postmarkStyle,
                    paperGrain = s.paperGrain,
                    motionStyle = s.motionStyle,
                    phase = phase,
                    beatEnergy = 0.25f + 0.35f * kotlin.math.abs(kotlin.math.sin(phase * 2f))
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
                Log.e(TAG, "Mosaic MP4 export failed", err)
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

    fun savePreset() {
        val s = _uiState.value
        viewModelScope.launch {
            runCatching {
                val thumb = withContext(Dispatchers.Default) {
                    val full = StampCanvasRenderer.renderPosterBitmap(
                        tiles = s.tiles,
                        rows = s.rows,
                        cols = s.cols,
                        perforated = s.perforatedBorders,
                        paletteId = s.paletteId,
                        masterSeed = s.masterSeed,
                        customPalette = s.customPalette,
                        postmarkStyle = s.postmarkStyle,
                        paperGrain = s.paperGrain
                    )
                    android.graphics.Bitmap.createScaledBitmap(full, 220, 220, true)
                }
                val paletteName = s.activePalette.name
                repository.saveMosaicPreset(
                    entity = MosaicPresetEntity(
                        title = "$paletteName · ${s.masterSeed}",
                        masterSeed = s.masterSeed,
                        rows = s.rows,
                        cols = s.cols,
                        paletteId = s.paletteId,
                        organicWeight = s.organicWeight,
                        perforatedBorders = s.perforatedBorders,
                        lockedTilesJson = encodeLockedTiles(s.lockedTiles)
                    ),
                    thumbnail = thumb
                )
            }.onSuccess {
                _uiState.update { it.copy(statusMessage = "Saved mosaic preset \"${s.masterSeed}\"") }
            }.onFailure { e ->
                Log.e(TAG, "Failed saving mosaic preset", e)
                _uiState.update { it.copy(errorMessage = "Save failed: ${e.localizedMessage}") }
            }
        }
    }

    fun loadPreset(entity: MosaicPresetEntity) {
        val locks = decodeLockedTiles(entity.lockedTilesJson)
        val firstCustom = locks.values.firstOrNull { !it.customPaletteHex.isNullOrEmpty() }
        val restoredCustom = firstCustom?.let {
            StampPalette(
                id = it.paletteId,
                name = "Saved",
                paperHex = it.customPaperHex ?: "#F3ECE1",
                colorsHex = it.customPaletteHex.orEmpty(),
                isCustom = true
            )
        }
        regenerate(
            MosaicUiState(
                masterSeed = entity.masterSeed,
                rows = entity.rows.coerceIn(2, 8),
                cols = entity.cols.coerceIn(2, 6),
                paletteId = entity.paletteId,
                customPalette = restoredCustom,
                organicWeight = entity.organicWeight.coerceIn(0f, 1f),
                perforatedBorders = entity.perforatedBorders,
                lockedTiles = locks,
                statusMessage = "Loaded preset \"${entity.masterSeed}\""
            )
        )
    }

    fun consumeMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun dismissError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    companion object {
        fun provideFactory(
            repository: StudioRepository,
            aiService: FirebaseAiService
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { MosaicViewModel(repository, aiService) }
        }
    }
}
