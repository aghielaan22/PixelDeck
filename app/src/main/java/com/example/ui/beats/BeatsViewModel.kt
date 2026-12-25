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

    fun toggleStep(padIndex: Int, stepIndex: Int) {
        _uiState.update { state ->
            val newPattern = state.activeKit.pattern.mapIndexed { pIdx, row ->
                if (pIdx != padIndex) row else row.mapIndexed { sIdx, value ->
                    if (sIdx == stepIndex) !value else value
                }
            }
            val updated = state.activeKit.copy(pattern = newPattern)
            synthEngine.updateKit(updated)
            state.copy(activeKit = updated)
        }
    }

    fun clearPattern() {
        _uiState.update { state ->
            val updated = state.activeKit.copy(pattern = List(8) { List(16) { false } })
            synthEngine.updateKit(updated)
            state.copy(activeKit = updated)
        }
    }

    fun randomizePattern() {
        _uiState.update { state ->
            val newPattern = List(8) { pIdx ->
                val density = when (pIdx) {
                    0 -> 0.28f // kick-ish
                    1 -> 0.18f // snare-ish
                    2 -> 0.45f // hat-ish
                    else -> 0.20f
                }
                List(16) { sIdx ->
                    if (pIdx == 0 && sIdx % 4 == 0) Random.nextFloat() < 0.78f
                    else if (pIdx == 1 && (sIdx == 4 || sIdx == 12)) Random.nextFloat() < 0.85f
                    else Random.nextFloat() < density
                }
            }
            val updated = state.activeKit.copy(pattern = newPattern)
            synthEngine.updateKit(updated)
            state.copy(activeKit = updated, statusMessage = "Shuffled 16-step beat pattern")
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
                val newKit = aiService.generateSynthKit(targetPrompt, bitMode)
                synthEngine.updateKit(newKit)
                _uiState.update {
                    it.copy(
                        activeKit = newKit,
                        selectedBitMode = newKit.bitMode,
                        isGeneratingKit = false,
                        statusMessage = "Loaded kit: ${newKit.name}"
                    )
                }
                // Fire a subtle audition hit on pad 0 so the user feels the new kit immediately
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
                _uiState.update { it.copy(statusMessage = "Saved \"${kit.name}\" to local vault") }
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
                        statusMessage = "Exported WAV to Music/PixelDeck/$fileName"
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
