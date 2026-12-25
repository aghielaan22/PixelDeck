package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "synth_kits")
data class SynthKitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val genrePrompt: String,
    val bitMode: String,
    val bpm: Int,
    val padsJson: String,
    val patternJson: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "mosaic_presets")
data class MosaicPresetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val masterSeed: String,
    val rows: Int,
    val cols: Int,
    val paletteId: String,
    val organicWeight: Float,
    val perforatedBorders: Boolean,
    val lockedTilesJson: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "voxel_scenes")
data class VoxelSceneEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val prompt: String,
    val aspectRatio: String,
    val referenceImagePath: String,
    val voxelHtml: String,
    val createdAt: Long = System.currentTimeMillis()
)
