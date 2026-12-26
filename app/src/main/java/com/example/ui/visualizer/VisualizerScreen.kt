package com.example.ui.visualizer

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.audio.PadTelemetry
import com.example.data.model.parseHexColor
import com.example.ui.theme.GlassCard
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LiquidGlassBackdrop
import com.example.ui.theme.LocalHapticsEnabled
import com.example.ui.theme.PixelDeckTheme

@Composable
fun VisualizerScreen(
    viewModel: VisualizerViewModel,
    telemetry: PadTelemetry,
    beatBpm: Int,
    onToggleBeatLoop: () -> Unit,
    onTriggerBeatPad: (Int) -> Unit,
    exportFps: Int = 24,
    onBuildAudioPcm: ((Float) -> ShortArray?)? = null,
    onSendToReelCut: (Bitmap, String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler {
        viewModel.stopMicReactivity()
        onBack()
    }
    DisposableEffect(Unit) {
        onDispose { viewModel.stopMicReactivity() }
    }

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val p = PixelDeckTheme.palette
    val onAccent = if (p.isDark) Color(0xFF070A0F) else Color.White
    val haptic = LocalHapticFeedback.current
    val hapticsOn = LocalHapticsEnabled.current
    val snackbarHostState = remember { SnackbarHostState() }

    fun tick() {
        if (hapticsOn) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) viewModel.startMicReactivity()
    }

    var phase by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(state.speed) {
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val dt = ((now - last) / 1_000_000_000f).coerceIn(0f, 0.05f)
            last = now
            phase += dt * state.speed * 1.4f
        }
    }

    LaunchedEffect(state.statusMessage) {
        state.statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.consumeMessage()
        }
    }

    val primaryAccent = parseHexColor(state.primaryHex)

    Box(modifier = modifier.fillMaxSize()) {
        LiquidGlassBackdrop()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = {
                        tick()
                        viewModel.stopMicReactivity()
                        onBack()
                    },
                    modifier = Modifier.testTag("visualizer_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back), tint = p.inkPrimary)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("VJ Visualizer", style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), color = p.inkPrimary)
                    Text("${state.mode.label} · ${state.mode.subtitle}", style = MaterialTheme.typography.labelSmall, color = p.inkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                IconButton(
                    onClick = {
                        tick()
                        if (state.micReactive) {
                            viewModel.stopMicReactivity()
                        } else {
                            val hasPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                            if (hasPerm) viewModel.startMicReactivity()
                            else micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                    modifier = Modifier.testTag("visualizer_mic_toggle")
                ) {
                    Icon(
                        if (state.micReactive) Icons.Rounded.Mic else Icons.Rounded.MicOff,
                        contentDescription = if (state.micReactive) "Disable mic reactivity" else "Enable mic reactivity",
                        tint = if (state.micReactive) p.coralAccent else p.inkSecondary
                    )
                }
            }

            state.errorMessage?.let { err ->
                Surface(
                    color = p.error.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, p.error.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth().clickable { viewModel.dismissError() }
                ) {
                    Text(err, style = MaterialTheme.typography.bodySmall, color = p.error, modifier = Modifier.padding(12.dp))
                }
            }

            // Live 1:1 Visualizer Canvas
            GlassCard(accent = primaryAccent, shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(22.dp))
                ) {
                    VisualizerRenderer.drawFrame(
                        canvas = drawContext.canvas.nativeCanvas,
                        width = size.width.toInt(),
                        height = size.height.toInt(),
                        mode = state.mode,
                        primaryHex = state.primaryHex,
                        secondaryHex = state.secondaryHex,
                        phase = phase,
                        intensity = state.intensity,
                        levels = telemetry.levels,
                        micLevel = state.micLevel,
                        showHud = state.showHudOverlay,
                        bpmLabel = "$beatBpm BPM"
                    )
                }
            }

            // 5 Visualizer Modes
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                VisualizerMode.entries.forEach { mode ->
                    val selected = state.mode == mode
                    FilterChip(
                        selected = selected,
                        onClick = { tick(); viewModel.selectMode(mode) },
                        label = { Text(mode.label, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = primaryAccent,
                            selectedLabelColor = onAccent,
                            containerColor = p.surface,
                            labelColor = p.inkSecondary
                        ),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("visualizer_mode_${mode.name.lowercase()}")
                    )
                }
            }

            // Mini Beat Bar for live triggering
            GlassCard(accent = p.beatsAccent, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { tick(); onToggleBeatLoop() },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (telemetry.isLoopPlaying) p.coralAccent else p.beatsAccent,
                            contentColor = if (telemetry.isLoopPlaying) Color.White else onAccent
                        ),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(if (telemetry.isLoopPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (telemetry.isLoopPlaying) "Stop" else "Beat", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                    }
                    Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (i in 0..3) {
                            val hit = (telemetry.levels.getOrNull(i) ?: 0f) > 0.25f
                            Surface(
                                onClick = { tick(); onTriggerBeatPad(i) },
                                color = if (hit) primaryAccent else p.well,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, if (hit) primaryAccent else p.bezel),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "P${i + 1}",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (hit) onAccent else p.inkSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Palette & Dynamics Card
            GlassCard(accent = primaryAccent, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("COLOR & DYNAMICS", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = primaryAccent)
                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Primary", style = MaterialTheme.typography.labelSmall, color = p.inkSecondary, modifier = Modifier.width(68.dp))
                        VISUALIZER_SWATCHES.forEach { hex ->
                            val selected = state.primaryHex.equals(hex, ignoreCase = true)
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable { tick(); viewModel.setPrimaryHex(hex) },
                                contentAlignment = Alignment.Center
                            ) {
                                Surface(
                                    color = parseHexColor(hex),
                                    shape = CircleShape,
                                    border = BorderStroke(if (selected) 3.dp else 1.dp, if (selected) p.inkPrimary else Color.Transparent),
                                    modifier = Modifier.size(30.dp)
                                ) {}
                            }
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Secondary", style = MaterialTheme.typography.labelSmall, color = p.inkSecondary, modifier = Modifier.width(68.dp))
                        VISUALIZER_SWATCHES.forEach { hex ->
                            val selected = state.secondaryHex.equals(hex, ignoreCase = true)
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable { tick(); viewModel.setSecondaryHex(hex) },
                                contentAlignment = Alignment.Center
                            ) {
                                Surface(
                                    color = parseHexColor(hex),
                                    shape = CircleShape,
                                    border = BorderStroke(if (selected) 3.dp else 1.dp, if (selected) p.inkPrimary else Color.Transparent),
                                    modifier = Modifier.size(30.dp)
                                ) {}
                            }
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Reactivity", style = MaterialTheme.typography.labelSmall, color = p.inkSecondary)
                        Text("${(state.intensity * 100).toInt()}%", fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelSmall, color = primaryAccent)
                    }
                    Slider(
                        value = state.intensity,
                        onValueChange = viewModel::setIntensity,
                        valueRange = 0.25f..1.3f,
                        colors = SliderDefaults.colors(thumbColor = primaryAccent, activeTrackColor = primaryAccent)
                    )

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Motion Speed", style = MaterialTheme.typography.labelSmall, color = p.inkSecondary)
                        Text(String.format("%.1fx", state.speed), fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelSmall, color = primaryAccent)
                    }
                    Slider(
                        value = state.speed,
                        onValueChange = viewModel::setSpeed,
                        valueRange = 0.4f..2.2f,
                        colors = SliderDefaults.colors(thumbColor = primaryAccent, activeTrackColor = primaryAccent)
                    )

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Show VJ HUD & BPM Overlay", style = MaterialTheme.typography.bodySmall, color = p.inkPrimary)
                        Switch(
                            checked = state.showHudOverlay,
                            onCheckedChange = { viewModel.toggleHudOverlay() },
                            colors = SwitchDefaults.colors(checkedTrackColor = primaryAccent)
                        )
                    }
                }
            }

            // Export & Bridge Actions
            if (state.isExporting) {
                LinearProgressIndicator(
                    progress = { state.exportProgress },
                    color = primaryAccent,
                    trackColor = p.well,
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = {
                        tick()
                        viewModel.exportMp4(
                            context = context,
                            bpm = beatBpm,
                            fps = exportFps,
                            audioPcm = onBuildAudioPcm?.invoke(4f)
                        )
                    },
                    enabled = !state.isExporting,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = primaryAccent, contentColor = onAccent),
                    modifier = Modifier.weight(1f).heightIn(min = 50.dp).testTag("visualizer_export_mp4")
                ) {
                    Icon(Icons.Rounded.MovieCreation, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (state.isExporting) "${(state.exportProgress * 100).toInt()}%" else "Export MP4")
                }
                OutlinedButton(
                    onClick = {
                        tick()
                        val bmp = VisualizerRenderer.renderFrameBitmap(640, state, phase, telemetry.levels, "$beatBpm BPM")
                        onSendToReelCut(bmp, "VJ ${state.mode.label}")
                    },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, p.voxelAccent.copy(alpha = 0.7f)),
                    modifier = Modifier.weight(1f).heightIn(min = 50.dp).testTag("visualizer_send_reelcut")
                ) {
                    Icon(Icons.Rounded.VideoLibrary, null, tint = p.voxelAccent, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("To Reel Cut", color = p.voxelAccent)
                }
            }

            Spacer(Modifier.height(16.dp))
        }
        SnackbarHost(hostState = snackbarHostState, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp))
    }
}
