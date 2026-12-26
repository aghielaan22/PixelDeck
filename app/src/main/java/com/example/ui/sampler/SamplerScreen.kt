package com.example.ui.sampler

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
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
import com.example.data.model.SynthKit
import com.example.ui.theme.GlassCard
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LiquidGlassBackdrop
import com.example.ui.theme.LocalHapticsEnabled
import com.example.ui.theme.PixelDeckTheme

@Composable
fun SamplerScreen(
    viewModel: SamplerViewModel,
    activeKit: SynthKit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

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
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) viewModel.startMicRecording()
        else viewModel.loadFromActiveKit(activeKit)
    }

    // Seed with active Beat Kit phrase so user can chop immediately
    LaunchedEffect(Unit) {
        if (state.durationSec <= 0f) {
            viewModel.loadFromActiveKit(activeKit)
        }
    }

    LaunchedEffect(state.statusMessage) {
        state.statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.consumeMessage()
        }
    }

    val selectedSlice = state.slices.getOrNull(state.selectedSliceIndex)

    Box(modifier = modifier.fillMaxSize()) {
        LiquidGlassBackdrop()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(onClick = { tick(); onBack() }, modifier = Modifier.testTag("sampler_back_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back), tint = p.inkPrimary)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Mic Sampler", style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), color = p.inkPrimary)
                    Text("${state.sourceLabel} · ${String.format("%.2fs", state.durationSec)}", style = MaterialTheme.typography.labelSmall, color = p.inkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            // Record / Load Kit Row
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = {
                        tick()
                        if (state.isRecording) {
                            viewModel.stopMicRecording()
                        } else {
                            val hasPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                            if (hasPerm) viewModel.startMicRecording()
                            else micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (state.isRecording) p.error else p.coralAccent,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 50.dp).testTag("sampler_record_button")
                ) {
                    Icon(if (state.isRecording) Icons.Rounded.Stop else Icons.Rounded.Mic, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (state.isRecording) "Stop Mic" else "Record Mic")
                }
                OutlinedButton(
                    onClick = { tick(); viewModel.loadFromActiveKit(activeKit) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 50.dp).testTag("sampler_load_kit")
                ) {
                    Icon(Icons.Rounded.GraphicEq, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Chop Kit")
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

            // Waveform & Auto-Slice Markers Card
            GlassCard(accent = p.beatsAccent, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("WAVEFORM & AUTO-SLICES", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = p.beatsAccent)
                        Text("Sensitivity ${(state.sensitivity * 100).toInt()}%", fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelSmall, color = p.inkMuted)
                    }
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(104.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(p.well)
                    ) {
                        val cy = size.height / 2f
                        val bars = state.waveformBars
                        val step = size.width / bars.size.coerceAtLeast(1)
                        val sel = selectedSlice
                        if (sel != null) {
                            drawRect(
                                color = p.beatsAccent.copy(alpha = 0.14f),
                                topLeft = Offset(sel.startFrac * size.width, 0f),
                                size = androidx.compose.ui.geometry.Size((sel.endFrac - sel.startFrac) * size.width, size.height)
                            )
                        }
                        bars.forEachIndexed { i, amp ->
                            val x = i * step + step / 2f
                            val halfH = amp * cy * 0.85f
                            val frac = i.toFloat() / bars.size
                            val insideSel = sel != null && frac >= sel.startFrac && frac <= sel.endFrac
                            drawLine(
                                color = if (insideSel) p.beatsAccent else p.inkMuted.copy(alpha = 0.7f),
                                start = Offset(x, cy - halfH),
                                end = Offset(x, cy + halfH),
                                strokeWidth = maxOf(2f, step * 0.55f)
                            )
                        }
                        state.slices.forEach { s ->
                            val sx = s.startFrac * size.width
                            drawLine(p.coralAccent.copy(alpha = 0.85f), Offset(sx, 0f), Offset(sx, size.height), strokeWidth = 2f)
                        }
                    }
                    Slider(
                        value = state.sensitivity,
                        onValueChange = viewModel::updateSensitivity,
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(thumbColor = p.beatsAccent, activeTrackColor = p.beatsAccent)
                    )
                }
            }

            // 8 Playable Chop Pads
            GlassCard(accent = p.coralAccent, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("8 CHOP PADS", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = p.coralAccent)
                    for (row in 0..1) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            for (col in 0..3) {
                                val idx = row * 4 + col
                                val slice = state.slices[idx]
                                val selected = idx == state.selectedSliceIndex
                                val hit = idx == state.activePlayingSlice
                                Surface(
                                    onClick = { tick(); viewModel.triggerSlice(idx) },
                                    color = when {
                                        hit -> p.beatsAccent
                                        selected -> p.coralAccent.copy(alpha = 0.24f)
                                        else -> p.well
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) p.coralAccent else p.bezel),
                                    modifier = Modifier.weight(1f).heightIn(min = 58.dp).testTag("sampler_pad_$idx")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Text(
                                            text = "S${idx + 1}",
                                            fontFamily = JetBrainsMonoFontFamily,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = if (hit) onAccent else p.inkPrimary
                                        )
                                        Text(
                                            text = "${String.format("%.1fx", slice.pitch)}${if (slice.reverse) " R" else ""}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (hit) onAccent else p.inkMuted
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Selected Slice Controls
            if (selectedSlice != null) {
                GlassCard(accent = p.voxelAccent, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("SLICE ${selectedSlice.index + 1} EDITOR", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = p.voxelAccent)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Pitch / Speed", style = MaterialTheme.typography.labelSmall, color = p.inkSecondary)
                            Text(String.format("%.2fx", selectedSlice.pitch), fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelSmall, color = p.voxelAccent)
                        }
                        Slider(
                            value = selectedSlice.pitch,
                            onValueChange = { v -> viewModel.updateSelectedSlice { it.copy(pitch = v) } },
                            valueRange = 0.5f..2.0f,
                            colors = SliderDefaults.colors(thumbColor = p.voxelAccent, activeTrackColor = p.voxelAccent)
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Reverse Slice", style = MaterialTheme.typography.bodySmall, color = p.inkPrimary)
                            Switch(
                                checked = selectedSlice.reverse,
                                onCheckedChange = { rev -> viewModel.updateSelectedSlice { it.copy(reverse = rev) } },
                                colors = SwitchDefaults.colors(checkedTrackColor = p.voxelAccent)
                            )
                        }
                        OutlinedButton(
                            onClick = { tick(); viewModel.exportSelectedSliceWav(context) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Rounded.Download, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Save Slice WAV to Music/PixelDeck/Samples")
                        }
                        Text(
                            "SEND SLICE S${selectedSlice.index + 1} → ARCADE BEATS PAD",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = p.beatsAccent
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            for (padIdx in 0..7) {
                                Surface(
                                    onClick = { tick(); viewModel.sendSelectedSliceToPad(padIdx) },
                                    color = p.beatsAccent.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, p.beatsAccent.copy(alpha = 0.5f)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("sampler_send_pad_$padIdx")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "P${padIdx + 1}",
                                            fontFamily = JetBrainsMonoFontFamily,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = p.beatsAccent
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 16-Step Slice Sequencer
            GlassCard(accent = p.beatsAccent, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("CHOP SEQUENCER · ${activeKit.bpm} BPM", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = p.beatsAccent)
                        Button(
                            onClick = { tick(); viewModel.toggleSequencer(activeKit.bpm) },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (state.isSequencerPlaying) p.coralAccent else p.beatsAccent,
                                contentColor = if (state.isSequencerPlaying) Color.White else onAccent
                            ),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(if (state.isSequencerPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (state.isSequencerPlaying) "Stop" else "Loop")
                        }
                    }
                    for (r in 0..1) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            for (c in 0..7) {
                                val step = r * 8 + c
                                val assigned = state.sequence[step]
                                val active = step == state.currentStep
                                Surface(
                                    onClick = { tick(); viewModel.toggleSeqStep(step) },
                                    color = when {
                                        active -> p.beatsAccent
                                        assigned >= 0 -> p.coralAccent.copy(alpha = 0.28f)
                                        else -> p.well
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, if (active) p.inkPrimary else p.bezel),
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = if (assigned >= 0) "${assigned + 1}" else "·",
                                            fontFamily = JetBrainsMonoFontFamily,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = if (active) onAccent else p.inkPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
        SnackbarHost(hostState = snackbarHostState, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp))
    }
}
