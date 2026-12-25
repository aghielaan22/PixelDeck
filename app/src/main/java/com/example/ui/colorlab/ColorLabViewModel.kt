package com.example.ui.colorlab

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
import com.example.data.model.COLOR_LAB_PRESETS
import com.example.data.model.ColorGrade
import com.example.data.model.ColorPresetLook
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "ColorLabViewModel"

data class ColorLabUiState(
    val sourceLabel: String = "No image loaded yet",
    val sourceBitmap: Bitmap? = null,
    val gradedBitmap: Bitmap? = null,
    val histogram: RgbHistogramData = RgbHistogramData(),
    val grade: ColorGrade = COLOR_LAB_PRESETS.first().grade,
    val selectedPresetId: String = COLOR_LAB_PRESETS.first().id,
    val splitPos: Float = 0.5f,
    val showBeforeAfter: Boolean = true,
    val moodPrompt: String = "Rainy Tokyo midnight neon",
    val isGeneratingAiLook: Boolean = false,
    val isExporting: Boolean = false,
    val errorMessage: String? = null,
    val statusMessage: String? = null
)

class ColorLabViewModel(
    private val aiService: FirebaseAiService
) : ViewModel() {

    private val _uiState = MutableStateFlow(ColorLabUiState())
    val uiState: StateFlow<ColorLabUiState> = _uiState.asStateFlow()

    fun loadSourceBitmap(bitmap: Bitmap, label: String) {
        viewModelScope.launch {
            val scaled = withContext(Dispatchers.Default) {
                val largest = maxOf(bitmap.width, bitmap.height).coerceAtLeast(1)
                if (largest > 1080) {
                    val f = 1080f / largest.toFloat()
                    Bitmap.createScaledBitmap(bitmap, (bitmap.width * f).toInt().coerceAtLeast(1), (bitmap.height * f).toInt().coerceAtLeast(1), true)
                } else bitmap
            }
            _uiState.update { it.copy(sourceBitmap = scaled, sourceLabel = label, errorMessage = null, statusMessage = "Loaded \"$label\" into Color Lab") }
            reprocess()
        }
    }

    fun loadFromPhotoUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream)
                    } ?: error("Could not decode photo.")
                }
            }.onSuccess { bmp ->
                loadSourceBitmap(bmp, "Device Photo")
            }.onFailure { e ->
                _uiState.update { it.copy(errorMessage = e.localizedMessage ?: "Failed loading photo.") }
            }
        }
    }

    fun applyPreset(preset: ColorPresetLook) {
        _uiState.update { it.copy(grade = preset.grade, selectedPresetId = preset.id) }
        reprocess()
    }

    fun updateGrade(transform: (ColorGrade) -> ColorGrade) {
        _uiState.update { it.copy(grade = transform(it.grade), selectedPresetId = "custom") }
        reprocess()
    }

    fun resetGrade() {
        applyPreset(COLOR_LAB_PRESETS.first())
    }

    fun onSplitPosChange(pos: Float) {
        _uiState.update { it.copy(splitPos = pos.coerceIn(0.05f, 0.95f)) }
    }

    fun toggleBeforeAfter() {
        _uiState.update { it.copy(showBeforeAfter = !it.showBeforeAfter) }
    }

    fun onMoodPromptChange(value: String) {
        _uiState.update { it.copy(moodPrompt = value, errorMessage = null) }
    }

    fun generateAiLook() {
        val prompt = _uiState.value.moodPrompt.trim()
        if (prompt.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Describe a mood or film style first.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isGeneratingAiLook = true, errorMessage = null) }
            try {
                val aiGrade = aiService.generateColorGrade(prompt)
                _uiState.update {
                    it.copy(
                        grade = aiGrade,
                        selectedPresetId = "ai",
                        isGeneratingAiLook = false,
                        statusMessage = "Applied AI grade: \"${aiGrade.name}\""
                    )
                }
                reprocess()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI grade failed", e)
                _uiState.update {
                    it.copy(isGeneratingAiLook = false, errorMessage = e.localizedMessage ?: "AI grade failed.")
                }
            }
        }
    }

    private fun reprocess() {
        val s = _uiState.value
        val src = s.sourceBitmap ?: return
        viewModelScope.launch {
            val (graded, hist) = withContext(Dispatchers.Default) {
                val g = ColorLabRenderer.renderGradedBitmap(src, s.grade, maxDim = 640)
                val h = ColorLabRenderer.computeHistogram(g)
                g to h
            }
            _uiState.update { it.copy(gradedBitmap = graded, histogram = hist) }
        }
    }

    fun exportPng(context: Context) {
        val s = _uiState.value
        val src = s.sourceBitmap ?: run {
            _uiState.update { it.copy(errorMessage = "Load an image or studio render first.") }
            return
        }
        if (s.isExporting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true, errorMessage = null) }
            val hiRes = withContext(Dispatchers.Default) {
                ColorLabRenderer.renderGradedBitmap(src, s.grade, maxDim = 1440)
            }
            ColorLabRenderer.savePngToPictures(context, hiRes, "colorlab_${s.grade.name}")
                .onSuccess { fileName ->
                    _uiState.update { it.copy(isExporting = false, statusMessage = "Saved graded PNG to Pictures/PixelDeck/$fileName") }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isExporting = false, errorMessage = err.localizedMessage ?: "Export failed.") }
                }
        }
    }

    fun latestGradedBitmap(): Bitmap? = _uiState.value.gradedBitmap ?: _uiState.value.sourceBitmap

    fun consumeMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun dismissError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    companion object {
        fun provideFactory(aiService: FirebaseAiService): ViewModelProvider.Factory = viewModelFactory {
            initializer { ColorLabViewModel(aiService) }
        }
    }
}
