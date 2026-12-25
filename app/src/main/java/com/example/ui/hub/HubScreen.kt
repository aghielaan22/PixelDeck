package com.example.ui.hub

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.key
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
import com.example.ui.theme.LocalHapticsEnabled
import com.example.ui.theme.PixelDeckTheme
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HubScreen(
    viewModel: HubViewModel,
    isExpanded: Boolean,
    onOpenBeats: () -> Unit,
    onOpenMosaic: () -> Unit,
    onOpenVoxel: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenVaultItem: (VaultItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val pullState = rememberPullToRefreshState()
    val p = PixelDeckTheme.palette
    val haptic = LocalHapticFeedback.current
    val hapticsOn = LocalHapticsEnabled.current
    var showSearch by remember { mutableStateOf(false) }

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

    Box(modifier = modifier.fillMaxSize().background(p.chassis)) {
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
                    .padding(horizontal = if (isExpanded) 24.dp else 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Top brand header bar with quick Settings access
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            listOf(p.beatsAccent, p.coralAccent, p.mosaicAccent, p.voxelAccent).forEach { dot ->
                                Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(dot))
                            }
                        }
                        Text(
                            text = stringResource(R.string.hub_tagline).uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = p.inkMuted
                        )
                    }
                    IconButton(
                        onClick = { tick(); onOpenSettings() },
                        modifier = Modifier.testTag("hub_settings_button")
                    ) {
                        Icon(
                            Icons.Rounded.Settings,
                            contentDescription = stringResource(R.string.nav_settings),
                            tint = p.inkSecondary
                        )
                    }
                }

                // Redesigned Hero Card: Artwork cleanly above, full readable description below (zero truncation)
                HubHeroCard(
                    kitCount = state.kitCount,
                    mosaicCount = state.mosaicCount,
                    voxelCount = state.voxelCount
                )

                // Quick-launch Studio Cards with custom live Canvas mini-previews
                if (isExpanded) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        StudioModuleCard(
                            title = stringResource(R.string.studio_beats_title),
                            description = stringResource(R.string.studio_beats_desc),
                            badge = "${state.kitCount} SAVED",
                            accent = p.beatsAccent,
                            icon = Icons.Rounded.GraphicEq,
                            preview = { BeatsMiniPreview(p.beatsAccent, p.coralAccent) },
                            onClick = { tick(); onOpenBeats() },
                            modifier = Modifier.weight(1f).testTag("launch_beats_card")
                        )
                        StudioModuleCard(
                            title = stringResource(R.string.studio_mosaic_title),
                            description = stringResource(R.string.studio_mosaic_desc),
                            badge = "${state.mosaicCount} SAVED",
                            accent = p.mosaicAccent,
                            icon = Icons.Rounded.AutoAwesomeMosaic,
                            preview = { MosaicMiniPreview(p.mosaicAccent, p.coralAccent, p.voxelAccent) },
                            onClick = { tick(); onOpenMosaic() },
                            modifier = Modifier.weight(1f).testTag("launch_mosaic_card")
                        )
                        StudioModuleCard(
                            title = stringResource(R.string.studio_voxel_title),
                            description = stringResource(R.string.studio_voxel_desc),
                            badge = "${state.voxelCount} SAVED",
                            accent = p.voxelAccent,
                            icon = Icons.Rounded.ViewInAr,
                            preview = { VoxelMiniPreview(p.voxelAccent, p.beatsAccent) },
                            onClick = { tick(); onOpenVoxel() },
                            modifier = Modifier.weight(1f).testTag("launch_voxel_card")
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        StudioModuleCard(
                            title = stringResource(R.string.studio_beats_title),
                            description = stringResource(R.string.studio_beats_desc),
                            badge = "${state.kitCount} SAVED",
                            accent = p.beatsAccent,
                            icon = Icons.Rounded.GraphicEq,
                            preview = { BeatsMiniPreview(p.beatsAccent, p.coralAccent) },
                            onClick = { tick(); onOpenBeats() },
                            modifier = Modifier.fillMaxWidth().testTag("launch_beats_card")
                        )
                        StudioModuleCard(
                            title = stringResource(R.string.studio_mosaic_title),
                            description = stringResource(R.string.studio_mosaic_desc),
                            badge = "${state.mosaicCount} SAVED",
                            accent = p.mosaicAccent,
                            icon = Icons.Rounded.AutoAwesomeMosaic,
                            preview = { MosaicMiniPreview(p.mosaicAccent, p.coralAccent, p.voxelAccent) },
                            onClick = { tick(); onOpenMosaic() },
                            modifier = Modifier.fillMaxWidth().testTag("launch_mosaic_card")
                        )
                        StudioModuleCard(
                            title = stringResource(R.string.studio_voxel_title),
                            description = stringResource(R.string.studio_voxel_desc),
                            badge = "${state.voxelCount} SAVED",
                            accent = p.voxelAccent,
                            icon = Icons.Rounded.ViewInAr,
                            preview = { VoxelMiniPreview(p.voxelAccent, p.beatsAccent) },
                            onClick = { tick(); onOpenVoxel() },
                            modifier = Modifier.fillMaxWidth().testTag("launch_voxel_card")
                        )
                    }
                }

                // Saved Vault section with Filter Chips + Search + Instant Delete
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = stringResource(R.string.hub_saved_vault),
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = p.inkPrimary
                            )
                            Text(
                                text = "${state.totalCount} saved · Pull down to refresh",
                                style = MaterialTheme.typography.labelSmall,
                                color = p.inkMuted
                            )
                        }
                        IconButton(
                            onClick = {
                                tick()
                                showSearch = !showSearch
                                if (!showSearch) viewModel.onSearchQueryChange("")
                            },
                            modifier = Modifier.testTag("hub_search_toggle")
                        ) {
                            Icon(
                                if (showSearch) Icons.Rounded.Close else Icons.Rounded.Search,
                                contentDescription = "Search Vault",
                                tint = p.inkSecondary
                            )
                        }
                    }

                    AnimatedVisibility(visible = showSearch) {
                        OutlinedTextField(
                            value = state.searchQuery,
                            onValueChange = viewModel::onSearchQueryChange,
                            placeholder = { Text("Search kits, posters, or voxels…") },
                            singleLine = true,
                            leadingIcon = {
                                Icon(Icons.Rounded.Search, contentDescription = null, tint = p.inkMuted)
                            },
                            trailingIcon = {
                                if (state.searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { viewModel.onSearchQueryChange("") }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Clear search", tint = p.inkMuted)
                                    }
                                }
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = p.beatsAccent,
                                unfocusedBorderColor = p.bezel,
                                focusedContainerColor = p.well,
                                unfocusedContainerColor = p.well,
                                focusedTextColor = p.inkPrimary,
                                unfocusedTextColor = p.inkPrimary
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("hub_search_input")
                        )
                    }

                    // Vault filter chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VaultFilter.entries.forEach { filter ->
                            val selected = state.selectedFilter == filter
                            val count = when (filter) {
                                VaultFilter.ALL -> state.totalCount
                                VaultFilter.BEATS -> state.kitCount
                                VaultFilter.MOSAIC -> state.mosaicCount
                                VaultFilter.VOXEL -> state.voxelCount
                            }
                            val accent = when (filter) {
                                VaultFilter.ALL -> p.inkPrimary
                                VaultFilter.BEATS -> p.beatsAccent
                                VaultFilter.MOSAIC -> p.mosaicAccent
                                VaultFilter.VOXEL -> p.voxelAccent
                            }
                            FilterChip(
                                selected = selected,
                                onClick = { tick(); viewModel.onFilterSelected(filter) },
                                label = {
                                    Text("${filter.label} ($count)", style = MaterialTheme.typography.labelSmall)
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = p.surface,
                                    selectedContainerColor = accent.copy(alpha = if (p.isDark) 0.2f else 0.14f),
                                    selectedLabelColor = accent,
                                    labelColor = p.inkSecondary
                                ),
                                modifier = Modifier.testTag("vault_filter_${filter.name}")
                            )
                        }
                    }

                    if (state.vaultItems.isEmpty()) {
                        Surface(
                            color = p.surface,
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, p.bezel),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Inventory2,
                                    contentDescription = null,
                                    tint = p.inkMuted,
                                    modifier = Modifier.size(30.dp)
                                )
                                Text(
                                    text = if (state.searchQuery.isNotBlank() || state.selectedFilter != VaultFilter.ALL) {
                                        "No saved items match this filter."
                                    } else {
                                        stringResource(R.string.hub_vault_empty)
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = p.inkMuted
                                )
                            }
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            state.vaultItems.forEach { item ->
                                key(item.key) {
                                    AnimatedVisibility(
                                        visible = true,
                                        enter = fadeIn(),
                                        exit = fadeOut() + shrinkVertically()
                                    ) {
                                        VaultItemRow(
                                            item = item,
                                            onOpen = { tick(); onOpenVaultItem(item) },
                                            onDelete = {
                                                tick()
                                                viewModel.deleteItem(item)
                                                scope.launch {
                                                    snackbarHostState.currentSnackbarData?.dismiss()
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
                }
                Spacer(Modifier.height(16.dp))
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 12.dp)
        )
    }
}

@Composable
private fun HubHeroCard(
    kitCount: Int,
    mosaicCount: Int,
    voxelCount: Int
) {
    val p = PixelDeckTheme.palette
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_hub_studio_console_1798180036745)
    } else {
        null
    }

    Surface(
        color = p.surface,
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, p.bezel),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            // Unobstructed console artwork banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(2.15f)
                    .background(p.well)
            ) {
                AsyncImage(
                    model = R.drawable.img_hub_studio_console_1798180036745,
                    contentDescription = stringResource(R.string.cd_hub_banner),
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Transparent,
                                0.65f to Color.Transparent,
                                1f to p.surface
                            )
                        )
                )
            }

            // Full, crisp description below the artwork — never truncated or cramped
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                        color = p.inkPrimary
                    )
                    Surface(
                        color = p.beatsAccent.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, p.beatsAccent.copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = "${kitCount + mosaicCount + voxelCount} IN VAULT",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = p.beatsAccent,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.hub_hero_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = p.inkSecondary
                )
            }
        }
    }
}

@Composable
private fun StudioModuleCard(
    title: String,
    description: String,
    badge: String,
    accent: Color,
    icon: ImageVector,
    preview: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val p = PixelDeckTheme.palette
    Surface(
        color = p.surface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, p.bezel),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.linearGradient(
                        listOf(accent.copy(alpha = if (p.isDark) 0.11f else 0.08f), Color.Transparent)
                    )
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(p.well)
                        .padding(6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    preview()
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = accent
                        )
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = p.inkPrimary
                    )
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodySmall,
                        color = p.inkSecondary
                    )
                }
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun BeatsMiniPreview(primary: Color, secondary: Color) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val heights = floatArrayOf(0.45f, 0.85f, 0.6f, 0.95f, 0.35f)
        val gap = size.width * 0.08f
        val barW = (size.width - gap * (heights.size - 1)) / heights.size
        heights.forEachIndexed { i, h ->
            val bh = size.height * h
            val col = if (i % 2 == 0) primary else secondary
            drawRoundRect(
                color = col,
                topLeft = Offset(i * (barW + gap), size.height - bh),
                size = Size(barW, bh),
                cornerRadius = CornerRadius(4f, 4f)
            )
        }
    }
}

@Composable
private fun MosaicMiniPreview(gold: Color, coral: Color, cobalt: Color) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val halfW = size.width / 2f
        val halfH = size.height / 2f
        drawRect(gold, Offset(0f, 0f), Size(halfW - 2f, halfH - 2f))
        drawCircle(coral, radius = (halfW - 3f) * 0.48f, center = Offset(halfW + halfW / 2f, halfH / 2f))
        drawCircle(cobalt, radius = (halfW - 3f) * 0.48f, center = Offset(halfW / 2f, halfH + halfH / 2f))
        drawRoundRect(
            color = gold.copy(alpha = 0.7f),
            topLeft = Offset(halfW + 2f, halfH + 2f),
            size = Size(halfW - 2f, halfH - 2f),
            cornerRadius = CornerRadius(6f, 6f)
        )
    }
}

@Composable
private fun VoxelMiniPreview(cobalt: Color, mint: Color) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val r = size.minDimension * 0.42f
        val top = Offset(cx, cy - r)
        val right = Offset(cx + r * 0.88f, cy - r * 0.42f)
        val left = Offset(cx - r * 0.88f, cy - r * 0.42f)
        val mid = Offset(cx, cy + r * 0.06f)
        val bottom = Offset(cx, cy + r)
        val br = Offset(cx + r * 0.88f, cy + r * 0.48f)
        val bl = Offset(cx - r * 0.88f, cy + r * 0.48f)

        val topFace = Path().apply {
            moveTo(top.x, top.y); lineTo(right.x, right.y); lineTo(mid.x, mid.y); lineTo(left.x, left.y); close()
        }
        val leftFace = Path().apply {
            moveTo(left.x, left.y); lineTo(mid.x, mid.y); lineTo(bottom.x, bottom.y); lineTo(bl.x, bl.y); close()
        }
        val rightFace = Path().apply {
            moveTo(mid.x, mid.y); lineTo(right.x, right.y); lineTo(br.x, br.y); lineTo(bottom.x, bottom.y); close()
        }
        drawPath(topFace, mint.copy(alpha = 0.85f))
        drawPath(leftFace, cobalt.copy(alpha = 0.72f))
        drawPath(rightFace, cobalt)
        drawPath(topFace, Color.White.copy(alpha = 0.25f), style = Stroke(width = 1.2f))
    }
}

@Composable
private fun VaultItemRow(
    item: VaultItem,
    onOpen: () -> Unit,
    onDelete: () -> Unit
) {
    val p = PixelDeckTheme.palette
    val (accent, icon) = when (item) {
        is VaultItem.BeatKit -> p.beatsAccent to Icons.Rounded.GraphicEq
        is VaultItem.MosaicPoster -> p.mosaicAccent to Icons.Rounded.AutoAwesomeMosaic
        is VaultItem.VoxelDiorama -> p.voxelAccent to Icons.Rounded.ViewInAr
    }

    Surface(
        color = p.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, p.bezel),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .testTag("vault_item_${item.key}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                    color = p.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = item.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = p.inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("delete_${item.key}")
            ) {
                Icon(
                    Icons.Rounded.DeleteOutline,
                    contentDescription = stringResource(R.string.cd_delete),
                    tint = p.inkMuted,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
