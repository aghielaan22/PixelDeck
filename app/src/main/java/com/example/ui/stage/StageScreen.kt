package com.example.ui.stage

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesomeMosaic
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.audio.PadTelemetry
import com.example.data.model.AtelierMotionMode
import com.example.data.model.SynthKit
import com.example.ui.atelier.AtelierRenderer
import com.example.ui.atelier.AtelierUiState
import com.example.ui.mosaic.MosaicUiState
import com.example.ui.mosaic.StampCanvasRenderer
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalHapticsEnabled
import com.example.ui.theme.PixelDeckTheme
import com.example.ui.voxel.VoxelCanvasRenderer
import com.example.ui.voxel.VoxelUiState
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

private enum class StageScene(val label: String) {
    QUAD("Quad"),
    MOSAIC("Mosaic"),
    VOXEL("Voxel"),
    ATELIER("Atelier")
}

/**
 * Fullscreen Live Stage performance deck combining:
 * - Real-time Arcade Beats audio driving Mosaic, Voxel & Atelier visualizers
 * - Interactive XY Synth FX filter & drive performance pad
 * - 8 illuminated live trigger pads with reactive meters
 */
@Composable
fun StageScreen(
    kit: SynthKit,
    telemetry: PadTelemetry,
    mosaicState: MosaicUiState,
    voxelState: VoxelUiState,
    atelierState: AtelierUiState,
    onToggleLoop: () -> Unit,
    onToggleRecord: () -> Unit,
    onTriggerPad: (Int) -> Unit,
    onSetXyFx: (cutoff: Float, drive: Float, active: Boolean) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val p = PixelDeckTheme.palette
    val haptic = LocalHapticFeedback.current
    val hapticsOn = LocalHapticsEnabled.current

    fun tick() {
        if (hapticsOn) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    var activeScene by remember { mutableStateOf(StageScene.QUAD) }
    var stageClock by remember { mutableFloatStateOf(0f) }
    var fxX by remember { mutableFloatStateOf(0.85f) }
    var fxY by remember { mutableFloatStateOf(0.20f) }
    var fxEngaged by remember { mutableStateOf(false) }
    var fxHold by remember { mutableStateOf(false) }

    // Always clean up live FX when leaving Live Stage
    DisposableEffect(Unit) {
        onDispose { onSetXyFx(1f, 0f, false) }
    }

    BackHandler {
        onSetXyFx(1f, 0f, false)
        onBack()
    }

    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                if (last != 0L) {
                    val dt = ((now - last) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    stageClock += dt
                }
                last = now
            }
        }
    }

    val low = telemetry.levels.take(2).maxOrNull() ?: 0f
    val mid = telemetry.levels.slice(2..4).maxOrNull() ?: 0f
    val high = telemetry.levels.drop(5).maxOrNull() ?: 0f
    val totalEnergy = ((low + mid + high) / 2.2f).coerceIn(0f, 1f)

    val stageBg = Color(0xFF07090F)
    val panelBg = Color(0xFF101521)
    val borderCol = Color(0xFF232C40)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(stageBg)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Top transport & status header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = {
                    tick()
                    onSetXyFx(1f, 0f, false)
                    onBack()
                },
                modifier = Modifier.testTag("stage_back_button")
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back),
                    tint = Color.White
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(if (telemetry.isLoopPlaying) p.beatsAccent else Color(0xFF566078))
                    )
                    Text(
                        text = "LIVE STAGE",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                }
                Text(
                    text = "${kit.name} · ${kit.bpm} BPM · ${if (telemetry.currentStep >= 0) String.format("%02d", telemetry.currentStep + 1) else "--"}/16",
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF94A3B8),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Record toggle
            Surface(
                onClick = { tick(); onToggleRecord() },
                color = if (telemetry.isRecording) p.coralAccent else panelBg,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, if (telemetry.isRecording) p.coralAccent else borderCol),
                modifier = Modifier.heightIn(min = 48.dp).testTag("stage_record_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        Icons.Rounded.FiberManualRecord,
                        contentDescription = stringResource(R.string.cd_record),
                        tint = if (telemetry.isRecording) Color.White else p.coralAccent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (telemetry.isRecording) "${telemetry.recordedSeconds.toInt()}s" else "REC",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                }
            }

            // Play/Stop loop
            Surface(
                onClick = { tick(); onToggleLoop() },
                color = if (telemetry.isLoopPlaying) p.beatsAccent else panelBg,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, if (telemetry.isLoopPlaying) p.beatsAccent else borderCol),
                modifier = Modifier.heightIn(min = 48.dp).testTag("stage_play_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        if (telemetry.isLoopPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(R.string.cd_play_loop),
                        tint = if (telemetry.isLoopPlaying) Color(0xFF070A0F) else p.beatsAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (telemetry.isLoopPlaying) "STOP" else "PLAY",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (telemetry.isLoopPlaying) Color(0xFF070A0F) else Color.White
                    )
                }
            }
        }

        // Scene switcher chips
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            StageScene.entries.forEach { scene ->
                val selected = activeScene == scene
                val accent = when (scene) {
                    StageScene.QUAD -> p.beatsAccent
                    StageScene.MOSAIC -> p.mosaicAccent
                    StageScene.VOXEL -> p.voxelAccent
                    StageScene.ATELIER -> p.coralAccent
                }
                val icon = when (scene) {
                    StageScene.QUAD -> Icons.Rounded.GridView
                    StageScene.MOSAIC -> Icons.Rounded.AutoAwesomeMosaic
                    StageScene.VOXEL -> Icons.Rounded.ViewInAr
                    StageScene.ATELIER -> Icons.Rounded.Brush
                }
                FilterChip(
                    selected = selected,
                    onClick = { tick(); activeScene = scene },
                    leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(15.dp)) },
                    label = { Text(scene.label, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = panelBg,
                        selectedContainerColor = accent.copy(alpha = 0.24f),
                        selectedLabelColor = accent,
                        selectedLeadingIconColor = accent,
                        labelColor = Color(0xFFB4C0D4),
                        iconColor = Color(0xFF7D8AA3)
                    ),
                    modifier = Modifier.weight(1f).testTag("stage_scene_${scene.name}")
                )
            }
        }

        // Main live visualizer viewport
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(20.dp))
                .background(panelBg)
        ) {
            when (activeScene) {
                StageScene.QUAD -> {
                    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box(modifier = Modifier.weight(1f).fillMaxSize().clip(RoundedCornerShape(14.dp))) {
                                StageMosaicCanvas(mosaicState, stageClock, totalEnergy)
                                SceneBadge("MOSAIC", p.mosaicAccent, Modifier.align(Alignment.TopStart).padding(6.dp))
                            }
                            Box(modifier = Modifier.weight(1f).fillMaxSize().clip(RoundedCornerShape(14.dp))) {
                                StageVoxelCanvas(voxelState, stageClock, low, mid)
                                SceneBadge("VOXEL 3D", p.voxelAccent, Modifier.align(Alignment.TopStart).padding(6.dp))
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box(modifier = Modifier.weight(1f).fillMaxSize().clip(RoundedCornerShape(14.dp))) {
                                StageAtelierCanvas(atelierState, stageClock, low, mid)
                                SceneBadge("ATELIER", p.coralAccent, Modifier.align(Alignment.TopStart).padding(6.dp))
                            }
                            Box(modifier = Modifier.weight(1f).fillMaxSize().clip(RoundedCornerShape(14.dp))) {
                                StageSpectrumScope(telemetry, p.beatsAccent, p.coralAccent, p.voxelAccent, p.mosaicAccent)
                                SceneBadge("SPECTRUM", p.beatsAccent, Modifier.align(Alignment.TopStart).padding(6.dp))
                            }
                        }
                    }
                }
                StageScene.MOSAIC -> StageMosaicCanvas(mosaicState, stageClock, totalEnergy)
                StageScene.VOXEL -> StageVoxelCanvas(voxelState, stageClock, low, mid)
                StageScene.ATELIER -> StageAtelierCanvas(atelierState, stageClock, low, mid)
            }
        }

        // XY Synth FX Filter + Grit Pad
        Surface(
            color = panelBg,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, if (fxEngaged || fxHold) p.beatsAccent.copy(alpha = 0.7f) else borderCol),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "XY SYNTH FX · CUTOFF ${(fxX * 100).toInt()}% · DRIVE ${(fxY * 100).toInt()}%",
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (fxEngaged || fxHold) p.beatsAccent else Color(0xFF94A3B8),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        onClick = {
                            tick()
                            val next = !fxHold
                            fxHold = next
                            onSetXyFx(fxX, fxY, next || fxEngaged)
                        },
                        color = if (fxHold) p.beatsAccent else Color(0xFF1A2233),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.heightIn(min = 32.dp).testTag("stage_fx_hold_chip")
                    ) {
                        Text(
                            text = if (fxHold) "HOLD ON" else "HOLD FX",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (fxHold) Color(0xFF070A0F) else Color(0xFFB4C0D4),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(104.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF090D16), Color(0xFF131B2E))
                            )
                        )
                        .pointerInput(fxHold) {
                            detectTapGestures { offset ->
                                fxX = (offset.x / size.width).coerceIn(0.06f, 1f)
                                fxY = (1f - offset.y / size.height).coerceIn(0f, 1f)
                                fxEngaged = true
                                onSetXyFx(fxX, fxY, true)
                                if (!fxHold) {
                                    // Tap applies momentary nudge until released or next drag
                                    fxEngaged = false
                                    onSetXyFx(1f, 0f, false)
                                }
                            }
                        }
                        .pointerInput(fxHold) {
                            detectDragGestures(
                                onDragStart = { offset ->
                                    fxX = (offset.x / size.width).coerceIn(0.06f, 1f)
                                    fxY = (1f - offset.y / size.height).coerceIn(0f, 1f)
                                    fxEngaged = true
                                    onSetXyFx(fxX, fxY, true)
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    fxX = (change.position.x / size.width).coerceIn(0.06f, 1f)
                                    fxY = (1f - change.position.y / size.height).coerceIn(0f, 1f)
                                    onSetXyFx(fxX, fxY, true)
                                },
                                onDragEnd = {
                                    fxEngaged = false
                                    if (!fxHold) onSetXyFx(1f, 0f, false)
                                },
                                onDragCancel = {
                                    fxEngaged = false
                                    if (!fxHold) onSetXyFx(1f, 0f, false)
                                }
                            )
                        }
                        .testTag("stage_xy_pad")
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val gridCol = Color.White.copy(alpha = 0.08f)
                        for (i in 1..3) {
                            drawLine(gridCol, Offset(size.width * i / 4f, 0f), Offset(size.width * i / 4f, size.height), 1f)
                            drawLine(gridCol, Offset(0f, size.height * i / 4f), Offset(size.width, size.height * i / 4f), 1f)
                        }
                        val rx = fxX * size.width
                        val ry = (1f - fxY) * size.height
                        val activeCol = if (fxEngaged || fxHold) p.beatsAccent else p.coralAccent
                        drawLine(activeCol.copy(alpha = 0.45f), Offset(rx, 0f), Offset(rx, size.height), 1.5f)
                        drawLine(activeCol.copy(alpha = 0.45f), Offset(0f, ry), Offset(size.width, ry), 1.5f)
                        drawCircle(activeCol.copy(alpha = 0.25f), radius = 26f + totalEnergy * 16f, center = Offset(rx, ry))
                        drawCircle(activeCol, radius = 10f, center = Offset(rx, ry))
                        drawCircle(Color.White, radius = 4f, center = Offset(rx, ry))
                    }
                    Text(
                        "DRIVE ↑",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.4f),
                        modifier = Modifier.align(Alignment.TopStart).padding(8.dp)
                    )
                    Text(
                        "FILTER →",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.4f),
                        modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp)
                    )
                }
            }
        }

        // 2x4 Live illuminated Beat Pads
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            for (row in 0 until 2) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (col in 0 until 4) {
                        val idx = row * 4 + col
                        val pad = kit.pads.getOrNull(idx)
                        val level = telemetry.levels.getOrElse(idx) { 0f }
                        val padAccent = when (idx % 4) {
                            0 -> p.beatsAccent
                            1 -> p.coralAccent
                            2 -> p.mosaicAccent
                            else -> p.voxelAccent
                        }
                        val bg by animateColorAsState(
                            targetValue = if (level > 0.25f) padAccent.copy(alpha = 0.35f) else panelBg,
                            label = "stage_pad_$idx"
                        )
                        Surface(
                            color = bg,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(if (level > 0.2f) 1.5.dp else 1.dp, if (level > 0.2f) padAccent else borderCol),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 52.dp)
                                .clickable {
                                    tick()
                                    onTriggerPad(idx)
                                }
                                .testTag("stage_pad_$idx")
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = pad?.label ?: "P${idx + 1}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (level > 0.25f) Color.White else Color(0xFFCBD5E1),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(4.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.08f))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(level.coerceIn(0.04f, 1f))
                                            .height(4.dp)
                                            .clip(CircleShape)
                                            .background(padAccent)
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
private fun SceneBadge(text: String, accent: Color, modifier: Modifier = Modifier) {
    Surface(
        color = Color(0xFF070A12).copy(alpha = 0.72f),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.5f)),
        modifier = modifier
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = accent,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun StageMosaicCanvas(
    state: MosaicUiState,
    clock: Float,
    beatEnergy: Float
) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        StampCanvasRenderer.drawKineticFrame(
            canvas = drawContext.canvas.nativeCanvas,
            width = size.width.toInt().coerceAtLeast(1),
            height = size.height.toInt().coerceAtLeast(1),
            tiles = state.tiles,
            rows = state.rows,
            cols = state.cols,
            perforated = state.perforatedBorders,
            paletteId = state.paletteId,
            customPalette = state.customPalette,
            postmarkStyle = state.postmarkStyle,
            paperGrain = state.paperGrain,
            motionStyle = state.motionStyle,
            phase = clock * 1.4f,
            beatEnergy = beatEnergy
        )
    }
}

@Composable
private fun StageVoxelCanvas(
    state: VoxelUiState,
    clock: Float,
    low: Float,
    mid: Float
) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        VoxelCanvasRenderer.drawFrame(
            canvas = drawContext.canvas.nativeCanvas,
            width = size.width.toInt().coerceAtLeast(1),
            height = size.height.toInt().coerceAtLeast(1),
            boxes = state.boxes,
            mood = state.lightingMood,
            yaw = 0.68f + clock * (0.55f + mid * 0.8f),
            pitch = 0.44f + sin(clock * 0.6f) * 0.1f,
            explodeAmount = (state.explodeAmount + mid * 0.35f).coerceIn(0f, 1f),
            showWireframe = state.showWireframe,
            zoom = 1f,
            pulseScale = 1f + low * 0.14f
        )
    }
}

@Composable
private fun StageAtelierCanvas(
    state: AtelierUiState,
    clock: Float,
    low: Float,
    mid: Float
) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val trim = if (state.motionMode == AtelierMotionMode.DRAW_ON) {
            ((clock * 0.35f) % 1.2f).coerceIn(0f, 1f)
        } else 1f
        val pulse = 1f + low * 0.08f + abs(sin(clock * 1.6f)) * 0.03f
        val angle = if (state.motionMode == AtelierMotionMode.ORBIT) (clock * 32f) % 360f else sin(clock * 0.7f) * 5f + mid * 8f
        AtelierRenderer.drawArtwork(
            canvas = drawContext.canvas.nativeCanvas,
            width = size.width,
            height = size.height,
            bgHex = state.bgHex,
            strokes = state.strokes,
            layers = state.layers,
            trimProgress = trim,
            showVectorNodes = false,
            pulseScale = pulse,
            vortexAngleDeg = angle
        )
    }
}

@Composable
private fun StageSpectrumScope(
    telemetry: PadTelemetry,
    c0: Color,
    c1: Color,
    c2: Color,
    c3: Color
) {
    val palette = listOf(c0, c1, c2, c3)
    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0B0F1A))
    ) {
        val pad = size.width * 0.08f
        val gap = size.width * 0.025f
        val barW = (size.width - pad * 2f - gap * 7f) / 8f
        val maxH = size.height * 0.72f
        val baseY = size.height * 0.88f
        for (i in 0 until 8) {
            val lvl = telemetry.levels.getOrElse(i) { 0f }.coerceIn(0.06f, 1f)
            val bh = lvl * maxH
            val col = palette[i % palette.size]
            val segs = 10
            val segH = (maxH - (segs - 1) * 4f) / segs
            val activeSegs = (lvl * segs).toInt().coerceAtLeast(1)
            for (s in 0 until segs) {
                val y = baseY - (s + 1) * (segH + 4f) + 4f
                val alpha = if (s < activeSegs) 0.92f else 0.12f
                drawRoundRect(
                    color = col.copy(alpha = alpha),
                    topLeft = Offset(pad + i * (barW + gap), y),
                    size = Size(barW, segH),
                    cornerRadius = CornerRadius(4f, 4f)
                )
            }
        }
        // Subtle outer glow frame
        drawRect(
            color = c0.copy(alpha = 0.14f),
            style = Stroke(width = 2f)
        )
    }
}
