package com.example.data.local

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

enum class PostVaultKind(val label: String) {
    COLOR_LAB("Color Lab"),
    MOTION_FX("Motion FX"),
    REEL_CUT("Reel Cut"),
    ZINE("Zine Cover")
}

data class SavedPostAsset(
    val id: String,
    val kind: PostVaultKind,
    val title: String,
    val subtitle: String,
    val payloadJson: String,
    val createdAt: Long,
    val thumbnailPath: String
)

/**
 * Zero-migration local vault for Post Suite & Zine presets (Color Lab LUT grades,
 * Motion FX keyframe rigs, Reel Cut project metadata, and Zine covers) plus
 * shareable `.pixeldeck` bundle export/import.
 */
class PostVaultStore(context: Context) {
    private val appContext = context.applicationContext
    private val postDir = File(appContext.filesDir, "post_vault").apply { mkdirs() }
    private val thumbsDir = File(appContext.filesDir, "vault_thumbs").apply { mkdirs() }

    private val _assets = MutableStateFlow<List<SavedPostAsset>>(emptyList())
    val assets: StateFlow<List<SavedPostAsset>> = _assets.asStateFlow()

    init {
        _assets.value = loadAllFromDisk()
    }

    suspend fun refreshFromDisk(): List<SavedPostAsset> = withContext(Dispatchers.IO) {
        val list = loadAllFromDisk()
        _assets.value = list
        list
    }

    suspend fun saveAsset(
        kind: PostVaultKind,
        title: String,
        subtitle: String,
        payloadJson: String,
        thumbnail: Bitmap?
    ): SavedPostAsset = withContext(Dispatchers.IO) {
        postDir.mkdirs()
        thumbsDir.mkdirs()
        val id = "${kind.name.lowercase()}_${UUID.randomUUID().toString().take(8)}"
        var thumbPath = ""
        if (thumbnail != null && !thumbnail.isRecycled) {
            val file = File(thumbsDir, "post_$id.png")
            FileOutputStream(file).use { out ->
                thumbnail.compress(Bitmap.CompressFormat.PNG, 88, out)
            }
            thumbPath = file.absolutePath
        }
        val asset = SavedPostAsset(
            id = id,
            kind = kind,
            title = title.ifBlank { kind.label },
            subtitle = subtitle,
            payloadJson = payloadJson,
            createdAt = System.currentTimeMillis(),
            thumbnailPath = thumbPath
        )
        File(postDir, "$id.json").writeText(encodeAsset(asset), Charsets.UTF_8)
        _assets.value = loadAllFromDisk()
        asset
    }

    suspend fun restoreAsset(asset: SavedPostAsset) = withContext(Dispatchers.IO) {
        postDir.mkdirs()
        File(postDir, "${asset.id}.json").writeText(encodeAsset(asset), Charsets.UTF_8)
        _assets.value = loadAllFromDisk()
    }

    suspend fun deleteAsset(id: String) = withContext(Dispatchers.IO) {
        runCatching { File(postDir, "$id.json").delete() }
        _assets.value = loadAllFromDisk()
    }

    suspend fun clearAll() = withContext(Dispatchers.IO) {
        runCatching { postDir.deleteRecursively() }
        postDir.mkdirs()
        _assets.value = emptyList()
    }

    /** Exports all Post Suite & Zine presets as a single `.pixeldeck` JSON bundle in Documents/PixelDeck/. */
    suspend fun exportBundleToDocuments(context: Context, packName: String = "pixeldeck_pack"): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val items = loadAllFromDisk()
                val arr = JSONArray()
                items.forEach { arr.put(JSONObject(encodeAsset(it))) }
                val root = JSONObject().apply {
                    put("format", "pixeldeck-bundle")
                    put("version", 1)
                    put("exportedAt", System.currentTimeMillis())
                    put("postAssets", arr)
                }
                val safe = packName.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "pixeldeck_pack" }
                val fileName = "${safe}_${System.currentTimeMillis()}.pixeldeck"
                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(MediaStore.MediaColumns.MIME_TYPE, "application/json")
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOCUMENTS}/PixelDeck")
                        put(MediaStore.MediaColumns.IS_PENDING, 1)
                    }
                }
                val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                } else {
                    MediaStore.Files.getContentUri("external")
                }
                val uri = resolver.insert(collection, values) ?: error("Could not create bundle file.")
                resolver.openOutputStream(uri)?.use { out ->
                    out.write(root.toString(2).toByteArray(Charsets.UTF_8))
                } ?: error("Could not write bundle.")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    values.clear()
                    values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                }
                fileName
            }
        }

    /** Imports presets from a `.pixeldeck` JSON file URI into the local vault. */
    suspend fun importBundleFromUri(context: Context, uri: Uri): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: error("Could not read bundle file.")
                val root = JSONObject(raw)
                val format = root.optString("format")
                if (format != "pixeldeck-bundle") error("Not a valid .pixeldeck bundle.")
                val arr = root.optJSONArray("postAssets") ?: return@runCatching 0
                var count = 0
                postDir.mkdirs()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val decoded = decodeAsset(obj.toString())
                    val imported = decoded.copy(id = "${decoded.kind.name.lowercase()}_${UUID.randomUUID().toString().take(8)}")
                    File(postDir, "${imported.id}.json").writeText(encodeAsset(imported), Charsets.UTF_8)
                    count++
                }
                _assets.value = loadAllFromDisk()
                count
            }
        }

    private fun loadAllFromDisk(): List<SavedPostAsset> {
        val files = postDir.listFiles { f -> f.isFile && f.extension == "json" } ?: return emptyList()
        return files.mapNotNull { file ->
            runCatching { decodeAsset(file.readText(Charsets.UTF_8)) }.getOrNull()
        }.sortedByDescending { it.createdAt }
    }

    private fun encodeAsset(a: SavedPostAsset): String = JSONObject().apply {
        put("id", a.id)
        put("kind", a.kind.name)
        put("title", a.title)
        put("subtitle", a.subtitle)
        put("payloadJson", a.payloadJson)
        put("createdAt", a.createdAt)
        put("thumbnailPath", a.thumbnailPath)
    }.toString()

    private fun decodeAsset(raw: String): SavedPostAsset {
        val obj = JSONObject(raw)
        val kind = runCatching { PostVaultKind.valueOf(obj.optString("kind")) }.getOrDefault(PostVaultKind.COLOR_LAB)
        return SavedPostAsset(
            id = obj.optString("id", UUID.randomUUID().toString().take(8)),
            kind = kind,
            title = obj.optString("title", kind.label),
            subtitle = obj.optString("subtitle", ""),
            payloadJson = obj.optString("payloadJson", "{}"),
            createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
            thumbnailPath = obj.optString("thumbnailPath", "")
        )
    }
}
