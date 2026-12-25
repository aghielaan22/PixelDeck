package com.example.ui.hub

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.theme.ArcadeMint
import com.example.ui.theme.ConsoleBezel
import com.example.ui.theme.ConsoleChassis
import com.example.ui.theme.ConsoleSurface
import com.example.ui.theme.ConsoleSurfaceElevated
import com.example.ui.theme.ConsoleWell
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.StampGold
import com.example.ui.theme.SynthCoral
import com.example.ui.theme.VoxelCobalt
import kotlinx.coroutines.launch

@Composable
fun HubScreen(
    viewModel: HubViewModel,
    isExpanded: Boolean,
    onOpenBeats: () -> Unit,
    onOpenMosaic: () -> Unit,
    onOpenVoxel: () -> Unit,
    onOpenVaultItem: (VaultItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    Box(modifier = modifier.fillMaxSize().background(ConsoleChassis)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = if (isExpanded) 24.dp else 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            HubHeroBanner()

            if (isExpanded) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    StudioModuleCard(
                        title = stringResource(R.string.studio_beats_title),
                        description = stringResource(R.string.studio_beats_desc),
                        badge = "${state.kitCount} SAVED",
                        accent = ArcadeMint,
                        icon = Icons.Rounded.GraphicEq,
                        onClick = onOpenBeats,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("launch_beats_card")
                    )
                    StudioModuleCard(
                        title = stringResource(R.string.studio_mosaic_title),
                        description = stringResource(R.string.studio_mosaic_desc),
                        badge = "${state.mosaicCount} SAVED",
                        accent = StampGold,
                        icon = Icons.Rounded.AutoAwesomeMosaic,
                        onClick = onOpenMosaic,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("launch_mosaic_card")
                    )
                    StudioModuleCard(
                        title = stringResource(R.string.studio_voxel_title),
                        description = stringResource(R.string.studio_voxel_desc),
                        badge = "${state.voxelCount} SAVED",
                        accent = VoxelCobalt,
                        icon = Icons.Rounded.ViewInAr,
                        onClick = onOpenVoxel,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("launch_voxel_card")
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    StudioModuleCard(
                        title = stringResource(R.string.studio_beats_title),
                        description = stringResource(R.string.studio_beats_desc),
                        badge = "${state.kitCount} SAVED",
                        accent = ArcadeMint,
                        icon = Icons.Rounded.GraphicEq,
                        onClick = onOpenBeats,
                        modifier = Modifier.fillMaxWidth().testTag("launch_beats_card")
                    )
                    StudioModuleCard(
                        title = stringResource(R.string.studio_mosaic_title),
                        description = stringResource(R.string.studio_mosaic_desc),
                        badge = "${state.mosaicCount} SAVED",
                        accent = StampGold,
                        icon = Icons.Rounded.AutoAwesomeMosaic,
                        onClick = onOpenMosaic,
                        modifier = Modifier.fillMaxWidth().testTag("launch_mosaic_card")
                    )
                    StudioModuleCard(
                        title = stringResource(R.string.studio_voxel_title),
                        description = stringResource(R.string.studio_voxel_desc),
                        badge = "${state.voxelCount} SAVED",
                        accent = VoxelCobalt,
                        icon = Icons.Rounded.ViewInAr,
                        onClick = onOpenVoxel,
                        modifier = Modifier.fillMaxWidth().testTag("launch_voxel_card")
                    )
                }
            }

            // Saved Vault section
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.hub_saved_vault),
                        style = MaterialTheme.typography.titleLarge,
                        color = InkPrimary
                    )
                    Text(
                        text = "${state.vaultItems.size} ITEMS",
                        style = MaterialTheme.typography.labelSmall,
                        color = InkMuted
                    )
                }

                if (state.vaultItems.isEmpty()) {
                    Surface(
                        color = ConsoleSurface,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, ConsoleBezel),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Inventory2,
                                contentDescription = null,
                                tint = InkMuted,
                                modifier = Modifier.size(30.dp)
                            )
                            Text(
                                text = stringResource(R.string.hub_vault_empty),
                                style = MaterialTheme.typography.bodySmall,
                                color = InkMuted
                            )
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.vaultItems.forEach { item ->
                            VaultItemRow(
                                item = item,
                                onOpen = { onOpenVaultItem(item) },
                                onDelete = {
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
            Spacer(Modifier.height(12.dp))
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
private fun HubHeroBanner() {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_hub_studio_console_1798180036745)
    } else {
        null
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(22.dp))
            .background(ConsoleWell)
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
                    Brush.horizontalGradient(
                        0f to ConsoleWell.copy(alpha = 0.94f),
                        0.55f to ConsoleWell.copy(alpha = 0.65f),
                        1f to Color.Transparent
                    )
                )
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(18.dp)
                .fillMaxWidth(0.72f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                listOf(ArcadeMint, SynthCoral, StampGold, VoxelCobalt).forEach { dot ->
                    Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(dot))
                }
                Spacer(Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.hub_tagline).uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = ArcadeMint
                )
            }
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.displaySmall,
                color = InkPrimary
            )
            Text(
                text = stringResource(R.string.hub_hero_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = InkSecondary,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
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
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = ConsoleSurface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, ConsoleBezel),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier.background(
                Brush.linearGradient(
                    listOf(accent.copy(alpha = 0.1f), Color.Transparent)
                )
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(28.dp))
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall,
                        color = accent
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        color = InkPrimary
                    )
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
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
private fun VaultItemRow(
    item: VaultItem,
    onOpen: () -> Unit,
    onDelete: () -> Unit
) {
    val (accent, icon) = when (item) {
        is VaultItem.BeatKit -> ArcadeMint to Icons.Rounded.GraphicEq
        is VaultItem.MosaicPoster -> StampGold to Icons.Rounded.AutoAwesomeMosaic
        is VaultItem.VoxelDiorama -> VoxelCobalt to Icons.Rounded.ViewInAr
    }

    Surface(
        color = ConsoleSurface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, ConsoleBezel),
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
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = item.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = InkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Rounded.DeleteOutline,
                    contentDescription = stringResource(R.string.cd_delete),
                    tint = InkMuted,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
