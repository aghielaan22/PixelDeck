package com.example.ui.reelcut

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesomeMosaic
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.MovieFilter
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.audio.PadTelemetry
import com.example.data.model.REEL_CLIP_SPEED_OPTIONS
import com.example.data.model.ReelTransition
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LiquidGlassBackdrop
import com.example.ui.theme.LocalHapticsEnabled
import com.example.ui.theme.PixelDeckTheme
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.sin

@Composable
fun ReelCutScreen(
    viewModel: ReelCutViewModel,
    beatBpm: Int,
    beatKitName: String,
    telemetry: PadTelemetry,
    onToggleBeatLoop: () -> Unit,
    onPullMosaic: () -> Bitmap,
    onPullVoxel: () -> Bitmap,
    onPullAtelier: () -> Bitmap,
    onPullColorLab: () -> Bitmap?,
    onPullMotionFx: () -> Bitmap,
    exportFps: Int = 24,
    onBuildAudioPcm: ((Float) -> ShortArray?)? = null,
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

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) viewModel.addPhotoClip(context, uri)
    }

    // Seed initial starter reel from live studios if timeline is empty
    LaunchedEffect(Unit) {
        if (state.clips.isEmpty()) {
            runCatching { onPullMosaic() }.onSuccess {
                viewModel.addClip(it, "Mosaic Intro", "MOSAIC", durationSec = 2.0f, transition = ReelTransition.CUT, caption = "PIXELDECK", accentHex = "#F5A623")
            }
            runCatching { onPullVoxel() }.onSuccess {
                viewModel.addClip(it, "Voxel Scene", "VOXEL", durationSec = 2.2f, transition = ReelTransition.ZOOM_PUNCH, caption = "3D SCULPT", accentHex = "#4DE1FF")
            }
            runCatching { onPullAtelier() }.onSuccess {
                viewModel.addClip(it, "Atelier Finale", "ATELIER", durationSec = 2.0f, transition = ReelTransition.SLIDE, caption = "LIVE MOTION", accentHex = "#FF6B6B")
            }
        }
    }

    // Playback loop (~30fps)
    LaunchedEffect(state.isPlaying, state.totalDurationSec) {
        if (!state.isPlaying || state.totalDurationSec <= 0f) return@LaunchedEffect
        val stepMs = 33L
        while (true) {
            val next = state.playheadSec + stepMs / 1000f
            if (next >= state.totalDurationSec) {
                viewModel.setPlayheadSec(0f)
            } else {
                viewModel.setPlayheadSec(next)
            }
            delay(stepMs)
        }
    }

    LaunchedEffect(state.statusMessage) {
        state.statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.consumeMessage()
        }
    }

    val selectedClip = state.selectedClip
    val totalDur = state.totalDurationSec.coerceAtLeast(0.01f)

    Box(modifier = modifier.fillMaxSize()) {
        LiquidGlassBackdrop()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(onClick = { tick(); onBack() }, modifier = Modifier.testTag("reelcut_back_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back), tint = p.inkPrimary)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Reel Cut", style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), color = p.inkPrimary)
                    Text("Multi-track editor · ${state.clips.size} clips · ${String.format("%.1fs", state.totalDurationSec)}", style = MaterialTheme.typography.labelSmall, color = p.inkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                IconButton(onClick = { tick(); viewModel.saveToVault() }, modifier = Modifier.testTag("reelcut_save_vault")) {
                    Icon(Icons.Rounded.BookmarkAdd, contentDescription = "Save Reel Cut recipe to Hub Vault", tint = p.beatsAccent)
                }
                Button(
                    onClick = { tick(); viewModel.autoCutToBeat(beatBpm) },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = p.beatsAccent, contentColor = onAccent),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("reelcut_autocut_button")
                ) {
                    Icon(Icons.Rounded.GraphicEq, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Auto-Cut", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                }
            }

            // 1:1 Program Monitor
            Surface(
                color = p.surface,
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, if (state.isPlaying) p.voxelAccent.copy(alpha = 0.6f) else p.bezel),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(22.dp))
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        ReelCutRenderer.drawTimelineFrame(
                            canvas = drawContext.canvas.nativeCanvas,
                            width = size.width.toInt(),
                            height = size.height.toInt(),
                            clips = state.clips,
                            timeSec = state.playheadSec,
                            beatBpm = beatBpm,
                            showWaveformOverlay = state.showWaveformOverlay
                        )
                    }
                    Surface(
                        color = Color.Black.copy(alpha = 0.58f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.align(Alignment.TopEnd).padding(12.dp)
                    ) {
                        Text(
                            text = String.format("%.2fs / %.2fs", state.playheadSec, state.totalDurationSec),
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Transport bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { tick(); viewModel.togglePlaying() },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (state.isPlaying) p.voxelAccent else p.surfaceElevated,
                        contentColor = if (state.isPlaying) onAccent else p.inkPrimary
                    ),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("reelcut_play_button")
                ) {
                    Icon(if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null, modifier = Modifier.size(20.dp))
                }
                Slider(
                    value = if (totalDur > 0f) (state.playheadSec / totalDur).coerceIn(0f, 1f) else 0f,
                    onValueChange = { viewModel.setPlayheadSec(it * totalDur) },
                    valueRange = 0f..1f,
                    colors = SliderDefaults.colors(thumbColor = p.voxelAccent, activeTrackColor = p.voxelAccent, inactiveTrackColor = p.surfaceHigh),
                    modifier = Modifier.weight(1f).testTag("reelcut_scrubber")
                )
                IconButton(
                    onClick = { tick(); viewModel.splitAtPlayhead() },
                    modifier = Modifier.testTag("reelcut_split_button")
                ) {
                    Icon(Icons.Rounded.ContentCut, contentDescription = "Split clip", tint = p.inkPrimary)
                }
            }

            // Error banner
            state.errorMessage?.let { err ->
                Surface(
                    color = p.coralAccent.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, p.coralAccent.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth().clickable { viewModel.dismissError() }
                ) {
                    Text(err, style = MaterialTheme.typography.bodySmall, color = p.coralAccent, modifier = Modifier.padding(12.dp))
                }
            }

            // Multi-Track Timeline Panel
            Surface(
                color = p.surface,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, p.bezel),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("MULTI-TRACK TIMELINE", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = p.voxelAccent)

                    // Track 1: Visual Clips Strip
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        state.clips.forEach { clip ->
                            val selected = clip.id == selectedClip?.id
                            val cardWidth = (clip.effectiveDurationSec * 52f).coerceIn(78f, 180f).dp
                            Surface(
                                color = p.well,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) p.voxelAccent else p.bezel),
                                modifier = Modifier
                                    .width(cardWidth)
                                    .height(74.dp)
                                    .clickable { tick(); viewModel.selectClip(clip.id) }
                            ) {
                                Box(modifier = Modifier.fillMaxSize()) {
                                    Image(
                                        bitmap = clip.bitmap.asImageBitmap(),
                                        contentDescription = clip.label,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(10.dp))
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(Color.Black.copy(alpha = if (selected) 0.25f else 0.42f))
                                    )
                                    Column(
                                        modifier = Modifier.fillMaxSize().padding(6.dp),
                                        verticalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = clip.sourceTag,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = if (selected) p.voxelAccent else Color.White,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = "${clip.label} · ${String.format("%.1fs", clip.effectiveDurationSec)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Track 2: Caption Overlay ribbon
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(p.well).padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("TXT", fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = p.mosaicAccent)
                        Text(
                            text = selectedClip?.caption?.ifBlank { "No caption on selected clip" } ?: "Empty track",
                            style = MaterialTheme.typography.labelSmall,
                            color = p.inkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(start = 8.dp).weight(1f)
                        )
                    }

                    // Track 3: Beat-Synced Audio Waveform Track
                    Surface(
                        color = p.well,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, if (telemetry.isLoopPlaying) p.beatsAccent.copy(alpha = 0.6f) else p.bezel),
                        modifier = Modifier.fillMaxWidth().clickable { tick(); onToggleBeatLoop() }
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("AUDIO · $beatKitName ($beatBpm BPM)", fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = p.beatsAccent)
                                Text(if (telemetry.isLoopPlaying) "PLAYING" else "TAP TO PREVIEW", style = MaterialTheme.typography.labelSmall, color = p.inkMuted)
                            }
                            Canvas(modifier = Modifier.fillMaxWidth().height(26.dp)) {
                                val bars = 42
                                val step = size.width / bars
                                val cy = size.height / 2f
                                val playX = (state.playheadSec / totalDur).coerceIn(0f, 1f) * size.width
                                for (i in 0 until bars) {
                                    val x = i * step + step / 2f
                                    val env = 0.25f + 0.75f * abs(sin(i * 0.65f + beatBpm * 0.03f))
                                    val halfH = env * cy * 0.9f
                                    drawLine(
                                        color = if (x <= playX) p.beatsAccent else p.bezel,
                                        start = Offset(x, cy - halfH),
                                        end = Offset(x, cy + halfH),
                                        strokeWidth = 3f
                                    )
                                }
                                drawLine(Color.White, Offset(playX, 0f), Offset(playX, size.height), strokeWidth = 2.5f)
                            }
                        }
                    }
                }
            }

            // Add Clip Source Strip
            Surface(
                color = p.surface,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, p.bezel),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("ADD CLIP FROM STUDIO", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = p.inkSecondary)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val chipColors = FilterChipDefaults.filterChipColors(containerColor = p.well, labelColor = p.inkPrimary)
                        FilterChip(
                            selected = false,
                            onClick = { tick(); viewModel.addClip(onPullMosaic(), "Mosaic Poster", "MOSAIC", accentHex = "#F5A623") },
                            label = { Text("+ Mosaic") },
                            leadingIcon = { Icon(Icons.Rounded.AutoAwesomeMosaic, null, modifier = Modifier.size(16.dp), tint = p.mosaicAccent) },
                            colors = chipColors,
                            modifier = Modifier.testTag("reelcut_add_mosaic")
                        )
                        FilterChip(
                            selected = false,
                            onClick = { tick(); viewModel.addClip(onPullVoxel(), "Voxel 3D", "VOXEL", accentHex = "#4DE1FF") },
                            label = { Text("+ Voxel") },
                            leadingIcon = { Icon(Icons.Rounded.ViewInAr, null, modifier = Modifier.size(16.dp), tint = p.voxelAccent) },
                            colors = chipColors
                        )
                        FilterChip(
                            selected = false,
                            onClick = { tick(); viewModel.addClip(onPullAtelier(), "Atelier Art", "ATELIER", accentHex = "#FF6B6B") },
                            label = { Text("+ Atelier") },
                            leadingIcon = { Icon(Icons.Rounded.Brush, null, modifier = Modifier.size(16.dp), tint = p.coralAccent) },
                            colors = chipColors
                        )
                        FilterChip(
                            selected = false,
                            onClick = {
                                tick()
                                onPullColorLab()?.let { viewModel.addClip(it, "Color Grade", "COLOR LAB", accentHex = "#F5A623") }
                            },
                            label = { Text("+ Color Lab") },
                            leadingIcon = { Icon(Icons.Rounded.Palette, null, modifier = Modifier.size(16.dp), tint = p.mosaicAccent) },
                            colors = chipColors
                        )
                        FilterChip(
                            selected = false,
                            onClick = { tick(); viewModel.addClip(onPullMotionFx(), "Motion Frame", "MOTION FX", accentHex = "#FF6B6B") },
                            label = { Text("+ Motion FX") },
                            leadingIcon = { Icon(Icons.Rounded.MovieFilter, null, modifier = Modifier.size(16.dp), tint = p.coralAccent) },
                            colors = chipColors
                        )
                        FilterChip(
                            selected = false,
                            onClick = {
                                tick()
                                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            label = { Text("+ Photo") },
                            leadingIcon = { Icon(Icons.Rounded.AddPhotoAlternate, null, modifier = Modifier.size(16.dp), tint = p.beatsAccent) },
                            colors = chipColors
                        )
                    }
                }
            }

            // Selected Clip Inspector
            if (selectedClip != null) {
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
                            Text("CLIP: ${selectedClip.label.uppercase()}", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = p.voxelAccent, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { tick(); viewModel.moveSelected(-1) }) {
                                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Move clip left", tint = p.inkPrimary)
                                }
                                IconButton(onClick = { tick(); viewModel.moveSelected(1) }) {
                                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Move clip right", tint = p.inkPrimary)
                                }
                                IconButton(onClick = { tick(); viewModel.duplicateSelected() }) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Duplicate clip", tint = p.inkPrimary)
                                }
                                IconButton(onClick = { tick(); viewModel.deleteSelected() }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete clip", tint = p.coralAccent)
                                }
                            }
                        }

                        // Trim Duration
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Trim Duration", style = MaterialTheme.typography.labelSmall, color = p.inkSecondary)
                            Text(String.format("%.1fs (eff. %.1fs)", selectedClip.durationSec, selectedClip.effectiveDurationSec), fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelSmall, color = p.voxelAccent)
                        }
                        Slider(
                            value = selectedClip.durationSec,
                            onValueChange = { v -> viewModel.updateSelectedClip { it.copy(durationSec = v) } },
                            valueRange = 0.6f..6.0f,
                            colors = SliderDefaults.colors(thumbColor = p.voxelAccent, activeTrackColor = p.voxelAccent, inactiveTrackColor = p.surfaceHigh)
                        )

                        // Speed Chips
                        Text("Speed", style = MaterialTheme.typography.labelSmall, color = p.inkSecondary)
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            REEL_CLIP_SPEED_OPTIONS.forEach { spd ->
                                val active = abs(selectedClip.speed - spd) < 0.05f
                                FilterChip(
                                    selected = active,
                                    onClick = { tick(); viewModel.updateSelectedClip { it.copy(speed = spd) } },
                                    label = { Text("${spd}×", style = MaterialTheme.typography.labelSmall) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = p.well,
                                        selectedContainerColor = p.beatsAccent.copy(alpha = 0.22f),
                                        selectedLabelColor = p.beatsAccent,
                                        labelColor = p.inkSecondary
                                    )
                                )
                            }
                        }

                        // Transition Chips
                        Text("Transition In", style = MaterialTheme.typography.labelSmall, color = p.inkSecondary)
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ReelTransition.entries.forEach { trans ->
                                FilterChip(
                                    selected = selectedClip.transitionIn == trans,
                                    onClick = { tick(); viewModel.updateSelectedClip { it.copy(transitionIn = trans) } },
                                    label = { Text(trans.label, style = MaterialTheme.typography.labelSmall) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = p.well,
                                        selectedContainerColor = p.mosaicAccent.copy(alpha = 0.22f),
                                        selectedLabelColor = p.mosaicAccent,
                                        labelColor = p.inkSecondary
                                    )
                                )
                            }
                        }

                        // Caption Input
                        OutlinedTextField(
                            value = selectedClip.caption,
                            onValueChange = { txt -> viewModel.updateSelectedClip { it.copy(caption = txt.take(32)) } },
                            label = { Text("Caption Overlay") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = p.voxelAccent,
                                unfocusedBorderColor = p.bezel,
                                focusedTextColor = p.inkPrimary,
                                unfocusedTextColor = p.inkPrimary
                            ),
                            modifier = Modifier.fillMaxWidth().testTag("reelcut_caption_input")
                        )
                    }
                }
            }

            // Reel Export Settings & Final Render
            Surface(
                color = p.surface,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, p.bezel),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = state.reelTitle,
                        onValueChange = viewModel::onTitleChange,
                        label = { Text("Reel Title") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = p.beatsAccent,
                            unfocusedBorderColor = p.bezel,
                            focusedTextColor = p.inkPrimary,
                            unfocusedTextColor = p.inkPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Show Beat Equalizer Bar in Export", style = MaterialTheme.typography.bodySmall, color = p.inkSecondary)
                        Switch(
                            checked = state.showWaveformOverlay,
                            onCheckedChange = { viewModel.toggleWaveformOverlay() },
                            colors = SwitchDefaults.colors(checkedTrackColor = p.beatsAccent)
                        )
                    }
                    if (state.isExporting) {
                        LinearProgressIndicator(
                            progress = { state.exportProgress },
                            color = p.voxelAccent,
                            trackColor = p.surfaceHigh,
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp))
                        )
                        Text(
                            "Rendering final MP4 reel… ${(state.exportProgress * 100).toInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = p.inkMuted
                        )
                    }
                    Button(
                        onClick = {
                            tick()
                            val dur = state.totalDurationSec.coerceIn(1.2f, 24f)
                            viewModel.exportReelMp4(
                                context = context,
                                bpm = beatBpm,
                                fps = exportFps,
                                audioPcm = onBuildAudioPcm?.invoke(dur)
                            )
                        },
                        enabled = !state.isExporting && state.clips.isNotEmpty(),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = p.voxelAccent, contentColor = onAccent),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("reelcut_export_mp4")
                    ) {
                        Icon(Icons.Rounded.MovieCreation, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Render Final Reel (MP4)", fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp)
        )
    }
}
