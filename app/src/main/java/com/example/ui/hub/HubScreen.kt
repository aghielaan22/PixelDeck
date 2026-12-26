package com.example.ui.hub

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesomeMosaic
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MovieFilter
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.REMIX_TEMPLATES
import com.example.data.model.RemixTemplate
import com.example.data.model.parseHexColor
import com.example.ui.theme.GlassCard
import com.example.ui.theme.LiquidGlassBackdrop
import com.example.ui.theme.LocalHapticsEnabled
import com.example.ui.theme.PixelDeckTheme
import java.io.File
import kotlinx.coroutines.launch

private enum class HubSection(val label: String) {
    STUDIOS("Studios"),
    LABS("Labs & Post"),
    VAULT("Vault")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HubScreen(
    viewModel: HubViewModel,
    isExpanded: Boolean,
    showBadges: Boolean = true,
    compactCards: Boolean = false,
    onOpenBeats: () -> Unit,
    onOpenMosaic: () -> Unit,
    onOpenVoxel: () -> Unit,
    onOpenAtelier: () -> Unit,
    onOpenStage: () -> Unit,
    onOpenCamera: () -> Unit,
    onOpenColorLab: () -> Unit,
    onOpenMotionFx: () -> Unit,
    onOpenReelCut: () -> Unit,
    onOpenZine: () -> Unit,
    onOpenTypeLab: () -> Unit,
    onOpenSampler: () -> Unit,
    onOpenVisualizer: () -> Unit,
    onApplyRemix: (RemixTemplate) -> Unit,
    onOpenGuide: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenVaultItem: (VaultItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val pullState = rememberPullToRefreshState()
    val p = PixelDeckTheme.palette
    val onAccent = if (p.isDark) Color(0xFF070A0F) else Color.White
    val haptic = LocalHapticFeedback.current
    val hapticsOn = LocalHapticsEnabled.current

    var activeSection by remember { mutableStateOf(HubSection.STUDIOS) }
    var showSearch by remember { mutableStateOf(false) }

    val bundlePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.importPixelDeckBundle(context, uri)
    }

    fun tick() {
        if (hapticsOn) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    LaunchedEffect(state.statusMessage) {
        val msg = state.statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeStatusMessage()
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        LiquidGlassBackdrop()
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = {
                tick()
                viewModel.refresh()
            },
            state = pullState,
            modifier = Modifier.fillMaxSize()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = if (isExpanded) 24.dp else 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Clean, calm header bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            listOf(p.beatsAccent, p.coralAccent, p.mosaicAccent, p.voxelAccent).forEach { dot ->
                                Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(dot))
                            }
                        }
                        Column {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = p.inkPrimary
                            )
                            Text(
                                text = stringResource(R.string.hub_tagline).uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = p.inkMuted
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { tick(); onOpenGuide() },
                            modifier = Modifier.testTag("hub_guide_button")
                        ) {
                            Icon(Icons.Rounded.MenuBook, contentDescription = stringResource(R.string.nav_guide), tint = p.inkSecondary)
                        }
                        IconButton(
                            onClick = { tick(); onOpenSettings() },
                            modifier = Modifier.testTag("hub_settings_button")
                        ) {
                            Icon(Icons.Rounded.Settings, contentDescription = stringResource(R.string.nav_settings), tint = p.inkSecondary)
                        }
                    }
                }

                // Compact Hero Banner + Side-by-Side Stage / Camera Quick Actions
                if (activeSection == HubSection.STUDIOS) {
                    HubHeroCard(totalCount = state.totalCount)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        GlassCard(
                            accent = p.beatsAccent,
                            shape = RoundedCornerShape(18.dp),
                            onClick = { tick(); onOpenStage() },
                            modifier = Modifier.weight(1f).testTag("launch_stage_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier.size(38.dp).clip(RoundedCornerShape(11.dp)).background(p.beatsAccent),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, null, tint = onAccent, modifier = Modifier.size(22.dp))
                                }
                                Column {
                                    Text("Live Stage", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = p.inkPrimary, maxLines = 1)
                                    Text("XY FX Deck", style = MaterialTheme.typography.labelSmall, color = p.inkMuted, maxLines = 1)
                                }
                            }
                        }

                        GlassCard(
                            accent = p.voxelAccent,
                            shape = RoundedCornerShape(18.dp),
                            onClick = { tick(); onOpenCamera() },
                            modifier = Modifier.weight(1f).testTag("launch_camera_card")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier.size(38.dp).clip(RoundedCornerShape(11.dp)).background(p.voxelAccent.copy(alpha = 0.22f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.CameraAlt, null, tint = p.voxelAccent, modifier = Modifier.size(20.dp))
                                }
                                Column {
                                    Text("Camera", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = p.inkPrimary, maxLines = 1)
                                    Text("Snap & LUT", style = MaterialTheme.typography.labelSmall, color = p.inkMuted, maxLines = 1)
                                }
                            }
                        }
                    }
                }

                // Segmented 3-Tab Switcher — keeps Hub spacious and organized
                GlassCard(
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(5.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        HubSection.entries.forEach { section ->
                            val selected = activeSection == section
                            val label = if (section == HubSection.VAULT && state.totalCount > 0) {
                                "Vault (${state.totalCount})"
                            } else {
                                section.label
                            }
                            Surface(
                                onClick = { tick(); activeSection = section },
                                color = if (selected) p.beatsAccent else Color.Transparent,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 44.dp)
                                    .testTag("hub_tab_${section.name.lowercase()}")
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium),
                                        color = if (selected) onAccent else p.inkSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                // Section Content
                when (activeSection) {
                    HubSection.STUDIOS -> {
                        val badgeFor: (Int) -> String? = { count -> if (showBadges) "$count SAVED" else null }
                        if (isExpanded) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    StudioTileCard("Arcade Beats", stringResource(R.string.studio_beats_desc), badgeFor(state.kitCount), p.beatsAccent, Icons.Rounded.GraphicEq, compactCards, { BeatsMiniPreview(p.beatsAccent, p.coralAccent) }, { tick(); onOpenBeats() }, Modifier.weight(1f).testTag("launch_beats_card"))
                                    StudioTileCard("Mosaic Stamps", stringResource(R.string.studio_mosaic_desc), badgeFor(state.mosaicCount), p.mosaicAccent, Icons.Rounded.AutoAwesomeMosaic, compactCards, { MosaicMiniPreview(p.mosaicAccent, p.coralAccent, p.voxelAccent) }, { tick(); onOpenMosaic() }, Modifier.weight(1f).testTag("launch_mosaic_card"))
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    StudioTileCard("Voxel Studio", stringResource(R.string.studio_voxel_desc), badgeFor(state.voxelCount), p.voxelAccent, Icons.Rounded.ViewInAr, compactCards, { VoxelMiniPreview(p.voxelAccent, p.beatsAccent) }, { tick(); onOpenVoxel() }, Modifier.weight(1f).testTag("launch_voxel_card"))
                                    StudioTileCard("Motion Atelier", stringResource(R.string.studio_atelier_desc), badgeFor(state.atelierCount), p.coralAccent, Icons.Rounded.Brush, compactCards, { AtelierMiniPreview(p.coralAccent, p.mosaicAccent, p.beatsAccent) }, { tick(); onOpenAtelier() }, Modifier.weight(1f).testTag("launch_atelier_card"))
                                }
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                StudioTileCard("Arcade Beats", stringResource(R.string.studio_beats_desc), badgeFor(state.kitCount), p.beatsAccent, Icons.Rounded.GraphicEq, compactCards, { BeatsMiniPreview(p.beatsAccent, p.coralAccent) }, { tick(); onOpenBeats() }, Modifier.fillMaxWidth().testTag("launch_beats_card"))
                                StudioTileCard("Mosaic Stamps", stringResource(R.string.studio_mosaic_desc), badgeFor(state.mosaicCount), p.mosaicAccent, Icons.Rounded.AutoAwesomeMosaic, compactCards, { MosaicMiniPreview(p.mosaicAccent, p.coralAccent, p.voxelAccent) }, { tick(); onOpenMosaic() }, Modifier.fillMaxWidth().testTag("launch_mosaic_card"))
                                StudioTileCard("Voxel Studio", stringResource(R.string.studio_voxel_desc), badgeFor(state.voxelCount), p.voxelAccent, Icons.Rounded.ViewInAr, compactCards, { VoxelMiniPreview(p.voxelAccent, p.beatsAccent) }, { tick(); onOpenVoxel() }, Modifier.fillMaxWidth().testTag("launch_voxel_card"))
                                StudioTileCard("Motion Atelier", stringResource(R.string.studio_atelier_desc), badgeFor(state.atelierCount), p.coralAccent, Icons.Rounded.Brush, compactCards, { AtelierMiniPreview(p.coralAccent, p.mosaicAccent, p.beatsAccent) }, { tick(); onOpenAtelier() }, Modifier.fillMaxWidth().testTag("launch_atelier_card"))
                            }
                        }

                        // 1-Tap Starter Remix Recipes Strip
                        Text(
                            text = "1-TAP REMIX RECIPES",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = p.inkSecondary,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            REMIX_TEMPLATES.forEach { tpl ->
                                val c1 = parseHexColor(tpl.accentHex)
                                val c2 = parseHexColor(tpl.secondaryHex)
                                GlassCard(
                                    accent = c1,
                                    shape = RoundedCornerShape(16.dp),
                                    onClick = {
                                        tick()
                                        onApplyRemix(tpl)
                                        scope.launch {
                                            snackbarHostState.showSnackbar("Applied \"${tpl.title}\" across studios!")
                                        }
                                    },
                                    modifier = Modifier.width(168.dp).testTag("remix_template_${tpl.id}")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(c1))
                                            Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(c2))
                                            Spacer(Modifier.weight(1f))
                                            Text(
                                                text = "${tpl.beatBpm}",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = c1
                                            )
                                        }
                                        Text(
                                            text = tpl.title,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = p.inkPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = tpl.subtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = p.inkMuted,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }

                    HubSection.LABS -> {
                        Text(
                            text = "POST SUITE · GRADE, ANIMATE & CUT",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = p.inkSecondary
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                LabGridCard("Color Lab", "8 LUTs, RGB histogram & AI Mood Grade", Icons.Rounded.Palette, p.mosaicAccent, { tick(); onOpenColorLab() }, Modifier.weight(1f).testTag("launch_colorlab_card"))
                                LabGridCard("Motion FX", "Keyframes, easing, particles & FX stack", Icons.Rounded.MovieFilter, p.coralAccent, { tick(); onOpenMotionFx() }, Modifier.weight(1f).testTag("launch_motionfx_card"))
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                LabGridCard("Reel Cut", "Multi-track editor, Auto-Cut & MP4 w/ audio", Icons.Rounded.VideoLibrary, p.voxelAccent, { tick(); onOpenReelCut() }, Modifier.weight(1f).testTag("launch_reelcut_card"))
                                LabGridCard("Mic Sampler", "Record mic, auto-slice 8 pads & chop", Icons.Rounded.Mic, p.beatsAccent, { tick(); onOpenSampler() }, Modifier.weight(1f).testTag("launch_sampler_card"))
                            }
                            Text(
                                text = "PRINT & TYPOGRAPHY LABS",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = p.inkSecondary,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                LabGridCard("Zine & Cover", "Vinyl sleeves, posters & PDF bleeds", Icons.Rounded.AutoStories, p.mosaicAccent, { tick(); onOpenZine() }, Modifier.weight(1f).testTag("launch_zine_card"))
                                LabGridCard("Type Lab", "Kinetic headlines, stickers & title MP4", Icons.Rounded.TextFields, p.beatsAccent, { tick(); onOpenTypeLab() }, Modifier.weight(1f).testTag("launch_typelab_card"))
                            }
                            Text(
                                text = "LIVE AUDIO & VISUALS",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = p.inkSecondary,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                            LabGridCard(
                                title = "VJ & Audio Visualizer Lab",
                                subtitle = "5 real-time scopes, rings, CRT matrix & beat tunnel · Mic-reactive · Audio-baked MP4",
                                icon = Icons.Rounded.GraphicEq,
                                accent = p.beatsAccent,
                                onClick = { tick(); onOpenVisualizer() },
                                modifier = Modifier.fillMaxWidth().testTag("launch_visualizer_card")
                            )
                        }
                    }

                    HubSection.VAULT -> {
                        // Vault Header + Bundle Actions
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Saved Vault", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = p.inkPrimary)
                                Text("${state.totalCount} items · Pull down to refresh", style = MaterialTheme.typography.labelSmall, color = p.inkMuted)
                            }
                            IconButton(
                                onClick = {
                                    tick()
                                    showSearch = !showSearch
                                    if (!showSearch) viewModel.onSearchQueryChange("")
                                },
                                modifier = Modifier.testTag("hub_search_toggle")
                            ) {
                                Icon(if (showSearch) Icons.Rounded.Close else Icons.Rounded.Search, contentDescription = "Search Vault", tint = p.inkSecondary)
                            }
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { tick(); viewModel.exportPixelDeckBundle(context) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("vault_export_bundle")
                            ) {
                                Icon(Icons.Rounded.FileUpload, null, Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("Export Pack", style = MaterialTheme.typography.labelSmall)
                            }
                            OutlinedButton(
                                onClick = { tick(); bundlePicker.launch(arrayOf("application/json", "*/*")) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("vault_import_bundle")
                            ) {
                                Icon(Icons.Rounded.FileDownload, null, Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("Import Pack", style = MaterialTheme.typography.labelSmall)
                            }
                        }

                        AnimatedVisibility(visible = showSearch) {
                            OutlinedTextField(
                                value = state.searchQuery,
                                onValueChange = viewModel::onSearchQueryChange,
                                placeholder = { Text("Search kits, posters, voxels, or zines…") },
                                singleLine = true,
                                leadingIcon = { Icon(Icons.Rounded.Search, null, tint = p.inkMuted) },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = p.beatsAccent,
                                    unfocusedBorderColor = p.bezel,
                                    focusedContainerColor = p.well,
                                    unfocusedContainerColor = p.well,
                                    focusedTextColor = p.inkPrimary,
                                    unfocusedTextColor = p.inkPrimary
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            VaultFilter.entries.forEach { filter ->
                                val selected = state.selectedFilter == filter
                                FilterChip(
                                    selected = selected,
                                    onClick = { tick(); viewModel.onFilterSelected(filter) },
                                    label = { Text(filter.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = p.beatsAccent.copy(alpha = 0.22f),
                                        selectedLabelColor = p.beatsAccent
                                    )
                                )
                            }
                        }

                        if (state.vaultItems.isEmpty()) {
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(28.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Rounded.Inventory2, null, tint = p.inkMuted, modifier = Modifier.size(36.dp))
                                    Text("Your Vault is quiet", style = MaterialTheme.typography.titleMedium, color = p.inkPrimary)
                                    Text("Save creations from any studio or import a .pixeldeck pack.", style = MaterialTheme.typography.bodySmall, color = p.inkMuted)
                                }
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                state.vaultItems.forEach { item ->
                                    VaultRowCard(
                                        item = item,
                                        onOpen = { tick(); onOpenVaultItem(item) },
                                        onDelete = {
                                            tick()
                                            viewModel.deleteItem(item)
                                            scope.launch {
                                                val res = snackbarHostState.showSnackbar(
                                                    message = "Removed \"${item.title}\"",
                                                    actionLabel = "Undo",
                                                    duration = SnackbarDuration.Short
                                                )
                                                if (res == SnackbarResult.ActionPerformed) {
                                                    viewModel.undoLastDelete()
                                                }
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(18.dp))
            }
        }

        SnackbarHost(hostState = snackbarHostState, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp))
    }
}

@Composable
private fun HubHeroCard(totalCount: Int) {
    val p = PixelDeckTheme.palette
    val previewPainter = if (LocalInspectionMode.current) painterResource(R.drawable.img_hub_studio_console_1798180036745) else null

    GlassCard(shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()) {
        Column {
            Box(modifier = Modifier.fillMaxWidth().aspectRatio(2.65f).background(p.well)) {
                AsyncImage(
                    model = R.drawable.img_hub_studio_console_1798180036745,
                    contentDescription = stringResource(R.string.cd_hub_banner),
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier.fillMaxSize().background(
                        Brush.verticalGradient(0f to Color.Transparent, 0.58f to Color.Transparent, 1f to p.surface.copy(alpha = 0.9f))
                    )
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.hub_hero_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = p.inkSecondary,
                    modifier = Modifier.weight(1f).padding(end = 10.dp)
                )
                Surface(
                    color = p.beatsAccent.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, p.beatsAccent.copy(alpha = 0.35f))
                ) {
                    Text(
                        text = "$totalCount SAVED",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = p.beatsAccent,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun StudioTileCard(
    title: String,
    description: String,
    badge: String?,
    accent: Color,
    icon: ImageVector,
    compact: Boolean,
    preview: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val p = PixelDeckTheme.palette
    GlassCard(accent = accent, shape = RoundedCornerShape(20.dp), onClick = onClick, modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(if (compact) 12.dp else 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier.size(if (compact) 54.dp else 66.dp).clip(RoundedCornerShape(14.dp)).background(p.well),
                contentAlignment = Alignment.Center
            ) { preview() }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(icon, null, tint = accent, modifier = Modifier.size(16.dp))
                    Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = p.inkPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (!compact) {
                    Text(description, style = MaterialTheme.typography.bodySmall, color = p.inkSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                if (badge != null) {
                    Text(badge, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), color = accent)
                }
            }
            Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = p.inkMuted, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun LabGridCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val p = PixelDeckTheme.palette
    GlassCard(accent = accent, shape = RoundedCornerShape(18.dp), onClick = onClick, modifier = modifier) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier.size(38.dp).clip(RoundedCornerShape(11.dp)).background(accent.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(20.dp))
            }
            Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = p.inkPrimary, maxLines = 1)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = p.inkSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun VaultRowCard(
    item: VaultItem,
    onOpen: () -> Unit,
    onDelete: () -> Unit
) {
    val p = PixelDeckTheme.palette
    val accent = when (item.filter) {
        VaultFilter.BEATS -> p.beatsAccent
        VaultFilter.MOSAIC -> p.mosaicAccent
        VaultFilter.VOXEL -> p.voxelAccent
        VaultFilter.ATELIER -> p.coralAccent
        VaultFilter.POST -> p.mosaicAccent
        VaultFilter.ZINE -> p.voxelAccent
        VaultFilter.ALL -> p.beatsAccent
    }
    GlassCard(accent = accent.copy(alpha = 0.4f), shape = RoundedCornerShape(16.dp), onClick = onOpen, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)).background(p.well),
                contentAlignment = Alignment.Center
            ) {
                val path = item.thumbnailPath
                if (!path.isNullOrBlank() && File(path).exists()) {
                    AsyncImage(model = File(path), contentDescription = item.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                } else {
                    Icon(
                        when (item.filter) {
                            VaultFilter.BEATS -> Icons.Rounded.GraphicEq
                            VaultFilter.MOSAIC -> Icons.Rounded.AutoAwesomeMosaic
                            VaultFilter.VOXEL -> Icons.Rounded.ViewInAr
                            VaultFilter.ATELIER -> Icons.Rounded.Brush
                            VaultFilter.POST -> Icons.Rounded.MovieFilter
                            VaultFilter.ZINE -> Icons.Rounded.AutoStories
                            VaultFilter.ALL -> Icons.Rounded.Inventory2
                        },
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(item.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = p.inkPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(item.subtitle, style = MaterialTheme.typography.labelSmall, color = p.inkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete ${item.title}", tint = p.inkMuted)
            }
        }
    }
}

@Composable
private fun BeatsMiniPreview(accent: Color, coral: Color) {
    Canvas(modifier = Modifier.fillMaxSize().padding(10.dp)) {
        val cols = 4
        val w = size.width / (cols * 1.45f)
        val heights = listOf(0.55f, 0.92f, 0.42f, 0.78f)
        heights.forEachIndexed { i, h ->
            val x = i * (w * 1.55f)
            drawRoundRect(
                color = if (i % 2 == 0) accent else coral,
                topLeft = Offset(x, size.height * (1f - h)),
                size = Size(w, size.height * h),
                cornerRadius = CornerRadius(4f, 4f)
            )
        }
    }
}

@Composable
private fun MosaicMiniPreview(gold: Color, coral: Color, blue: Color) {
    Canvas(modifier = Modifier.fillMaxSize().padding(9.dp)) {
        val hw = size.width / 2f - 2f
        val hh = size.height / 2f - 2f
        drawRoundRect(gold, Offset(0f, 0f), Size(hw, hh), CornerRadius(5f, 5f))
        drawCircle(coral, radius = minOf(hw, hh) * 0.48f, center = Offset(hw + 4f + hw / 2f, hh / 2f))
        drawCircle(blue, radius = minOf(hw, hh) * 0.48f, center = Offset(hw / 2f, hh + 4f + hh / 2f))
        drawRoundRect(gold.copy(alpha = 0.7f), Offset(hw + 4f, hh + 4f), Size(hw, hh), CornerRadius(5f, 5f))
    }
}

@Composable
private fun VoxelMiniPreview(blue: Color, mint: Color) {
    Canvas(modifier = Modifier.fillMaxSize().padding(10.dp)) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val r = size.minDimension * 0.42f
        val top = Path().apply {
            moveTo(cx, cy - r); lineTo(cx + r, cy - r * 0.4f); lineTo(cx, cy + r * 0.2f); lineTo(cx - r, cy - r * 0.4f); close()
        }
        val left = Path().apply {
            moveTo(cx - r, cy - r * 0.4f); lineTo(cx, cy + r * 0.2f); lineTo(cx, cy + r); lineTo(cx - r, cy + r * 0.4f); close()
        }
        val right = Path().apply {
            moveTo(cx + r, cy - r * 0.4f); lineTo(cx + r, cy + r * 0.4f); lineTo(cx, cy + r); lineTo(cx, cy + r * 0.2f); close()
        }
        drawPath(top, mint)
        drawPath(left, blue.copy(alpha = 0.8f))
        drawPath(right, blue)
    }
}

@Composable
private fun AtelierMiniPreview(coral: Color, gold: Color, mint: Color) {
    Canvas(modifier = Modifier.fillMaxSize().padding(10.dp)) {
        val path = Path().apply {
            moveTo(0f, size.height * 0.75f)
            cubicTo(size.width * 0.3f, size.height * 0.05f, size.width * 0.65f, size.height * 0.95f, size.width, size.height * 0.25f)
        }
        drawPath(path, coral, style = Stroke(width = 6f))
        drawCircle(gold, radius = 6f, center = Offset(size.width * 0.28f, size.height * 0.32f))
        drawCircle(mint, radius = 5f, center = Offset(size.width * 0.74f, size.height * 0.68f))
    }
}
