package com.example.ui.hub

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.local.MosaicPresetEntity
import com.example.data.local.StudioRepository
import com.example.data.local.SynthKitEntity
import com.example.data.local.VaultSnapshot
import com.example.data.local.VoxelSceneEntity
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "HubViewModel"

enum class VaultFilter(val label: String) {
    ALL("All"),
    BEATS("Beats"),
    MOSAIC("Mosaic"),
    VOXEL("Voxel")
}

sealed interface VaultItem {
    val key: String
    val title: String
    val subtitle: String
    val createdAt: Long
    val filter: VaultFilter

    data class BeatKit(val entity: SynthKitEntity) : VaultItem {
        override val key: String = "kit_${entity.id}"
        override val title: String = entity.name
        override val subtitle: String = "${entity.bitMode} · ${entity.bpm} BPM"
        override val createdAt: Long = entity.createdAt
        override val filter: VaultFilter = VaultFilter.BEATS
    }

    data class MosaicPoster(val entity: MosaicPresetEntity) : VaultItem {
        override val key: String = "mosaic_${entity.id}"
        override val title: String = entity.title
        override val subtitle: String = "${entity.cols}×${entity.rows} · Seed ${entity.masterSeed}"
        override val createdAt: Long = entity.createdAt
        override val filter: VaultFilter = VaultFilter.MOSAIC
    }

    data class VoxelDiorama(val entity: VoxelSceneEntity) : VaultItem {
        override val key: String = "voxel_${entity.id}"
        override val title: String = entity.title
        override val subtitle: String = "3D Voxel · ${entity.aspectRatio}"
        override val createdAt: Long = entity.createdAt
        override val filter: VaultFilter = VaultFilter.VOXEL
    }
}

data class HubUiState(
    val kitCount: Int = 0,
    val mosaicCount: Int = 0,
    val voxelCount: Int = 0,
    val totalCount: Int = 0,
    val selectedFilter: VaultFilter = VaultFilter.ALL,
    val searchQuery: String = "",
    val isRefreshing: Boolean = false,
    val vaultItems: List<VaultItem> = emptyList(),
    val statusMessage: String? = null
)

class HubViewModel(
    private val repository: StudioRepository
) : ViewModel() {

    private val pendingDeletes = MutableStateFlow<Set<String>>(emptySet())
    private val selectedFilter = MutableStateFlow(VaultFilter.ALL)
    private val searchQuery = MutableStateFlow("")
    private val isRefreshing = MutableStateFlow(false)
    private val manualSnapshot = MutableStateFlow<VaultSnapshot?>(null)
    private val statusMessage = MutableStateFlow<String?>(null)

    private val lastDeleted = MutableStateFlow<VaultItem?>(null)

    private data class FilterMeta(
        val pending: Set<String>,
        val filter: VaultFilter,
        val query: String,
        val refreshing: Boolean,
        val status: String?
    )

    private val filterMetaFlow = combine(
        pendingDeletes,
        selectedFilter,
        searchQuery,
        isRefreshing,
        statusMessage
    ) { pending, filter, query, refreshing, status ->
        FilterMeta(pending, filter, query, refreshing, status)
    }

    private val dbSnapshotFlow = combine(
        repository.synthKits,
        repository.mosaicPresets,
        repository.voxelScenes
    ) { kits, mosaics, voxels ->
        VaultSnapshot(kits, mosaics, voxels)
    }

    val uiState: StateFlow<HubUiState> = combine(
        dbSnapshotFlow,
        manualSnapshot,
        filterMetaFlow
    ) { dbSnap, overrideSnap, meta ->
        val snap = overrideSnap ?: dbSnap
        val activeKits = snap.kits.filterNot { "kit_${it.id}" in meta.pending }
        val activeMosaics = snap.mosaics.filterNot { "mosaic_${it.id}" in meta.pending }
        val activeVoxels = snap.voxels.filterNot { "voxel_${it.id}" in meta.pending }

        val merged = buildList {
            activeKits.forEach { add(VaultItem.BeatKit(it)) }
            activeMosaics.forEach { add(VaultItem.MosaicPoster(it)) }
            activeVoxels.forEach { add(VaultItem.VoxelDiorama(it)) }
        }.sortedByDescending { it.createdAt }

        val trimmedQuery = meta.query.trim()
        val filtered = merged.filter { item ->
            val matchesFilter = meta.filter == VaultFilter.ALL || item.filter == meta.filter
            val matchesSearch = trimmedQuery.isEmpty() ||
                item.title.contains(trimmedQuery, ignoreCase = true) ||
                item.subtitle.contains(trimmedQuery, ignoreCase = true)
            matchesFilter && matchesSearch
        }

        HubUiState(
            kitCount = activeKits.size,
            mosaicCount = activeMosaics.size,
            voxelCount = activeVoxels.size,
            totalCount = merged.size,
            selectedFilter = meta.filter,
            searchQuery = meta.query,
            isRefreshing = meta.refreshing,
            vaultItems = filtered,
            statusMessage = meta.status
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = HubUiState()
    )

    fun onFilterSelected(filter: VaultFilter) {
        selectedFilter.value = filter
    }

    fun onSearchQueryChange(query: String) {
        searchQuery.value = query
    }

    fun refresh() {
        if (isRefreshing.value) return
        viewModelScope.launch {
            isRefreshing.value = true
            try {
                val fresh = repository.fetchSnapshot()
                manualSnapshot.value = fresh
                // Keep pendingDeletes in sync only for keys that still somehow exist
                val presentKeys = buildSet {
                    fresh.kits.forEach { add("kit_${it.id}") }
                    fresh.mosaics.forEach { add("mosaic_${it.id}") }
                    fresh.voxels.forEach { add("voxel_${it.id}") }
                }
                pendingDeletes.update { it.intersect(presentKeys) }
                // Let the DB Flow take back control seamlessly
                delay(260)
                manualSnapshot.value = null
            } catch (e: Exception) {
                Log.e(TAG, "Vault refresh failed", e)
                statusMessage.value = "Could not refresh Vault: ${e.localizedMessage ?: "error"}"
            } finally {
                isRefreshing.value = false
            }
        }
    }

    fun deleteItem(item: VaultItem) {
        // Optimistic immediate UI removal before waiting for SQLite I/O
        pendingDeletes.update { it + item.key }
        lastDeleted.value = item
        viewModelScope.launch {
            try {
                when (item) {
                    is VaultItem.BeatKit -> repository.deleteSynthKit(item.entity.id)
                    is VaultItem.MosaicPoster -> repository.deleteMosaicPreset(item.entity.id)
                    is VaultItem.VoxelDiorama -> repository.deleteVoxelScene(item.entity)
                }
                // Force an explicit fresh snapshot to guarantee Room observers & UI never lag
                val fresh = repository.fetchSnapshot()
                manualSnapshot.value = fresh
                pendingDeletes.update { it - item.key }
                manualSnapshot.value = null
            } catch (e: Exception) {
                Log.e(TAG, "Failed deleting vault item ${item.key}", e)
                pendingDeletes.update { it - item.key }
                if (lastDeleted.value?.key == item.key) {
                    lastDeleted.value = null
                }
                statusMessage.value = "Delete failed: ${e.localizedMessage ?: "try again"}"
            }
        }
    }

    fun undoLastDelete() {
        val deleted = lastDeleted.value ?: return
        lastDeleted.value = null
        pendingDeletes.update { it - deleted.key }
        viewModelScope.launch {
            try {
                when (deleted) {
                    is VaultItem.BeatKit -> repository.saveSynthKit(deleted.entity)
                    is VaultItem.MosaicPoster -> repository.saveMosaicPreset(deleted.entity)
                    is VaultItem.VoxelDiorama -> repository.restoreVoxelScene(deleted.entity)
                }
                manualSnapshot.value = null
            } catch (e: Exception) {
                Log.e(TAG, "Failed undoing delete for ${deleted.key}", e)
                statusMessage.value = "Could not restore item."
            }
        }
    }

    suspend fun clearAllVault() {
        pendingDeletes.value = emptySet()
        lastDeleted.value = null
        repository.clearAllCreations()
        manualSnapshot.value = VaultSnapshot(emptyList(), emptyList(), emptyList())
        manualSnapshot.value = null
    }

    fun consumeStatusMessage() {
        statusMessage.value = null
    }

    companion object {
        fun provideFactory(repository: StudioRepository): ViewModelProvider.Factory = viewModelFactory {
            initializer { HubViewModel(repository) }
        }
    }
}
