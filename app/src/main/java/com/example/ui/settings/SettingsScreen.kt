package com.example.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoAwesomeMosaic
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.model.VoxelLightingMood
import com.example.data.prefs.AppAccentChoice
import com.example.data.prefs.AppCornerStyle
import com.example.data.prefs.AppThemePreset
import com.example.data.prefs.SettingsRepository
import com.example.data.prefs.StudioSettings
import com.example.ui.hub.HubUiState
import com.example.ui.theme.GlassCard
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LiquidGlassBackdrop
import com.example.ui.theme.LocalHapticsEnabled
import com.example.ui.theme.PixelDeckTheme
import com.example.ui.theme.paletteFor
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    settings: StudioSettings,
    vaultState: HubUiState,
    settingsRepository: SettingsRepository,
    onClearVault: suspend () -> Unit,
    onResetDefaults: suspend () -> Unit,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val p = PixelDeckTheme.palette
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val hapticsOn = LocalHapticsEnabled.current
    val snackbarHostState = remember { SnackbarHostState() }
    var showClearDialog by remember { mutableStateOf(false) }

    fun pulse() {
        if (hapticsOn) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    Box(modifier = modifier.fillMaxSize()) {
        LiquidGlassBackdrop()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (onBack != null) {
                    IconButton(
                        onClick = { pulse(); onBack() },
                        modifier = Modifier.testTag("settings_back_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = p.inkPrimary
                        )
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Settings",
                        style = MaterialTheme.typography.headlineMedium,
                        color = p.inkPrimary
                    )
                    Text(
                        text = "Personalize themes, acoustics, studio defaults, and local storage.",
                        style = MaterialTheme.typography.bodySmall,
                        color = p.inkMuted
                    )
                }
            }

            // APPEARANCE SECTION
            SettingsGroupCard(
                title = "Appearance",
                icon = Icons.Rounded.Palette,
                accent = p.beatsAccent
            ) {
                Text("Theme Studio", style = MaterialTheme.typography.labelLarge, color = p.inkPrimary)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AppThemePreset.entries.forEach { preset ->
                        ThemePreviewTile(
                            preset = preset,
                            selected = settings.themePreset == preset,
                            onClick = {
                                pulse()
                                scope.launch { settingsRepository.setThemePreset(preset) }
                            }
                        )
                    }
                }

                HorizontalDivider(color = p.bezel.copy(alpha = 0.6f))

                Text("Accent Color", style = MaterialTheme.typography.labelLarge, color = p.inkPrimary)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppAccentChoice.entries.forEach { choice ->
                        val selected = settings.accentChoice == choice
                        val dotColor = choice.hex?.let { Color(android.graphics.Color.parseColor(it)) } ?: p.beatsAccent
                        Surface(
                            onClick = {
                                pulse()
                                scope.launch { settingsRepository.setAccentChoice(choice) }
                            },
                            color = if (selected) dotColor.copy(alpha = 0.16f) else p.well,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) dotColor else p.bezel),
                            modifier = Modifier.testTag("settings_accent_${choice.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(dotColor)
                                )
                                Text(
                                    text = choice.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) p.inkPrimary else p.inkSecondary
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = p.bezel.copy(alpha = 0.6f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Corner Geometry", style = MaterialTheme.typography.titleSmall, color = p.inkPrimary)
                        Text("Soft rounded vs crisp hardware edges", style = MaterialTheme.typography.bodySmall, color = p.inkMuted)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AppCornerStyle.entries.forEach { style ->
                            FilterChip(
                                selected = settings.cornerStyle == style,
                                onClick = {
                                    pulse()
                                    scope.launch { settingsRepository.setCornerStyle(style) }
                                },
                                label = { Text(style.label, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = p.beatsAccent.copy(alpha = 0.2f),
                                    selectedLabelColor = p.beatsAccent
                                )
                            )
                        }
                    }
                }
            }

            // LIQUID GLASS STUDIO
            SettingsGroupCard(
                title = "Liquid Glass",
                icon = Icons.Rounded.AutoAwesome,
                accent = p.voxelAccent
            ) {
                // Live animated glass preview tile
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(104.dp)
                        .clip(RoundedCornerShape(18.dp))
                ) {
                    LiquidGlassBackdrop(forceEnabled = true)
                    GlassCard(
                        forceGlass = true,
                        accent = p.beatsAccent,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .fillMaxWidth(0.84f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(p.beatsAccent.copy(alpha = 0.25f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, null, tint = p.beatsAccent, modifier = Modifier.size(18.dp))
                            }
                            Column {
                                Text(
                                    text = if (settings.liquidGlassEnabled) "Liquid Glass Active" else "Preview Only — Toggle On",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = p.inkPrimary
                                )
                                Text(
                                    text = "Refractive rims · fluid ambient glow",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = p.inkSecondary
                                )
                            }
                        }
                    }
                }

                SettingsToggleRow(
                    title = "Enable Liquid Glass UI",
                    subtitle = "Animated fluid backdrop, translucent frost & specular borders",
                    icon = Icons.Rounded.AutoAwesome,
                    checked = settings.liquidGlassEnabled,
                    accent = p.voxelAccent,
                    onCheckedChange = { on ->
                        pulse()
                        scope.launch { settingsRepository.setLiquidGlassEnabled(on) }
                    }
                )

                HorizontalDivider(color = p.bezel.copy(alpha = 0.5f))

                GlassControlSlider("Frost Translucency", settings.glassIntensity, 0.15f..1f, "${(settings.glassIntensity * 100).toInt()}%", p.voxelAccent) { v ->
                    scope.launch { settingsRepository.setGlassIntensity(v) }
                }
                GlassControlSlider("Specular Sheen", settings.glassSpecularStrength, 0f..1f, "${(settings.glassSpecularStrength * 100).toInt()}%", p.beatsAccent) { v ->
                    scope.launch { settingsRepository.setGlassSpecularStrength(v) }
                }
                GlassControlSlider("Fluid Motion Speed", settings.glassAnimationSpeed, 0f..1.5f, if (settings.glassAnimationSpeed < 0.04f) "Paused" else String.format("%.2fx", settings.glassAnimationSpeed), p.coralAccent) { v ->
                    scope.launch { settingsRepository.setGlassAnimationSpeed(v) }
                }
                GlassControlSlider("Color Tint Bleed", settings.glassTintStrength, 0f..1f, "${(settings.glassTintStrength * 100).toInt()}%", p.mosaicAccent) { v ->
                    scope.launch { settingsRepository.setGlassTintStrength(v) }
                }
                GlassControlSlider("Refraction Glow", settings.glassRefractionGlow, 0f..1f, "${(settings.glassRefractionGlow * 100).toInt()}%", p.voxelAccent) { v ->
                    scope.launch { settingsRepository.setGlassRefractionGlow(v) }
                }
                GlassControlSlider("Rim Border Thickness", settings.glassRimWidth, 0.5f..2.5f, String.format("%.1fdp", settings.glassRimWidth), p.inkPrimary) { v ->
                    scope.launch { settingsRepository.setGlassRimWidth(v) }
                }
            }

            // HUB LAYOUT & VIDEO EXPORT
            SettingsGroupCard(
                title = "Hub & Video Export",
                icon = Icons.Rounded.MovieCreation,
                accent = p.mosaicAccent
            ) {
                SettingsToggleRow(
                    title = "Bake Arcade Beats Audio in MP4s",
                    subtitle = "Mux your active synth groove directly into Motion FX, Type Lab & Reel Cut exports",
                    icon = Icons.Rounded.GraphicEq,
                    checked = settings.autoBakeAudioInMp4,
                    accent = p.beatsAccent,
                    onCheckedChange = { on -> scope.launch { settingsRepository.setAutoBakeAudioInMp4(on) } }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Video Export Frame Rate", style = MaterialTheme.typography.titleSmall, color = p.inkPrimary)
                        Text("24 fps cinematic vs 30 fps smooth", style = MaterialTheme.typography.bodySmall, color = p.inkMuted)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(24, 30).forEach { fps ->
                            FilterChip(
                                selected = settings.videoExportFps == fps,
                                onClick = {
                                    pulse()
                                    scope.launch { settingsRepository.setVideoExportFps(fps) }
                                },
                                label = { Text("$fps FPS", style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = p.mosaicAccent.copy(alpha = 0.22f),
                                    selectedLabelColor = p.mosaicAccent
                                )
                            )
                        }
                    }
                }

                SettingsToggleRow(
                    title = "Show Hub Count Badges",
                    subtitle = "Display saved counts on studio launch cards",
                    icon = Icons.Rounded.Dashboard,
                    checked = settings.showHubBadges,
                    accent = p.mosaicAccent,
                    onCheckedChange = { on -> scope.launch { settingsRepository.setShowHubBadges(on) } }
                )

                SettingsToggleRow(
                    title = "Compact Studio Cards",
                    subtitle = "Tighter vertical density on the Hub grid",
                    icon = Icons.Rounded.Dashboard,
                    checked = settings.compactHubCards,
                    accent = p.mosaicAccent,
                    onCheckedChange = { on -> scope.launch { settingsRepository.setCompactHubCards(on) } }
                )
            }

            // AUDIO & HAPTICS
            SettingsGroupCard(
                title = "Audio & Feel",
                icon = Icons.Rounded.VolumeUp,
                accent = p.coralAccent
            ) {
                Column {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Master Synth Volume", style = MaterialTheme.typography.titleSmall, color = p.inkPrimary)
                        Text("${(settings.masterVolume * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = p.coralAccent)
                    }
                    Slider(
                        value = settings.masterVolume,
                        onValueChange = { vol ->
                            scope.launch { settingsRepository.setMasterVolume(vol) }
                        },
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(
                            thumbColor = p.coralAccent,
                            activeTrackColor = p.coralAccent
                        ),
                        modifier = Modifier.testTag("settings_volume_slider")
                    )
                }

                SettingsToggleRow(
                    title = "Haptic Feedback",
                    subtitle = "Tactile vibration on pads, locks, and switches",
                    icon = Icons.Rounded.Vibration,
                    checked = settings.hapticsEnabled,
                    accent = p.coralAccent,
                    onCheckedChange = { on ->
                        scope.launch { settingsRepository.setHapticsEnabled(on) }
                    }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Default Synth Era", style = MaterialTheme.typography.titleSmall, color = p.inkPrimary)
                        Text("Initial mode for new generated kits", style = MaterialTheme.typography.bodySmall, color = p.inkMuted)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("8-BIT", "16-BIT").forEach { mode ->
                            FilterChip(
                                selected = settings.defaultBitMode == mode,
                                onClick = {
                                    pulse()
                                    scope.launch { settingsRepository.setDefaultBitMode(mode) }
                                },
                                label = { Text(mode, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = p.beatsAccent.copy(alpha = 0.2f),
                                    selectedLabelColor = p.beatsAccent
                                )
                            )
                        }
                    }
                }
            }

            // STUDIO DEFAULTS
            SettingsGroupCard(
                title = "Studio Defaults",
                icon = Icons.Rounded.ViewInAr,
                accent = p.voxelAccent
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Default 3D Lighting Rig", style = MaterialTheme.typography.titleSmall, color = p.inkPrimary)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VoxelLightingMood.entries.forEach { mood ->
                            FilterChip(
                                selected = settings.defaultVoxelMood == mood,
                                onClick = {
                                    pulse()
                                    scope.launch { settingsRepository.setDefaultVoxelMood(mood) }
                                },
                                label = { Text(mood.label, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = p.voxelAccent.copy(alpha = 0.2f),
                                    selectedLabelColor = p.voxelAccent
                                )
                            )
                        }
                    }
                }

                SettingsToggleRow(
                    title = "Auto-Rotate 3D Scenes",
                    subtitle = "Spin dioramas smoothly on load",
                    icon = Icons.Rounded.ViewInAr,
                    checked = settings.voxelAutoRotateDefault,
                    accent = p.voxelAccent,
                    onCheckedChange = { scope.launch { settingsRepository.setVoxelAutoRotateDefault(it) } }
                )

                SettingsToggleRow(
                    title = "Voxel Edge Wireframes",
                    subtitle = "Highlight crisp edges on every cube",
                    icon = Icons.Rounded.GraphicEq,
                    checked = settings.voxelWireframeDefault,
                    accent = p.voxelAccent,
                    onCheckedChange = { scope.launch { settingsRepository.setVoxelWireframeDefault(it) } }
                )

                SettingsToggleRow(
                    title = "Perforated Stamp Edges",
                    subtitle = "Enable scalloped borders on new Mosaic posters",
                    icon = Icons.Rounded.AutoAwesomeMosaic,
                    checked = settings.mosaicPerforatedDefault,
                    accent = p.mosaicAccent,
                    onCheckedChange = { scope.launch { settingsRepository.setMosaicPerforatedDefault(it) } }
                )
            }

            // LOCAL STORAGE & DATA
            SettingsGroupCard(
                title = "Local Vault & Data",
                icon = Icons.Rounded.DeleteForever,
                accent = p.error
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VaultCountChip("Beats", vaultState.kitCount, p.beatsAccent, Modifier.weight(1f))
                    VaultCountChip("Mosaic", vaultState.mosaicCount, p.mosaicAccent, Modifier.weight(1f))
                    VaultCountChip("Voxel", vaultState.voxelCount, p.voxelAccent, Modifier.weight(1f))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VaultCountChip("Atelier", vaultState.atelierCount, p.coralAccent, Modifier.weight(1f))
                    VaultCountChip("Post", vaultState.postCount, p.mosaicAccent, Modifier.weight(1f))
                    VaultCountChip("Zine", vaultState.zineCount, p.voxelAccent, Modifier.weight(1f))
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            pulse()
                            scope.launch {
                                onResetDefaults()
                                snackbarHostState.showSnackbar("Settings reset to defaults")
                            }
                        },
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(1.dp, p.bezel),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("settings_reset_button")
                    ) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = null, tint = p.inkSecondary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Reset UI", color = p.inkPrimary)
                    }

                    Button(
                        onClick = { showClearDialog = true },
                        enabled = vaultState.vaultItems.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = p.errorContainer,
                            contentColor = p.error
                        ),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("settings_clear_vault_button")
                    ) {
                        Icon(Icons.Rounded.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Clear Vault")
                    }
                }
            }

            // ABOUT
            SettingsGroupCard(
                title = "About PixelDeck",
                icon = Icons.Rounded.Info,
                accent = p.inkMuted
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Version", style = MaterialTheme.typography.bodyMedium, color = p.inkSecondary)
                    Text(BuildConfig.VERSION_NAME, style = MaterialTheme.typography.labelMedium, color = p.inkPrimary)
                }
                Text(
                    text = "Local-first creative suite — all kits, posters, and 3D voxel scenes stay private on your device.",
                    style = MaterialTheme.typography.bodySmall,
                    color = p.inkMuted
                )
            }
            Spacer(Modifier.height(16.dp))
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 12.dp)
        )
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            containerColor = p.surface,
            title = { Text("Clear all saved creations?", color = p.inkPrimary) },
            text = {
                Text(
                    "This permanently removes ${vaultState.vaultItems.size} saved items from your device vault.",
                    color = p.inkSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearDialog = false
                        scope.launch {
                            onClearVault()
                            snackbarHostState.showSnackbar("Local vault cleared")
                        }
                    }
                ) {
                    Text("Clear All", color = p.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text("Cancel", color = p.inkSecondary)
                }
            }
        )
    }
}

@Composable
private fun SettingsGroupCard(
    title: String,
    icon: ImageVector,
    accent: Color,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    val p = PixelDeckTheme.palette
    GlassCard(
        shape = MaterialTheme.shapes.large,
        accent = accent.copy(alpha = 0.5f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                }
                Text(title, style = MaterialTheme.typography.titleMedium, color = p.inkPrimary)
            }
            content()
        }
    }
}

@Composable
private fun GlassControlSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    readout: String,
    accent: Color,
    onChange: (Float) -> Unit
) {
    val p = PixelDeckTheme.palette
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = p.inkPrimary)
            Text(readout, fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelSmall, color = accent)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = p.surfaceHigh.copy(alpha = 0.65f)
            )
        )
    }
}

@Composable
private fun ThemePreviewTile(
    preset: AppThemePreset,
    selected: Boolean,
    onClick: () -> Unit
) {
    val p = PixelDeckTheme.palette
    val preview = remember(preset) { paletteFor(preset, AppAccentChoice.AUTO) }
    Surface(
        onClick = onClick,
        color = preview.chassis,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) p.beatsAccent else p.bezel
        ),
        modifier = Modifier
            .width(126.dp)
            .testTag("settings_theme_${preset.id}")
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(preview.beatsAccent))
                    Box(Modifier.size(10.dp).clip(CircleShape).background(preview.coralAccent))
                    Box(Modifier.size(10.dp).clip(CircleShape).background(preview.voxelAccent))
                }
                if (selected) {
                    Icon(
                        Icons.Rounded.Check,
                        contentDescription = null,
                        tint = p.beatsAccent,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(26.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(preview.surface)
                    .border(1.dp, preview.bezel, RoundedCornerShape(6.dp))
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(horizontal = 6.dp)
                        .fillMaxWidth(0.6f)
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(preview.inkPrimary.copy(alpha = 0.7f))
                )
            }
            Column {
                Text(preset.label, style = MaterialTheme.typography.labelLarge, color = preview.inkPrimary)
                Text(preset.description, style = MaterialTheme.typography.labelSmall, color = preview.inkMuted, maxLines = 1)
            }
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    checked: Boolean,
    accent: Color,
    onCheckedChange: (Boolean) -> Unit
) {
    val p = PixelDeckTheme.palette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(icon, contentDescription = null, tint = p.inkMuted, modifier = Modifier.size(18.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall, color = p.inkPrimary)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = p.inkMuted)
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = if (p.isDark) Color(0xFF0A0C10) else Color.White,
                checkedTrackColor = accent
            )
        )
    }
}

@Composable
private fun VaultCountChip(
    label: String,
    count: Int,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val p = PixelDeckTheme.palette
    Surface(
        color = p.well,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, p.bezel),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("$count", style = MaterialTheme.typography.titleLarge, color = accent)
            Text(label, style = MaterialTheme.typography.labelSmall, color = p.inkMuted)
        }
    }
}
