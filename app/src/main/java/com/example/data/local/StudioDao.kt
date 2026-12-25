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

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSynthKit(kit: SynthKitEntity): Long

    @Query("DELETE FROM synth_kits WHERE id = :id")
    suspend fun deleteSynthKit(id: Long)

    @Query("SELECT * FROM mosaic_presets ORDER BY createdAt DESC")
    fun observeMosaicPresets(): Flow<List<MosaicPresetEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMosaicPreset(preset: MosaicPresetEntity): Long

    @Query("DELETE FROM mosaic_presets WHERE id = :id")
    suspend fun deleteMosaicPreset(id: Long)

    @Query("SELECT * FROM voxel_scenes ORDER BY createdAt DESC")
    fun observeVoxelScenes(): Flow<List<VoxelSceneEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVoxelScene(scene: VoxelSceneEntity): Long

    @Query("DELETE FROM voxel_scenes WHERE id = :id")
    suspend fun deleteVoxelScene(id: Long)
}
