package com.example.data.local

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

data class VaultSnapshot(
    val kits: List<SynthKitEntity>,
    val mosaics: List<MosaicPresetEntity>,
    val voxels: List<VoxelSceneEntity>
)

class StudioRepository(
    private val context: Context,
    private val dao: StudioDao
) {
    val synthKits: Flow<List<SynthKitEntity>> = dao.observeSynthKits()
    val mosaicPresets: Flow<List<MosaicPresetEntity>> = dao.observeMosaicPresets()
    val voxelScenes: Flow<List<VoxelSceneEntity>> = dao.observeVoxelScenes()
    val atelierVault: AtelierVaultStore = AtelierVaultStore(context)
    val atelierArtworks: Flow<List<SavedAtelierArtwork>> = atelierVault.artworks
    val postVault: PostVaultStore = PostVaultStore(context)
    val postAssets: Flow<List<SavedPostAsset>> = postVault.assets

    suspend fun fetchSnapshot(): VaultSnapshot = withContext(Dispatchers.IO) {
        atelierVault.refreshFromDisk()
        postVault.refreshFromDisk()
        VaultSnapshot(
            kits = dao.getAllSynthKits(),
            mosaics = dao.getAllMosaicPresets(),
            voxels = dao.getAllVoxelScenes()
        )
    }

    suspend fun saveSynthKit(entity: SynthKitEntity): Long = dao.insertSynthKit(entity)
    suspend fun deleteSynthKit(id: Long) = dao.deleteSynthKit(id)

    suspend fun saveMosaicPreset(entity: MosaicPresetEntity, thumbnail: Bitmap? = null): Long {
        val id = dao.insertMosaicPreset(entity)
        if (thumbnail != null) {
            runCatching { atelierVault.saveThumbnail("mosaic", id, thumbnail) }
        }
        return id
    }

    suspend fun deleteMosaicPreset(id: Long) {
        dao.deleteMosaicPreset(id)
    }

    suspend fun saveVoxelScene(
        title: String,
        prompt: String,
        aspectRatio: String,
        referenceBitmap: Bitmap?,
        voxelHtml: String,
        thumbnail: Bitmap? = null
    ): Long {
        val imagePath = if (referenceBitmap != null) {
            saveBitmapToInternalStorage(referenceBitmap)
        } else {
            ""
        }
        val id = dao.insertVoxelScene(
            VoxelSceneEntity(
                title = title,
                prompt = prompt,
                aspectRatio = aspectRatio,
                referenceImagePath = imagePath,
                voxelHtml = voxelHtml
            )
        )
        if (thumbnail != null) {
            runCatching { atelierVault.saveThumbnail("voxel", id, thumbnail) }
        }
        return id
    }

    suspend fun restoreVoxelScene(entity: VoxelSceneEntity): Long = dao.insertVoxelScene(entity)

    suspend fun deleteVoxelScene(entity: VoxelSceneEntity) {
        dao.deleteVoxelScene(entity.id)
        if (entity.referenceImagePath.isNotBlank()) {
            withContext(Dispatchers.IO) {
                runCatching { File(entity.referenceImagePath).delete() }
            }
        }
    }

    suspend fun saveAtelierArtwork(artwork: SavedAtelierArtwork, thumbnail: Bitmap): SavedAtelierArtwork =
        atelierVault.saveArtwork(artwork, thumbnail)

    suspend fun deleteAtelierArtwork(id: String) = atelierVault.deleteArtwork(id)

    suspend fun restoreAtelierArtwork(artwork: SavedAtelierArtwork) = atelierVault.restoreArtwork(artwork)

    suspend fun savePostAsset(
        kind: PostVaultKind,
        title: String,
        subtitle: String,
        payloadJson: String,
        thumbnail: Bitmap?
    ): SavedPostAsset = postVault.saveAsset(kind, title, subtitle, payloadJson, thumbnail)

    suspend fun deletePostAsset(id: String) = postVault.deleteAsset(id)

    suspend fun restorePostAsset(asset: SavedPostAsset) = postVault.restoreAsset(asset)

    fun vaultThumbnailFile(prefix: String, id: Long): File? = atelierVault.thumbnailFile(prefix, id)

    suspend fun clearAllCreations() = withContext(Dispatchers.IO) {
        dao.clearSynthKits()
        dao.clearMosaicPresets()
        dao.clearVoxelScenes()
        atelierVault.clearAll()
        postVault.clearAll()
        runCatching {
            File(context.filesDir, "voxel_refs").deleteRecursively()
        }
    }

    suspend fun loadVoxelBitmap(path: String): Bitmap? = withContext(Dispatchers.IO) {
        if (path.isBlank()) return@withContext null
        val file = File(path)
        if (!file.exists()) return@withContext null
        BitmapFactory.decodeFile(file.absolutePath)
    }

    private suspend fun saveBitmapToInternalStorage(bitmap: Bitmap): String =
        withContext(Dispatchers.IO) {
            val dir = File(context.filesDir, "voxel_refs").apply { mkdirs() }
            val file = File(dir, "ref_${System.currentTimeMillis()}.jpg")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 88, out)
            }
            file.absolutePath
        }
}
