package com.example.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.VoxelLightingMood
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.studioDataStore by preferencesDataStore(name = "pixeldeck_settings")

enum class AppThemePreset(
    val id: String,
    val label: String,
    val description: String,
    val isDark: Boolean
) {
    OBSIDIAN("obsidian", "Obsidian", "Anodized dark console", true),
    WARM_PAPER("paper", "Warm Paper", "Mid-century daylight desk", false),
    MIDNIGHT_NEON("neon", "Midnight", "Deep navy synthwave", true),
    MONO_SLATE("mono", "Mono Slate", "Minimal graphite studio", true);

    companion object {
        fun fromId(id: String?): AppThemePreset =
            entries.firstOrNull { it.id == id } ?: OBSIDIAN
    }
}

enum class AppAccentChoice(val id: String, val label: String, val hex: String?) {
    AUTO("auto", "Studio", null),
    MINT("mint", "Mint", "#35F2B8"),
    CORAL("coral", "Coral", "#FF6B57"),
    GOLD("gold", "Gold", "#F5C451"),
    COBALT("cobalt", "Cobalt", "#5B9DFF"),
    VIOLET("violet", "Violet", "#B784FF");

    companion object {
        fun fromId(id: String?): AppAccentChoice =
            entries.firstOrNull { it.id == id } ?: AUTO
    }
}

enum class AppCornerStyle(val id: String, val label: String, val scale: Float) {
    ROUNDED("rounded", "Soft", 1f),
    CRISP("crisp", "Crisp", 0.55f);

    companion object {
        fun fromId(id: String?): AppCornerStyle =
            entries.firstOrNull { it.id == id } ?: ROUNDED
    }
}

data class StudioSettings(
    val themePreset: AppThemePreset = AppThemePreset.OBSIDIAN,
    val accentChoice: AppAccentChoice = AppAccentChoice.AUTO,
    val cornerStyle: AppCornerStyle = AppCornerStyle.ROUNDED,
    val masterVolume: Float = 0.85f,
    val hapticsEnabled: Boolean = true,
    val defaultBitMode: String = "8-BIT",
    val defaultVoxelMood: VoxelLightingMood = VoxelLightingMood.STUDIO,
    val voxelAutoRotateDefault: Boolean = true,
    val voxelWireframeDefault: Boolean = true,
    val mosaicPerforatedDefault: Boolean = true
)

class SettingsRepository(private val context: Context) {
    private object Keys {
        val THEME = stringPreferencesKey("theme_preset")
        val ACCENT = stringPreferencesKey("accent_choice")
        val CORNERS = stringPreferencesKey("corner_style")
        val VOLUME = floatPreferencesKey("master_volume")
        val HAPTICS = booleanPreferencesKey("haptics_enabled")
        val BIT_MODE = stringPreferencesKey("default_bit_mode")
        val VOXEL_MOOD = stringPreferencesKey("default_voxel_mood")
        val VOXEL_AUTOROTATE = booleanPreferencesKey("voxel_autorotate")
        val VOXEL_WIREFRAME = booleanPreferencesKey("voxel_wireframe")
        val MOSAIC_PERFORATED = booleanPreferencesKey("mosaic_perforated")
    }

    val settings: Flow<StudioSettings> = context.studioDataStore.data.map { prefs ->
        StudioSettings(
            themePreset = AppThemePreset.fromId(prefs[Keys.THEME]),
            accentChoice = AppAccentChoice.fromId(prefs[Keys.ACCENT]),
            cornerStyle = AppCornerStyle.fromId(prefs[Keys.CORNERS]),
            masterVolume = (prefs[Keys.VOLUME] ?: 0.85f).coerceIn(0f, 1f),
            hapticsEnabled = prefs[Keys.HAPTICS] ?: true,
            defaultBitMode = prefs[Keys.BIT_MODE]?.takeIf { it == "8-BIT" || it == "16-BIT" } ?: "8-BIT",
            defaultVoxelMood = VoxelLightingMood.entries.firstOrNull { it.name == prefs[Keys.VOXEL_MOOD] }
                ?: VoxelLightingMood.STUDIO,
            voxelAutoRotateDefault = prefs[Keys.VOXEL_AUTOROTATE] ?: true,
            voxelWireframeDefault = prefs[Keys.VOXEL_WIREFRAME] ?: true,
            mosaicPerforatedDefault = prefs[Keys.MOSAIC_PERFORATED] ?: true
        )
    }

    suspend fun setThemePreset(preset: AppThemePreset) = context.studioDataStore.edit {
        it[Keys.THEME] = preset.id
    }

    suspend fun setAccentChoice(choice: AppAccentChoice) = context.studioDataStore.edit {
        it[Keys.ACCENT] = choice.id
    }

    suspend fun setCornerStyle(style: AppCornerStyle) = context.studioDataStore.edit {
        it[Keys.CORNERS] = style.id
    }

    suspend fun setMasterVolume(volume: Float) = context.studioDataStore.edit {
        it[Keys.VOLUME] = volume.coerceIn(0f, 1f)
    }

    suspend fun setHapticsEnabled(enabled: Boolean) = context.studioDataStore.edit {
        it[Keys.HAPTICS] = enabled
    }

    suspend fun setDefaultBitMode(mode: String) = context.studioDataStore.edit {
        it[Keys.BIT_MODE] = mode
    }

    suspend fun setDefaultVoxelMood(mood: VoxelLightingMood) = context.studioDataStore.edit {
        it[Keys.VOXEL_MOOD] = mood.name
    }

    suspend fun setVoxelAutoRotateDefault(enabled: Boolean) = context.studioDataStore.edit {
        it[Keys.VOXEL_AUTOROTATE] = enabled
    }

    suspend fun setVoxelWireframeDefault(enabled: Boolean) = context.studioDataStore.edit {
        it[Keys.VOXEL_WIREFRAME] = enabled
    }

    suspend fun setMosaicPerforatedDefault(enabled: Boolean) = context.studioDataStore.edit {
        it[Keys.MOSAIC_PERFORATED] = enabled
    }

    suspend fun resetAll() = context.studioDataStore.edit { it.clear() }
}
