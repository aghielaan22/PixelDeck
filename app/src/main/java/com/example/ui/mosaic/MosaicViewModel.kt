package com.example.ui.mosaic

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.local.MosaicPresetEntity
import com.example.data.local.StudioRepository
import com.example.data.model.CURATED_PALETTES
import com.example.data.model.StampTile
import com.example.data.model.decodeLockedTiles
import com.example.data.model.encodeLockedTiles
import com.example.data.model.generateStampGrid
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.random.Random

private const val TAG = "MosaicViewModel"

data class MosaicUiState(
    val masterSeed: String = "BAUHAUS-1968",
    val rows: Int = 4,
    val cols: Int = 3,
    val paletteId: String = CURATED_PALETTES.first().id,
    val organicWeight: Float = 0.55f,
    val perforatedBorders: Boolean = true,
    val lockedTiles: Map<String, StampTile> = emptyMap(),
    val tiles: List<StampTile> = emptyList(),
    val inspectedTile: StampTile? = null,
    val isExporting: Boolean = false,
    val statusMessage: String? = null
)

class MosaicViewModel(
    private val repository: StudioRepository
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
            lockedTiles = prunedLocks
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
        regenerate(_uiState.value.copy(paletteId = paletteId))
    }

    fun onOrganicWeightChange(weight: Float) {
        regenerate(_uiState.value.copy(organicWeight = weight.coerceIn(0f, 1f)))
    }

    fun onPerforatedToggle(enabled: Boolean) {
        _uiState.update { it.copy(perforatedBorders = enabled) }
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

    fun savePreset() {
        val s = _uiState.value
        viewModelScope.launch {
            runCatching {
                val paletteName = CURATED_PALETTES.firstOrNull { it.id == s.paletteId }?.name ?: "Custom"
                repository.saveMosaicPreset(
                    MosaicPresetEntity(
                        title = "${paletteName} · ${s.masterSeed}",
                        masterSeed = s.masterSeed,
                        rows = s.rows,
                        cols = s.cols,
                        paletteId = s.paletteId,
                        organicWeight = s.organicWeight,
                        perforatedBorders = s.perforatedBorders,
                        lockedTilesJson = encodeLockedTiles(s.lockedTiles)
                    )
                )
            }.onSuccess {
                _uiState.update { it.copy(statusMessage = "Saved mosaic preset \"${s.masterSeed}\"") }
            }.onFailure { e ->
                Log.e(TAG, "Failed saving mosaic preset", e)
                _uiState.update { it.copy(statusMessage = "Save failed: ${e.localizedMessage}") }
            }
        }
    }

    fun loadPreset(entity: MosaicPresetEntity) {
        val locks = decodeLockedTiles(entity.lockedTilesJson)
        regenerate(
            MosaicUiState(
                masterSeed = entity.masterSeed,
                rows = entity.rows.coerceIn(2, 8),
                cols = entity.cols.coerceIn(2, 6),
                paletteId = entity.paletteId,
                organicWeight = entity.organicWeight.coerceIn(0f, 1f),
                perforatedBorders = entity.perforatedBorders,
                lockedTiles = locks,
                statusMessage = "Loaded preset \"${entity.masterSeed}\""
            )
        )
    }

    fun exportPoster(context: Context) {
        val s = _uiState.value
        if (s.isExporting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true) }
            val bitmap = StampCanvasRenderer.renderPosterBitmap(
                tiles = s.tiles,
                rows = s.rows,
                cols = s.cols,
                perforated = s.perforatedBorders,
                paletteId = s.paletteId,
                masterSeed = s.masterSeed
            )
            val result = StampCanvasRenderer.saveBitmapToPictures(context, bitmap, "poster_${s.masterSeed}")
            result.onSuccess { fileName ->
                _uiState.update {
                    it.copy(
                        isExporting = false,
                        statusMessage = "Poster saved to Pictures/PixelDeck/$fileName"
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isExporting = false,
                        statusMessage = "Export failed: ${err.localizedMessage}"
                    )
                }
            }
        }
    }

    fun exportSingleStamp(context: Context, tile: StampTile) {
        val s = _uiState.value
        viewModelScope.launch {
            val bitmap = StampCanvasRenderer.renderSingleStampBitmap(tile, s.perforatedBorders)
            val result = StampCanvasRenderer.saveBitmapToPictures(context, bitmap, "stamp_${tile.tileSeed}")
            result.onSuccess { fileName ->
                _uiState.update { it.copy(statusMessage = "Stamp saved to Pictures/PixelDeck/$fileName") }
            }.onFailure { err ->
                _uiState.update { it.copy(statusMessage = "Export failed: ${err.localizedMessage}") }
            }
        }
    }

    fun consumeMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    companion object {
        fun provideFactory(repository: StudioRepository): ViewModelProvider.Factory = viewModelFactory {
            initializer { MosaicViewModel(repository) }
        }
    }
}
