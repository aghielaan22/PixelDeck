package com.example.ui.motionfx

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
import com.example.data.model.FxEasing
import com.example.data.model.FxKeyframe
import com.example.data.model.FxParticleStyle
import com.example.data.model.MotionFxLayerState
import com.example.data.model.interpolateKeyframes
import com.example.media.Mp4LoopRecorder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import kotlin.math.abs

private const val TAG = "MotionFxViewModel"

data class MotionFxUiState(
    val sourceLabel: String = "No visual loaded",
    val sourceBitmap: Bitmap? = null,
    val layer: MotionFxLayerState = MotionFxLayerState(),
    val playhead: Float = 0f,
    val isPlaying: Boolean = true,
    val selectedKeyframeId: String? = "kf_mid",
    val isRecordingVideo: Boolean = false,
    val videoProgress: Float = 0f,
    val errorMessage: String? = null,
    val statusMessage: String? = null
)

class MotionFxViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(MotionFxUiState())
    val uiState: StateFlow<MotionFxUiState> = _uiState.asStateFlow()

    fun loadSourceBitmap(bitmap: Bitmap, label: String) {
        viewModelScope.launch {
            val scaled = withContext(Dispatchers.Default) {
                val largest = maxOf(bitmap.width, bitmap.height).coerceAtLeast(1)
                if (largest > 960) {
                    val f = 960f / largest.toFloat()
                    Bitmap.createScaledBitmap(bitmap, (bitmap.width * f).toInt().coerceAtLeast(1), (bitmap.height * f).toInt().coerceAtLeast(1), true)
                } else bitmap
            }
            _uiState.update {
                it.copy(
                    sourceBitmap = scaled,
                    sourceLabel = label,
                    statusMessage = "Loaded \"$label\" into Motion FX",
                    errorMessage = null
                )
            }
        }
    }

    fun loadFromPhotoUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                        ?: error("Could not decode photo.")
                }
            }.onSuccess { bmp ->
                loadSourceBitmap(bmp, "Device Photo")
            }.onFailure { err ->
                _uiState.update { it.copy(errorMessage = err.localizedMessage ?: "Failed loading photo.") }
            }
        }
    }

    fun updateLayer(transform: (MotionFxLayerState) -> MotionFxLayerState) {
        _uiState.update { it.copy(layer = transform(it.layer)) }
    }

    fun togglePlaying() {
        _uiState.update { it.copy(isPlaying = !it.isPlaying) }
    }

    fun setPlayhead(progress: Float) {
        _uiState.update { it.copy(playhead = progress.coerceIn(0f, 1f)) }
    }

    fun selectKeyframe(id: String) {
        val kf = _uiState.value.layer.keyframes.firstOrNull { it.id == id } ?: return
        _uiState.update { it.copy(selectedKeyframeId = id, playhead = kf.time, isPlaying = false) }
    }

    fun addOrUpdateKeyframeAtPlayhead() {
        val s = _uiState.value
        val t = s.playhead.coerceIn(0f, 1f)
        val existing = s.layer.keyframes.firstOrNull { abs(it.time - t) < 0.04f }
        if (existing != null) {
            _uiState.update {
                it.copy(
                    selectedKeyframeId = existing.id,
                    statusMessage = "Selected existing keyframe at ${(existing.time * 100).toInt()}%"
                )
            }
            return
        }
        val sampled = interpolateKeyframes(s.layer.keyframes, t)
        val newKf = FxKeyframe(
            id = "kf_${UUID.randomUUID().toString().take(6)}",
            time = t,
            posX = sampled.posX,
            posY = sampled.posY,
            scale = sampled.scale,
            rotation = sampled.rotation,
            opacity = sampled.opacity,
            glow = sampled.glow,
            easing = FxEasing.SMOOTH
        )
        val updated = (s.layer.keyframes + newKf).sortedBy { it.time }
        _uiState.update {
            it.copy(
                layer = it.layer.copy(keyframes = updated),
                selectedKeyframeId = newKf.id,
                isPlaying = false,
                statusMessage = "Added keyframe at ${(t * 100).toInt()}%"
            )
        }
    }

    fun updateSelectedKeyframe(transform: (FxKeyframe) -> FxKeyframe) {
        val s = _uiState.value
        val targetId = s.selectedKeyframeId ?: s.layer.keyframes.firstOrNull()?.id ?: return
        val updated = s.layer.keyframes.map { if (it.id == targetId) transform(it) else it }.sortedBy { it.time }
        _uiState.update { it.copy(layer = it.layer.copy(keyframes = updated)) }
    }

    fun deleteSelectedKeyframe() {
        val s = _uiState.value
        if (s.layer.keyframes.size <= 2) {
            _uiState.update { it.copy(errorMessage = "Keep at least 2 keyframes on the timeline.") }
            return
        }
        val targetId = s.selectedKeyframeId ?: return
        val updated = s.layer.keyframes.filterNot { it.id == targetId }
        _uiState.update {
            it.copy(
                layer = it.layer.copy(keyframes = updated),
                selectedKeyframeId = updated.firstOrNull()?.id,
                statusMessage = "Removed keyframe"
            )
        }
    }

    fun applyPresetStyle(name: String) {
        _uiState.update { state ->
            val updated = when (name) {
                "CRT" -> state.layer.copy(chromaticSplit = 0.35f, scanlines = 0.55f, vhsJitter = 0.16f, halationGlow = 0.35f, vignette = 0.5f, particleStyle = FxParticleStyle.DUST)
                "Neon" -> state.layer.copy(chromaticSplit = 0.25f, scanlines = 0.15f, vhsJitter = 0.04f, halationGlow = 0.65f, vignette = 0.4f, particleStyle = FxParticleStyle.SPARKS, accentColorHex = "#4DE1FF")
                "Cinema" -> state.layer.copy(chromaticSplit = 0.05f, scanlines = 0f, vhsJitter = 0f, halationGlow = 0.28f, vignette = 0.55f, particleStyle = FxParticleStyle.DUST, accentColorHex = "#FFB84D")
                else -> state.layer.copy(chromaticSplit = 0.1f, scanlines = 0.08f, vhsJitter = 0.02f, halationGlow = 0.2f, vignette = 0.25f, particleStyle = FxParticleStyle.CONFETTI, accentColorHex = "#FF6B6B")
            }
            state.copy(layer = updated, statusMessage = "Applied $name FX look")
        }
    }

    fun renderCurrentFrameBitmap(size: Int = 512): Bitmap {
        val s = _uiState.value
        return MotionFxRenderer.renderFrameBitmap(
            source = s.sourceBitmap,
            layer = s.layer,
            progress = s.playhead,
            beatKick = 0f,
            beatMid = 0f,
            size = size
        )
    }

    fun exportMp4(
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
                title = "motionfx_${s.layer.titleText}",
                width = 512,
                height = 512,
                fps = fps,
                durationSeconds = s.layer.durationSec,
                audioPcmMono = audioPcm,
                onProgress = { prog ->
                    _uiState.update { it.copy(videoProgress = prog) }
                }
            ) { canvas, w, h, progress, _ ->
                MotionFxRenderer.drawFrame(
                    canvas = canvas,
                    width = w,
                    height = h,
                    source = s.sourceBitmap,
                    layer = s.layer,
                    progress = progress,
                    beatKick = if (s.layer.beatReactive) kotlin.math.abs(kotlin.math.sin(progress * Math.PI * 8)).toFloat() * 0.45f else 0f,
                    beatMid = if (s.layer.beatReactive) kotlin.math.abs(kotlin.math.cos(progress * Math.PI * 4)).toFloat() * 0.3f else 0f
                )
            }
            result.onSuccess { fileName ->
                val audioTag = if (audioPcm != null) " (with audio)" else ""
                _uiState.update {
                    it.copy(
                        isRecordingVideo = false,
                        videoProgress = 1f,
                        statusMessage = "Saved Motion FX clip$audioTag to Movies/PixelDeck/$fileName"
                    )
                }
            }.onFailure { err ->
                Log.e(TAG, "Motion FX MP4 export failed", err)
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

    fun consumeMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun dismissError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    companion object {
        fun provideFactory(): ViewModelProvider.Factory = viewModelFactory {
            initializer { MotionFxViewModel() }
        }
    }
}
