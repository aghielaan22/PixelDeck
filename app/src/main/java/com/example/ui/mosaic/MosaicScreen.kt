package com.example.ui.mosaic

import android.graphics.RectF
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.audio.PadTelemetry
import com.example.data.model.CURATED_PALETTES
import com.example.data.model.KineticMotionStyle
import com.example.data.model.MOSAIC_COLLECTION_THEMES
import com.example.data.model.MosaicExportFormat
import com.example.data.model.PostmarkStyle
import com.example.data.model.StampMotifFamily
import com.example.data.model.StampPalette
import com.example.data.model.StampTile
import com.example.data.model.parseHexColor
import com.example.ui.theme.LiquidGlassBackdrop
import com.example.ui.theme.LocalHapticsEnabled
import com.example.ui.theme.PixelDeckTheme
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.sqrt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MosaicScreen(
    viewModel: MosaicViewModel,
    isExpanded: Boolean,
    telemetry: PadTelemetry = PadTelemetry(),
    onToggleBeatLoop: () -> Unit = {},
    onTriggerBeatPad: (Int) -> Unit = {},
    onSendToVoxel: ((android.graphics.Bitmap, String) -> Unit)? = null,
    exportFps: Int = 24,
    onBuildAudioPcm: ((Float) -> ShortArray?)? = null,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val clipboardManager = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val p = PixelDeckTheme.palette
    val haptic = LocalHapticFeedback.current
    val hapticsOn = LocalHapticsEnabled.current

    fun tick() {
        if (hapticsOn) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.extractPaletteFromPhoto(context, uri)
        }
    }

    // Smooth 60fps animation clock while Kinetic mode is enabled
    var motionTime by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(state.kineticEnabled) {
        if (state.kineticEnabled) {
            var last = withFrameNanos { it }
            while (true) {
                val now = withFrameNanos { it }
                val dt = ((now - last) / 1_000_000_000f).coerceIn(0f, 0.05f)
                last = now
                motionTime += dt
            }
        }
    }

    val audioLow = if (state.kineticEnabled) {
        maxOf(telemetry.levels.getOrNull(0) ?: 0f, telemetry.levels.getOrNull(3) ?: 0f)
    } else 0f
    val audioMid = if (state.kineticEnabled) {
        maxOf(
            telemetry.levels.getOrNull(1) ?: 0f,
            telemetry.levels.getOrNull(4) ?: 0f,
            telemetry.levels.getOrNull(7) ?: 0f
        )
    } else 0f
    val audioHigh = if (state.kineticEnabled) {
        maxOf(
            telemetry.levels.getOrNull(2) ?: 0f,
            telemetry.levels.getOrNull(5) ?: 0f,
            telemetry.levels.getOrNull(6) ?: 0f
        )
    } else 0f

    LaunchedEffect(state.statusMessage) {
        val msg = state.statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeMessage()
        }
    }

    val copySeedAction = {
        clipboardManager.setText(AnnotatedString(state.masterSeed))
        scope.launch { snackbarHostState.showSnackbar("Copied seed \"${state.masterSeed}\"") }
        Unit
    }

    val launchPhotoPicker = {
        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    Box(modifier = modifier.fillMaxSize()) {
        LiquidGlassBackdrop()
        if (isExpanded) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(0.45f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MosaicHeader(state)
                    MosaicErrorBanner(state.errorMessage, viewModel::dismissError)
                    MosaicKineticCard(
                        state = state,
                        isLoopPlaying = telemetry.isLoopPlaying,
                        audioLow = audioLow,
                        audioMid = audioMid,
                        onToggleKinetic = { tick(); viewModel.toggleKineticMode() },
                        onSelectStyle = { style -> tick(); viewModel.onMotionStyleSelected(style) },
                        onToggleBeatLoop = { tick(); onToggleBeatLoop() },
                        onTriggerPad = { idx -> tick(); onTriggerBeatPad(idx) }
                    )
                    MosaicThemeStudioCard(
                        state = state,
                        viewModel = viewModel,
                        onHapticTick = ::tick,
                        onPickPhoto = launchPhotoPicker
                    )
                    MosaicControlsDeck(
                        state = state,
                        viewModel = viewModel,
                        onHapticTick = ::tick,
                        onCopySeed = copySeedAction
                    )
                    MosaicExportStudioCard(
                        state = state,
                        viewModel = viewModel,
                        onHapticTick = ::tick,
                        onExport = { viewModel.exportSelectedFormat(context) },
                        onSendToVoxel = onSendToVoxel,
                        exportFps = exportFps,
                        onBuildAudioPcm = onBuildAudioPcm
                    )
                    Spacer(Modifier.height(12.dp))
                }
                Box(
                    modifier = Modifier
                        .weight(0.55f)
                        .verticalScroll(rememberScrollState()),
                    contentAlignment = Alignment.TopCenter
                ) {
                    MosaicPosterBoard(
                        state = state,
                        hapticsOn = hapticsOn,
                        motionTime = motionTime,
                        audioLow = audioLow,
                        audioMid = audioMid,
                        audioHigh = audioHigh,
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
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MosaicHeader(state)
                MosaicErrorBanner(state.errorMessage, viewModel::dismissError)
                MosaicPosterBoard(
                    state = state,
                    hapticsOn = hapticsOn,
                    motionTime = motionTime,
                    audioLow = audioLow,
                    audioMid = audioMid,
                    audioHigh = audioHigh,
                    onInspect = viewModel::inspectTile,
                    onToggleLock = viewModel::toggleTileLock
                )
                MosaicKineticCard(
                    state = state,
                    isLoopPlaying = telemetry.isLoopPlaying,
                    audioLow = audioLow,
                    audioMid = audioMid,
                    onToggleKinetic = { tick(); viewModel.toggleKineticMode() },
                    onSelectStyle = { style -> tick(); viewModel.onMotionStyleSelected(style) },
                    onToggleBeatLoop = { tick(); onToggleBeatLoop() },
                    onTriggerPad = { idx -> tick(); onTriggerBeatPad(idx) }
                )
                MosaicThemeStudioCard(
                    state = state,
                    viewModel = viewModel,
                    onHapticTick = ::tick,
                    onPickPhoto = launchPhotoPicker
                )
                MosaicControlsDeck(
                    state = state,
                    viewModel = viewModel,
                    onHapticTick = ::tick,
                    onCopySeed = copySeedAction
                )
                MosaicExportStudioCard(
                    state = state,
                    viewModel = viewModel,
                    onHapticTick = ::tick,
                    onExport = { viewModel.exportSelectedFormat(context) },
                    onSendToVoxel = onSendToVoxel,
                    exportFps = exportFps,
                    onBuildAudioPcm = onBuildAudioPcm
                )
                Spacer(Modifier.height(14.dp))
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
            containerColor = p.surface,
            contentColor = p.inkPrimary
        ) {
            StampDetailModalContent(
                tile = inspected,
                perforated = state.perforatedBorders,
                customPalette = state.customPalette,
                defaultPostmark = state.postmarkStyle,
                paperGrain = state.paperGrain,
                onSelectMotif = { motif -> tick(); viewModel.remixTileMotif(inspected, motif) },
                onRotate = { tick(); viewModel.rotateTile(inspected) },
                onCycleColors = { tick(); viewModel.cycleTileColorway(inspected) },
                onOverridePostmark = { style -> tick(); viewModel.overrideTilePostmark(inspected, style) },
                onToggleLock = { tick(); viewModel.toggleTileLock(inspected) },
                onExportSingle = { tick(); viewModel.exportSingleStamp(context, inspected) },
                onClose = { viewModel.inspectTile(null) }
            )
        }
    }
}

@Composable
private fun MosaicHeader(state: MosaicUiState) {
    val p = PixelDeckTheme.palette
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(p.mosaicAccent))
                Text(
                    text = "MOSAIC STUDIO · ${state.activePalette.name.uppercase()}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = p.mosaicAccent
                )
            }
            Text(
                text = state.masterSeed,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                color = p.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Surface(
            color = p.mosaicAccent.copy(alpha = 0.14f),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, p.mosaicAccent.copy(alpha = 0.35f))
        ) {
            Text(
                text = "${state.cols}×${state.rows}",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = p.mosaicAccent,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
private fun MosaicErrorBanner(
    errorMessage: String?,
    onDismiss: () -> Unit
) {
    AnimatedVisibility(visible = !errorMessage.isNullOrBlank()) {
        Surface(
            color = MaterialTheme.colorScheme.errorContainer,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(start = 14.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = errorMessage.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_close),
                        tint = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
        }
    }
}

@Composable
private fun MosaicPosterBoard(
    state: MosaicUiState,
    hapticsOn: Boolean,
    motionTime: Float,
    audioLow: Float,
    audioMid: Float,
    audioHigh: Float,
    onInspect: (StampTile) -> Unit,
    onToggleLock: (StampTile) -> Unit
) {
    val p = PixelDeckTheme.palette
    val borderAccent = if (state.kineticEnabled && audioLow > 0.25f) p.coralAccent else p.bezel
    val centerR = (state.rows - 1) / 2f
    val centerC = (state.cols - 1) / 2f

    Surface(
        color = p.well,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(if (state.kineticEnabled && audioLow > 0.25f) 1.8.dp else 1.dp, borderAccent),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Tap to remix layer · Hold to lock (${state.lockedTiles.size})",
                    style = MaterialTheme.typography.labelSmall,
                    color = p.inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (state.kineticEnabled) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(p.coralAccent))
                        Text(
                            text = state.motionStyle.label.uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = p.coralAccent
                        )
                    }
                } else if (state.lockedTiles.isNotEmpty()) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = p.mosaicAccent, modifier = Modifier.size(16.dp))
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val rows = state.tiles.chunked(state.cols)
                rows.forEach { rowTiles ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowTiles.forEach { tile ->
                            val dist = sqrt((tile.row - centerR) * (tile.row - centerR) + (tile.col - centerC) * (tile.col - centerC))
                            val phase = motionTime * 2.8f + dist * 0.9f
                            var tileScale = 1f
                            var tileRot = 0f
                            var shiftOffset = 0

                            if (state.kineticEnabled) {
                                when (state.motionStyle) {
                                    KineticMotionStyle.PULSE -> {
                                        val wave = sin(phase) * 0.035f
                                        tileScale = 1f + wave + audioLow * 0.085f
                                    }
                                    KineticMotionStyle.ROTATE -> {
                                        val dir = if ((tile.row + tile.col) % 2 == 0) 1f else -1f
                                        tileRot = dir * (sin(motionTime * 1.4f + dist * 0.4f) * 8f + audioMid * 18f)
                                        tileScale = 1f + audioLow * 0.05f
                                    }
                                    KineticMotionStyle.RIPPLE -> {
                                        val ripple = sin(motionTime * 4.2f - dist * 1.6f)
                                        tileScale = (0.94f + ripple * 0.055f + audioLow * 0.07f).coerceIn(0.84f, 1.1f)
                                    }
                                    KineticMotionStyle.SHUFFLE -> {
                                        val stepBucket = (motionTime * 1.6f + audioMid * 2.2f + audioHigh * 1.4f).toInt()
                                        shiftOffset = (stepBucket + tile.row + tile.col) % 5
                                        tileScale = 1f + audioHigh * 0.04f
                                    }
                                }
                            }

                            StampTileCell(
                                tile = tile,
                                perforated = state.perforatedBorders,
                                customPalette = state.customPalette,
                                postmarkStyle = state.postmarkStyle,
                                paperGrain = state.paperGrain,
                                colorShiftOffset = shiftOffset,
                                scale = tileScale,
                                rotationDeg = tileRot,
                                hapticsOn = hapticsOn,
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
    customPalette: StampPalette?,
    postmarkStyle: PostmarkStyle,
    paperGrain: Float,
    colorShiftOffset: Int,
    scale: Float,
    rotationDeg: Float,
    hapticsOn: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onLockIconTap: () -> Unit,
    modifier: Modifier = Modifier
) {
    val p = PixelDeckTheme.palette
    val haptic = LocalHapticFeedback.current
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                rotationZ = rotationDeg
            }
            .combinedClickable(
                onClick = onClick,
                onLongClick = {
                    if (hapticsOn) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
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
                perforated = perforated,
                customPalette = customPalette,
                postmarkStyle = postmarkStyle,
                paperGrain = paperGrain,
                colorShiftOffset = colorShiftOffset
            )
        }
        if (tile.isLocked) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .minimumInteractiveComponentSize()
                    .clickable {
                        if (hapticsOn) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onLockIconTap()
                    },
                contentAlignment = Alignment.TopEnd
            ) {
                Box(
                    modifier = Modifier
                        .padding(4.dp)
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(p.well.copy(alpha = 0.88f))
                        .border(1.dp, p.mosaicAccent, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.Lock,
                        contentDescription = stringResource(R.string.cd_lock_tile),
                        tint = p.mosaicAccent,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun MosaicKineticCard(
    state: MosaicUiState,
    isLoopPlaying: Boolean,
    audioLow: Float,
    audioMid: Float,
    onToggleKinetic: () -> Unit,
    onSelectStyle: (KineticMotionStyle) -> Unit,
    onToggleBeatLoop: () -> Unit,
    onTriggerPad: (Int) -> Unit
) {
    val p = PixelDeckTheme.palette
    val onAccent = if (p.isDark) Color(0xFF070A0F) else Color.White

    Surface(
        color = p.surface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (state.kineticEnabled) p.coralAccent.copy(alpha = 0.65f) else p.bezel
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = p.coralAccent, modifier = Modifier.size(20.dp))
                    Column {
                        Text(
                            text = "KINETIC MOTION POSTER",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = p.coralAccent
                        )
                        Text(
                            text = if (state.kineticEnabled) "Synced to Arcade Beats live" else "Animate stamps with music",
                            style = MaterialTheme.typography.labelSmall,
                            color = p.inkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Switch(
                    checked = state.kineticEnabled,
                    onCheckedChange = { onToggleKinetic() },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = onAccent,
                        checkedTrackColor = p.coralAccent
                    ),
                    modifier = Modifier.testTag("mosaic_kinetic_switch")
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                KineticMotionStyle.entries.forEach { style ->
                    val selected = state.kineticEnabled && state.motionStyle == style
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectStyle(style) },
                        label = { Text(style.label, style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = p.surfaceElevated,
                            selectedContainerColor = p.coralAccent.copy(alpha = 0.22f),
                            selectedLabelColor = p.coralAccent,
                            labelColor = p.inkSecondary
                        ),
                        modifier = Modifier.testTag("mosaic_motion_${style.name}")
                    )
                }
            }

            AnimatedVisibility(visible = state.kineticEnabled) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(p.well)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(audioLow.coerceIn(0.06f, 1f))
                                    .height(6.dp)
                                    .clip(CircleShape)
                                    .background(p.coralAccent)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(p.well)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(audioMid.coerceIn(0.06f, 1f))
                                    .height(6.dp)
                                    .clip(CircleShape)
                                    .background(p.mosaicAccent)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = onToggleBeatLoop,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isLoopPlaying) p.coralAccent else p.surfaceElevated,
                                contentColor = if (isLoopPlaying) onAccent else p.inkPrimary
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("mosaic_mini_loop_button")
                        ) {
                            Icon(
                                if (isLoopPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                contentDescription = if (isLoopPlaying) "Stop beat loop" else "Play beat loop",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(if (isLoopPlaying) "Stop" else "Beat", maxLines = 1)
                        }
                        listOf("Kick" to 0, "Snare" to 1, "Hat" to 2, "Synth" to 4).forEach { (label, idx) ->
                            Surface(
                                onClick = { onTriggerPad(idx) },
                                color = p.well,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, p.bezel),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("mosaic_mini_pad_$idx")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = p.inkPrimary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MosaicThemeStudioCard(
    state: MosaicUiState,
    viewModel: MosaicViewModel,
    onHapticTick: () -> Unit,
    onPickPhoto: () -> Unit
) {
    val p = PixelDeckTheme.palette
    val onAccent = if (p.isDark) Color(0xFF070A0F) else Color.White

    Surface(
        color = p.surface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, p.bezel),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "AI THEME & PHOTO COLLECTION",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = p.mosaicAccent
                )
                Text("Curated + Custom", style = MaterialTheme.typography.labelSmall, color = p.inkMuted)
            }

            // One-tap curated collection themes
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MOSAIC_COLLECTION_THEMES.forEach { theme ->
                    val selected = state.activeThemeId == theme.id
                    val accent = remember(theme.accentHex) { parseHexColor(theme.accentHex) }
                    Surface(
                        onClick = { onHapticTick(); viewModel.applyCollectionTheme(theme) },
                        color = if (selected) accent.copy(alpha = 0.2f) else p.well,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) accent else p.bezel),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("mosaic_theme_${theme.id}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(accent))
                            Text(
                                text = theme.label,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (selected) p.inkPrimary else p.inkSecondary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // AI theme prompt input + Create button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = state.themePrompt,
                    onValueChange = viewModel::onThemePromptChange,
                    label = { Text("Theme idea") },
                    placeholder = { Text("e.g. Retro Kyoto") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = p.mosaicAccent,
                        unfocusedBorderColor = p.bezel,
                        focusedContainerColor = p.well,
                        unfocusedContainerColor = p.well,
                        focusedTextColor = p.inkPrimary,
                        unfocusedTextColor = p.inkPrimary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("mosaic_ai_theme_input")
                )
                Button(
                    onClick = { onHapticTick(); viewModel.generateAiTheme() },
                    enabled = !state.isGeneratingTheme,
                    colors = ButtonDefaults.buttonColors(containerColor = p.mosaicAccent, contentColor = onAccent),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .heightIn(min = 52.dp)
                        .testTag("mosaic_ai_theme_button")
                ) {
                    if (state.isGeneratingTheme) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = onAccent)
                    } else {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("AI")
                    }
                }
            }

            // Photo Palette Extractor (Android Photo Picker — zero storage permissions)
            OutlinedButton(
                onClick = { onHapticTick(); onPickPhoto() },
                enabled = !state.isExtractingPhoto,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, p.mosaicAccent.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("mosaic_extract_photo_button")
            ) {
                if (state.isExtractingPhoto) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = p.mosaicAccent)
                    Spacer(Modifier.width(8.dp))
                    Text("Extracting palette...", color = p.mosaicAccent)
                } else {
                    Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, tint = p.mosaicAccent, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Extract Palette from Photo", color = p.inkPrimary)
                }
            }
        }
    }
}

@Composable
private fun MosaicControlsDeck(
    state: MosaicUiState,
    viewModel: MosaicViewModel,
    onHapticTick: () -> Unit,
    onCopySeed: () -> Unit
) {
    val p = PixelDeckTheme.palette
    val onAccent = if (p.isDark) Color(0xFF070A0F) else Color.White
    val palettes = remember(state.customPalette) {
        if (state.customPalette != null) listOf(state.customPalette) + CURATED_PALETTES else CURATED_PALETTES
    }

    Surface(
        color = p.surface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, p.bezel),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = state.masterSeed,
                    onValueChange = viewModel::onSeedChange,
                    label = { Text("Master Seed") },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.labelLarge.copy(color = p.inkPrimary),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = p.mosaicAccent,
                        unfocusedBorderColor = p.bezel,
                        focusedContainerColor = p.well,
                        unfocusedContainerColor = p.well
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("mosaic_seed_input")
                )
                IconButton(
                    onClick = { onHapticTick(); onCopySeed() },
                    modifier = Modifier.testTag("mosaic_copy_seed_button")
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy seed", tint = p.inkSecondary)
                }
                FilledTonalIconButton(
                    onClick = { onHapticTick(); viewModel.shuffleSeed() },
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = p.mosaicAccent.copy(alpha = 0.18f),
                        contentColor = p.mosaicAccent
                    ),
                    modifier = Modifier.testTag("mosaic_shuffle_button")
                ) {
                    Icon(Icons.Rounded.Casino, contentDescription = stringResource(R.string.cd_shuffle))
                }
                FilledTonalIconButton(
                    onClick = { onHapticTick(); viewModel.savePreset() },
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = p.surfaceElevated,
                        contentColor = p.inkPrimary
                    ),
                    modifier = Modifier.testTag("mosaic_save_button")
                ) {
                    Icon(Icons.Rounded.BookmarkAdd, contentDescription = stringResource(R.string.cd_save))
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Palettes", style = MaterialTheme.typography.labelSmall, color = p.inkMuted)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    palettes.forEach { palette ->
                        val selected = palette.id == state.paletteId
                        Surface(
                            onClick = { onHapticTick(); viewModel.onPaletteSelected(palette.id) },
                            color = if (selected) p.surfaceElevated else p.well,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) p.mosaicAccent else p.bezel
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
                                    text = if (palette.isCustom) "★ ${palette.name}" else palette.name,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) p.mosaicAccent else p.inkSecondary
                                )
                            }
                        }
                    }
                }
            }

            // Postmark Cancellation Overlay Chips
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Postmark Cancellation", style = MaterialTheme.typography.labelSmall, color = p.inkMuted)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PostmarkStyle.entries.forEach { style ->
                        FilterChip(
                            selected = state.postmarkStyle == style,
                            onClick = { onHapticTick(); viewModel.onPostmarkStyleSelected(style) },
                            label = { Text(style.label, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = p.surfaceElevated,
                                selectedContainerColor = p.mosaicAccent.copy(alpha = 0.22f),
                                selectedLabelColor = p.mosaicAccent,
                                labelColor = p.inkSecondary
                            ),
                            modifier = Modifier.testTag("postmark_${style.name}")
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Columns", style = MaterialTheme.typography.labelSmall, color = p.inkMuted)
                        Text("${state.cols}", style = MaterialTheme.typography.labelSmall, color = p.mosaicAccent)
                    }
                    Slider(
                        value = state.cols.toFloat(),
                        onValueChange = { viewModel.onColsChange(it.toInt()) },
                        valueRange = 2f..6f,
                        steps = 3,
                        colors = SliderDefaults.colors(
                            thumbColor = p.mosaicAccent,
                            activeTrackColor = p.mosaicAccent,
                            inactiveTrackColor = p.surfaceHigh
                        ),
                        modifier = Modifier.testTag("mosaic_cols_slider")
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Rows", style = MaterialTheme.typography.labelSmall, color = p.inkMuted)
                        Text("${state.rows}", style = MaterialTheme.typography.labelSmall, color = p.mosaicAccent)
                    }
                    Slider(
                        value = state.rows.toFloat(),
                        onValueChange = { viewModel.onRowsChange(it.toInt()) },
                        valueRange = 2f..8f,
                        steps = 5,
                        colors = SliderDefaults.colors(
                            thumbColor = p.mosaicAccent,
                            activeTrackColor = p.mosaicAccent,
                            inactiveTrackColor = p.surfaceHigh
                        ),
                        modifier = Modifier.testTag("mosaic_rows_slider")
                    )
                }
            }

            Column {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Geometric", style = MaterialTheme.typography.labelSmall, color = p.inkMuted)
                    Text(
                        "${(state.organicWeight * 100).toInt()}% Organic",
                        style = MaterialTheme.typography.labelSmall,
                        color = p.mosaicAccent
                    )
                    Text("Organic", style = MaterialTheme.typography.labelSmall, color = p.inkMuted)
                }
                Slider(
                    value = state.organicWeight,
                    onValueChange = viewModel::onOrganicWeightChange,
                    valueRange = 0f..1f,
                    colors = SliderDefaults.colors(
                        thumbColor = p.mosaicAccent,
                        activeTrackColor = p.mosaicAccent,
                        inactiveTrackColor = p.surfaceHigh
                    ),
                    modifier = Modifier.testTag("mosaic_organic_slider")
                )
            }

            Column {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Archival Paper Grain", style = MaterialTheme.typography.labelSmall, color = p.inkMuted)
                    Text("${(state.paperGrain * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = p.mosaicAccent)
                }
                Slider(
                    value = state.paperGrain,
                    onValueChange = viewModel::onPaperGrainChange,
                    valueRange = 0f..1f,
                    colors = SliderDefaults.colors(
                        thumbColor = p.mosaicAccent,
                        activeTrackColor = p.mosaicAccent,
                        inactiveTrackColor = p.surfaceHigh
                    ),
                    modifier = Modifier.testTag("mosaic_grain_slider")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Perforated Stamp Borders", style = MaterialTheme.typography.titleSmall, color = p.inkPrimary)
                    Text("Classic scalloped postage edge cuts", style = MaterialTheme.typography.bodySmall, color = p.inkMuted)
                }
                Switch(
                    checked = state.perforatedBorders,
                    onCheckedChange = viewModel::onPerforatedToggle,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = onAccent,
                        checkedTrackColor = p.mosaicAccent
                    ),
                    modifier = Modifier.testTag("mosaic_perforated_switch")
                )
            }

            if (state.lockedTiles.isNotEmpty()) {
                OutlinedButton(
                    onClick = { onHapticTick(); viewModel.unlockAll() },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, p.bezel),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Rounded.LockOpen, contentDescription = null, tint = p.inkSecondary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Unlock All (${state.lockedTiles.size})", color = p.inkPrimary)
                }
            }
        }
    }
}

@Composable
private fun MosaicExportStudioCard(
    state: MosaicUiState,
    viewModel: MosaicViewModel,
    onHapticTick: () -> Unit,
    onExport: () -> Unit,
    onSendToVoxel: ((android.graphics.Bitmap, String) -> Unit)?,
    exportFps: Int = 24,
    onBuildAudioPcm: ((Float) -> ShortArray?)? = null
) {
    val p = PixelDeckTheme.palette
    val onAccent = if (p.isDark) Color(0xFF070A0F) else Color.White
    val fmt = state.selectedExportFormat

    Surface(
        color = p.surface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, p.bezel),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.GridView, contentDescription = null, tint = p.mosaicAccent, modifier = Modifier.size(18.dp))
                    Text(
                        text = "EXPORT & PRINT STUDIO",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = p.mosaicAccent
                    )
                }
                Text(fmt.subtitle, style = MaterialTheme.typography.labelSmall, color = p.inkMuted)
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MosaicExportFormat.entries.forEach { format ->
                    val selected = fmt == format
                    FilterChip(
                        selected = selected,
                        onClick = { onHapticTick(); viewModel.onExportFormatSelected(format) },
                        leadingIcon = if (format.isPdf) {
                            { Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else null,
                        label = { Text(format.label, style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = p.well,
                            selectedContainerColor = p.mosaicAccent.copy(alpha = 0.22f),
                            selectedLabelColor = p.mosaicAccent,
                            selectedLeadingIconColor = p.mosaicAccent,
                            labelColor = p.inkSecondary
                        ),
                        modifier = Modifier.testTag("export_format_${format.name}")
                    )
                }
            }

            Button(
                onClick = { onHapticTick(); onExport() },
                enabled = !state.isExporting,
                colors = ButtonDefaults.buttonColors(containerColor = p.mosaicAccent, contentColor = onAccent),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("mosaic_export_poster_button")
            ) {
                if (state.isExporting) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = onAccent)
                    Spacer(Modifier.width(8.dp))
                    Text("Exporting ${fmt.label}...")
                } else {
                    Icon(
                        if (fmt.isPdf) Icons.Rounded.PictureAsPdf else Icons.Rounded.Download,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Export ${fmt.label}")
                }
            }

            val videoContext = LocalContext.current
            OutlinedButton(
                onClick = {
                    onHapticTick()
                    viewModel.exportLoopVideo(videoContext, fps = exportFps, audioPcm = onBuildAudioPcm?.invoke(3.5f))
                },
                enabled = !state.isRecordingVideo,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, p.coralAccent.copy(alpha = 0.7f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("mosaic_export_mp4_button")
            ) {
                if (state.isRecordingVideo) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = p.coralAccent)
                    Spacer(Modifier.width(8.dp))
                    Text("Recording MP4 (${(state.videoProgress * 100).toInt()}%)…", color = p.coralAccent)
                } else {
                    Icon(Icons.Rounded.Videocam, contentDescription = null, tint = p.coralAccent, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Export Looping MP4 (${state.motionStyle.label})", color = p.coralAccent)
                }
            }
            if (state.isRecordingVideo) {
                LinearProgressIndicator(
                    progress = { state.videoProgress },
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)),
                    color = p.coralAccent,
                    trackColor = p.surfaceHigh
                )
            }

            if (onSendToVoxel != null) {
                OutlinedButton(
                    onClick = {
                        onHapticTick()
                        val bmp = StampCanvasRenderer.renderPosterBitmap(
                            tiles = state.tiles,
                            rows = state.rows,
                            cols = state.cols,
                            perforated = state.perforatedBorders,
                            paletteId = state.paletteId,
                            masterSeed = state.masterSeed,
                            customPalette = state.customPalette,
                            postmarkStyle = state.postmarkStyle,
                            paperGrain = state.paperGrain
                        )
                        onSendToVoxel(bmp, state.masterSeed)
                    },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, p.voxelAccent.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("mosaic_send_to_voxel_button")
                ) {
                    Icon(Icons.Rounded.ViewInAr, contentDescription = null, tint = p.voxelAccent, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Sculpt Poster in 3D Voxel Studio", color = p.voxelAccent)
                }
            }
        }
    }
}

@Composable
private fun StampDetailModalContent(
    tile: StampTile,
    perforated: Boolean,
    customPalette: StampPalette?,
    defaultPostmark: PostmarkStyle,
    paperGrain: Float,
    onSelectMotif: (StampMotifFamily) -> Unit,
    onRotate: () -> Unit,
    onCycleColors: () -> Unit,
    onOverridePostmark: (PostmarkStyle?) -> Unit,
    onToggleLock: () -> Unit,
    onExportSingle: () -> Unit,
    onClose: () -> Unit
) {
    val p = PixelDeckTheme.palette
    val onAccent = if (p.isDark) Color(0xFF070A0F) else Color.White
    val allPalettes = if (customPalette != null) CURATED_PALETTES + customPalette else CURATED_PALETTES
    val palette = tile.resolvePalette(allPalettes)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Remix · ${tile.motif.label}",
                    style = MaterialTheme.typography.titleLarge,
                    color = p.inkPrimary
                )
                Text(
                    text = "Tile (${tile.col + 1}, ${tile.row + 1}) · Seed #${tile.tileSeed}",
                    style = MaterialTheme.typography.labelSmall,
                    color = p.mosaicAccent
                )
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_close), tint = p.inkSecondary)
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth(0.62f)
                .aspectRatio(1f)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                StampCanvasRenderer.drawStamp(
                    canvas = drawContext.canvas.nativeCanvas,
                    bounds = RectF(0f, 0f, size.width, size.height),
                    tile = tile,
                    perforated = perforated,
                    customPalette = customPalette,
                    postmarkStyle = defaultPostmark,
                    paperGrain = paperGrain
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            palette.colorsHex.forEachIndexed { idx, hex ->
                val active = idx == tile.bgIndex || idx == tile.primaryIndex || idx == tile.secondaryIndex || idx == tile.accentIndex
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(parseHexColor(hex))
                            .border(if (active) 2.dp else 1.dp, if (active) p.inkPrimary else p.bezel, CircleShape)
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(hex.takeLast(4), style = MaterialTheme.typography.labelSmall, color = p.inkMuted)
                }
            }
        }

        // Rotate + Cycle Colors quick layer tools
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = onRotate,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, p.bezel),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("modal_rotate_tile_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.RotateRight, contentDescription = null, tint = p.inkPrimary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Rotate 90°", color = p.inkPrimary)
            }
            OutlinedButton(
                onClick = onCycleColors,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, p.bezel),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("modal_cycle_color_button")
            ) {
                Icon(Icons.Rounded.ColorLens, contentDescription = null, tint = p.mosaicAccent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Shift Color", color = p.inkPrimary)
            }
        }

        // Motif Layer Picker (13 motifs)
        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Swap Motif Layer", style = MaterialTheme.typography.labelSmall, color = p.inkMuted)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StampMotifFamily.entries.forEach { motif ->
                    val selected = tile.motif == motif
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectMotif(motif) },
                        label = { Text(motif.label, style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = p.well,
                            selectedContainerColor = p.mosaicAccent.copy(alpha = 0.22f),
                            selectedLabelColor = p.mosaicAccent,
                            labelColor = p.inkSecondary
                        )
                    )
                }
            }
        }

        // Per-Tile Postmark Override
        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Tile Postmark Mark", style = MaterialTheme.typography.labelSmall, color = p.inkMuted)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = tile.postmarkOverride == null,
                    onClick = { onOverridePostmark(null) },
                    label = { Text("Sheet Default", style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = p.well,
                        selectedContainerColor = p.mosaicAccent.copy(alpha = 0.22f),
                        selectedLabelColor = p.mosaicAccent,
                        labelColor = p.inkSecondary
                    )
                )
                PostmarkStyle.entries.forEach { style ->
                    FilterChip(
                        selected = tile.postmarkOverride == style,
                        onClick = { onOverridePostmark(style) },
                        label = { Text(style.label, style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = p.well,
                            selectedContainerColor = p.mosaicAccent.copy(alpha = 0.22f),
                            selectedLabelColor = p.mosaicAccent,
                            labelColor = p.inkSecondary
                        )
                    )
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
                border = BorderStroke(1.dp, if (tile.isLocked) p.mosaicAccent else p.bezel),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("modal_lock_tile_button")
            ) {
                Icon(
                    if (tile.isLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                    contentDescription = null,
                    tint = if (tile.isLocked) p.mosaicAccent else p.inkSecondary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(if (tile.isLocked) "Locked" else "Lock Tile", color = if (tile.isLocked) p.mosaicAccent else p.inkPrimary)
            }

            Button(
                onClick = onExportSingle,
                colors = ButtonDefaults.buttonColors(containerColor = p.mosaicAccent, contentColor = onAccent),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("modal_export_stamp_button")
            ) {
                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Save Icon PNG")
            }
        }
    }
}
