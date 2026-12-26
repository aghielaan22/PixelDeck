package com.example.ui.atelier

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LinearScale
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Polyline
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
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
import com.example.data.model.ATELIER_SAMPLE_PROMPTS
import com.example.data.model.AtelierBrush
import com.example.data.model.AtelierBuiltIns
import com.example.data.model.AtelierMotionMode
import com.example.data.model.AtelierStroke
import com.example.data.model.AtelierStyle
import com.example.data.model.VecPoint
import com.example.data.model.parseHexColor
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LiquidGlassBackdrop
import com.example.ui.theme.LocalHapticsEnabled
import com.example.ui.theme.PixelDeckTheme
import kotlinx.coroutines.launch
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AtelierScreen(
    viewModel: AtelierViewModel,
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

    // 60fps After Effects-style Motion Timeline clock
    var motionClock by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(state.isTimelinePlaying, state.motionMode, state.timelineSpeed) {
        if (state.isTimelinePlaying && state.motionMode != AtelierMotionMode.STILL) {
            var last = withFrameNanos { it }
            var drawT = state.timelineProgress
            while (true) {
                val now = withFrameNanos { it }
                val dt = ((now - last) / 1_000_000_000f).coerceIn(0f, 0.05f)
                last = now
                motionClock += dt * (0.6f + state.timelineSpeed * 1.4f)
                if (state.motionMode == AtelierMotionMode.DRAW_ON) {
                    drawT += dt * state.timelineSpeed * 0.42f
                    if (drawT > 1.0f) drawT = 0f
                    viewModel.onTimelineTick(drawT)
                }
            }
        }
    }

    val audioLow = if (state.motionMode == AtelierMotionMode.BEAT_PULSE) {
        maxOf(telemetry.levels.getOrNull(0) ?: 0f, telemetry.levels.getOrNull(3) ?: 0f)
    } else 0f
    val audioMid = if (state.motionMode == AtelierMotionMode.BEAT_PULSE) {
        maxOf(telemetry.levels.getOrNull(1) ?: 0f, telemetry.levels.getOrNull(4) ?: 0f)
    } else 0f

    LaunchedEffect(state.statusMessage) {
        val msg = state.statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeMessage()
        }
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
                        .weight(0.52f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AtelierHeader(state)
                    AtelierErrorBanner(state.errorMessage, viewModel::dismissError)
                    AtelierInteractiveCanvas(
                        state = state,
                        motionClock = motionClock,
                        audioLow = audioLow,
                        audioMid = audioMid,
                        onCommitStroke = { pts -> viewModel.addUserStroke(pts) }
                    )
                    AtelierMotionTimelineCard(
                        state = state,
                        isLoopPlaying = telemetry.isLoopPlaying,
                        onTogglePlay = { tick(); viewModel.toggleTimelinePlay() },
                        onSelectMode = { mode -> tick(); viewModel.onMotionModeSelected(mode) },
                        onScrub = viewModel::onTimelineScrub,
                        onSpeedChange = viewModel::onTimelineSpeedChange,
                        onToggleBeatLoop = { tick(); onToggleBeatLoop() },
                        onTriggerPad = { idx -> tick(); onTriggerBeatPad(idx) }
                    )
                }
                Column(
                    modifier = Modifier
                        .weight(0.48f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AtelierPresetsRow(state, viewModel, ::tick)
                    AtelierBrushAndLayersCard(state, viewModel, ::tick)
                    AtelierAiStudioCard(state, viewModel, ::tick)
                    AtelierExportCard(
                        state = state,
                        onSaveToVault = { tick(); viewModel.saveToVault() },
                        onExportPng = { tick(); viewModel.exportPng(context) },
                        onExportSvg = { tick(); viewModel.exportSvgFile(context) },
                        onExportMp4 = {
                            tick()
                            viewModel.exportLoopVideo(context, fps = exportFps, audioPcm = onBuildAudioPcm?.invoke(4f))
                        },
                        onInspectSvg = { tick(); viewModel.openSvgModal() },
                        onSendToVoxel = onSendToVoxel?.let { cb ->
                            {
                                tick()
                                cb(viewModel.renderForVoxelBridge(), state.title)
                            }
                        }
                    )
                    Spacer(Modifier.height(14.dp))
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
                AtelierHeader(state)
                AtelierErrorBanner(state.errorMessage, viewModel::dismissError)
                AtelierInteractiveCanvas(
                    state = state,
                    motionClock = motionClock,
                    audioLow = audioLow,
                    audioMid = audioMid,
                    onCommitStroke = { pts -> viewModel.addUserStroke(pts) }
                )
                AtelierBrushAndLayersCard(state, viewModel, ::tick)
                AtelierMotionTimelineCard(
                    state = state,
                    isLoopPlaying = telemetry.isLoopPlaying,
                    onTogglePlay = { tick(); viewModel.toggleTimelinePlay() },
                    onSelectMode = { mode -> tick(); viewModel.onMotionModeSelected(mode) },
                    onScrub = viewModel::onTimelineScrub,
                    onSpeedChange = viewModel::onTimelineSpeedChange,
                    onToggleBeatLoop = { tick(); onToggleBeatLoop() },
                    onTriggerPad = { idx -> tick(); onTriggerBeatPad(idx) }
                )
                AtelierPresetsRow(state, viewModel, ::tick)
                AtelierAiStudioCard(state, viewModel, ::tick)
                AtelierExportCard(
                    state = state,
                    onSaveToVault = { tick(); viewModel.saveToVault() },
                    onExportPng = { tick(); viewModel.exportPng(context) },
                    onExportSvg = { tick(); viewModel.exportSvgFile(context) },
                    onExportMp4 = {
                        tick()
                        viewModel.exportLoopVideo(context, fps = exportFps, audioPcm = onBuildAudioPcm?.invoke(4f))
                    },
                    onInspectSvg = { tick(); viewModel.openSvgModal() },
                    onSendToVoxel = onSendToVoxel?.let { cb ->
                        {
                            tick()
                            cb(viewModel.renderForVoxelBridge(), state.title)
                        }
                    }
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

    if (state.showSvgModal) {
        ModalBottomSheet(
            onDismissRequest = viewModel::closeSvgModal,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = p.surface,
            contentColor = p.inkPrimary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Vector SVG Source", style = MaterialTheme.typography.titleLarge, color = p.inkPrimary)
                        Text("${state.strokes.size} vector strokes · Illustrator ready", style = MaterialTheme.typography.bodySmall, color = p.inkMuted)
                    }
                    IconButton(onClick = viewModel::closeSvgModal) {
                        Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_close), tint = p.inkSecondary)
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(p.well)
                        .border(1.dp, p.bezel, RoundedCornerShape(14.dp))
                        .verticalScroll(rememberScrollState())
                        .padding(12.dp)
                ) {
                    Text(
                        text = state.exportedSvg,
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = p.inkSecondary
                    )
                }
                Button(
                    onClick = {
                        tick()
                        clipboardManager.setText(AnnotatedString(state.exportedSvg))
                        scope.launch { snackbarHostState.showSnackbar("Copied SVG vector code!") }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = p.coralAccent, contentColor = Color.White),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Copy SVG Vector Code")
                }
            }
        }
    }
}

@Composable
private fun AtelierHeader(state: AtelierUiState) {
    val p = PixelDeckTheme.palette
    val accent = remember(state.activeStyle.accentHex) { parseHexColor(state.activeStyle.accentHex) }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(accent))
                Text(
                    text = "MOTION ATELIER · ${state.activeStyle.label.uppercase()}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = accent
                )
            }
            Text(
                text = state.title,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                color = p.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = state.artistNote,
                style = MaterialTheme.typography.bodySmall,
                color = p.inkMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Surface(
            color = accent.copy(alpha = 0.14f),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
        ) {
            Text(
                text = "${state.strokes.size} PATHS",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = accent,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
private fun AtelierErrorBanner(errorMessage: String?, onDismiss: () -> Unit) {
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
                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_close), tint = MaterialTheme.colorScheme.onErrorContainer)
                }
            }
        }
    }
}

@Composable
private fun AtelierInteractiveCanvas(
    state: AtelierUiState,
    motionClock: Float,
    audioLow: Float,
    audioMid: Float,
    onCommitStroke: (List<VecPoint>) -> Unit
) {
    val p = PixelDeckTheme.palette
    val livePoints = remember { mutableStateListOf<VecPoint>() }
    val styleAccent = remember(state.activeStyle.accentHex) { parseHexColor(state.activeStyle.accentHex) }

    val pulseScale = when (state.motionMode) {
        AtelierMotionMode.BREATHE -> 1f + sin(motionClock * 2.2f) * 0.045f
        AtelierMotionMode.BEAT_PULSE -> 1f + audioLow * 0.10f
        else -> 1f
    }
    val vortexAngle = when (state.motionMode) {
        AtelierMotionMode.ORBIT -> sin(motionClock * 1.1f) * 8f
        AtelierMotionMode.BEAT_PULSE -> sin(motionClock * 2.4f) * (2f + audioMid * 8f)
        else -> 0f
    }
    val trim = if (state.motionMode == AtelierMotionMode.DRAW_ON) state.timelineProgress else 1f

    Surface(
        color = p.well,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(
            width = if (state.motionMode == AtelierMotionMode.BEAT_PULSE && audioLow > 0.25f) 2.dp else 1.2.dp,
            color = if (state.motionMode == AtelierMotionMode.BEAT_PULSE && audioLow > 0.25f) p.coralAccent else styleAccent.copy(alpha = 0.45f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(state.activeLayerIndex, state.activeBrush, state.isGenerating) {
                        if (state.isGenerating) return@pointerInput
                        detectDragGestures(
                            onDragStart = { offset ->
                                livePoints.clear()
                                val nx = (offset.x / size.width).coerceIn(0f, 1f)
                                val ny = (offset.y / size.height).coerceIn(0f, 1f)
                                livePoints.add(VecPoint(nx, ny))
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                val nx = (change.position.x / size.width).coerceIn(0f, 1f)
                                val ny = (change.position.y / size.height).coerceIn(0f, 1f)
                                livePoints.add(VecPoint(nx, ny))
                            },
                            onDragEnd = {
                                if (livePoints.isNotEmpty()) {
                                    onCommitStroke(livePoints.toList())
                                }
                                livePoints.clear()
                            },
                            onDragCancel = { livePoints.clear() }
                        )
                    }
                    .testTag("atelier_canvas")
            ) {
                val previewStrokes = if (livePoints.isNotEmpty()) {
                    state.strokes + AtelierStroke(
                        id = -1L,
                        layerIndex = state.activeLayerIndex,
                        brush = state.activeBrush,
                        colorHex = state.activeColorHex,
                        widthFrac = state.brushWidthFrac,
                        points = livePoints.toList()
                    )
                } else state.strokes

                AtelierRenderer.drawArtwork(
                    canvas = drawContext.canvas.nativeCanvas,
                    width = size.width,
                    height = size.height,
                    bgHex = state.bgHex,
                    strokes = previewStrokes,
                    layers = state.layers,
                    trimProgress = if (livePoints.isNotEmpty()) 1f else trim,
                    showVectorNodes = state.showVectorNodes,
                    pulseScale = pulseScale,
                    vortexAngleDeg = vortexAngle
                )
            }

            if (state.isGenerating) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF070A12).copy(alpha = 0.72f)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(24.dp)
                    ) {
                        CircularProgressIndicator(color = styleAccent)
                        Text("Painting in ${state.activeStyle.label} style...", style = MaterialTheme.typography.titleMedium, color = Color.White)
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(0.7f).clip(CircleShape),
                            color = styleAccent,
                            trackColor = Color.White.copy(alpha = 0.2f)
                        )
                        Text("${state.streamedChars} vector chars", style = MaterialTheme.typography.labelSmall, color = styleAccent)
                    }
                }
            }
        }
    }
}

@Composable
private fun AtelierBrushAndLayersCard(
    state: AtelierUiState,
    viewModel: AtelierViewModel,
    onHapticTick: () -> Unit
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
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.Brush, contentDescription = null, tint = p.coralAccent, modifier = Modifier.size(18.dp))
                    Text("BRUSHES, VECTOR & LAYERS", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = p.coralAccent)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { onHapticTick(); viewModel.undo() }, enabled = state.canUndo, modifier = Modifier.testTag("atelier_undo_button")) {
                        Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo stroke", tint = if (state.canUndo) p.inkPrimary else p.inkMuted, modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = { onHapticTick(); viewModel.redo() }, enabled = state.canRedo, modifier = Modifier.testTag("atelier_redo_button")) {
                        Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = "Redo stroke", tint = if (state.canRedo) p.inkPrimary else p.inkMuted, modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = { onHapticTick(); viewModel.clearAllCanvas() }, modifier = Modifier.testTag("atelier_clear_button")) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = "Clear canvas", tint = p.inkSecondary, modifier = Modifier.size(20.dp))
                    }
                }
            }

            // 6 Brush engines
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AtelierBrush.entries.forEach { brush ->
                    FilterChip(
                        selected = state.activeBrush == brush,
                        onClick = { onHapticTick(); viewModel.onBrushSelected(brush) },
                        label = { Text(brush.label, style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = p.well,
                            selectedContainerColor = p.coralAccent.copy(alpha = 0.22f),
                            selectedLabelColor = p.coralAccent,
                            labelColor = p.inkSecondary
                        ),
                        modifier = Modifier.testTag("atelier_brush_${brush.name}")
                    )
                }
            }

            // Style-matched color swatches + brush size
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                state.activeStyle.paletteHex.forEach { hex ->
                    val selected = state.activeColorHex.equals(hex, ignoreCase = true)
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .clickable { onHapticTick(); viewModel.onColorSelected(hex) }
                            .padding(3.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(if (selected) 32.dp else 26.dp)
                                .clip(CircleShape)
                                .background(parseHexColor(hex))
                                .border(if (selected) 2.5.dp else 1.dp, if (selected) Color.White else p.bezel, CircleShape)
                        )
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Size", style = MaterialTheme.typography.labelSmall, color = p.inkSecondary)
                Slider(
                    value = state.brushWidthFrac,
                    onValueChange = viewModel::onBrushWidthChange,
                    valueRange = 0.007f..0.05f,
                    colors = SliderDefaults.colors(thumbColor = p.coralAccent, activeTrackColor = p.coralAccent, inactiveTrackColor = p.surfaceHigh),
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = state.smartShapeSnap,
                    onClick = { onHapticTick(); viewModel.toggleSmartShapeSnap() },
                    leadingIcon = { Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(14.dp)) },
                    label = { Text("Snap", style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = p.well,
                        selectedContainerColor = p.beatsAccent.copy(alpha = 0.22f),
                        selectedLabelColor = p.beatsAccent,
                        selectedLeadingIconColor = p.beatsAccent,
                        labelColor = p.inkSecondary
                    ),
                    modifier = Modifier.testTag("atelier_smart_snap_chip")
                )
                FilterChip(
                    selected = state.showVectorNodes,
                    onClick = { onHapticTick(); viewModel.toggleVectorNodes() },
                    leadingIcon = { Icon(Icons.Rounded.Polyline, contentDescription = null, modifier = Modifier.size(14.dp)) },
                    label = { Text("Nodes", style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = p.well,
                        selectedContainerColor = p.voxelAccent.copy(alpha = 0.22f),
                        selectedLabelColor = p.voxelAccent,
                        selectedLeadingIconColor = p.voxelAccent,
                        labelColor = p.inkSecondary
                    ),
                    modifier = Modifier.testTag("atelier_vector_nodes_chip")
                )
            }

            // 3-Layer stack (Illustrator style)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Layers, contentDescription = null, tint = p.inkMuted, modifier = Modifier.size(16.dp))
                state.layers.forEach { layer ->
                    val active = state.activeLayerIndex == layer.index
                    Surface(
                        onClick = { onHapticTick(); viewModel.selectLayer(layer.index) },
                        color = if (active) p.coralAccent else p.well,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, if (active) p.coralAccent else p.bezel),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.padding(start = 8.dp, end = 2.dp)
                        ) {
                            Text(
                                text = layer.name.take(7),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (active) onAccent else p.inkPrimary,
                                maxLines = 1
                            )
                            IconButton(
                                onClick = { onHapticTick(); viewModel.toggleLayerVisibility(layer.index) }
                            ) {
                                Icon(
                                    if (layer.visible) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                                    contentDescription = "Toggle ${layer.name} visibility",
                                    tint = if (active) onAccent else p.inkMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AtelierMotionTimelineCard(
    state: AtelierUiState,
    isLoopPlaying: Boolean,
    onTogglePlay: () -> Unit,
    onSelectMode: (AtelierMotionMode) -> Unit,
    onScrub: (Float) -> Unit,
    onSpeedChange: (Float) -> Unit,
    onToggleBeatLoop: () -> Unit,
    onTriggerPad: (Int) -> Unit
) {
    val p = PixelDeckTheme.palette
    val onAccent = if (p.isDark) Color(0xFF070A0F) else Color.White

    Surface(
        color = p.surface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, if (state.isTimelinePlaying) p.beatsAccent.copy(alpha = 0.6f) else p.bezel),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.LinearScale, contentDescription = null, tint = p.beatsAccent, modifier = Modifier.size(18.dp))
                    Text("MOTION & TRIM PATHS TIMELINE", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = p.beatsAccent)
                }
                Text("${(state.timelineProgress * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = p.beatsAccent)
            }

            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AtelierMotionMode.entries.forEach { mode ->
                    FilterChip(
                        selected = state.motionMode == mode,
                        onClick = { onSelectMode(mode) },
                        label = { Text(mode.label, style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = p.well,
                            selectedContainerColor = p.beatsAccent.copy(alpha = 0.22f),
                            selectedLabelColor = p.beatsAccent,
                            labelColor = p.inkSecondary
                        ),
                        modifier = Modifier.testTag("atelier_motion_${mode.name}")
                    )
                }
            }

            // Keyframe scrubber row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onTogglePlay,
                    enabled = state.motionMode != AtelierMotionMode.STILL,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (state.isTimelinePlaying) p.beatsAccent else p.surfaceElevated,
                        contentColor = if (state.isTimelinePlaying) onAccent else p.inkPrimary
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("atelier_timeline_play_button")
                ) {
                    Icon(
                        if (state.isTimelinePlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                        contentDescription = if (state.isTimelinePlaying) "Pause timeline" else "Play timeline",
                        modifier = Modifier.size(18.dp)
                    )
                }
                Slider(
                    value = state.timelineProgress,
                    onValueChange = onScrub,
                    valueRange = 0f..1f,
                    colors = SliderDefaults.colors(thumbColor = p.beatsAccent, activeTrackColor = p.beatsAccent, inactiveTrackColor = p.surfaceHigh),
                    modifier = Modifier.weight(1f).testTag("atelier_timeline_scrubber")
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Speed", style = MaterialTheme.typography.labelSmall, color = p.inkMuted)
                Slider(
                    value = state.timelineSpeed,
                    onValueChange = onSpeedChange,
                    valueRange = 0.15f..1.4f,
                    colors = SliderDefaults.colors(thumbColor = p.beatsAccent, activeTrackColor = p.beatsAccent, inactiveTrackColor = p.surfaceHigh),
                    modifier = Modifier.weight(1f)
                )
            }

            AnimatedVisibility(visible = state.motionMode == AtelierMotionMode.BEAT_PULSE) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Button(
                        onClick = onToggleBeatLoop,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isLoopPlaying) p.coralAccent else p.surfaceElevated,
                            contentColor = if (isLoopPlaying) Color.White else p.inkPrimary
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.GraphicEq, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isLoopPlaying) "Stop" else "Beat")
                    }
                    listOf("Kick" to 0, "Snare" to 1, "Synth" to 4).forEach { (label, idx) ->
                        Surface(
                            onClick = { onTriggerPad(idx) },
                            color = p.well,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, p.bezel),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(label, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), color = p.inkPrimary)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AtelierPresetsRow(
    state: AtelierUiState,
    viewModel: AtelierViewModel,
    onHapticTick: () -> Unit
) {
    val p = PixelDeckTheme.palette
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("STARTER MASTERPIECES", style = MaterialTheme.typography.labelSmall, color = p.inkMuted)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AtelierBuiltIns.all.forEach { preset ->
                val selected = state.selectedPresetId == preset.id
                val accent = remember(preset.style.accentHex) { parseHexColor(preset.style.accentHex) }
                Surface(
                    onClick = { onHapticTick(); viewModel.loadPreset(preset) },
                    color = if (selected) accent.copy(alpha = 0.16f) else p.surface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(if (selected) 1.6.dp else 1.dp, if (selected) accent else p.bezel),
                    modifier = Modifier.width(150.dp).testTag("atelier_preset_${preset.id}")
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(preset.style.label.uppercase(), style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = accent)
                        Text(preset.title, style = MaterialTheme.typography.titleSmall, color = p.inkPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(preset.subtitle, style = MaterialTheme.typography.bodySmall, color = p.inkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun AtelierAiStudioCard(
    state: AtelierUiState,
    viewModel: AtelierViewModel,
    onHapticTick: () -> Unit
) {
    val p = PixelDeckTheme.palette
    val accent = remember(state.activeStyle.accentHex) { parseHexColor(state.activeStyle.accentHex) }
    val onAccent = if (p.isDark) Color(0xFF070A0F) else Color.White

    Surface(
        color = p.surface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, p.bezel),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("AI MASTER ART RECREATOR", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = accent)
                Text(state.activeStyle.artistRef, style = MaterialTheme.typography.labelSmall, color = p.inkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }

            // 8 Artist Movement Styles
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AtelierStyle.entries.forEach { style ->
                    val sAccent = remember(style.accentHex) { parseHexColor(style.accentHex) }
                    FilterChip(
                        selected = state.activeStyle == style,
                        onClick = { onHapticTick(); viewModel.onStyleSelected(style) },
                        label = { Text(style.label, style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = p.well,
                            selectedContainerColor = sAccent.copy(alpha = 0.22f),
                            selectedLabelColor = sAccent,
                            labelColor = p.inkSecondary
                        ),
                        modifier = Modifier.testTag("atelier_style_${style.name}")
                    )
                }
            }

            OutlinedTextField(
                value = state.promptInput,
                onValueChange = viewModel::onPromptChange,
                label = { Text("What should we paint?") },
                placeholder = { Text("e.g. Starry harbor with sailboats") },
                maxLines = 2,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accent,
                    unfocusedBorderColor = p.bezel,
                    focusedContainerColor = p.well,
                    unfocusedContainerColor = p.well,
                    focusedTextColor = p.inkPrimary,
                    unfocusedTextColor = p.inkPrimary
                ),
                modifier = Modifier.fillMaxWidth().testTag("atelier_prompt_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ATELIER_SAMPLE_PROMPTS.forEach { sample ->
                    FilterChip(
                        selected = state.promptInput == sample,
                        onClick = { onHapticTick(); viewModel.onPromptChange(sample) },
                        label = { Text(sample.take(26) + if (sample.length > 26) "…" else "", style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = p.surfaceElevated,
                            selectedContainerColor = accent.copy(alpha = 0.2f),
                            selectedLabelColor = accent,
                            labelColor = p.inkSecondary
                        )
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Guide AI with My Sketch", style = MaterialTheme.typography.titleSmall, color = p.inkPrimary)
                    Text("Keep your canvas layout & re-paint in ${state.activeStyle.label} style", style = MaterialTheme.typography.bodySmall, color = p.inkMuted)
                }
                Switch(
                    checked = state.useSketchAsReference,
                    onCheckedChange = { onHapticTick(); viewModel.toggleUseSketchAsRef() },
                    colors = SwitchDefaults.colors(checkedThumbColor = onAccent, checkedTrackColor = accent)
                )
            }

            Button(
                onClick = { onHapticTick(); viewModel.generateMasterpiece() },
                enabled = !state.isGenerating,
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = onAccent),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("atelier_generate_button")
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (state.useSketchAsReference && state.strokes.isNotEmpty()) "Transform Sketch (${state.activeStyle.label})" else "Paint in ${state.activeStyle.label} Style")
            }
        }
    }
}

@Composable
private fun AtelierExportCard(
    state: AtelierUiState,
    onSaveToVault: () -> Unit,
    onExportPng: () -> Unit,
    onExportSvg: () -> Unit,
    onExportMp4: () -> Unit,
    onInspectSvg: () -> Unit,
    onSendToVoxel: (() -> Unit)?
) {
    val p = PixelDeckTheme.palette
    val onAccent = if (p.isDark) Color(0xFF070A0F) else Color.White

    Surface(
        color = p.surface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, p.bezel),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("SAVE, VIDEO & VECTOR EXPORT", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = p.coralAccent)
            Button(
                onClick = onSaveToVault,
                colors = ButtonDefaults.buttonColors(containerColor = p.beatsAccent, contentColor = onAccent),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("atelier_save_vault_button")
            ) {
                Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Save Artwork & Layers to Vault")
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onExportPng,
                    enabled = !state.isExporting,
                    colors = ButtonDefaults.buttonColors(containerColor = p.coralAccent, contentColor = onAccent),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("atelier_export_png_button")
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Save PNG")
                }
                OutlinedButton(
                    onClick = onExportSvg,
                    enabled = !state.isExporting,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, p.bezel),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("atelier_export_svg_button")
                ) {
                    Icon(Icons.Rounded.Code, contentDescription = null, tint = p.inkPrimary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Save .SVG", color = p.inkPrimary)
                }
            }
            OutlinedButton(
                onClick = onExportMp4,
                enabled = !state.isRecordingVideo && state.strokes.isNotEmpty(),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, p.mosaicAccent.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("atelier_export_mp4_button")
            ) {
                if (state.isRecordingVideo) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = p.mosaicAccent)
                    Spacer(Modifier.width(8.dp))
                    Text("Recording MP4 (${(state.videoProgress * 100).toInt()}%)…", color = p.mosaicAccent)
                } else {
                    Icon(Icons.Rounded.Videocam, contentDescription = null, tint = p.mosaicAccent, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Export Looping MP4 (${state.motionMode.label})", color = p.mosaicAccent)
                }
            }
            if (state.isRecordingVideo) {
                LinearProgressIndicator(
                    progress = { state.videoProgress },
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)),
                    color = p.mosaicAccent,
                    trackColor = p.surfaceHigh
                )
            }
            OutlinedButton(
                onClick = onInspectSvg,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, p.bezel),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("atelier_inspect_svg_button")
            ) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = p.inkSecondary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Inspect / Copy Illustrator SVG", color = p.inkPrimary)
            }
            if (onSendToVoxel != null) {
                OutlinedButton(
                    onClick = onSendToVoxel,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, p.voxelAccent.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("atelier_send_to_voxel_button")
                ) {
                    Icon(Icons.Rounded.ViewInAr, contentDescription = null, tint = p.voxelAccent, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Sculpt Painting in 3D Voxel Studio", color = p.voxelAccent)
                }
            }
        }
    }
}
