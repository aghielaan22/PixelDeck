package com.example.ui.mosaic

import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.CURATED_PALETTES
import com.example.data.model.StampTile
import com.example.ui.theme.ConsoleBezel
import com.example.ui.theme.ConsoleChassis
import com.example.ui.theme.ConsoleSurface
import com.example.ui.theme.ConsoleSurfaceElevated
import com.example.ui.theme.ConsoleWell
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.StampGold
import com.example.ui.theme.VoxelCobalt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MosaicScreen(
    viewModel: MosaicViewModel,
    isExpanded: Boolean,
    onSendToVoxel: ((android.graphics.Bitmap, String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.statusMessage) {
        val msg = state.statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeMessage()
        }
    }

    Box(modifier = modifier.fillMaxSize().background(ConsoleChassis)) {
        if (isExpanded) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(0.4f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MosaicControlsDeck(
                        state = state,
                        viewModel = viewModel,
                        onExportPoster = { viewModel.exportPoster(context) },
                        onSendToVoxel = onSendToVoxel
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(0.6f)
                        .verticalScroll(rememberScrollState()),
                    contentAlignment = Alignment.TopCenter
                ) {
                    MosaicPosterBoard(
                        state = state,
                        onInspect = viewModel::inspectTile,
                        onToggleLock = viewModel::toggleTileLock
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                MosaicPosterBoard(
                    state = state,
                    onInspect = viewModel::inspectTile,
                    onToggleLock = viewModel::toggleTileLock
                )
                MosaicControlsDeck(
                    state = state,
                    viewModel = viewModel,
                    onExportPoster = { viewModel.exportPoster(context) },
                    onSendToVoxel = onSendToVoxel
                )
                Spacer(Modifier.height(12.dp))
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 12.dp)
        )
    }

    val inspected = state.inspectedTile
    if (inspected != null) {
        ModalBottomSheet(
            onDismissRequest = { viewModel.inspectTile(null) },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = ConsoleSurface,
            contentColor = InkPrimary
        ) {
            StampDetailModalContent(
                tile = inspected,
                perforated = state.perforatedBorders,
                onToggleLock = { viewModel.toggleTileLock(inspected) },
                onExportSingle = { viewModel.exportSingleStamp(context, inspected) },
                onClose = { viewModel.inspectTile(null) }
            )
        }
    }
}

@Composable
private fun MosaicPosterBoard(
    state: MosaicUiState,
    onInspect: (StampTile) -> Unit,
    onToggleLock: (StampTile) -> Unit
) {
    Surface(
        color = ConsoleWell,
        shape = RoundedCornerShape(20.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, ConsoleBezel),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "STAMP POSTER · ${state.cols}×${state.rows}",
                        style = MaterialTheme.typography.labelSmall,
                        color = StampGold
                    )
                    Text(
                        text = "Tap to inspect · Hold to lock (${state.lockedTiles.size} locked)",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (state.lockedTiles.isNotEmpty()) {
                    FilledTonalIconButton(
                        onClick = {},
                        enabled = false,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            disabledContainerColor = StampGold.copy(alpha = 0.14f),
                            disabledContentColor = StampGold
                        )
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                }
            }

            // Grid of rendered stamp tiles
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val rows = state.tiles.chunked(state.cols)
                rows.forEach { rowTiles ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowTiles.forEach { tile ->
                            StampTileCell(
                                tile = tile,
                                perforated = state.perforatedBorders,
                                onClick = { onInspect(tile) },
                                onLongClick = { onToggleLock(tile) },
                                onLockIconTap = { onToggleLock(tile) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StampTileCell(
    tile: StampTile,
    perforated: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onLockIconTap: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .combinedClickable(
                onClick = onClick,
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongClick()
                }
            )
            .testTag("stamp_tile_${tile.row}_${tile.col}")
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            StampCanvasRenderer.drawStamp(
                canvas = drawContext.canvas.nativeCanvas,
                bounds = RectF(0f, 0f, size.width, size.height),
                tile = tile,
                perforated = perforated
            )
        }
        if (tile.isLocked) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .minimumInteractiveComponentSize()
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onLockIconTap()
                    },
                contentAlignment = Alignment.TopEnd
            ) {
                Box(
                    modifier = Modifier
                        .padding(4.dp)
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(ConsoleWell.copy(alpha = 0.85f))
                        .border(1.dp, StampGold, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.Lock,
                        contentDescription = stringResource(R.string.cd_lock_tile),
                        tint = StampGold,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun MosaicControlsDeck(
    state: MosaicUiState,
    viewModel: MosaicViewModel,
    onExportPoster: () -> Unit,
    onSendToVoxel: ((android.graphics.Bitmap, String) -> Unit)?
) {
    Surface(
        color = ConsoleSurface,
        shape = RoundedCornerShape(18.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, ConsoleBezel),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // Master seed + shuffle + save
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = state.masterSeed,
                    onValueChange = viewModel::onSeedChange,
                    label = { Text("Master Seed") },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.labelLarge.copy(color = InkPrimary),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = StampGold,
                        unfocusedBorderColor = ConsoleBezel,
                        focusedContainerColor = ConsoleWell,
                        unfocusedContainerColor = ConsoleWell
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("mosaic_seed_input")
                )
                FilledTonalIconButton(
                    onClick = viewModel::shuffleSeed,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = StampGold.copy(alpha = 0.18f),
                        contentColor = StampGold
                    ),
                    modifier = Modifier.testTag("mosaic_shuffle_button")
                ) {
                    Icon(Icons.Rounded.Casino, contentDescription = stringResource(R.string.cd_shuffle))
                }
                FilledTonalIconButton(
                    onClick = viewModel::savePreset,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = ConsoleSurfaceElevated,
                        contentColor = InkPrimary
                    ),
                    modifier = Modifier.testTag("mosaic_save_button")
                ) {
                    Icon(Icons.Rounded.BookmarkAdd, contentDescription = stringResource(R.string.cd_save))
                }
            }

            // Palette strip
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Curated Palettes", style = MaterialTheme.typography.labelSmall, color = InkMuted)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CURATED_PALETTES.forEach { palette ->
                        val selected = palette.id == state.paletteId
                        Surface(
                            onClick = { viewModel.onPaletteSelected(palette.id) },
                            color = if (selected) ConsoleSurfaceElevated else ConsoleWell,
                            shape = RoundedCornerShape(12.dp),
                            border = androidx.compose.foundation.BorderStroke(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) StampGold else ConsoleBezel
                            ),
                            modifier = Modifier.testTag("palette_${palette.id}")
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                    palette.colors.forEach { swatch ->
                                        Box(
                                            modifier = Modifier
                                                .size(12.dp)
                                                .clip(CircleShape)
                                                .background(swatch)
                                        )
                                    }
                                }
                                Text(
                                    text = palette.name,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) StampGold else InkSecondary
                                )
                            }
                        }
                    }
                }
            }

            // Rows & Columns sliders
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Columns", style = MaterialTheme.typography.labelSmall, color = InkMuted)
                        Text("${state.cols}", style = MaterialTheme.typography.labelSmall, color = StampGold)
                    }
                    Slider(
                        value = state.cols.toFloat(),
                        onValueChange = { viewModel.onColsChange(it.toInt()) },
                        valueRange = 2f..6f,
                        steps = 3,
                        colors = SliderDefaults.colors(thumbColor = StampGold, activeTrackColor = StampGold),
                        modifier = Modifier.testTag("mosaic_cols_slider")
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Rows", style = MaterialTheme.typography.labelSmall, color = InkMuted)
                        Text("${state.rows}", style = MaterialTheme.typography.labelSmall, color = StampGold)
                    }
                    Slider(
                        value = state.rows.toFloat(),
                        onValueChange = { viewModel.onRowsChange(it.toInt()) },
                        valueRange = 2f..8f,
                        steps = 5,
                        colors = SliderDefaults.colors(thumbColor = StampGold, activeTrackColor = StampGold),
                        modifier = Modifier.testTag("mosaic_rows_slider")
                    )
                }
            }

            // Organic vs Geometric balance slider
            Column {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Geometric", style = MaterialTheme.typography.labelSmall, color = InkMuted)
                    Text(
                        "${(state.organicWeight * 100).toInt()}% Organic",
                        style = MaterialTheme.typography.labelSmall,
                        color = StampGold
                    )
                    Text("Organic", style = MaterialTheme.typography.labelSmall, color = InkMuted)
                }
                Slider(
                    value = state.organicWeight,
                    onValueChange = viewModel::onOrganicWeightChange,
                    valueRange = 0f..1f,
                    colors = SliderDefaults.colors(thumbColor = StampGold, activeTrackColor = StampGold),
                    modifier = Modifier.testTag("mosaic_organic_slider")
                )
            }

            // Perforated border toggle & Unlock all
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Perforated Stamp Borders", style = MaterialTheme.typography.titleSmall, color = InkPrimary)
                    Text("Classic scalloped postage edge cuts", style = MaterialTheme.typography.bodySmall, color = InkMuted)
                }
                Switch(
                    checked = state.perforatedBorders,
                    onCheckedChange = viewModel::onPerforatedToggle,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = ConsoleWell,
                        checkedTrackColor = StampGold
                    ),
                    modifier = Modifier.testTag("mosaic_perforated_switch")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (state.lockedTiles.isNotEmpty()) {
                    OutlinedButton(
                        onClick = viewModel::unlockAll,
                        shape = RoundedCornerShape(12.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, ConsoleBezel),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.LockOpen, contentDescription = null, tint = InkSecondary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Unlock All", color = InkPrimary)
                    }
                }
                Button(
                    onClick = onExportPoster,
                    enabled = !state.isExporting,
                    colors = ButtonDefaults.buttonColors(containerColor = StampGold, contentColor = ConsoleWell),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("mosaic_export_poster_button")
                ) {
                    if (state.isExporting) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = ConsoleWell)
                    } else {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(6.dp))
                    Text("Download Poster PNG")
                }
            }

            if (onSendToVoxel != null) {
                OutlinedButton(
                    onClick = {
                        val bmp = StampCanvasRenderer.renderPosterBitmap(
                            tiles = state.tiles,
                            rows = state.rows,
                            cols = state.cols,
                            perforated = state.perforatedBorders,
                            paletteId = state.paletteId,
                            masterSeed = state.masterSeed
                        )
                        onSendToVoxel(bmp, state.masterSeed)
                    },
                    shape = RoundedCornerShape(12.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, VoxelCobalt.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("mosaic_send_to_voxel_button")
                ) {
                    Icon(Icons.Rounded.ViewInAr, contentDescription = null, tint = VoxelCobalt, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Sculpt Poster in 3D Voxel Studio", color = VoxelCobalt)
                }
            }
        }
    }
}

@Composable
private fun StampDetailModalContent(
    tile: StampTile,
    perforated: Boolean,
    onToggleLock: () -> Unit,
    onExportSingle: () -> Unit,
    onClose: () -> Unit
) {
    val palette = CURATED_PALETTES.firstOrNull { it.id == tile.paletteId } ?: CURATED_PALETTES.first()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = tile.motif.name.replace("_", " "),
                    style = MaterialTheme.typography.titleLarge,
                    color = InkPrimary
                )
                Text(
                    text = "Tile (${tile.col + 1}, ${tile.row + 1}) · Seed #${tile.tileSeed}",
                    style = MaterialTheme.typography.labelSmall,
                    color = StampGold
                )
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_close), tint = InkSecondary)
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth(0.72f)
                .aspectRatio(1f)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                StampCanvasRenderer.drawStamp(
                    canvas = drawContext.canvas.nativeCanvas,
                    bounds = RectF(0f, 0f, size.width, size.height),
                    tile = tile,
                    perforated = perforated
                )
            }
        }

        // Swatch breakdown
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            palette.colorsHex.forEachIndexed { idx, hex ->
                val active = idx == tile.bgIndex || idx == tile.primaryIndex || idx == tile.secondaryIndex || idx == tile.accentIndex
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color(android.graphics.Color.parseColor(hex)))
                            .border(if (active) 2.dp else 1.dp, if (active) Color.White else ConsoleBezel, CircleShape)
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(hex.takeLast(4), style = MaterialTheme.typography.labelSmall, color = InkMuted)
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onToggleLock,
                shape = RoundedCornerShape(12.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, if (tile.isLocked) StampGold else ConsoleBezel),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("modal_lock_tile_button")
            ) {
                Icon(
                    if (tile.isLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                    contentDescription = null,
                    tint = if (tile.isLocked) StampGold else InkSecondary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(if (tile.isLocked) "Locked" else "Lock Tile", color = if (tile.isLocked) StampGold else InkPrimary)
            }

            Button(
                onClick = onExportSingle,
                colors = ButtonDefaults.buttonColors(containerColor = StampGold, contentColor = ConsoleWell),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("modal_export_stamp_button")
            ) {
                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Save Stamp")
            }
        }
    }
}
