package com.example.data.local

import android.content.Context
import android.graphics.Bitmap
import com.example.data.model.AtelierBrush
import com.example.data.model.AtelierLayer
import com.example.data.model.AtelierMotionMode
import com.example.data.model.AtelierPrimitiveKind
import com.example.data.model.AtelierStroke
import com.example.data.model.AtelierStyle
import com.example.data.model.VecPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

data class SavedAtelierArtwork(
    val id: String,
    val title: String,
    val artistNote: String,
    val style: AtelierStyle,
    val bgHex: String,
    val motionMode: AtelierMotionMode,
    val layers: List<AtelierLayer>,
    val strokes: List<AtelierStroke>,
    val createdAt: Long,
    val thumbnailPath: String
)

/**
 * Lightweight zero-migration local vault for Motion Atelier artworks
 * and shared PNG artwork thumbnails for Mosaic, Voxel, and Atelier Vault cards.
 */
class AtelierVaultStore(context: Context) {
    private val appContext = context.applicationContext
    private val vaultDir = File(appContext.filesDir, "atelier_vault").apply { mkdirs() }
    private val thumbsDir = File(appContext.filesDir, "vault_thumbs").apply { mkdirs() }

    private val _artworks = MutableStateFlow<List<SavedAtelierArtwork>>(emptyList())
    val artworks: StateFlow<List<SavedAtelierArtwork>> = _artworks.asStateFlow()

    init {
        _artworks.value = loadAllFromDisk()
    }

    suspend fun refreshFromDisk(): List<SavedAtelierArtwork> = withContext(Dispatchers.IO) {
        val loaded = loadAllFromDisk()
        _artworks.value = loaded
        loaded
    }

    suspend fun saveArtwork(artwork: SavedAtelierArtwork, thumbnail: Bitmap): SavedAtelierArtwork =
        withContext(Dispatchers.IO) {
            vaultDir.mkdirs()
            thumbsDir.mkdirs()
            val thumbFile = File(thumbsDir, "atelier_${artwork.id}.png")
            FileOutputStream(thumbFile).use { out ->
                thumbnail.compress(Bitmap.CompressFormat.PNG, 90, out)
            }
            val saved = artwork.copy(thumbnailPath = thumbFile.absolutePath)
            val jsonFile = File(vaultDir, "${saved.id}.json")
            jsonFile.writeText(encodeArtwork(saved), Charsets.UTF_8)
            _artworks.value = loadAllFromDisk()
            saved
        }

    suspend fun restoreArtwork(artwork: SavedAtelierArtwork) = withContext(Dispatchers.IO) {
        vaultDir.mkdirs()
        val jsonFile = File(vaultDir, "${artwork.id}.json")
        jsonFile.writeText(encodeArtwork(artwork), Charsets.UTF_8)
        _artworks.value = loadAllFromDisk()
    }

    suspend fun deleteArtwork(id: String) = withContext(Dispatchers.IO) {
        runCatching { File(vaultDir, "$id.json").delete() }
        // Keep thumbnail until undo window expires or clear on full vault clear
        _artworks.value = loadAllFromDisk()
    }

    suspend fun clearAll() = withContext(Dispatchers.IO) {
        runCatching { vaultDir.deleteRecursively() }
        runCatching { thumbsDir.deleteRecursively() }
        vaultDir.mkdirs()
        thumbsDir.mkdirs()
        _artworks.value = emptyList()
    }

    /** Saves a PNG thumbnail for a Mosaic preset or Voxel diorama so Hub displays rich artwork previews. */
    suspend fun saveThumbnail(prefix: String, id: Long, bitmap: Bitmap): String =
        withContext(Dispatchers.IO) {
            thumbsDir.mkdirs()
            val file = File(thumbsDir, "${prefix}_$id.png")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 88, out)
            }
            file.absolutePath
        }

    fun thumbnailFile(prefix: String, id: Long): File? {
        val f = File(thumbsDir, "${prefix}_$id.png")
        return if (f.exists()) f else null
    }

    suspend fun deleteThumbnail(prefix: String, id: Long) = withContext(Dispatchers.IO) {
        runCatching { File(thumbsDir, "${prefix}_$id.png").delete() }
    }

    private fun loadAllFromDisk(): List<SavedAtelierArtwork> {
        val files = vaultDir.listFiles { f -> f.isFile && f.extension == "json" } ?: return emptyList()
        return files.mapNotNull { file ->
            runCatching { decodeArtwork(file.readText(Charsets.UTF_8)) }.getOrNull()
        }.sortedByDescending { it.createdAt }
    }

    private fun encodeArtwork(art: SavedAtelierArtwork): String {
        val obj = JSONObject()
        obj.put("id", art.id)
        obj.put("title", art.title)
        obj.put("artistNote", art.artistNote)
        obj.put("style", art.style.name)
        obj.put("bgHex", art.bgHex)
        obj.put("motionMode", art.motionMode.name)
        obj.put("createdAt", art.createdAt)
        obj.put("thumbnailPath", art.thumbnailPath)

        val layersArr = JSONArray()
        art.layers.forEach { layer ->
            layersArr.put(JSONObject().apply {
                put("index", layer.index)
                put("name", layer.name)
                put("visible", layer.visible)
            })
        }
        obj.put("layers", layersArr)

        val strokesArr = JSONArray()
        art.strokes.forEach { s ->
            val ptsArr = JSONArray()
            s.points.forEach { pt ->
                ptsArr.put(JSONArray().put(pt.x.toDouble()).put(pt.y.toDouble()))
            }
            strokesArr.put(JSONObject().apply {
                put("id", s.id)
                put("layerIndex", s.layerIndex)
                put("brush", s.brush.name)
                put("colorHex", s.colorHex)
                put("widthFrac", s.widthFrac.toDouble())
                put("alpha", s.alpha.toDouble())
                put("kind", s.kind.name)
                put("filled", s.filled)
                put("snapped", s.isSmartSnapped)
                put("points", ptsArr)
            })
        }
        obj.put("strokes", strokesArr)
        return obj.toString()
    }

    private fun decodeArtwork(raw: String): SavedAtelierArtwork {
        val obj = JSONObject(raw)
        val style = runCatching { AtelierStyle.valueOf(obj.optString("style", AtelierStyle.VAN_GOGH.name)) }
            .getOrDefault(AtelierStyle.VAN_GOGH)
        val motion = runCatching { AtelierMotionMode.valueOf(obj.optString("motionMode", AtelierMotionMode.DRAW_ON.name)) }
            .getOrDefault(AtelierMotionMode.DRAW_ON)

        val layers = mutableListOf<AtelierLayer>()
        val layersArr = obj.optJSONArray("layers")
        if (layersArr != null) {
            for (i in 0 until layersArr.length()) {
                val l = layersArr.getJSONObject(i)
                layers.add(AtelierLayer(l.optInt("index", i), l.optString("name", "Layer $i"), l.optBoolean("visible", true)))
            }
        }
        if (layers.isEmpty()) {
            layers.addAll(listOf(AtelierLayer(0, "Backdrop", true), AtelierLayer(1, "Subject", true), AtelierLayer(2, "Highlights", true)))
        }

        val strokes = mutableListOf<AtelierStroke>()
        val strokesArr = obj.optJSONArray("strokes")
        if (strokesArr != null) {
            for (i in 0 until strokesArr.length()) {
                val s = strokesArr.getJSONObject(i)
                val pts = mutableListOf<VecPoint>()
                val ptsArr = s.optJSONArray("points")
                if (ptsArr != null) {
                    for (j in 0 until ptsArr.length()) {
                        val p = ptsArr.getJSONArray(j)
                        pts.add(VecPoint(p.optDouble(0, 0.0).toFloat(), p.optDouble(1, 0.0).toFloat()))
                    }
                }
                if (pts.isEmpty()) continue
                strokes.add(
                    AtelierStroke(
                        id = s.optLong("id", i.toLong()),
                        layerIndex = s.optInt("layerIndex", 1),
                        brush = runCatching { AtelierBrush.valueOf(s.optString("brush")) }.getOrDefault(AtelierBrush.PEN),
                        colorHex = s.optString("colorHex", "#FFFFFF"),
                        widthFrac = s.optDouble("widthFrac", 0.02).toFloat(),
                        alpha = s.optDouble("alpha", 1.0).toFloat(),
                        kind = runCatching { AtelierPrimitiveKind.valueOf(s.optString("kind")) }.getOrDefault(AtelierPrimitiveKind.POLYLINE),
                        filled = s.optBoolean("filled", false),
                        points = pts,
                        isSmartSnapped = s.optBoolean("snapped", false)
                    )
                )
            }
        }

        return SavedAtelierArtwork(
            id = obj.getString("id"),
            title = obj.optString("title", "Untitled Canvas"),
            artistNote = obj.optString("artistNote", ""),
            style = style,
            bgHex = obj.optString("bgHex", style.bgHex),
            motionMode = motion,
            layers = layers,
            strokes = strokes,
            createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
            thumbnailPath = obj.optString("thumbnailPath", "")
        )
    }
}
