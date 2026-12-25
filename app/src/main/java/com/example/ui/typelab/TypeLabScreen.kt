package com.example.ui.typelab

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.MovieFilter
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.audio.PadTelemetry
import com.example.ui.theme.GlassCard
import com.example.ui.theme.LiquidGlassBackdrop
import com.example.ui.theme.LocalHapticsEnabled
import com.example.ui.theme.PixelDeckTheme
import kotlinx.coroutines.delay

@Composable
fun TypeLabScreen(
    viewModel: TypeLabViewModel,
    telemetry: PadTelemetry,
    onToggleBeatLoop: () -> Unit,
    onExportMp4WithAudio: (durationSec: Float) -> ShortArray?,
    exportFps: Int,
    onSendToMotionFx: (Bitmap, String) -> Unit,
    onSendToReelCut: (Bitmap, String) -> Unit,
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

    LaunchedEffect(state.isPlaying, state.speed) {
        if (!state.isPlaying) return@LaunchedEffect
        while (true) {
            val delta = 0.011f * state.speed.coerceIn(0.3f, 2.2f)
            viewModel.update { it.copy(playhead = (it.playhead + delta) % 1f) }
            delay(33L)
        }
    }

    LaunchedEffect(state.statusMessage) {
        state.statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.consumeMessage()
        }
    }

    val kick = maxOf(telemetry.levels.getOrNull(0) ?: 0f, telemetry.levels.getOrNull(3) ?: 0f)

    Box(modifier = modifier.fillMaxSize()) {
        LiquidGlassBackdrop()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton(onClick = { tick(); onBack() }, modifier = Modifier.testTag("typelab_back_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back), tint = p.inkPrimary)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Type Lab", style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), color = p.inkPrimary)
                    Text("Kinetic headlines & sticker cards", style = MaterialTheme.typography.labelSmall, color = p.inkMuted)
                }
                IconButton(onClick = { tick(); viewModel.update { it.copy(isPlaying = !it.isPlaying) } }) {
                    Icon(if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null, tint = p.beatsAccent)
                }
            }

            // Live Animated Canvas
            GlassCard(accent = p.beatsAccent, modifier = Modifier.fillMaxWidth()) {
                Box(modifier = Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(18.dp))) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        TypeLabRenderer.drawFrame(drawContext.canvas.nativeCanvas, size.width.toInt(), size.height.toInt(), state, state.playhead, beatKick = kick)
                    }
                }
            }

            // Motion Styles
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TypeMotionStyle.entries.forEach { st ->
                    FilterChip(
                        selected = state.style == st,
                        onClick = { tick(); viewModel.update { it.copy(style = st) } },
                        label = { Text(st.label) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = p.beatsAccent.copy(alpha = 0.22f), selectedLabelColor = p.beatsAccent)
                    )
                }
            }

            // Typography Controls
            GlassCard(accent = p.bezelBright, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val tfColors = OutlinedTextFieldDefaults.colors(focusedBorderColor = p.beatsAccent, unfocusedBorderColor = p.bezel, focusedTextColor = p.inkPrimary, unfocusedTextColor = p.inkPrimary)
                    OutlinedTextField(value = state.headline, onValueChange = { v -> viewModel.update { it.copy(headline = v.take(18)) } }, label = { Text("Headline") }, singleLine = true, colors = tfColors, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = state.subline, onValueChange = { v -> viewModel.update { it.copy(subline = v.take(28)) } }, label = { Text("Sub-line") }, singleLine = true, colors = tfColors, modifier = Modifier.fillMaxWidth())

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            TypeBgMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = state.bgMode == mode,
                                    onClick = { tick(); viewModel.update { it.copy(bgMode = mode) } },
                                    label = { Text(mode.label, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Outline", style = MaterialTheme.typography.labelSmall, color = p.inkSecondary)
                            Switch(checked = state.outlined, onCheckedChange = { o -> viewModel.update { it.copy(outlined = o) } }, colors = SwitchDefaults.colors(checkedTrackColor = p.beatsAccent))
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        listOf("#35F2B8", "#FF6B57", "#F5C451", "#5B9DFF", "#B784FF", "#FFFFFF").forEach { hex ->
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color(android.graphics.Color.parseColor(hex)))
                                    .clickable { tick(); viewModel.update { it.copy(accentHex = hex) } }
                            )
                        }
                    }

                    Text("Motion Speed · ${String.format("%.1fx", state.speed)}", style = MaterialTheme.typography.labelSmall, color = p.inkSecondary)
                    Slider(value = state.speed, onValueChange = { v -> viewModel.update { it.copy(speed = v) } }, valueRange = 0.3f..2.2f, colors = SliderDefaults.colors(thumbColor = p.beatsAccent, activeTrackColor = p.beatsAccent))
                    Text("Amplitude · ${(state.amplitude * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = p.inkSecondary)
                    Slider(value = state.amplitude, onValueChange = { v -> viewModel.update { it.copy(amplitude = v) } }, valueRange = 0.1f..1f, colors = SliderDefaults.colors(thumbColor = p.coralAccent, activeTrackColor = p.coralAccent))
                }
            }

            if (state.isExporting) {
                LinearProgressIndicator(progress = { state.exportProgress }, color = p.beatsAccent, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)))
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { tick(); onToggleBeatLoop() }, shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = if (telemetry.isLoopPlaying) p.coralAccent else p.surfaceElevated, contentColor = if (telemetry.isLoopPlaying) Color.White else p.inkPrimary), modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.Rounded.GraphicEq, null, Modifier.size(18.dp))
                }
                OutlinedButton(onClick = { tick(); viewModel.exportStickerPng(context) }, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                    Icon(Icons.Rounded.Download, null, Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("Sticker")
                }
                Button(
                    onClick = { tick(); viewModel.exportTitleMp4(context, exportFps, onExportMp4WithAudio(3.5f)) },
                    enabled = !state.isExporting,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = p.beatsAccent, contentColor = onAccent),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Rounded.MovieCreation, null, Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("MP4")
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = { tick(); onSendToMotionFx(viewModel.renderFrameForBridge(), state.headline) }, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                    Icon(Icons.Rounded.MovieFilter, null, Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("Motion FX")
                }
                OutlinedButton(onClick = { tick(); onSendToReelCut(viewModel.renderFrameForBridge(), state.headline) }, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                    Icon(Icons.Rounded.VideoLibrary, null, Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("Reel Cut")
                }
            }
            Spacer(Modifier.height(16.dp))
        }
        SnackbarHost(hostState = snackbarHostState, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp))
    }
}
