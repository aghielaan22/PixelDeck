package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface StudioDao {
    @Query("SELECT * FROM synth_kits ORDER BY createdAt DESC")
    fun observeSynthKits(): Flow<List<SynthKitEntity>>

    @Query("SELECT * FROM synth_kits ORDER BY createdAt DESC")
    suspend fun getAllSynthKits(): List<SynthKitEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSynthKit(kit: SynthKitEntity): Long

    @Query("DELETE FROM synth_kits WHERE id = :id")
    suspend fun deleteSynthKit(id: Long)

    @Query("DELETE FROM synth_kits")
    suspend fun clearSynthKits()

    @Query("SELECT * FROM mosaic_presets ORDER BY createdAt DESC")
    fun observeMosaicPresets(): Flow<List<MosaicPresetEntity>>

    @Query("SELECT * FROM mosaic_presets ORDER BY createdAt DESC")
    suspend fun getAllMosaicPresets(): List<MosaicPresetEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMosaicPreset(preset: MosaicPresetEntity): Long

    @Query("DELETE FROM mosaic_presets WHERE id = :id")
    suspend fun deleteMosaicPreset(id: Long)

    @Query("DELETE FROM mosaic_presets")
    suspend fun clearMosaicPresets()

    @Query("SELECT * FROM voxel_scenes ORDER BY createdAt DESC")
    fun observeVoxelScenes(): Flow<List<VoxelSceneEntity>>

    @Query("SELECT * FROM voxel_scenes ORDER BY createdAt DESC")
    suspend fun getAllVoxelScenes(): List<VoxelSceneEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVoxelScene(scene: VoxelSceneEntity): Long

    @Query("DELETE FROM voxel_scenes WHERE id = :id")
    suspend fun deleteVoxelScene(id: Long)

    @Query("DELETE FROM voxel_scenes")
    suspend fun clearVoxelScenes()
}
