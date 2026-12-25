package com.example.data.model

import android.graphics.Bitmap
import androidx.compose.ui.graphics.Color
import com.example.data.local.MosaicPresetEntity
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.sqrt

data class StampPalette(
    val id: String,
    val name: String,
    val paperHex: String,
    val colorsHex: List<String>,
    val isCustom: Boolean = false
) {
    val paperColor: Color get() = parseHexColor(paperHex)
    val colors: List<Color> get() = colorsHex.map { parseHexColor(it) }
}

fun parseHexColor(hex: String): Color {
    return runCatching {
        Color(android.graphics.Color.parseColor(hex))
    }.getOrDefault(Color(0xFF35F2B8))
}

val CURATED_PALETTES = listOf(
    StampPalette(
        id = "bauhaus",
        name = "Bauhaus",
        paperHex = "#F3ECE1",
        colorsHex = listOf("#1C2230", "#D94436", "#E7A929", "#28589C", "#548C72")
    ),
    StampPalette(
        id = "kyoto",
        name = "Kyoto",
        paperHex = "#EFECE3",
        colorsHex = listOf("#233329", "#4D7759", "#B84C3D", "#D6A954", "#6E7F80")
    ),
    StampPalette(
        id = "terracotta",
        name = "Terracotta",
        paperHex = "#F6EBDD",
        colorsHex = listOf("#2C1E1B", "#C85A38", "#E39A4A", "#68867A", "#8F3D46")
    ),
    StampPalette(
        id = "arcade_dusk",
        name = "Arcade",
        paperHex = "#151923",
        colorsHex = listOf("#35F2B8", "#FF6B57", "#F5C451", "#5B9DFF", "#C87BFF")
    ),
    StampPalette(
        id = "nordic",
        name = "Nordic",
        paperHex = "#EBF0F2",
        colorsHex = listOf("#21303E", "#4D768E", "#C97E6B", "#88A89A", "#D3AF68")
    ),
    StampPalette(
        id = "cobalt",
        name = "Cobalt",
        paperHex = "#F1EFEA",
        colorsHex = listOf("#122659", "#275DAD", "#E85D3F", "#F2C14E", "#7EA3CC")
    )
)

enum class StampMotifFamily(val label: String) {
    // Geometric motifs
    DIAGONAL_SPLIT("Diagonal"),
    MODULAR_GRID("Modular Grid"),
    CHEVRON_BAND("Chevron"),
    CONCENTRIC_SQUARE("Concentric"),
    STEPPED_PYRAMID("Pyramid"),
    SUNDIAL("Sundial"),
    ARCHWAY("Archway"),
    TYPO_MARK("Typo Mark"),
    // Organic motifs
    BOTANICAL_LEAF("Botanical"),
    SOLAR_ARCH("Solar Arch"),
    WAVE_RIBBON("Wave Ribbon"),
    PETAL_BLOOM("Petal Bloom"),
    PEBBLE_CLUSTER("Pebbles")
}

enum class PostmarkStyle(val label: String) {
    NONE("Clean"),
    WAVY("Wavy"),
    CIRCULAR("Postmark"),
    AIRMAIL("Airmail")
}

enum class KineticMotionStyle(val label: String) {
    PULSE("Pulse"),
    ROTATE("Spin"),
    RIPPLE("Ripple"),
    SHUFFLE("Color Shift")
}

enum class MosaicExportFormat(val label: String, val subtitle: String, val isPdf: Boolean = false) {
    POSTER("Poster PNG", "Framed collector print"),
    WALLPAPER("Phone 9:20", "1080×2400 wallpaper"),
    TABLET("Wide 16:10", "1920×1200 desktop"),
    SEAMLESS("Seamless Tile", "1024×1024 repeating"),
    STAMP_SHEET_PDF("Print Sheet PDF", "US Letter w/ cut lines", isPdf = true)
}

data class MosaicCollectionTheme(
    val id: String,
    val label: String,
    val seedPrefix: String,
    val paletteId: String,
    val organicWeight: Float,
    val postmarkStyle: PostmarkStyle,
    val paperGrain: Float,
    val perforated: Boolean,
    val accentHex: String
)

val MOSAIC_COLLECTION_THEMES = listOf(
    MosaicCollectionTheme(
        id = "retro_kyoto",
        label = "Retro Kyoto",
        seedPrefix = "KYOTO",
        paletteId = "kyoto",
        organicWeight = 0.72f,
        postmarkStyle = PostmarkStyle.CIRCULAR,
        paperGrain = 0.45f,
        perforated = true,
        accentHex = "#B84C3D"
    ),
    MosaicCollectionTheme(
        id = "solar_punk",
        label = "Solar Punk",
        seedPrefix = "SOLAR",
        paletteId = "terracotta",
        organicWeight = 0.65f,
        postmarkStyle = PostmarkStyle.WAVY,
        paperGrain = 0.35f,
        perforated = true,
        accentHex = "#E39A4A"
    ),
    MosaicCollectionTheme(
        id = "bauhaus_press",
        label = "Bauhaus Print",
        seedPrefix = "BAUHAUS",
        paletteId = "bauhaus",
        organicWeight = 0.22f,
        postmarkStyle = PostmarkStyle.AIRMAIL,
        paperGrain = 0.55f,
        perforated = true,
        accentHex = "#D94436"
    ),
    MosaicCollectionTheme(
        id = "cyber_arcade",
        label = "Cyber Arcade",
        seedPrefix = "ARCADE",
        paletteId = "arcade_dusk",
        organicWeight = 0.3f,
        postmarkStyle = PostmarkStyle.NONE,
        paperGrain = 0.2f,
        perforated = false,
        accentHex = "#35F2B8"
    ),
    MosaicCollectionTheme(
        id = "nordic_post",
        label = "Nordic Press",
        seedPrefix = "NORDIC",
        paletteId = "nordic",
        organicWeight = 0.58f,
        postmarkStyle = PostmarkStyle.CIRCULAR,
        paperGrain = 0.48f,
        perforated = true,
        accentHex = "#4D768E"
    ),
    MosaicCollectionTheme(
        id = "cobalt_air",
        label = "Cobalt Air",
        seedPrefix = "AIRMAIL",
        paletteId = "cobalt",
        organicWeight = 0.4f,
        postmarkStyle = PostmarkStyle.AIRMAIL,
        paperGrain = 0.4f,
        perforated = true,
        accentHex = "#E85D3F"
    )
)

data class StampTile(
    val row: Int,
    val col: Int,
    val tileSeed: Long,
    val paletteId: String,
    val motif: StampMotifFamily,
    val bgIndex: Int,
    val primaryIndex: Int,
    val secondaryIndex: Int,
    val accentIndex: Int,
    val rotationQuarter: Int,
    val organicFactor: Float,
    val detailDensity: Int,
    val stampValueLabel: String,
    val isLocked: Boolean = false,
    // Optional layered remix overrides (kept backward-compatible in JSON)
    val postmarkOverride: PostmarkStyle? = null,
    val customPaletteHex: List<String>? = null,
    val customPaperHex: String? = null
) {
    val key: String get() = "${row}_${col}"

    fun resolvePalette(allPalettes: List<StampPalette>): StampPalette {
        if (!customPaletteHex.isNullOrEmpty()) {
            return StampPalette(
                id = paletteId,
                name = "Custom",
                paperHex = customPaperHex ?: "#F3ECE1",
                colorsHex = customPaletteHex,
                isCustom = true
            )
        }
        return allPalettes.firstOrNull { it.id == paletteId }
            ?: CURATED_PALETTES.firstOrNull { it.id == paletteId }
            ?: CURATED_PALETTES.first()
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("row", row)
        put("col", col)
        put("tileSeed", tileSeed)
        put("paletteId", paletteId)
        put("motif", motif.name)
        put("bgIndex", bgIndex)
        put("primaryIndex", primaryIndex)
        put("secondaryIndex", secondaryIndex)
        put("accentIndex", accentIndex)
        put("rotationQuarter", rotationQuarter)
        put("organicFactor", organicFactor.toDouble())
        put("detailDensity", detailDensity)
        put("stampValueLabel", stampValueLabel)
        put("isLocked", true)
        if (postmarkOverride != null) put("postmarkOverride", postmarkOverride.name)
        if (!customPaletteHex.isNullOrEmpty()) {
            val arr = JSONArray()
            customPaletteHex.forEach { arr.put(it) }
            put("customPaletteHex", arr)
        }
        if (!customPaperHex.isNullOrBlank()) put("customPaperHex", customPaperHex)
    }

    companion object {
        fun fromJson(obj: JSONObject): StampTile {
            val motifName = obj.optString("motif", StampMotifFamily.SOLAR_ARCH.name)
            val motif = StampMotifFamily.entries.firstOrNull { it.name == motifName }
                ?: StampMotifFamily.SOLAR_ARCH
            val postmarkName = obj.optString("postmarkOverride", "")
            val postmark = if (postmarkName.isNotBlank()) {
                PostmarkStyle.entries.firstOrNull { it.name == postmarkName }
            } else null
            val customArr = obj.optJSONArray("customPaletteHex")
            val customColors = if (customArr != null && customArr.length() >= 3) {
                (0 until customArr.length()).map { customArr.optString(it, "#35F2B8") }
            } else null
            val customPaper = obj.optString("customPaperHex", "").ifBlank { null }

            return StampTile(
                row = obj.optInt("row", 0),
                col = obj.optInt("col", 0),
                tileSeed = obj.optLong("tileSeed", 1L),
                paletteId = obj.optString("paletteId", "bauhaus"),
                motif = motif,
                bgIndex = obj.optInt("bgIndex", 0),
                primaryIndex = obj.optInt("primaryIndex", 1),
                secondaryIndex = obj.optInt("secondaryIndex", 2),
                accentIndex = obj.optInt("accentIndex", 3),
                rotationQuarter = obj.optInt("rotationQuarter", 0),
                organicFactor = obj.optDouble("organicFactor", 0.5).toFloat(),
                detailDensity = obj.optInt("detailDensity", 3),
                stampValueLabel = obj.optString("stampValueLabel", "12¢"),
                isLocked = true,
                postmarkOverride = postmark,
                customPaletteHex = customColors,
                customPaperHex = customPaper
            )
        }
    }
}

/** Deterministic Mulberry32 PRNG keyed from string/long seeds. */
class SeededRandom(seed: Long) {
    private var state: Int = (seed xor (seed ushr 32)).toInt().let { if (it == 0) 0x6D2B79F5 else it }

    fun nextFloat(): Float {
        state += 0x6D2B79F5
        var t = state
        t = (t xor (t ushr 15)) * (t or 1)
        t = t xor (t + ((t xor (t ushr 7)) * (t or 61)))
        val out = (t xor (t ushr 14)) ushr 0
        return out.toFloat() / 4294967296f
    }

    fun nextInt(bound: Int): Int {
        if (bound <= 1) return 0
        return (nextFloat() * bound).toInt().coerceIn(0, bound - 1)
    }
}

fun hashSeedString(seed: String): Long {
    var h = 1125899906842597L // FNV-style 64-bit prime seed
    for (ch in seed) {
        h = 31L * h + ch.code.toLong()
    }
    return abs(h)
}

/**
 * Extracts a crisp, well-contrasted 5-color collection palette + warm/cool paper tint
 * directly from any user photo on-device (no network or broad storage permissions required).
 */
fun extractPaletteFromBitmap(bitmap: Bitmap, label: String = "Photo"): StampPalette {
    val sampleW = 32
    val sampleH = 32
    val scaled = Bitmap.createScaledBitmap(bitmap, sampleW, sampleH, true)
    val pixels = IntArray(sampleW * sampleH)
    scaled.getPixels(pixels, 0, sampleW, 0, 0, sampleW, sampleH)
    if (scaled !== bitmap) scaled.recycle()

    // Bucket into 4x4x4 RGB bins weighted by mild saturation preference
    data class Bucket(var rSum: Long = 0, var gSum: Long = 0, var bSum: Long = 0, var count: Int = 0, var weight: Float = 0f)
    val buckets = Array(64) { Bucket() }
    val hsv = FloatArray(3)
    var avgLum = 0.0

    for (px in pixels) {
        val r = (px shr 16) and 0xFF
        val g = (px shr 8) and 0xFF
        val b = px and 0xFF
        android.graphics.Color.RGBToHSV(r, g, b, hsv)
        val lum = (0.299 * r + 0.587 * g + 0.114 * b) / 255.0
        avgLum += lum
        val idx = ((r shr 6) shl 4) or ((g shr 6) shl 2) or (b shr 6)
        val bkt = buckets[idx]
        bkt.rSum += r
        bkt.gSum += g
        bkt.bSum += b
        bkt.count++
        bkt.weight += 1f + hsv[1] * 2.2f
    }

    val ranked = buckets
        .filter { it.count > 0 }
        .sortedByDescending { it.weight }
        .map { bkt ->
            Triple(
                (bkt.rSum / bkt.count).toInt().coerceIn(0, 255),
                (bkt.gSum / bkt.count).toInt().coerceIn(0, 255),
                (bkt.bSum / bkt.count).toInt().coerceIn(0, 255)
            )
        }

    // Pick 5 maximally spaced dominant swatches
    val chosen = mutableListOf<Triple<Int, Int, Int>>()
    for (c in ranked) {
        if (chosen.size >= 5) break
        val farEnough = chosen.all { e ->
            val dr = (c.first - e.first).toFloat()
            val dg = (c.second - e.second).toFloat()
            val db = (c.third - e.third).toFloat()
            sqrt(dr * dr + dg * dg + db * db) > 58f
        }
        if (farEnough || chosen.isEmpty()) chosen.add(c)
    }
    // Fill remaining if photo was very monochromatic
    for (c in ranked) {
        if (chosen.size >= 5) break
        if (!chosen.contains(c)) chosen.add(c)
    }
    val fallback = listOf(
        Triple(28, 34, 48),
        Triple(217, 68, 54),
        Triple(231, 169, 41),
        Triple(40, 88, 156),
        Triple(84, 140, 114)
    )
    var fi = 0
    while (chosen.size < 5) {
        chosen.add(fallback[fi++ % fallback.size])
    }

    val swatches = chosen.map { (r, g, b) -> String.format("#%02X%02X%02X", r, g, b) }
    val darkImage = (avgLum / pixels.size.coerceAtLeast(1)) < 0.36
    val paperHex = if (darkImage) "#171B24" else "#F4EFE6"

    return StampPalette(
        id = "photo_custom",
        name = label.take(10),
        paperHex = paperHex,
        colorsHex = swatches,
        isCustom = true
    )
}

fun generateStampGrid(
    masterSeed: String,
    rows: Int,
    cols: Int,
    paletteId: String,
    organicWeight: Float,
    lockedTiles: Map<String, StampTile>,
    customPalette: StampPalette? = null
): List<StampTile> {
    val palette = if (customPalette != null && paletteId == customPalette.id) {
        customPalette
    } else {
        CURATED_PALETTES.firstOrNull { it.id == paletteId } ?: CURATED_PALETTES.first()
    }
    val colorCount = palette.colorsHex.size.coerceAtLeast(3)
    val baseHash = hashSeedString(masterSeed.ifBlank { "MIDCENTURY-64" })

    val geometricPool = listOf(
        StampMotifFamily.DIAGONAL_SPLIT,
        StampMotifFamily.MODULAR_GRID,
        StampMotifFamily.CHEVRON_BAND,
        StampMotifFamily.CONCENTRIC_SQUARE,
        StampMotifFamily.STEPPED_PYRAMID,
        StampMotifFamily.SUNDIAL,
        StampMotifFamily.ARCHWAY,
        StampMotifFamily.TYPO_MARK
    )
    val organicPool = listOf(
        StampMotifFamily.BOTANICAL_LEAF,
        StampMotifFamily.SOLAR_ARCH,
        StampMotifFamily.WAVE_RIBBON,
        StampMotifFamily.PETAL_BLOOM,
        StampMotifFamily.PEBBLE_CLUSTER
    )
    val denoms = listOf("05¢", "10¢", "12¢", "15¢", "20¢", "25¢", "40¢", "50¢", "75¢", "1.0")

    val tiles = mutableListOf<StampTile>()
    for (r in 0 until rows) {
        for (c in 0 until cols) {
            val key = "${r}_${c}"
            val locked = lockedTiles[key]
            if (locked != null) {
                tiles.add(locked.copy(row = r, col = c, isLocked = true))
                continue
            }
            val tileSeed = baseHash xor ((r + 1).toLong() * 73856093L) xor ((c + 1).toLong() * 19349663L)
            val rng = SeededRandom(tileSeed)
            val pickOrganic = rng.nextFloat() < organicWeight
            val motif = if (pickOrganic) {
                organicPool[rng.nextInt(organicPool.size)]
            } else {
                geometricPool[rng.nextInt(geometricPool.size)]
            }
            val bgIdx = rng.nextInt(colorCount)
            var primIdx = rng.nextInt(colorCount)
            if (primIdx == bgIdx) primIdx = (primIdx + 1) % colorCount
            var secIdx = rng.nextInt(colorCount)
            if (secIdx == bgIdx || secIdx == primIdx) secIdx = (primIdx + 1) % colorCount
            if (secIdx == bgIdx) secIdx = (secIdx + 1) % colorCount
            val accIdx = (secIdx + 1) % colorCount

            tiles.add(
                StampTile(
                    row = r,
                    col = c,
                    tileSeed = abs(tileSeed % 999999L),
                    paletteId = palette.id,
                    motif = motif,
                    bgIndex = bgIdx,
                    primaryIndex = primIdx,
                    secondaryIndex = secIdx,
                    accentIndex = accIdx,
                    rotationQuarter = rng.nextInt(4),
                    organicFactor = organicWeight,
                    detailDensity = 2 + rng.nextInt(4),
                    stampValueLabel = denoms[rng.nextInt(denoms.size)],
                    isLocked = false,
                    customPaletteHex = if (palette.isCustom) palette.colorsHex else null,
                    customPaperHex = if (palette.isCustom) palette.paperHex else null
                )
            )
        }
    }
    return tiles
}

fun encodeLockedTiles(map: Map<String, StampTile>): String {
    val obj = JSONObject()
    map.forEach { (key, tile) ->
        obj.put(key, tile.toJson())
    }
    return obj.toString()
}

fun decodeLockedTiles(json: String): Map<String, StampTile> {
    if (json.isBlank()) return emptyMap()
    return runCatching {
        val obj = JSONObject(json)
        val out = mutableMapOf<String, StampTile>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            out[k] = StampTile.fromJson(obj.getJSONObject(k))
        }
        out
    }.getOrDefault(emptyMap())
}

fun MosaicPresetEntity.toTitleLabel(): String = title.ifBlank { masterSeed }
