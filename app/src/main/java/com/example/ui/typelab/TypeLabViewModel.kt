package com.example.ui.typelab

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.Typeface
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.media.Mp4LoopRecorder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class TypeMotionStyle(val label: String) {
    WAVE("Wave"),
    ORBIT("Orbital Ring"),
    STACK("Stagger Stack"),
    GLITCH("Glitch Split"),
    PULSE("Beat Pulse")
}

enum class TypeBgMode(val label: String) {
    DARK("Dark"),
    LIGHT("Light"),
    CLEAR("Sticker")
}

data class TypeLabUiState(
    val headline: String = "PIXELDECK",
    val subline: String = "MAKE LOUD ART",
    val style: TypeMotionStyle = TypeMotionStyle.WAVE,
    val bgMode: TypeBgMode = TypeBgMode.DARK,
    val accentHex: String = "#35F2B8",
    val outlined: Boolean = false,
    val speed: Float = 1.0f,
    val amplitude: Float = 0.55f,
    val tracking: Float = 0.12f,
    val playhead: Float = 0f,
    val isPlaying: Boolean = true,
    val isExporting: Boolean = false,
    val exportProgress: Float = 0f,
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

object TypeLabRenderer {
    fun drawFrame(
        canvas: Canvas,
        width: Int,
        height: Int,
        state: TypeLabUiState,
        progress: Float,
        beatKick: Float = 0f,
        transparentSticker: Boolean = false
    ) {
        val w = width.toFloat()
        val h = height.toFloat()
        val p = progress.coerceIn(0f, 1f)
        val accent = runCatching { Color.parseColor(state.accentHex) }.getOrDefault(Color.parseColor("#35F2B8"))
        val clearBg = transparentSticker || state.bgMode == TypeBgMode.CLEAR

        if (clearBg) {
            canvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
        } else {
            canvas.drawColor(if (state.bgMode == TypeBgMode.LIGHT) Color.parseColor("#F5F1E9") else Color.parseColor("#0A0E16"))
        }

        val ink = if (state.bgMode == TypeBgMode.LIGHT && !clearBg) Color.parseColor("#141923") else Color.WHITE
        val text = state.headline.ifBlank { "PIXELDECK" }.uppercase()
        val amp = state.amplitude * h * 0.08f
        val kick = beatKick.coerceIn(0f, 1f)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            style = if (state.outlined) Paint.Style.STROKE else Paint.Style.FILL
            strokeWidth = maxOf(3f, w * 0.008f)
            letterSpacing = state.tracking
        }

        when (state.style) {
            TypeMotionStyle.WAVE -> {
                paint.textSize = w * 0.125f
                val step = (w * 0.82f) / text.length.coerceAtLeast(1)
                val startX = w * 0.09f + step / 2f
                text.forEachIndexed { idx, ch ->
                    val phase = p * 2f * PI.toFloat() + idx * 0.65f
                    val y = h * 0.48f + sin(phase) * (amp + kick * 24f)
                    paint.color = if (idx % 3 == 0) accent else ink
                    canvas.drawText(ch.toString(), startX + idx * step, y, paint)
                }
            }
            TypeMotionStyle.ORBIT -> {
                paint.textSize = w * 0.095f
                val radius = w * (0.28f + kick * 0.04f)
                val ring = "$text · $text · "
                ring.forEachIndexed { idx, ch ->
                    val angle = p * 2f * PI.toFloat() + (idx.toFloat() / ring.length) * 2f * PI.toFloat()
                    val x = w / 2f + cos(angle) * radius
                    val y = h / 2f + sin(angle) * radius
                    canvas.save()
                    canvas.translate(x, y)
                    canvas.rotate(Math.toDegrees(angle.toDouble()).toFloat() + 90f)
                    paint.color = if (idx % 2 == 0) accent else ink
                    canvas.drawText(ch.toString(), 0f, 0f, paint)
                    canvas.restore()
                }
            }
            TypeMotionStyle.STACK -> {
                paint.textSize = w * 0.11f
                for (row in -2..2) {
                    val shift = sin(p * 2f * PI.toFloat() + row * 0.8f) * amp * 1.4f
                    val y = h * 0.50f + row * h * 0.125f
                    paint.color = if (row == 0) accent else ink
                    paint.alpha = if (row == 0) 255 else (210 - kotlin.math.abs(row) * 55).coerceIn(55, 220)
                    canvas.drawText(text, w / 2f + shift, y, paint)
                }
                paint.alpha = 255
            }
            TypeMotionStyle.GLITCH -> {
                paint.textSize = w * 0.14f
                val split = (8f + amp * 0.35f) * (0.5f + 0.5f * sin(p * 12f * PI.toFloat()))
                paint.color = Color.argb(200, 255, 65, 110)
                canvas.drawText(text, w / 2f - split, h * 0.49f, paint)
                paint.color = Color.argb(200, 60, 230, 255)
                canvas.drawText(text, w / 2f + split, h * 0.51f, paint)
                paint.color = ink
                canvas.drawText(text, w / 2f, h * 0.50f, paint)
            }
            TypeMotionStyle.PULSE -> {
                val scale = 1f + sin(p * 4f * PI.toFloat()) * 0.08f * state.amplitude + kick * 0.14f
                canvas.save()
                canvas.translate(w / 2f, h * 0.50f)
                canvas.scale(scale, scale)
                paint.textSize = w * 0.15f
                paint.color = accent
                paint.setShadowLayer(w * 0.03f, 0f, 0f, accent)
                canvas.drawText(text, 0f, 0f, paint)
                canvas.restore()
            }
        }

        if (state.subline.isNotBlank()) {
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accent
                textAlign = Paint.Align.CENTER
                typeface = Typeface.MONOSPACE
                textSize = w * 0.036f
                letterSpacing = 0.2f
            }
            canvas.drawText(state.subline.uppercase(), w / 2f, h * 0.86f, subPaint)
        }
    }

    fun renderBitmap(state: TypeLabUiState, size: Int = 640, transparent: Boolean = false): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        drawFrame(Canvas(bmp), size, size, state, state.playhead, beatKick = 0f, transparentSticker = transparent)
        return bmp
    }
}

class TypeLabViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(TypeLabUiState())
    val uiState: StateFlow<TypeLabUiState> = _uiState.asStateFlow()

    fun update(transform: (TypeLabUiState) -> TypeLabUiState) = _uiState.update(transform)

    fun exportStickerPng(context: Context) {
        val s = _uiState.value
        viewModelScope.launch {
            runCatching {
                val bmp = withContext(Dispatchers.Default) { TypeLabRenderer.renderBitmap(s, 1024, transparent = true) }
                withContext(Dispatchers.IO) {
                    val fileName = "sticker_${s.headline.lowercase().replace(Regex("[^a-z0-9]+"), "_").ifBlank { "type" }}_${System.currentTimeMillis()}.png"
                    val values = ContentValues().apply {
                        put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                        put(MediaStore.MediaColumns.MIME_TYPE, "image/png")
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/PixelDeck")
                            put(MediaStore.MediaColumns.IS_PENDING, 1)
                        }
                    }
                    val col = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY) else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                    val uri = context.contentResolver.insert(col, values) ?: error("Could not save PNG.")
                    context.contentResolver.openOutputStream(uri)?.use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        values.clear(); values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                        context.contentResolver.update(uri, values, null, null)
                    }
                    fileName
                }
            }.onSuccess { f -> _uiState.update { it.copy(statusMessage = "Saved sticker PNG to Pictures/PixelDeck/$f") } }
                .onFailure { e -> _uiState.update { it.copy(errorMessage = e.localizedMessage) } }
        }
    }

    fun exportTitleMp4(context: Context, fps: Int = 24, audioPcm: ShortArray? = null) {
        val s = _uiState.value
        if (s.isExporting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true, exportProgress = 0f) }
            Mp4LoopRecorder.recordCanvasLoopToMovies(
                context = context,
                title = "typelab_${s.headline}",
                width = 512,
                height = 512,
                fps = fps,
                durationSeconds = 3.5f,
                audioPcmMono = audioPcm,
                onProgress = { p -> _uiState.update { it.copy(exportProgress = p) } }
            ) { canvas, w, h, prog, _ ->
                TypeLabRenderer.drawFrame(canvas, w, h, s, prog, beatKick = kotlin.math.abs(sin(prog * PI * 6)).toFloat() * 0.45f, transparentSticker = false)
            }.onSuccess { f ->
                val tag = if (audioPcm != null) " (with audio)" else ""
                _uiState.update { it.copy(isExporting = false, exportProgress = 1f, statusMessage = "Saved title card$tag to Movies/PixelDeck/$f") }
            }.onFailure { e ->
                _uiState.update { it.copy(isExporting = false, errorMessage = e.localizedMessage) }
            }
        }
    }

    fun renderFrameForBridge(): Bitmap = TypeLabRenderer.renderBitmap(_uiState.value, 640, transparent = false)
    fun consumeMessage() = _uiState.update { it.copy(statusMessage = null) }
    fun dismissError() = _uiState.update { it.copy(errorMessage = null) }

    companion object {
        fun provideFactory(): ViewModelProvider.Factory = viewModelFactory { initializer { TypeLabViewModel() } }
    }
}
