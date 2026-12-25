package com.example.ui.atelier

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.data.model.AtelierBrush
import com.example.data.model.AtelierLayer
import com.example.data.model.AtelierPrimitiveKind
import com.example.data.model.AtelierStroke
import com.example.data.model.SeededRandom
import com.example.data.model.VecPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

object AtelierRenderer {

    /**
     * Renders layered strokes with optional Trim Paths progress (0..1),
     * live motion offsets, and Illustrator-style vector anchor node guides.
     */
    fun drawArtwork(
        canvas: Canvas,
        width: Float,
        height: Float,
        bgHex: String,
        strokes: List<AtelierStroke>,
        layers: List<AtelierLayer>,
        trimProgress: Float = 1f,
        showVectorNodes: Boolean = false,
        pulseScale: Float = 1f,
        vortexAngleDeg: Float = 0f
    ) {
        val bgInt = runCatching { Color.parseColor(bgHex) }.getOrDefault(Color.parseColor("#101E3A"))
        canvas.drawColor(bgInt)

        val visibleLayers = layers.filter { it.visible }.map { it.index }.toSet()
        val ordered = strokes
            .filter { it.layerIndex in visibleLayers }
            .sortedBy { it.layerIndex }

        if (ordered.isEmpty()) return

        canvas.save()
        if (pulseScale != 1f || vortexAngleDeg != 0f) {
            canvas.rotate(vortexAngleDeg, width / 2f, height / 2f)
            canvas.scale(pulseScale, pulseScale, width / 2f, height / 2f)
        }

        val total = ordered.size.toFloat()
        val revealedF = (trimProgress.coerceIn(0f, 1f) * total)

        ordered.forEachIndexed { idx, stroke ->
            val localProgress = (revealedF - idx).coerceIn(0f, 1f)
            if (localProgress <= 0f) return@forEachIndexed
            drawStroke(canvas, width, height, stroke, localProgress, showVectorNodes)
        }
        canvas.restore()
    }

    private fun drawStroke(
        canvas: Canvas,
        width: Float,
        height: Float,
        stroke: AtelierStroke,
        progress: Float,
        showVectorNodes: Boolean
    ) {
        val baseColor = runCatching { Color.parseColor(stroke.colorHex) }.getOrDefault(Color.WHITE)
        val alphaInt = (stroke.alpha.coerceIn(0.1f, 1f) * 255).toInt()
        val paintColor = Color.argb(alphaInt, Color.red(baseColor), Color.green(baseColor), Color.blue(baseColor))
        val sizeRef = min(width, height)
        val strokeW = max(2f, stroke.widthFrac * sizeRef)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = paintColor
            strokeWidth = strokeW
            strokeCap = if (stroke.brush == AtelierBrush.MARKER) Paint.Cap.SQUARE else Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            style = if (stroke.filled) Paint.Style.FILL else Paint.Style.STROKE
        }

        val pts = stroke.points.map { VecPoint(it.x * width, it.y * height) }
        if (pts.isEmpty()) return

        // 4-way radial symmetry mirror brush draws into all quadrants
        if (stroke.brush == AtelierBrush.SYMMETRY && stroke.kind == AtelierPrimitiveKind.POLYLINE) {
            val transforms = listOf(
                Pair(1f, 1f),
                Pair(-1f, 1f),
                Pair(1f, -1f),
                Pair(-1f, -1f)
            )
            transforms.forEach { (sx, sy) ->
                val mirrored = pts.map { p ->
                    val dx = p.x - width / 2f
                    val dy = p.y - height / 2f
                    VecPoint(width / 2f + dx * sx, height / 2f + dy * sy)
                }
                drawPolylinePath(canvas, mirrored, stroke.brush, paint, paintColor, strokeW, progress, stroke.id)
            }
            return
        }

        when (stroke.kind) {
            AtelierPrimitiveKind.CIRCLE -> {
                val c = pts.first()
                val edge = pts.getOrElse(1) { VecPoint(c.x + sizeRef * 0.08f, c.y) }
                val r = max(4f, hypot(edge.x - c.x, edge.y - c.y)) * progress
                canvas.drawCircle(c.x, c.y, r, paint)
                if (stroke.brush == AtelierBrush.IMPASTO && !stroke.filled) {
                    val inner = Paint(paint).apply {
                        color = tint(paintColor, 0.25f)
                        strokeWidth = strokeW * 0.48f
                    }
                    canvas.drawCircle(c.x, c.y, r * 0.92f, inner)
                }
            }
            AtelierPrimitiveKind.RECT -> {
                val p0 = pts.first()
                val p1 = pts.getOrElse(1) { VecPoint(p0.x + sizeRef * 0.14f, p0.y + sizeRef * 0.1f) }
                val l = min(p0.x, p1.x)
                val t = min(p0.y, p1.y)
                val r = l + abs(p1.x - p0.x) * progress
                val b = t + abs(p1.y - p0.y)
                canvas.drawRoundRect(RectF(l, t, r, b), strokeW * 0.4f, strokeW * 0.4f, paint)
            }
            AtelierPrimitiveKind.TRIANGLE -> {
                val p0 = pts.first()
                val p1 = pts.getOrElse(1) { VecPoint(p0.x + sizeRef * 0.18f, p0.y + sizeRef * 0.18f) }
                val l = min(p0.x, p1.x)
                val r = max(p0.x, p1.x)
                val topY = min(p0.y, p1.y)
                val botY = max(p0.y, p1.y)
                val midX = (l + r) / 2f
                val path = Path().apply {
                    moveTo(midX, topY)
                    lineTo(l + (r - l) * progress, botY)
                    lineTo(l, botY)
                    close()
                }
                canvas.drawPath(path, paint)
            }
            AtelierPrimitiveKind.SWIRL -> {
                val c = pts.first()
                val edge = pts.getOrElse(1) { VecPoint(c.x + sizeRef * 0.12f, c.y) }
                val maxR = max(10f, hypot(edge.x - c.x, edge.y - c.y))
                val steps = max(12, (48 * progress).toInt())
                val path = Path()
                for (i in 0..steps) {
                    val t = i / 48f
                    val angle = t * PI.toFloat() * 4.5f
                    val rad = maxR * t
                    val px = c.x + cos(angle) * rad
                    val py = c.y + sin(angle) * rad
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                paint.style = Paint.Style.STROKE
                canvas.drawPath(path, paint)
                // Impasto parallel highlight ridge
                if (stroke.brush == AtelierBrush.IMPASTO || stroke.brush == AtelierBrush.RIBBON) {
                    val ridge = Paint(paint).apply {
                        color = tint(paintColor, 0.32f)
                        strokeWidth = strokeW * 0.42f
                    }
                    canvas.drawPath(path, ridge)
                }
            }
            AtelierPrimitiveKind.CROWN -> {
                val p0 = pts.first()
                val p1 = pts.getOrElse(1) { VecPoint(p0.x + sizeRef * 0.25f, p0.y + sizeRef * 0.14f) }
                val l = min(p0.x, p1.x)
                val r = max(p0.x, p1.x)
                val topY = min(p0.y, p1.y)
                val botY = max(p0.y, p1.y)
                val w = r - l
                val crownPts = listOf(
                    VecPoint(l, botY),
                    VecPoint(l + w * 0.04f, topY + (botY - topY) * 0.15f),
                    VecPoint(l + w * 0.28f, topY + (botY - topY) * 0.58f),
                    VecPoint(l + w * 0.50f, topY),
                    VecPoint(l + w * 0.72f, topY + (botY - topY) * 0.58f),
                    VecPoint(l + w * 0.96f, topY + (botY - topY) * 0.15f),
                    VecPoint(r, botY),
                    VecPoint(l, botY)
                )
                drawPolylinePath(canvas, crownPts, stroke.brush, paint, paintColor, strokeW, progress, stroke.id)
            }
            AtelierPrimitiveKind.DOT_CLUSTER -> {
                val rng = SeededRandom(stroke.id)
                val count = max(1, (pts.size * progress).toInt())
                paint.style = Paint.Style.FILL
                for (i in 0 until count) {
                    val p = pts[i]
                    val rad = strokeW * (0.45f + rng.nextFloat() * 0.65f)
                    canvas.drawCircle(p.x, p.y, rad, paint)
                    // soft halo dots around each star/speck
                    paint.alpha = (alphaInt * 0.4f).toInt()
                    canvas.drawCircle(p.x, p.y, rad * 1.9f, paint)
                    paint.alpha = alphaInt
                }
            }
            AtelierPrimitiveKind.POLYLINE -> {
                drawPolylinePath(canvas, pts, stroke.brush, paint, paintColor, strokeW, progress, stroke.id)
            }
        }

        // Illustrator-style vector anchor nodes overlay
        if (showVectorNodes && progress >= 0.98f) {
            val handlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#35F2B8")
                style = Paint.Style.FILL
            }
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#0B0E14")
                style = Paint.Style.STROKE
                strokeWidth = 2f
            }
            val stride = max(1, pts.size / 6)
            pts.forEachIndexed { idx, p ->
                if (idx % stride == 0 || idx == pts.lastIndex) {
                    canvas.drawCircle(p.x, p.y, 4.5f, handlePaint)
                    canvas.drawCircle(p.x, p.y, 4.5f, borderPaint)
                }
            }
        }
    }

    private fun drawPolylinePath(
        canvas: Canvas,
        pts: List<VecPoint>,
        brush: AtelierBrush,
        paint: Paint,
        paintColor: Int,
        strokeW: Float,
        progress: Float,
        seed: Long
    ) {
        if (pts.size == 1) {
            paint.style = Paint.Style.FILL
            canvas.drawCircle(pts[0].x, pts[0].y, strokeW * 0.55f, paint)
            return
        }
        val visibleCount = max(2, (pts.size * progress).toInt().coerceAtMost(pts.size))

        if (brush == AtelierBrush.SPRAY) {
            val rng = SeededRandom(seed)
            paint.style = Paint.Style.FILL
            for (i in 0 until visibleCount) {
                val p = pts[i]
                for (s in 0 until 7) {
                    val angle = rng.nextFloat() * 2f * PI.toFloat()
                    val dist = rng.nextFloat() * strokeW * 1.45f
                    val dotR = max(1.2f, strokeW * (0.11f + rng.nextFloat() * 0.16f))
                    paint.alpha = ((Color.alpha(paintColor)) * (0.35f + rng.nextFloat() * 0.65f)).toInt()
                    canvas.drawCircle(p.x + cos(angle) * dist, p.y + sin(angle) * dist, dotR, paint)
                }
            }
            paint.alpha = Color.alpha(paintColor)
            return
        }

        val path = Path().apply {
            moveTo(pts[0].x, pts[0].y)
            for (i in 1 until visibleCount - 1) {
                val mx = (pts[i].x + pts[i + 1].x) / 2f
                val my = (pts[i].y + pts[i + 1].y) / 2f
                quadTo(pts[i].x, pts[i].y, mx, my)
            }
            lineTo(pts[visibleCount - 1].x, pts[visibleCount - 1].y)
        }
        paint.style = Paint.Style.STROKE
        canvas.drawPath(path, paint)

        when (brush) {
            AtelierBrush.IMPASTO -> {
                // Van Gogh tactile offset ridge lines
                val ridgeDark = Paint(paint).apply {
                    color = shade(paintColor, 0.25f)
                    strokeWidth = strokeW * 0.34f
                }
                val ridgeLight = Paint(paint).apply {
                    color = tint(paintColor, 0.35f)
                    strokeWidth = strokeW * 0.28f
                }
                canvas.save()
                canvas.translate(strokeW * 0.22f, strokeW * 0.18f)
                canvas.drawPath(path, ridgeDark)
                canvas.restore()
                canvas.save()
                canvas.translate(-strokeW * 0.18f, -strokeW * 0.18f)
                canvas.drawPath(path, ridgeLight)
                canvas.restore()
            }
            AtelierBrush.RIBBON -> {
                val glow = Paint(paint).apply {
                    color = tint(paintColor, 0.45f)
                    strokeWidth = strokeW * 0.38f
                }
                canvas.drawPath(path, glow)
            }
            else -> Unit
        }
    }

    /**
     * Illustrator-style Smart Auto-Shape recognizer:
     * detects rough hand-drawn lines, circles, or rectangles and snaps them to crisp vector geometry.
     */
    fun snapToSmartShape(raw: AtelierStroke): AtelierStroke {
        val pts = raw.points
        if (pts.size < 4 || raw.kind != AtelierPrimitiveKind.POLYLINE || raw.brush == AtelierBrush.SYMMETRY) {
            return raw
        }
        val first = pts.first()
        val last = pts.last()
        val minX = pts.minOf { it.x }
        val maxX = pts.maxOf { it.x }
        val minY = pts.minOf { it.y }
        val maxY = pts.maxOf { it.y }
        val boxW = maxX - minX
        val boxH = maxY - minY
        val diag = hypot(boxW, boxH)
        if (diag < 0.08f) return raw

        // Total drawn length
        var pathLen = 0f
        for (i in 1 until pts.size) {
            pathLen += hypot(pts[i].x - pts[i - 1].x, pts[i].y - pts[i - 1].y)
        }
        val chord = hypot(last.x - first.x, last.y - first.y)

        // 1. Straight line snap (path length very close to end-to-end distance)
        if (pathLen > 0.06f && (chord / pathLen) > 0.90f) {
            return raw.copy(
                points = listOf(first, last),
                isSmartSnapped = true
            )
        }

        // 2. Closed shape detection (start and end reasonably close)
        if (chord < diag * 0.34f && boxW > 0.06f && boxH > 0.06f) {
            val cx = (minX + maxX) / 2f
            val cy = (minY + maxY) / 2f
            val avgR = pts.map { hypot(it.x - cx, it.y - cy) }.average().toFloat()
            val variance = pts.map { abs(hypot(it.x - cx, it.y - cy) - avgR) }.average().toFloat()

            // Circle snap
            if (avgR > 0.03f && variance / avgR < 0.22f && abs(boxW - boxH) < max(boxW, boxH) * 0.35f) {
                return raw.copy(
                    kind = AtelierPrimitiveKind.CIRCLE,
                    points = listOf(VecPoint(cx, cy), VecPoint(cx + avgR, cy)),
                    isSmartSnapped = true
                )
            }
            // Rectangle snap
            return raw.copy(
                kind = AtelierPrimitiveKind.RECT,
                points = listOf(VecPoint(minX, minY), VecPoint(maxX, maxY)),
                isSmartSnapped = true
            )
        }
        return raw
    }

    private fun tint(color: Int, factor: Float): Int {
        val r = (Color.red(color) + (255 - Color.red(color)) * factor).toInt().coerceIn(0, 255)
        val g = (Color.green(color) + (255 - Color.green(color)) * factor).toInt().coerceIn(0, 255)
        val b = (Color.blue(color) + (255 - Color.blue(color)) * factor).toInt().coerceIn(0, 255)
        return Color.argb(Color.alpha(color), r, g, b)
    }

    private fun shade(color: Int, factor: Float): Int {
        val r = (Color.red(color) * (1f - factor)).toInt().coerceIn(0, 255)
        val g = (Color.green(color) * (1f - factor)).toInt().coerceIn(0, 255)
        val b = (Color.blue(color) * (1f - factor)).toInt().coerceIn(0, 255)
        return Color.argb(Color.alpha(color), r, g, b)
    }

    fun renderBitmap(
        size: Int,
        bgHex: String,
        strokes: List<AtelierStroke>,
        layers: List<AtelierLayer>
    ): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        drawArtwork(canvas, size.toFloat(), size.toFloat(), bgHex, strokes, layers, trimProgress = 1f)
        return bmp
    }

    /** Generates clean Illustrator-compatible standalone SVG vector markup. */
    fun buildSvg(
        title: String,
        bgHex: String,
        strokes: List<AtelierStroke>,
        layers: List<AtelierLayer>,
        size: Int = 1000
    ): String {
        val visible = layers.filter { it.visible }.map { it.index }.toSet()
        val sb = StringBuilder()
        sb.appendLine("""<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 $size $size" width="$size" height="$size">""")
        sb.appendLine("  <title>${escapeXml(title)}</title>")
        sb.appendLine("""  <rect width="$size" height="$size" fill="$bgHex" />""")

        strokes.filter { it.layerIndex in visible }.sortedBy { it.layerIndex }.forEach { s ->
            val sw = String.format("%.1f", max(2f, s.widthFrac * size))
            val op = String.format("%.2f", s.alpha)
            val fill = if (s.filled) s.colorHex else "none"
            val strokeAttr = if (s.filled) "none" else s.colorHex
            when (s.kind) {
                AtelierPrimitiveKind.CIRCLE -> {
                    val c = s.points.first()
                    val e = s.points.getOrElse(1) { VecPoint(c.x + 0.08f, c.y) }
                    val r = hypot((e.x - c.x) * size, (e.y - c.y) * size)
                    sb.appendLine("""  <circle cx="${(c.x * size).toInt()}" cy="${(c.y * size).toInt()}" r="${r.toInt()}" fill="$fill" stroke="$strokeAttr" stroke-width="$sw" opacity="$op" />""")
                }
                AtelierPrimitiveKind.RECT -> {
                    val p0 = s.points.first()
                    val p1 = s.points.getOrElse(1) { VecPoint(p0.x + 0.14f, p0.y + 0.1f) }
                    val x = (min(p0.x, p1.x) * size).toInt()
                    val y = (min(p0.y, p1.y) * size).toInt()
                    val w = (abs(p1.x - p0.x) * size).toInt()
                    val h = (abs(p1.y - p0.y) * size).toInt()
                    sb.appendLine("""  <rect x="$x" y="$y" width="$w" height="$h" rx="4" fill="$fill" stroke="$strokeAttr" stroke-width="$sw" opacity="$op" />""")
                }
                AtelierPrimitiveKind.TRIANGLE -> {
                    val p0 = s.points.first()
                    val p1 = s.points.getOrElse(1) { VecPoint(p0.x + 0.16f, p0.y + 0.16f) }
                    val l = (min(p0.x, p1.x) * size).toInt()
                    val r = (max(p0.x, p1.x) * size).toInt()
                    val t = (min(p0.y, p1.y) * size).toInt()
                    val b = (max(p0.y, p1.y) * size).toInt()
                    val m = (l + r) / 2
                    sb.appendLine("""  <polygon points="$m,$t $r,$b $l,$b" fill="$fill" stroke="$strokeAttr" stroke-width="$sw" opacity="$op" />""")
                }
                else -> {
                    val d = s.points.mapIndexed { idx, p ->
                        val cmd = if (idx == 0) "M" else "L"
                        "$cmd${(p.x * size).toInt()},${(p.y * size).toInt()}"
                    }.joinToString(" ")
                    sb.appendLine("""  <path d="$d" fill="none" stroke="${s.colorHex}" stroke-width="$sw" stroke-linecap="round" stroke-linejoin="round" opacity="$op" />""")
                }
            }
        }
        sb.appendLine("</svg>")
        return sb.toString()
    }

    private fun escapeXml(s: String): String =
        s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

    suspend fun savePngToPictures(context: Context, bitmap: Bitmap, title: String): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val safe = title.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "atelier" }
                val fileName = "${safe}_${System.currentTimeMillis()}.png"
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(MediaStore.MediaColumns.MIME_TYPE, "image/png")
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/PixelDeck")
                        put(MediaStore.MediaColumns.IS_PENDING, 1)
                    }
                }
                val resolver = context.contentResolver
                val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                } else {
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                }
                val uri = resolver.insert(collection, values) ?: error("Could not create MediaStore image.")
                resolver.openOutputStream(uri)?.use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                } ?: error("Could not write PNG stream.")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    values.clear()
                    values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                }
                fileName
            }
        }

    suspend fun saveSvgToDocuments(context: Context, svgContent: String, title: String): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val safe = title.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "atelier" }
                val fileName = "${safe}_${System.currentTimeMillis()}.svg"
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(MediaStore.MediaColumns.MIME_TYPE, "image/svg+xml")
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOCUMENTS}/PixelDeck")
                        put(MediaStore.MediaColumns.IS_PENDING, 1)
                    }
                }
                val resolver = context.contentResolver
                val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                } else {
                    MediaStore.Files.getContentUri("external")
                }
                val uri = resolver.insert(collection, values) ?: error("Could not create SVG file entry.")
                resolver.openOutputStream(uri)?.use { out ->
                    out.write(svgContent.toByteArray(Charsets.UTF_8))
                } ?: error("Could not write SVG stream.")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    values.clear()
                    values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                }
                fileName
            }
        }
}
