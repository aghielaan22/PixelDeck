package com.example.ui.zine

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.local.PostVaultKind
import com.example.data.local.StudioRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import kotlin.math.min

enum class ZineTemplate(val label: String, val wRatio: Float, val hRatio: Float, val outW: Int, val outH: Int) {
    VINYL("Vinyl 1:1", 1f, 1f, 1080, 1080),
    POSTER("Poster 3:4", 3f, 4f, 960, 1280),
    SPREAD("Spread 16:10", 16f, 10f, 1280, 800),
    STORY("Story 9:16", 9f, 16f, 720, 1280)
}

data class ZineUiState(
    val template: ZineTemplate = ZineTemplate.VINYL,
    val title: String = "NIGHT FREQUENCY",
    val subtitle: String = "PIXELDECK SESSIONS · VOL. 01",
    val catalogTag: String = "PD-001 · STEREO",
    val creditsLine: String = "01. Neon Drift  ·  02. Paper Moon  ·  03. Tape Glow",
    val paperHex: String = "#F4EFE6",
    val inkHex: String = "#141820",
    val accentHex: String = "#FF6B57",
    val showBleedMarks: Boolean = true,
    val grain: Float = 0.25f,
    val sourceBitmap: Bitmap? = null,
    val sourceLabel: String = "No artwork",
    val isExporting: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

object ZineRenderer {
    fun drawCover(
        canvas: Canvas,
        width: Int,
        height: Int,
        state: ZineUiState
    ) {
        val w = width.toFloat()
        val h = height.toFloat()
        val paperInt = runCatching { Color.parseColor(state.paperHex) }.getOrDefault(Color.parseColor("#F4EFE6"))
        val inkInt = runCatching { Color.parseColor(state.inkHex) }.getOrDefault(Color.parseColor("#141820"))
        val accentInt = runCatching { Color.parseColor(state.accentHex) }.getOrDefault(Color.parseColor("#FF6B57"))

        canvas.drawColor(paperInt)
        val margin = min(w, h) * 0.075f
        val artBottom = if (state.template == ZineTemplate.SPREAD) h - margin else h * 0.72f

        // Optional print bleed & crop marks
        if (state.showBleedMarks) {
            val cropPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(110, Color.red(inkInt), Color.green(inkInt), Color.blue(inkInt))
                strokeWidth = maxOf(1.5f, min(w, h) * 0.0025f)
            }
            val cm = margin * 0.55f
            val bleed = margin * 0.35f
            // Top-left, top-right, bottom-left, bottom-right crop lines
            canvas.drawLine(bleed, bleed, bleed + cm, bleed, cropPaint)
            canvas.drawLine(bleed, bleed, bleed, bleed + cm, cropPaint)
            canvas.drawLine(w - bleed, bleed, w - bleed - cm, bleed, cropPaint)
            canvas.drawLine(w - bleed, bleed, w - bleed, bleed + cm, cropPaint)
            canvas.drawLine(bleed, h - bleed, bleed + cm, h - bleed, cropPaint)
            canvas.drawLine(bleed, h - bleed, bleed, h - bleed - cm, cropPaint)
            canvas.drawLine(w - bleed, h - bleed, w - bleed - cm, h - bleed, cropPaint)
            canvas.drawLine(w - bleed, h - bleed, w - bleed, h - bleed - cm, cropPaint)

            if (state.template == ZineTemplate.SPREAD) {
                val foldPaint = Paint().apply {
                    color = Color.argb(80, Color.red(inkInt), Color.green(inkInt), Color.blue(inkInt))
                    strokeWidth = 2f
                    pathEffect = DashPathEffect(floatArrayOf(10f, 10f), 0f)
                }
                canvas.drawLine(w / 2f, bleed, w / 2f, h - bleed, foldPaint)
            }
        }

        // Top catalog strip
        val catPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentInt
            typeface = Typeface.MONOSPACE
            textSize = min(w, h) * 0.026f
            letterSpacing = 0.14f
        }
        canvas.drawText(state.catalogTag.uppercase(), margin, margin * 1.15f, catPaint)

        // Artwork frame
        val artRect = if (state.template == ZineTemplate.SPREAD) {
            RectF(margin, margin * 1.45f, w * 0.47f, artBottom)
        } else {
            RectF(margin, margin * 1.45f, w - margin, artBottom)
        }
        val frameBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentInt }
        canvas.drawRect(RectF(artRect.left + 6f, artRect.top + 6f, artRect.right + 6f, artRect.bottom + 6f), frameBg)

        val src = state.sourceBitmap
        if (src != null && !src.isRecycled) {
            val bw = src.width.coerceAtLeast(1).toFloat()
            val bh = src.height.coerceAtLeast(1).toFloat()
            val cover = maxOf(artRect.width() / bw, artRect.height() / bh)
            val dw = bw * cover
            val dh = bh * cover
            val dst = RectF(
                artRect.centerX() - dw / 2f,
                artRect.centerY() - dh / 2f,
                artRect.centerX() + dw / 2f,
                artRect.centerY() + dh / 2f
            )
            canvas.save()
            canvas.clipRect(artRect)
            canvas.drawBitmap(src, null, dst, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
            canvas.restore()
        } else {
            val emptyPaint = Paint().apply { color = Color.parseColor("#1D2330") }
            canvas.drawRect(artRect, emptyPaint)
            val lbl = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textAlign = Paint.Align.CENTER
                textSize = min(w, h) * 0.036f
            }
            canvas.drawText("PULL ARTWORK", artRect.centerX(), artRect.centerY(), lbl)
        }

        // Editorial typography block
        val textLeft = if (state.template == ZineTemplate.SPREAD) w * 0.53f else margin
        val textTop = if (state.template == ZineTemplate.SPREAD) h * 0.34f else artBottom + margin * 0.85f
        val textWidth = if (state.template == ZineTemplate.SPREAD) w * 0.40f else w - margin * 2f

        val headlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkInt
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = min(w, h) * (if (state.template == ZineTemplate.SPREAD) 0.078f else 0.068f)
            letterSpacing = 0.02f
        }
        val words = state.title.uppercase().split(" ")
        var line = ""
        var y = textTop
        val lineHeight = headlinePaint.textSize * 1.06f
        words.forEach { word ->
            val candidate = if (line.isEmpty()) word else "$line $word"
            if (headlinePaint.measureText(candidate) > textWidth && line.isNotEmpty()) {
                canvas.drawText(line, textLeft, y, headlinePaint)
                y += lineHeight
                line = word
            } else {
                line = candidate
            }
        }
        if (line.isNotEmpty()) {
            canvas.drawText(line, textLeft, y, headlinePaint)
            y += lineHeight * 0.65f
        }

        // Accent rule bar
        canvas.drawRect(textLeft, y, textLeft + textWidth * 0.35f, y + maxOf(4f, min(w, h) * 0.008f), frameBg)
        y += min(w, h) * 0.055f

        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentInt
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = min(w, h) * 0.028f
            letterSpacing = 0.12f
        }
        canvas.drawText(state.subtitle.uppercase(), textLeft, y, subPaint)
        y += min(w, h) * 0.048f

        val creditsPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(190, Color.red(inkInt), Color.green(inkInt), Color.blue(inkInt))
            typeface = Typeface.MONOSPACE
            textSize = min(w, h) * 0.022f
        }
        canvas.drawText(state.creditsLine.take(58), textLeft, min(y, h - margin * 0.8f), creditsPaint)

        // Tactile risograph grain
        if (state.grain > 0.02f) {
            val dotPaint = Paint().apply {
                color = Color.argb((state.grain * 42f).toInt().coerceIn(4, 65), Color.red(inkInt), Color.green(inkInt), Color.blue(inkInt))
            }
            val dots = (state.grain * 900f).toInt()
            var seed = 1337
            for (i in 0 until dots) {
                seed = seed * 1664525 + 1013904223
                val px = ((seed ushr 16) and 0xFFFF) / 65535f * w
                seed = seed * 1664525 + 1013904223
                val py = ((seed ushr 16) and 0xFFFF) / 65535f * h
                canvas.drawRect(px, py, px + 2f, py + 2f, dotPaint)
            }
        }
    }

    fun renderBitmap(state: ZineUiState, scale: Float = 1f): Bitmap {
        val bw = (state.template.outW * scale).toInt().coerceAtLeast(256)
        val bh = (state.template.outH * scale).toInt().coerceAtLeast(256)
        val bmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
        drawCover(Canvas(bmp), bw, bh, state)
        return bmp
    }
}

class ZineViewModel(
    private val repository: StudioRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ZineUiState())
    val uiState: StateFlow<ZineUiState> = _uiState.asStateFlow()

    fun update(transform: (ZineUiState) -> ZineUiState) {
        _uiState.update(transform)
    }

    fun loadSourceBitmap(bitmap: Bitmap, label: String) {
        _uiState.update { it.copy(sourceBitmap = bitmap, sourceLabel = label, statusMessage = "Placed \"$label\" on cover") }
    }

    fun loadPhotoUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                        ?: error("Could not read photo.")
                }
            }.onSuccess { loadSourceBitmap(it, "Device Photo") }
                .onFailure { err -> _uiState.update { it.copy(errorMessage = err.localizedMessage) } }
        }
    }

    fun loadFromPayload(payloadJson: String) {
        runCatching {
            val o = JSONObject(payloadJson)
            _uiState.update {
                it.copy(
                    title = o.optString("title", it.title),
                    subtitle = o.optString("subtitle", it.subtitle),
                    catalogTag = o.optString("catalogTag", it.catalogTag),
                    creditsLine = o.optString("creditsLine", it.creditsLine),
                    paperHex = o.optString("paperHex", it.paperHex),
                    inkHex = o.optString("inkHex", it.inkHex),
                    accentHex = o.optString("accentHex", it.accentHex),
                    template = runCatching { ZineTemplate.valueOf(o.optString("template")) }.getOrDefault(it.template),
                    statusMessage = "Loaded saved cover layout"
                )
            }
        }
    }

    fun applyRemixRecipe(
        title: String,
        subtitle: String,
        catalogTag: String,
        paperHex: String,
        inkHex: String,
        accentHex: String
    ) {
        _uiState.update {
            it.copy(
                title = title,
                subtitle = subtitle,
                catalogTag = catalogTag,
                paperHex = paperHex,
                inkHex = inkHex,
                accentHex = accentHex,
                statusMessage = "Applied remix cover \"$title\""
            )
        }
    }

    fun exportPng(context: Context) {
        val s = _uiState.value
        if (s.isExporting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true) }
            runCatching {
                val bmp = withContext(Dispatchers.Default) { ZineRenderer.renderBitmap(s, 1f) }
                withContext(Dispatchers.IO) {
                    val fileName = "zine_${s.title.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "cover" }}_${System.currentTimeMillis()}.png"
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
                    context.contentResolver.openOutputStream(uri)?.use { bmp.compress(Bitmap.CompressFormat.PNG, 96, it) }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        values.clear(); values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                        context.contentResolver.update(uri, values, null, null)
                    }
                    fileName
                }
            }.onSuccess { f ->
                _uiState.update { it.copy(isExporting = false, statusMessage = "Saved cover PNG to Pictures/PixelDeck/$f") }
            }.onFailure { e ->
                _uiState.update { it.copy(isExporting = false, errorMessage = e.localizedMessage) }
            }
        }
    }

    fun exportPdf(context: Context) {
        val s = _uiState.value
        if (s.isExporting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true) }
            runCatching {
                val bmp = withContext(Dispatchers.Default) { ZineRenderer.renderBitmap(s, 0.75f) }
                withContext(Dispatchers.IO) {
                    val doc = PdfDocument()
                    val pageInfo = PdfDocument.PageInfo.Builder(bmp.width, bmp.height, 1).create()
                    val page = doc.startPage(pageInfo)
                    page.canvas.drawBitmap(bmp, 0f, 0f, null)
                    doc.finishPage(page)
                    val baos = ByteArrayOutputStream()
                    doc.writeTo(baos)
                    doc.close()
                    val fileName = "zine_${System.currentTimeMillis()}.pdf"
                    val values = ContentValues().apply {
                        put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                        put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOCUMENTS}/PixelDeck")
                            put(MediaStore.MediaColumns.IS_PENDING, 1)
                        }
                    }
                    val col = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY) else MediaStore.Files.getContentUri("external")
                    val uri = context.contentResolver.insert(col, values) ?: error("Could not save PDF.")
                    context.contentResolver.openOutputStream(uri)?.use { it.write(baos.toByteArray()) }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        values.clear(); values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                        context.contentResolver.update(uri, values, null, null)
                    }
                    fileName
                }
            }.onSuccess { f ->
                _uiState.update { it.copy(isExporting = false, statusMessage = "Saved printable PDF to Documents/PixelDeck/$f") }
            }.onFailure { e ->
                _uiState.update { it.copy(isExporting = false, errorMessage = e.localizedMessage) }
            }
        }
    }

    fun saveToVault() {
        val s = _uiState.value
        viewModelScope.launch {
            val thumb = withContext(Dispatchers.Default) { ZineRenderer.renderBitmap(s, 0.35f) }
            val payload = JSONObject().apply {
                put("template", s.template.name)
                put("title", s.title)
                put("subtitle", s.subtitle)
                put("catalogTag", s.catalogTag)
                put("creditsLine", s.creditsLine)
                put("paperHex", s.paperHex)
                put("inkHex", s.inkHex)
                put("accentHex", s.accentHex)
            }.toString()
            repository.savePostAsset(PostVaultKind.ZINE, s.title, "${s.template.label} · ${s.catalogTag}", payload, thumb)
            _uiState.update { it.copy(statusMessage = "Saved \"${s.title}\" to Hub Vault") }
        }
    }

    fun renderPreviewBitmap(): Bitmap = ZineRenderer.renderBitmap(_uiState.value, 0.6f)
    fun consumeMessage() = _uiState.update { it.copy(statusMessage = null) }
    fun dismissError() = _uiState.update { it.copy(errorMessage = null) }

    companion object {
        fun provideFactory(repository: StudioRepository): ViewModelProvider.Factory = viewModelFactory {
            initializer { ZineViewModel(repository) }
        }
    }
}
