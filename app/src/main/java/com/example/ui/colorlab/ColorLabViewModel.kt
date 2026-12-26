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
import com.example.data.local.PostVaultKind
import com.example.data.local.StudioRepository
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
import org.json.JSONObject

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
    private val aiService: FirebaseAiService,
    private val repository: StudioRepository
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

    fun applyPresetById(presetId: String) {
        val preset = COLOR_LAB_PRESETS.firstOrNull { it.id == presetId } ?: return
        applyPreset(preset)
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

    fun saveToVault() {
        val s = _uiState.value
        viewModelScope.launch {
            val g = s.grade
            val payload = JSONObject().apply {
                put("presetId", s.selectedPresetId)
                put("name", g.name)
                put("exposure", g.exposure.toDouble())
                put("contrast", g.contrast.toDouble())
                put("warmth", g.warmth.toDouble())
                put("tint", g.tint.toDouble())
                put("saturation", g.saturation.toDouble())
                put("highlights", g.highlights.toDouble())
                put("shadows", g.shadows.toDouble())
                put("vignette", g.vignette.toDouble())
                put("grain", g.grain.toDouble())
                put("crtGlow", g.crtGlow.toDouble())
                put("splitToneHex", g.splitToneHex)
                put("splitToneStrength", g.splitToneStrength.toDouble())
            }.toString()
            val thumb = latestGradedBitmap()?.let { bmp ->
                withContext(Dispatchers.Default) {
                    Bitmap.createScaledBitmap(bmp, 224, 224, true)
                }
            }
            repository.savePostAsset(
                kind = PostVaultKind.COLOR_LAB,
                title = g.name.ifBlank { "Custom LUT" },
                subtitle = "LUT · Exp ${String.format("%+.2f", g.exposure)} · Sat ${String.format("%+.2f", g.saturation)}",
                payloadJson = payload,
                thumbnail = thumb
            )
            _uiState.update { it.copy(statusMessage = "Saved \"${g.name}\" grade to Hub Vault") }
        }
    }

    fun loadFromPayload(payloadJson: String) {
        runCatching {
            val o = JSONObject(payloadJson)
            val loaded = ColorGrade(
                name = o.optString("name", "Loaded Look"),
                exposure = o.optDouble("exposure", 0.0).toFloat(),
                contrast = o.optDouble("contrast", 0.0).toFloat(),
                warmth = o.optDouble("warmth", 0.0).toFloat(),
                tint = o.optDouble("tint", 0.0).toFloat(),
                saturation = o.optDouble("saturation", 0.0).toFloat(),
                highlights = o.optDouble("highlights", 0.0).toFloat(),
                shadows = o.optDouble("shadows", 0.0).toFloat(),
                vignette = o.optDouble("vignette", 0.0).toFloat(),
                grain = o.optDouble("grain", 0.0).toFloat(),
                crtGlow = o.optDouble("crtGlow", 0.0).toFloat(),
                splitToneHex = o.optString("splitToneHex", "#000000"),
                splitToneStrength = o.optDouble("splitToneStrength", 0.0).toFloat()
            )
            _uiState.update {
                it.copy(
                    grade = loaded,
                    selectedPresetId = o.optString("presetId", "custom"),
                    statusMessage = "Loaded \"${loaded.name}\" from Vault"
                )
            }
            reprocess()
        }.onFailure { e ->
            _uiState.update { it.copy(errorMessage = e.localizedMessage ?: "Could not load saved grade.") }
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
        fun provideFactory(
            aiService: FirebaseAiService,
            repository: StudioRepository
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { ColorLabViewModel(aiService, repository) }
        }
    }
}
