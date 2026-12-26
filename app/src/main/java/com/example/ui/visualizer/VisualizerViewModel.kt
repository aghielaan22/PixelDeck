package com.example.ui.visualizer

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.media.Mp4LoopRecorder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

enum class VisualizerMode(val label: String, val subtitle: String) {
    OSCILLOSCOPE("Scope", "Glowing waveform ribbons"),
    SPECTRUM_RING("Ring", "Radial equalizer halo"),
    LISSAJOUS("Lissajous", "Harmonic XY phase loop"),
    CRT_MATRIX("CRT Grid", "Retro phosphor level matrix"),
    BEAT_TUNNEL("Tunnel", "Audio-reactive warp rings")
}

val VISUALIZER_SWATCHES = listOf(
    "#35F2B8", "#FF6B57", "#F5C451", "#5B9DFF", "#C87BFF", "#FFFFFF"
)

data class VisualizerUiState(
    val mode: VisualizerMode = VisualizerMode.SPECTRUM_RING,
    val primaryHex: String = "#35F2B8",
    val secondaryHex: String = "#C87BFF",
    val intensity: Float = 0.78f,
    val speed: Float = 1.0f,
    val showHudOverlay: Boolean = true,
    val micReactive: Boolean = false,
    val micLevel: Float = 0f,
    val isExporting: Boolean = false,
    val exportProgress: Float = 0f,
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

object VisualizerRenderer {
    fun drawFrame(
        canvas: Canvas,
        width: Int,
        height: Int,
        mode: VisualizerMode,
        primaryHex: String,
        secondaryHex: String,
        phase: Float,
        intensity: Float,
        levels: List<Float>,
        micLevel: Float,
        showHud: Boolean,
        bpmLabel: String
    ) {
        val w = width.toFloat()
        val h = height.toFloat()
        val cx = w / 2f
        val cy = h / 2f
        val minDim = min(w, h)
        val c1 = runCatching { Color.parseColor(primaryHex) }.getOrDefault(Color.parseColor("#35F2B8"))
        val c2 = runCatching { Color.parseColor(secondaryHex) }.getOrDefault(Color.parseColor("#C87BFF"))

        val safeLevels = FloatArray(8) { i ->
            val padLvl = levels.getOrNull(i) ?: 0f
            (padLvl + micLevel * 0.7f).coerceIn(0f, 1.3f)
        }
        val energy = (safeLevels.average().toFloat() * 0.9f + micLevel * 0.6f).coerceIn(0.08f, 1.25f) * intensity

        // Deep arcade OLED backdrop with subtle vignette tint
        canvas.drawColor(Color.rgb(7, 10, 16))
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((26 + energy * 38).toInt().coerceIn(0, 95), Color.red(c1), Color.green(c1), Color.blue(c1))
        }
        canvas.drawCircle(cx, cy, minDim * (0.28f + energy * 0.16f), glowPaint)

        when (mode) {
            VisualizerMode.OSCILLOSCOPE -> {
                val path1 = Path()
                val path2 = Path()
                val steps = 96
                for (i in 0..steps) {
                    val t = i.toFloat() / steps
                    val x = t * w
                    val env = sin(t * PI).toFloat()
                    val bIdx = (t * 7f).toInt().coerceIn(0, 7)
                    val amp = (0.06f + safeLevels[bIdx] * 0.24f + energy * 0.12f) * minDim * env
                    val y1 = cy + sin(t * 14f + phase * 3.2f) * amp + cos(t * 6f - phase * 2f) * amp * 0.35f
                    val y2 = cy + sin(t * 9f - phase * 2.4f + 1.1f) * amp * 0.7f
                    if (i == 0) {
                        path1.moveTo(x, y1)
                        path2.moveTo(x, y2)
                    } else {
                        path1.lineTo(x, y1)
                        path2.lineTo(x, y2)
                    }
                }
                val p2 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = maxOf(3f, minDim * 0.008f)
                    color = Color.argb(175, Color.red(c2), Color.green(c2), Color.blue(c2))
                    strokeCap = Paint.Cap.ROUND
                }
                val p1 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = maxOf(4f, minDim * 0.012f)
                    color = c1
                    strokeCap = Paint.Cap.ROUND
                }
                canvas.drawPath(path2, p2)
                canvas.drawPath(path1, p1)
            }

            VisualizerMode.SPECTRUM_RING -> {
                val bars = 48
                val baseR = minDim * (0.23f + energy * 0.04f)
                val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    strokeWidth = maxOf(4f, minDim * 0.016f)
                    strokeCap = Paint.Cap.ROUND
                }
                for (i in 0 until bars) {
                    val angle = (i.toFloat() / bars) * (2f * PI.toFloat()) + phase * 0.4f
                    val band = safeLevels[i % 8]
                    val wave = 0.5f + 0.5f * sin(i * 0.55f + phase * 3.5f)
                    val len = minDim * (0.04f + (band * 0.16f + wave * 0.06f * energy))
                    val x0 = cx + cos(angle) * baseR
                    val y0 = cy + sin(angle) * baseR
                    val x1 = cx + cos(angle) * (baseR + len)
                    val y1 = cy + sin(angle) * (baseR + len)
                    barPaint.color = if (i % 2 == 0) c1 else c2
                    canvas.drawLine(x0, y0, x1, y1, barPaint)
                }
                val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = maxOf(3f, minDim * 0.008f)
                    color = Color.argb(180, Color.red(c1), Color.green(c1), Color.blue(c1))
                }
                canvas.drawCircle(cx, cy, baseR * 0.72f, ringPaint)
            }

            VisualizerMode.LISSAJOUS -> {
                val path = Path()
                val pts = 240
                val rx = minDim * (0.30f + energy * 0.10f)
                val ry = minDim * (0.28f + energy * 0.11f)
                val freqA = 3f + (safeLevels[0] * 1.2f)
                val freqB = 2f + (safeLevels[1] * 1.2f)
                for (i in 0..pts) {
                    val t = (i.toFloat() / pts) * (2f * PI.toFloat())
                    val x = cx + sin(freqA * t + phase * 1.6f) * rx
                    val y = cy + sin(freqB * t + phase * 0.9f) * ry
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                val halo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = maxOf(8f, minDim * 0.022f)
                    color = Color.argb(75, Color.red(c2), Color.green(c2), Color.blue(c2))
                }
                val core = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = maxOf(3f, minDim * 0.009f)
                    color = c1
                }
                canvas.drawPath(path, halo)
                canvas.drawPath(path, core)
            }

            VisualizerMode.CRT_MATRIX -> {
                val cols = 12
                val rows = 12
                val pad = minDim * 0.12f
                val cellW = (w - pad * 2f) / cols
                val cellH = (h - pad * 2f) / rows
                val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG)
                for (c in 0 until cols) {
                    val band = safeLevels[c % 8]
                    val wave = 0.35f + 0.35f * sin(phase * 3f + c * 0.65f)
                    val activeRows = ((band * 0.7f + wave * energy * 0.6f) * rows).toInt().coerceIn(1, rows)
                    for (r in 0 until rows) {
                        val inv = rows - 1 - r
                        val isLit = inv < activeRows
                        cellPaint.color = when {
                            isLit && inv >= rows - 3 -> c2
                            isLit -> c1
                            else -> Color.argb(38, 255, 255, 255)
                        }
                        val rect = RectF(
                            pad + c * cellW + cellW * 0.16f,
                            pad + r * cellH + cellH * 0.18f,
                            pad + (c + 1) * cellW - cellW * 0.16f,
                            pad + (r + 1) * cellH - cellH * 0.18f
                        )
                        canvas.drawRoundRect(rect, cellW * 0.2f, cellW * 0.2f, cellPaint)
                    }
                }
            }

            VisualizerMode.BEAT_TUNNEL -> {
                val rings = 10
                val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                }
                for (i in 0 until rings) {
                    val norm = ((i.toFloat() / rings) + phase * 0.22f) % 1f
                    val r = norm * minDim * 0.56f * (0.9f + energy * 0.2f)
                    val alpha = ((1f - abs(norm - 0.55f) * 1.6f).coerceIn(0.15f, 1f) * 235).toInt()
                    ringPaint.color = Color.argb(
                        alpha,
                        Color.red(if (i % 2 == 0) c1 else c2),
                        Color.green(if (i % 2 == 0) c1 else c2),
                        Color.blue(if (i % 2 == 0) c1 else c2)
                    )
                    ringPaint.strokeWidth = maxOf(2f, (1f + norm * 8f) * (minDim / 512f))
                    val rot = phase * 30f + i * 16f
                    canvas.save()
                    canvas.rotate(rot, cx, cy)
                    val sides = 6
                    val poly = Path()
                    for (s in 0..sides) {
                        val a = (s.toFloat() / sides) * (2f * PI.toFloat())
                        val px = cx + cos(a) * r
                        val py = cy + sin(a) * r
                        if (s == 0) poly.moveTo(px, py) else poly.lineTo(px, py)
                    }
                    canvas.drawPath(poly, ringPaint)
                    canvas.restore()
                }
            }
        }

        // Subtle CRT scanlines
        val scanPaint = Paint().apply { color = Color.argb(26, 0, 0, 0) }
        var sy = 0f
        while (sy < h) {
            canvas.drawLine(0f, sy, w, sy, scanPaint)
            sy += maxOf(4f, h / 128f)
        }

        if (showHud) {
            val hudPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(190, 255, 255, 255)
                textSize = minDim * 0.032f
                letterSpacing = 0.14f
            }
            canvas.drawText("VJ LAB · ${mode.label.uppercase()}", minDim * 0.055f, minDim * 0.08f, hudPaint)
            hudPaint.textAlign = Paint.Align.RIGHT
            hudPaint.color = c1
            canvas.drawText(bpmLabel, w - minDim * 0.055f, minDim * 0.08f, hudPaint)
        }
    }

    fun renderFrameBitmap(
        size: Int,
        state: VisualizerUiState,
        phase: Float,
        levels: List<Float>,
        bpmLabel: String
    ): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        drawFrame(
            canvas = canvas,
            width = size,
            height = size,
            mode = state.mode,
            primaryHex = state.primaryHex,
            secondaryHex = state.secondaryHex,
            phase = phase,
            intensity = state.intensity,
            levels = levels,
            micLevel = state.micLevel,
            showHud = state.showHudOverlay,
            bpmLabel = bpmLabel
        )
        return bmp
    }
}

class VisualizerViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(VisualizerUiState())
    val uiState: StateFlow<VisualizerUiState> = _uiState.asStateFlow()

    private var micJob: Job? = null

    fun selectMode(mode: VisualizerMode) {
        _uiState.update { it.copy(mode = mode) }
    }

    fun selectModeByName(name: String) {
        val match = VisualizerMode.entries.firstOrNull { it.name == name } ?: return
        _uiState.update { it.copy(mode = match) }
    }

    fun setPrimaryHex(hex: String) {
        _uiState.update { it.copy(primaryHex = hex) }
    }

    fun setSecondaryHex(hex: String) {
        _uiState.update { it.copy(secondaryHex = hex) }
    }

    fun setIntensity(value: Float) {
        _uiState.update { it.copy(intensity = value.coerceIn(0.25f, 1.3f)) }
    }

    fun setSpeed(value: Float) {
        _uiState.update { it.copy(speed = value.coerceIn(0.4f, 2.2f)) }
    }

    fun toggleHudOverlay() {
        _uiState.update { it.copy(showHudOverlay = !it.showHudOverlay) }
    }

    @SuppressLint("MissingPermission")
    fun startMicReactivity() {
        if (_uiState.value.micReactive) return
        micJob?.cancel()
        micJob = viewModelScope.launch(Dispatchers.IO) {
            val sampleRate = 22050
            val minBuf = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(2048)
            val recorder = runCatching {
                AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuf * 2
                )
            }.getOrNull()
            if (recorder == null || recorder.state != AudioRecord.STATE_INITIALIZED) {
                runCatching { recorder?.release() }
                _uiState.update { it.copy(errorMessage = "Mic unavailable — reacting to Arcade Beats telemetry instead.") }
                return@launch
            }
            _uiState.update { it.copy(micReactive = true, statusMessage = "Mic reactivity live") }
            val buf = ShortArray(512)
            try {
                recorder.startRecording()
                while (isActive && _uiState.value.micReactive) {
                    val read = recorder.read(buf, 0, buf.size)
                    if (read > 0) {
                        var sumSq = 0.0
                        for (i in 0 until read) {
                            val v = buf[i] / 32768.0
                            sumSq += v * v
                        }
                        val rms = sqrt(sumSq / read).toFloat()
                        val smooth = (_uiState.value.micLevel * 0.55f + (rms * 5.2f).coerceIn(0f, 1f) * 0.45f)
                        _uiState.update { it.copy(micLevel = smooth) }
                    }
                }
            } catch (_: Exception) {
                // Gracefully wind down
            } finally {
                runCatching { recorder.stop() }
                runCatching { recorder.release() }
                _uiState.update { it.copy(micReactive = false, micLevel = 0f) }
            }
        }
    }

    fun stopMicReactivity() {
        _uiState.update { it.copy(micReactive = false, micLevel = 0f) }
        micJob?.cancel()
    }

    fun exportMp4(
        context: Context,
        bpm: Int,
        fps: Int = 24,
        audioPcm: ShortArray? = null
    ) {
        val s = _uiState.value
        if (s.isExporting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true, exportProgress = 0f, errorMessage = null) }
            val result = Mp4LoopRecorder.recordCanvasLoopToMovies(
                context = context,
                title = "vj_${s.mode.name.lowercase()}",
                width = 512,
                height = 512,
                fps = fps,
                durationSeconds = 4f,
                audioPcmMono = audioPcm,
                onProgress = { prog -> _uiState.update { it.copy(exportProgress = prog) } }
            ) { canvas, w, h, progress, _ ->
                val phase = (progress * 2f * PI * s.speed).toFloat()
                val synthLevels = List(8) { i ->
                    (0.32f + 0.55f * abs(sin(phase * 2.0 + i * 0.78))).toFloat()
                }
                VisualizerRenderer.drawFrame(
                    canvas = canvas,
                    width = w,
                    height = h,
                    mode = s.mode,
                    primaryHex = s.primaryHex,
                    secondaryHex = s.secondaryHex,
                    phase = phase,
                    intensity = s.intensity,
                    levels = synthLevels,
                    micLevel = 0f,
                    showHud = s.showHudOverlay,
                    bpmLabel = "$bpm BPM"
                )
            }
            result.onSuccess { fileName ->
                val audioTag = if (audioPcm != null) " (with audio)" else ""
                _uiState.update {
                    it.copy(
                        isExporting = false,
                        exportProgress = 1f,
                        statusMessage = "Exported VJ visual$audioTag to Movies/PixelDeck/$fileName"
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isExporting = false,
                        exportProgress = 0f,
                        errorMessage = err.localizedMessage ?: "VJ MP4 export failed."
                    )
                }
            }
        }
    }

    fun consumeMessage() = _uiState.update { it.copy(statusMessage = null) }
    fun dismissError() = _uiState.update { it.copy(errorMessage = null) }

    override fun onCleared() {
        stopMicReactivity()
        super.onCleared()
    }

    companion object {
        fun provideFactory(): ViewModelProvider.Factory = viewModelFactory {
            initializer { VisualizerViewModel() }
        }
    }
}
