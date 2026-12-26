package com.example.ui.reelcut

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
import com.example.data.local.PostVaultKind
import com.example.data.local.StudioRepository
import com.example.data.model.ReelClip
import com.example.data.model.ReelTransition
import com.example.data.model.totalReelDuration
import com.example.media.Mp4LoopRecorder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private const val TAG = "ReelCutViewModel"

data class ReelCutUiState(
    val reelTitle: String = "PixelDeck Cut",
    val clips: List<ReelClip> = emptyList(),
    val selectedClipId: String? = null,
    val playheadSec: Float = 0f,
    val isPlaying: Boolean = false,
    val showWaveformOverlay: Boolean = true,
    val isExporting: Boolean = false,
    val exportProgress: Float = 0f,
    val errorMessage: String? = null,
    val statusMessage: String? = null
) {
    val totalDurationSec: Float get() = totalReelDuration(clips)
    val selectedClip: ReelClip? get() = clips.firstOrNull { it.id == selectedClipId } ?: clips.firstOrNull()
}

class ReelCutViewModel(
    private val repository: StudioRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ReelCutUiState())
    val uiState: StateFlow<ReelCutUiState> = _uiState.asStateFlow()

    fun onTitleChange(value: String) {
        _uiState.update { it.copy(reelTitle = value.take(28)) }
    }

    fun addClip(
        bitmap: Bitmap,
        label: String,
        sourceTag: String,
        durationSec: Float = 2.0f,
        transition: ReelTransition = ReelTransition.CROSSFADE,
        caption: String = "",
        accentHex: String = "#4DE1FF"
    ) {
        viewModelScope.launch {
            val scaled = withContext(Dispatchers.Default) {
                val largest = maxOf(bitmap.width, bitmap.height).coerceAtLeast(1)
                if (largest > 720) {
                    val f = 720f / largest.toFloat()
                    Bitmap.createScaledBitmap(bitmap, (bitmap.width * f).toInt().coerceAtLeast(1), (bitmap.height * f).toInt().coerceAtLeast(1), true)
                } else bitmap
            }
            val clip = ReelClip(
                id = "clip_${UUID.randomUUID().toString().take(6)}",
                label = label.ifBlank { sourceTag },
                sourceTag = sourceTag,
                bitmap = scaled,
                durationSec = durationSec.coerceIn(0.6f, 8f),
                transitionIn = transition,
                caption = caption,
                accentHex = accentHex
            )
            _uiState.update {
                it.copy(
                    clips = it.clips + clip,
                    selectedClipId = clip.id,
                    statusMessage = "Added \"$label\" to timeline",
                    errorMessage = null
                )
            }
        }
    }

    fun addPhotoClip(context: Context, uri: Uri) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                        ?: error("Could not decode photo.")
                }
            }.onSuccess { bmp ->
                addClip(bmp, "Gallery Frame", "PHOTO", accentHex = "#4DE1FF")
            }.onFailure { err ->
                _uiState.update { it.copy(errorMessage = err.localizedMessage ?: "Failed loading photo.") }
            }
        }
    }

    fun selectClip(id: String) {
        val s = _uiState.value
        var offset = 0f
        for (c in s.clips) {
            if (c.id == id) {
                _uiState.update { it.copy(selectedClipId = id, playheadSec = offset, isPlaying = false) }
                return
            }
            offset += c.effectiveDurationSec
        }
        _uiState.update { it.copy(selectedClipId = id) }
    }

    fun updateSelectedClip(transform: (ReelClip) -> ReelClip) {
        val s = _uiState.value
        val targetId = s.selectedClip?.id ?: return
        _uiState.update { state ->
            val updated = state.clips.map { if (it.id == targetId) transform(it) else it }
            state.copy(clips = updated, playheadSec = state.playheadSec.coerceIn(0f, totalReelDuration(updated)))
        }
    }

    fun splitAtPlayhead() {
        val s = _uiState.value
        if (s.clips.isEmpty()) return
        var cursor = 0f
        for (i in s.clips.indices) {
            val clip = s.clips[i]
            val dur = clip.effectiveDurationSec
            if (s.playheadSec > cursor + 0.35f && s.playheadSec < cursor + dur - 0.35f) {
                val ratio = ((s.playheadSec - cursor) / dur).coerceIn(0.15f, 0.85f)
                val first = clip.copy(durationSec = clip.durationSec * ratio)
                val second = clip.copy(
                    id = "clip_${UUID.randomUUID().toString().take(6)}",
                    label = "${clip.label} B",
                    durationSec = clip.durationSec * (1f - ratio),
                    transitionIn = ReelTransition.CUT
                )
                val updated = s.clips.toMutableList().apply {
                    removeAt(i)
                    add(i, first)
                    add(i + 1, second)
                }
                _uiState.update { it.copy(clips = updated, selectedClipId = second.id, statusMessage = "Split clip at playhead") }
                return
            }
            cursor += dur
        }
        _uiState.update { it.copy(errorMessage = "Move the playhead inside a clip to split it.") }
    }

    fun duplicateSelected() {
        val s = _uiState.value
        val idx = s.clips.indexOfFirst { it.id == s.selectedClip?.id }
        if (idx < 0) return
        val orig = s.clips[idx]
        val copy = orig.copy(
            id = "clip_${UUID.randomUUID().toString().take(6)}",
            label = "${orig.label} (Copy)"
        )
        val updated = s.clips.toMutableList().apply { add(idx + 1, copy) }
        _uiState.update { it.copy(clips = updated, selectedClipId = copy.id, statusMessage = "Duplicated clip") }
    }

    fun moveSelected(delta: Int) {
        val s = _uiState.value
        val idx = s.clips.indexOfFirst { it.id == s.selectedClip?.id }
        val dest = idx + delta
        if (idx < 0 || dest !in s.clips.indices) return
        val updated = s.clips.toMutableList().apply {
            val item = removeAt(idx)
            add(dest, item)
        }
        _uiState.update { it.copy(clips = updated) }
    }

    fun deleteSelected() {
        val s = _uiState.value
        val targetId = s.selectedClip?.id ?: return
        val updated = s.clips.filterNot { it.id == targetId }
        _uiState.update {
            it.copy(
                clips = updated,
                selectedClipId = updated.firstOrNull()?.id,
                playheadSec = it.playheadSec.coerceIn(0f, totalReelDuration(updated)),
                statusMessage = "Removed clip from timeline"
            )
        }
    }

    fun autoCutToBeat(bpm: Int) {
        val s = _uiState.value
        if (s.clips.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Add at least one clip before syncing to beat.") }
            return
        }
        val safeBpm = bpm.coerceIn(60, 200)
        // 2 beats per cut feels punchy for reels
        val twoBeatsSec = ((60f / safeBpm) * 2f).coerceIn(0.6f, 3.0f)
        val cycleTransitions = listOf(
            ReelTransition.ZOOM_PUNCH,
            ReelTransition.CROSSFADE,
            ReelTransition.SLIDE,
            ReelTransition.GLITCH_FLASH
        )
        val updated = s.clips.mapIndexed { idx, clip ->
            clip.copy(
                durationSec = (twoBeatsSec * clip.speed).coerceIn(0.5f, 8f),
                transitionIn = if (idx == 0) ReelTransition.CUT else cycleTransitions[idx % cycleTransitions.size]
            )
        }
        _uiState.update {
            it.copy(
                clips = updated,
                playheadSec = 0f,
                statusMessage = "Synced ${updated.size} clips to $safeBpm BPM beat grid!"
            )
        }
    }

    fun toggleWaveformOverlay() {
        _uiState.update { it.copy(showWaveformOverlay = !it.showWaveformOverlay) }
    }

    fun togglePlaying() {
        val s = _uiState.value
        if (s.clips.isEmpty()) return
        val restart = s.playheadSec >= s.totalDurationSec - 0.05f
        _uiState.update { it.copy(isPlaying = !it.isPlaying, playheadSec = if (restart) 0f else it.playheadSec) }
    }

    fun setPlayheadSec(sec: Float) {
        val total = _uiState.value.totalDurationSec
        _uiState.update { it.copy(playheadSec = sec.coerceIn(0f, total)) }
    }

    fun exportReelMp4(
        context: Context,
        bpm: Int,
        fps: Int = 24,
        audioPcm: ShortArray? = null
    ) {
        val s = _uiState.value
        if (s.clips.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Add at least one clip to export your reel.") }
            return
        }
        if (s.isExporting) return
        val duration = s.totalDurationSec.coerceIn(1.2f, 24f)
        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true, exportProgress = 0f, isPlaying = false, errorMessage = null) }
            val result = Mp4LoopRecorder.recordCanvasLoopToMovies(
                context = context,
                title = "reel_${s.reelTitle}",
                width = 512,
                height = 512,
                fps = fps,
                durationSeconds = duration,
                audioPcmMono = audioPcm,
                onProgress = { prog ->
                    _uiState.update { it.copy(exportProgress = prog) }
                }
            ) { canvas, w, h, _, timeSec ->
                ReelCutRenderer.drawTimelineFrame(
                    canvas = canvas,
                    width = w,
                    height = h,
                    clips = s.clips,
                    timeSec = timeSec,
                    beatBpm = bpm,
                    showWaveformOverlay = s.showWaveformOverlay
                )
            }
            result.onSuccess { fileName ->
                val audioTag = if (audioPcm != null) " (with audio)" else ""
                _uiState.update {
                    it.copy(
                        isExporting = false,
                        exportProgress = 1f,
                        statusMessage = "Exported reel$audioTag to Movies/PixelDeck/$fileName"
                    )
                }
            }.onFailure { err ->
                Log.e(TAG, "Reel Cut MP4 export failed", err)
                _uiState.update {
                    it.copy(
                        isExporting = false,
                        exportProgress = 0f,
                        errorMessage = err.localizedMessage ?: "Reel export failed on this device."
                    )
                }
            }
        }
    }

    fun saveToVault() {
        val s = _uiState.value
        viewModelScope.launch {
            val clipsArr = JSONArray().apply {
                s.clips.forEach { c ->
                    put(
                        JSONObject().apply {
                            put("label", c.label)
                            put("sourceTag", c.sourceTag)
                            put("durationSec", c.durationSec.toDouble())
                            put("speed", c.speed.toDouble())
                            put("transition", c.transitionIn.name)
                            put("caption", c.caption)
                            put("accentHex", c.accentHex)
                        }
                    )
                }
            }
            val payload = JSONObject().apply {
                put("reelTitle", s.reelTitle)
                put("showWaveformOverlay", s.showWaveformOverlay)
                put("clips", clipsArr)
            }.toString()
            val thumb = s.clips.firstOrNull()?.bitmap?.let { bmp ->
                withContext(Dispatchers.Default) {
                    Bitmap.createScaledBitmap(bmp, 224, 224, true)
                }
            }
            repository.savePostAsset(
                kind = PostVaultKind.REEL_CUT,
                title = s.reelTitle.ifBlank { "PixelDeck Cut" },
                subtitle = "Reel · ${s.clips.size} clips · ${String.format("%.1fs", s.totalDurationSec)}",
                payloadJson = payload,
                thumbnail = thumb
            )
            _uiState.update { it.copy(statusMessage = "Saved \"${s.reelTitle}\" timeline to Hub Vault") }
        }
    }

    fun loadFromPayload(payloadJson: String) {
        runCatching {
            val o = JSONObject(payloadJson)
            val title = o.optString("reelTitle", "PixelDeck Cut")
            val wave = o.optBoolean("showWaveformOverlay", true)
            val arr = o.optJSONArray("clips")
            _uiState.update { state ->
                val updatedClips = if (arr != null && arr.length() > 0 && state.clips.isNotEmpty()) {
                    state.clips.mapIndexed { idx, clip ->
                        if (idx < arr.length()) {
                            val meta = arr.getJSONObject(idx)
                            clip.copy(
                                label = meta.optString("label", clip.label),
                                durationSec = meta.optDouble("durationSec", clip.durationSec.toDouble()).toFloat().coerceIn(0.6f, 8f),
                                speed = meta.optDouble("speed", clip.speed.toDouble()).toFloat().coerceIn(0.5f, 2f),
                                transitionIn = runCatching { ReelTransition.valueOf(meta.optString("transition", clip.transitionIn.name)) }.getOrDefault(clip.transitionIn),
                                caption = meta.optString("caption", clip.caption),
                                accentHex = meta.optString("accentHex", clip.accentHex)
                            )
                        } else clip
                    }
                } else state.clips
                state.copy(
                    reelTitle = title,
                    showWaveformOverlay = wave,
                    clips = updatedClips,
                    statusMessage = "Loaded \"$title\" timeline recipe from Vault"
                )
            }
        }.onFailure { e ->
            _uiState.update { it.copy(errorMessage = e.localizedMessage ?: "Could not load saved reel.") }
        }
    }

    fun consumeMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun dismissError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    companion object {
        fun provideFactory(repository: StudioRepository): ViewModelProvider.Factory = viewModelFactory {
            initializer { ReelCutViewModel(repository) }
        }
    }
}
