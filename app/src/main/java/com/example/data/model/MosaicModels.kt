package com.example.data.model

import androidx.compose.ui.graphics.Color
import com.example.data.local.MosaicPresetEntity
import org.json.JSONObject
import kotlin.math.abs

data class StampPalette(
    val id: String,
    val name: String,
    val paperHex: String,
    val colorsHex: List<String>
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

enum class StampMotifFamily {
    // Geometric motifs
    DIAGONAL_SPLIT,
    MODULAR_GRID,
    CHEVRON_BAND,
    CONCENTRIC_SQUARE,
    STEPPED_PYRAMID,
    // Organic motifs
    BOTANICAL_LEAF,
    SOLAR_ARCH,
    WAVE_RIBBON,
    PETAL_BLOOM,
    PEBBLE_CLUSTER
}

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
    val isLocked: Boolean = false
) {
    val key: String get() = "${row}_${col}"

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
    }

    companion object {
        fun fromJson(obj: JSONObject): StampTile {
            val motifName = obj.optString("motif", StampMotifFamily.SOLAR_ARCH.name)
            val motif = StampMotifFamily.entries.firstOrNull { it.name == motifName }
                ?: StampMotifFamily.SOLAR_ARCH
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
                isLocked = true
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

fun generateStampGrid(
    masterSeed: String,
    rows: Int,
    cols: Int,
    paletteId: String,
    organicWeight: Float,
    lockedTiles: Map<String, StampTile>
): List<StampTile> {
    val palette = CURATED_PALETTES.firstOrNull { it.id == paletteId } ?: CURATED_PALETTES.first()
    val colorCount = palette.colorsHex.size.coerceAtLeast(3)
    val baseHash = hashSeedString(masterSeed.ifBlank { "MIDCENTURY-64" })

    val geometricPool = listOf(
        StampMotifFamily.DIAGONAL_SPLIT,
        StampMotifFamily.MODULAR_GRID,
        StampMotifFamily.CHEVRON_BAND,
        StampMotifFamily.CONCENTRIC_SQUARE,
        StampMotifFamily.STEPPED_PYRAMID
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
                    isLocked = false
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
