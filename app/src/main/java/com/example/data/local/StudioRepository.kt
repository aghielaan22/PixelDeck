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

    suspend fun fetchSnapshot(): VaultSnapshot = withContext(Dispatchers.IO) {
        VaultSnapshot(
            kits = dao.getAllSynthKits(),
            mosaics = dao.getAllMosaicPresets(),
            voxels = dao.getAllVoxelScenes()
        )
    }

    suspend fun saveSynthKit(entity: SynthKitEntity): Long = dao.insertSynthKit(entity)
    suspend fun deleteSynthKit(id: Long) = dao.deleteSynthKit(id)

    suspend fun saveMosaicPreset(entity: MosaicPresetEntity): Long = dao.insertMosaicPreset(entity)
    suspend fun deleteMosaicPreset(id: Long) = dao.deleteMosaicPreset(id)

    suspend fun saveVoxelScene(
        title: String,
        prompt: String,
        aspectRatio: String,
        referenceBitmap: Bitmap?,
        voxelHtml: String
    ): Long {
        val imagePath = if (referenceBitmap != null) {
            saveBitmapToInternalStorage(referenceBitmap)
        } else {
            ""
        }
        return dao.insertVoxelScene(
            VoxelSceneEntity(
                title = title,
                prompt = prompt,
                aspectRatio = aspectRatio,
                referenceImagePath = imagePath,
                voxelHtml = voxelHtml
            )
        )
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

    suspend fun clearAllCreations() = withContext(Dispatchers.IO) {
        dao.clearSynthKits()
        dao.clearMosaicPresets()
        dao.clearVoxelScenes()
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
