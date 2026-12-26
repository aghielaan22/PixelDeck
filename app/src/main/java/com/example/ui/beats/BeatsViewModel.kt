package com.example.ui.beats

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.ai.FirebaseAiService
import com.example.data.audio.PadTelemetry
import com.example.data.audio.RetroSynthEngine
import com.example.data.local.StudioRepository
import com.example.data.local.SynthKitEntity
import com.example.data.model.SynthKit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.random.Random

private const val TAG = "BeatsViewModel"

data class BeatsUiState(
    val activeKit: SynthKit = SynthKit.defaultArcadeKit(),
    val promptInput: String = "Chiptune Boss Battle",
    val selectedBitMode: String = "8-BIT",
    val isLoopPlaying: Boolean = false,
    val isGeneratingKit: Boolean = false,
    val isExportingWav: Boolean = false,
    val isExportingSongWav: Boolean = false,
    val isExportingStems: Boolean = false,
    val showSequencerSheet: Boolean = false,
    val errorMessage: String? = null,
    val statusMessage: String? = null
)

class BeatsViewModel(
    private val aiService: FirebaseAiService,
    private val synthEngine: RetroSynthEngine,
    private val repository: StudioRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(BeatsUiState())
    val uiState: StateFlow<BeatsUiState> = _uiState.asStateFlow()

    val telemetry: StateFlow<PadTelemetry> = synthEngine.telemetry

    private var appliedInitialDefaults = false
    private val tapTimestamps = ArrayDeque<Long>()
    private val grooveTapStartMs = mutableListOf<Long>()

    init {
        synthEngine.updateKit(_uiState.value.activeKit)
    }

    fun applyDefaultBitMode(mode: String) {
        if (appliedInitialDefaults) return
        appliedInitialDefaults = true
        if (mode == "8-BIT" || mode == "16-BIT") {
            onBitModeSelected(mode)
        }
    }

    fun onPromptChange(value: String) {
        _uiState.update { it.copy(promptInput = value, errorMessage = null) }
    }

    fun onBitModeSelected(mode: String) {
        _uiState.update { state ->
            val updated = state.activeKit.copy(bitMode = mode)
            synthEngine.updateKit(updated)
            state.copy(selectedBitMode = mode, activeKit = updated)
        }
    }

    fun triggerPad(padIndex: Int) {
        synthEngine.triggerPad(padIndex)
    }

    fun setXyFx(cutoff: Float, drive: Float, active: Boolean) {
        synthEngine.setXyFx(cutoff, drive, active)
    }

    fun renderActiveKitPcm(durationSec: Float): ShortArray =
        synthEngine.renderLoopPcm(_uiState.value.activeKit, durationSec)

    /**
     * Captures rhythmic taps and quantizes them into a fresh 16-step Kick row
     * on the active pattern bank for instant tap-to-beat authoring.
     */
    fun tapGrooveToPattern() {
        val now = System.currentTimeMillis()
        if (grooveTapStartMs.isNotEmpty() && now - grooveTapStartMs.last() > 2600L) {
            grooveTapStartMs.clear()
        }
        grooveTapStartMs.add(now)
        triggerPad(0)
        if (grooveTapStartMs.size >= 2) {
            val first = grooveTapStartMs.first()
            val bpm = _uiState.value.activeKit.bpm.coerceIn(70, 190)
            val barMs = (60_000f / bpm) * 4f
            val row = MutableList(16) { false }
            grooveTapStartMs.forEach { ts ->
                val rel = ((ts - first) % barMs.toLong()).toFloat() / barMs
                val step = (rel * 16f).toInt().coerceIn(0, 15)
                row[step] = true
            }
            _uiState.update { state ->
                val kit = state.activeKit
                val bankIdx = kit.activeBankIndex
                val updatedBanks = kit.banks.toMutableList()
                val bankPat = kit.bankPattern(bankIdx).mapIndexed { idx, existing ->
                    if (idx == 0) row else existing
                }
                while (updatedBanks.size <= bankIdx) updatedBanks.add(bankPat)
                updatedBanks[bankIdx] = bankPat
                val updatedKit = kit.copy(
                    banks = updatedBanks,
                    pattern = if (bankIdx == 0) bankPat else kit.pattern
                )
                synthEngine.updateKit(updatedKit)
                state.copy(
                    activeKit = updatedKit,
                    statusMessage = "Quantized ${grooveTapStartMs.size} taps onto Kick track!"
                )
            }
        }
    }

    fun toggleLoop() {
        val next = !_uiState.value.isLoopPlaying
        synthEngine.setLoopPlaying(next)
        _uiState.update { it.copy(isLoopPlaying = next) }
    }

    fun stopAll() {
        synthEngine.stopAll()
        _uiState.update { it.copy(isLoopPlaying = false, statusMessage = "Playback stopped") }
    }

    fun toggleRecording() {
        val recordingNow = synthEngine.toggleRecording()
        if (recordingNow && !_uiState.value.isLoopPlaying) {
            _uiState.update { it.copy(statusMessage = "Recording live take...") }
        } else if (recordingNow) {
            _uiState.update { it.copy(statusMessage = "Recording loop + live pads...") }
        } else {
            _uiState.update { it.copy(statusMessage = "Take captured — ready to export WAV") }
        }
    }

    fun adjustBpm(delta: Int) {
        _uiState.update { state ->
            val nextBpm = (state.activeKit.bpm + delta).coerceIn(70, 190)
            val updated = state.activeKit.copy(bpm = nextBpm)
            synthEngine.updateKit(updated)
            state.copy(activeKit = updated)
        }
    }

    fun applyRemixRecipe(name: String, prompt: String, bitMode: String, bpm: Int, swing: Float) {
        _uiState.update { state ->
            val updated = state.activeKit.copy(
                name = name,
                genrePrompt = prompt,
                bitMode = bitMode,
                bpm = bpm.coerceIn(70, 190),
                swing = swing.coerceIn(0f, 0.42f)
            )
            synthEngine.updateKit(updated)
            state.copy(
                activeKit = updated,
                promptInput = prompt,
                selectedBitMode = bitMode,
                statusMessage = "Loaded remix kit \"$name\" ($bpm BPM)"
            )
        }
    }

    fun tapTempo() {
        val now = System.currentTimeMillis()
        if (tapTimestamps.isNotEmpty() && now - tapTimestamps.last() > 2200L) {
            tapTimestamps.clear()
        }
        tapTimestamps.addLast(now)
        while (tapTimestamps.size > 5) {
            tapTimestamps.removeFirst()
        }
        if (tapTimestamps.size >= 2) {
            val intervals = tapTimestamps.zipWithNext { a, b -> b - a }
            val avgMs = intervals.average()
            val bpm = (60_000.0 / avgMs).toInt().coerceIn(70, 190)
            _uiState.update { state ->
                val updated = state.activeKit.copy(bpm = bpm)
                synthEngine.updateKit(updated)
                state.copy(activeKit = updated)
            }
        }
    }

    fun onSwingChange(swing: Float) {
        _uiState.update { state ->
            val updated = state.activeKit.copy(swing = swing.coerceIn(0f, 0.42f))
            synthEngine.updateKit(updated)
            state.copy(activeKit = updated)
        }
    }

    // Pattern Banks A / B / C / D
    fun selectBank(bankIndex: Int) {
        _uiState.update { state ->
            val updated = state.activeKit.withActiveBank(bankIndex)
            synthEngine.updateKit(updated)
            state.copy(activeKit = updated)
        }
    }

    fun copyActiveBankToNext() {
        _uiState.update { state ->
            val cur = state.activeKit.activeBankIndex.coerceIn(0, 3)
            val target = (cur + 1) % 4
            val banks = SynthKit.ensureFourBanks(state.activeKit.banks, state.activeKit.pattern).toMutableList()
            banks[target] = state.activeKit.pattern.map { it.toList() }
            val updated = state.activeKit.copy(
                banks = banks,
                activeBankIndex = target,
                pattern = banks[target]
            )
            synthEngine.updateKit(updated)
            val label = SynthKit.BANK_LABELS[target]
            state.copy(activeKit = updated, statusMessage = "Copied to Bank $label")
        }
    }

    // Song Chain controls
    fun toggleChainMode() {
        _uiState.update { state ->
            val next = !state.activeKit.chainModeEnabled
            val updated = state.activeKit.copy(chainModeEnabled = next)
            synthEngine.updateKit(updated)
            state.copy(
                activeKit = updated,
                statusMessage = if (next) "Song Chain ON (${updated.songChain.size} bars)" else "Looping single bank"
            )
        }
    }

    fun appendBankToChain(bankIndex: Int) {
        _uiState.update { state ->
            if (state.activeKit.songChain.size >= 16) {
                return@update state.copy(statusMessage = "Song chain max is 16 bars")
            }
            val nextChain = state.activeKit.songChain + bankIndex.coerceIn(0, 3)
            val updated = state.activeKit.copy(songChain = nextChain)
            synthEngine.updateKit(updated)
            state.copy(activeKit = updated)
        }
    }

    fun removeLastFromChain() {
        _uiState.update { state ->
            if (state.activeKit.songChain.size <= 1) return@update state
            val nextChain = state.activeKit.songChain.dropLast(1)
            val updated = state.activeKit.copy(songChain = nextChain)
            synthEngine.updateKit(updated)
            state.copy(activeKit = updated)
        }
    }

    fun resetChain() {
        _uiState.update { state ->
            val updated = state.activeKit.copy(songChain = listOf(0, 0, 1, 2, 3))
            synthEngine.updateKit(updated)
            state.copy(activeKit = updated)
        }
    }

    fun toggleStep(padIndex: Int, stepIndex: Int) {
        _uiState.update { state ->
            val newPattern = state.activeKit.pattern.mapIndexed { pIdx, row ->
                if (pIdx != padIndex) row else row.mapIndexed { sIdx, value ->
                    if (sIdx == stepIndex) !value else value
                }
            }
            val updated = state.activeKit.withUpdatedActivePattern(newPattern)
            synthEngine.updateKit(updated)
            state.copy(activeKit = updated)
        }
    }

    fun clearPattern() {
        _uiState.update { state ->
            val updated = state.activeKit.withUpdatedActivePattern(List(8) { List(16) { false } })
            synthEngine.updateKit(updated)
            state.copy(activeKit = updated)
        }
    }

    fun randomizePattern() {
        _uiState.update { state ->
            val newPattern = List(8) { pIdx ->
                val density = when (pIdx) {
                    0 -> 0.28f
                    1 -> 0.18f
                    2 -> 0.45f
                    else -> 0.20f
                }
                List(16) { sIdx ->
                    if (pIdx == 0 && sIdx % 4 == 0) Random.nextFloat() < 0.78f
                    else if (pIdx == 1 && (sIdx == 4 || sIdx == 12)) Random.nextFloat() < 0.85f
                    else Random.nextFloat() < density
                }
            }
            val updated = state.activeKit.withUpdatedActivePattern(newPattern)
            synthEngine.updateKit(updated)
            val bankLabel = SynthKit.BANK_LABELS[updated.activeBankIndex.coerceIn(0, 3)]
            state.copy(activeKit = updated, statusMessage = "Shuffled Bank $bankLabel pattern")
        }
    }

    fun setSequencerSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(showSequencerSheet = visible) }
    }

    fun generateKit(overridePrompt: String? = null) {
        val targetPrompt = (overridePrompt ?: _uiState.value.promptInput).trim()
        if (targetPrompt.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Enter a genre or mood first.") }
            return
        }
        val bitMode = _uiState.value.selectedBitMode
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    promptInput = targetPrompt,
                    isGeneratingKit = true,
                    errorMessage = null,
                    statusMessage = null
                )
            }
            try {
                val rawKit = aiService.generateSynthKit(targetPrompt, bitMode)
                val newKit = rawKit.copy(
                    banks = SynthKit.defaultBanksFrom(rawKit.pattern),
                    activeBankIndex = 0,
                    songChain = listOf(0, 0, 1, 2, 3),
                    swing = _uiState.value.activeKit.swing
                )
                synthEngine.updateKit(newKit)
                _uiState.update {
                    it.copy(
                        activeKit = newKit,
                        selectedBitMode = newKit.bitMode,
                        isGeneratingKit = false,
                        statusMessage = "Loaded kit: ${newKit.name} (4 banks ready)"
                    )
                }
                synthEngine.triggerPad(0)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Synth kit generation timed out", e)
                _uiState.update {
                    it.copy(
                        isGeneratingKit = false,
                        errorMessage = "Kit generation timed out. Try again in a moment."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Synth kit generation failed", e)
                _uiState.update {
                    it.copy(
                        isGeneratingKit = false,
                        errorMessage = e.localizedMessage ?: "Failed to generate synth kit."
                    )
                }
            }
        }
    }

    fun saveCurrentKit() {
        val kit = _uiState.value.activeKit
        viewModelScope.launch {
            try {
                repository.saveSynthKit(kit.toEntity())
                _uiState.update { it.copy(statusMessage = "Saved \"${kit.name}\" (4 banks + chain) to Vault") }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to save kit", e)
                _uiState.update { it.copy(errorMessage = e.localizedMessage ?: "Could not save kit.") }
            }
        }
    }

    fun loadSavedKit(entity: SynthKitEntity) {
        runCatching { SynthKit.fromEntity(entity) }
            .onSuccess { kit ->
                synthEngine.updateKit(kit)
                _uiState.update {
                    it.copy(
                        activeKit = kit,
                        promptInput = kit.genrePrompt,
                        selectedBitMode = kit.bitMode,
                        statusMessage = "Loaded \"${kit.name}\"",
                        errorMessage = null
                    )
                }
            }
            .onFailure { e ->
                _uiState.update { it.copy(errorMessage = "Could not load saved kit: ${e.message}") }
            }
    }

    fun exportWav(context: Context) {
        if (_uiState.value.isExportingWav) return
        viewModelScope.launch {
            _uiState.update { it.copy(isExportingWav = true, errorMessage = null) }
            val result = synthEngine.exportWavToMediaStore(context, _uiState.value.activeKit.name)
            result.onSuccess { fileName ->
                _uiState.update {
                    it.copy(
                        isExportingWav = false,
                        statusMessage = "Exported take to Music/PixelDeck/$fileName"
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isExportingWav = false,
                        errorMessage = err.localizedMessage ?: "Could not export WAV file."
                    )
                }
            }
        }
    }

    fun exportSongWav(context: Context) {
        if (_uiState.value.isExportingSongWav) return
        viewModelScope.launch {
            _uiState.update { it.copy(isExportingSongWav = true, errorMessage = null) }
            val result = synthEngine.exportSongWavToMediaStore(context, _uiState.value.activeKit)
            result.onSuccess { fileName ->
                _uiState.update {
                    it.copy(
                        isExportingSongWav = false,
                        statusMessage = "Exported Song Chain WAV to Music/PixelDeck/$fileName"
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isExportingSongWav = false,
                        errorMessage = err.localizedMessage ?: "Could not export song WAV."
                    )
                }
            }
        }
    }

    fun exportPadStems(context: Context) {
        if (_uiState.value.isExportingStems) return
        viewModelScope.launch {
            _uiState.update { it.copy(isExportingStems = true, errorMessage = null) }
            val result = synthEngine.exportPadStemsToMediaStore(context, _uiState.value.activeKit)
            result.onSuccess { count ->
                _uiState.update {
                    it.copy(
                        isExportingStems = false,
                        statusMessage = "Exported $count pad WAV stems to Music/PixelDeck/Stems/"
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isExportingStems = false,
                        errorMessage = err.localizedMessage ?: "Could not export pad stems."
                    )
                }
            }
        }
    }

    fun consumeMessages() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun dismissError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    companion object {
        fun provideFactory(
            aiService: FirebaseAiService,
            synthEngine: RetroSynthEngine,
            repository: StudioRepository
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { BeatsViewModel(aiService, synthEngine, repository) }
        }
    }
}
