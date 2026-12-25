package com.example.ui.hub

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.local.MosaicPresetEntity
import com.example.data.local.StudioRepository
import com.example.data.local.SynthKitEntity
import com.example.data.local.VoxelSceneEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface VaultItem {
    val key: String
    val title: String
    val subtitle: String
    val createdAt: Long

    data class BeatKit(val entity: SynthKitEntity) : VaultItem {
        override val key: String = "kit_${entity.id}"
        override val title: String = entity.name
        override val subtitle: String = "${entity.bitMode} · ${entity.bpm} BPM"
        override val createdAt: Long = entity.createdAt
    }

    data class MosaicPoster(val entity: MosaicPresetEntity) : VaultItem {
        override val key: String = "mosaic_${entity.id}"
        override val title: String = entity.title
        override val subtitle: String = "${entity.cols}×${entity.rows} · Seed ${entity.masterSeed}"
        override val createdAt: Long = entity.createdAt
    }

    data class VoxelDiorama(val entity: VoxelSceneEntity) : VaultItem {
        override val key: String = "voxel_${entity.id}"
        override val title: String = entity.title
        override val subtitle: String = "3D Voxel · ${entity.aspectRatio}"
        override val createdAt: Long = entity.createdAt
    }
}

data class HubUiState(
    val kitCount: Int = 0,
    val mosaicCount: Int = 0,
    val voxelCount: Int = 0,
    val vaultItems: List<VaultItem> = emptyList()
)

class HubViewModel(
    private val repository: StudioRepository
) : ViewModel() {

    val uiState: StateFlow<HubUiState> = combine(
        repository.synthKits,
        repository.mosaicPresets,
        repository.voxelScenes
    ) { kits, mosaics, voxels ->
        val merged = buildList {
            kits.forEach { add(VaultItem.BeatKit(it)) }
            mosaics.forEach { add(VaultItem.MosaicPoster(it)) }
            voxels.forEach { add(VaultItem.VoxelDiorama(it)) }
        }.sortedByDescending { it.createdAt }

        HubUiState(
            kitCount = kits.size,
            mosaicCount = mosaics.size,
            voxelCount = voxels.size,
            vaultItems = merged
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = HubUiState()
    )

    private val _lastDeleted = MutableStateFlow<VaultItem?>(null)

    fun deleteItem(item: VaultItem) {
        viewModelScope.launch {
            _lastDeleted.value = item
            when (item) {
                is VaultItem.BeatKit -> repository.deleteSynthKit(item.entity.id)
                is VaultItem.MosaicPoster -> repository.deleteMosaicPreset(item.entity.id)
                is VaultItem.VoxelDiorama -> repository.deleteVoxelScene(item.entity)
            }
        }
    }

    fun undoLastDelete() {
        val deleted = _lastDeleted.value ?: return
        _lastDeleted.value = null
        viewModelScope.launch {
            when (deleted) {
                is VaultItem.BeatKit -> repository.saveSynthKit(deleted.entity)
                is VaultItem.MosaicPoster -> repository.saveMosaicPreset(deleted.entity)
                is VaultItem.VoxelDiorama -> repository.restoreVoxelScene(deleted.entity)
            }
        }
    }

    companion object {
        fun provideFactory(repository: StudioRepository): ViewModelProvider.Factory = viewModelFactory {
            initializer { HubViewModel(repository) }
        }
    }
}
