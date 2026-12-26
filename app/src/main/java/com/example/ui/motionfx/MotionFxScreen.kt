package com.example.ui.motionfx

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesomeMosaic
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.ViewInAr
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
import androidx.compose.ui.graphics.Path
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
import com.example.data.model.FxEasing
import com.example.data.model.FxParticleStyle
import com.example.data.model.MOTION_FX_SAMPLE_TITLES
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LiquidGlassBackdrop
import com.example.ui.theme.LocalHapticsEnabled
import com.example.ui.theme.PixelDeckTheme
import kotlinx.coroutines.delay

@Composable
fun MotionFxScreen(
    viewModel: MotionFxViewModel,
    telemetry: PadTelemetry,
    onToggleBeatLoop: () -> Unit,
    onTriggerBeatPad: (Int) -> Unit,
    onPullColorLab: () -> Bitmap?,
    onPullMosaic: () -> Bitmap,
    onPullVoxel: () -> Bitmap,
    onPullAtelier: () -> Bitmap,
    onSendToReelCut: (Bitmap, String) -> Unit,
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
        if (uri != null) viewModel.loadFromPhotoUri(context, uri)
    }

    // Seed with Color Lab or Mosaic visual so stage is alive on open
    LaunchedEffect(Unit) {
        if (state.sourceBitmap == null) {
            val graded = onPullColorLab()
            if (graded != null) {
                viewModel.loadSourceBitmap(graded, "Color Lab Grade")
            } else {
                runCatching { onPullMosaic() }.onSuccess { bmp ->
                    viewModel.loadSourceBitmap(bmp, "Mosaic Poster")
                }
            }
        }
    }

    // Real-time timeline playback loop (~30fps)
    LaunchedEffect(state.isPlaying, state.layer.durationSec) {
        if (!state.isPlaying) return@LaunchedEffect
        val stepMs = 33L
        while (true) {
            val delta = (stepMs / 1000f) / state.layer.durationSec.coerceIn(2f, 10f)
            viewModel.setPlayhead((state.playhead + delta) % 1f)
            delay(stepMs)
        }
    }

    LaunchedEffect(state.statusMessage) {
        state.statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.consumeMessage()
        }
    }

    val kickLevel = maxOf(telemetry.levels.getOrNull(0) ?: 0f, telemetry.levels.getOrNull(3) ?: 0f)
    val midLevel = maxOf(telemetry.levels.getOrNull(1) ?: 0f, telemetry.levels.getOrNull(4) ?: 0f)
    val selectedKf = state.layer.keyframes.firstOrNull { it.id == state.selectedKeyframeId }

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
                IconButton(onClick = { tick(); onBack() }, modifier = Modifier.testTag("motionfx_back_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back), tint = p.inkPrimary)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Motion FX", style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), color = p.inkPrimary)
                    Text("Keyframe compositor · ${state.sourceLabel}", style = MaterialTheme.typography.labelSmall, color = p.inkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                IconButton(onClick = { tick(); viewModel.saveToVault() }, modifier = Modifier.testTag("motionfx_save_vault")) {
                    Icon(Icons.Rounded.BookmarkAdd, contentDescription = "Save Motion FX comp to Hub Vault", tint = p.beatsAccent)
                }
                IconButton(onClick = { tick(); viewModel.togglePlaying() }, modifier = Modifier.testTag("motionfx_play_toggle")) {
                    Icon(
                        if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (state.isPlaying) "Pause preview" else "Play preview",
                        tint = p.coralAccent
                    )
                }
            }

            // Source Import Strip
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val chipColors = FilterChipDefaults.filterChipColors(
                    containerColor = p.surface,
                    labelColor = p.inkPrimary
                )
                FilterChip(
                    selected = false,
                    onClick = {
                        tick()
                        onPullColorLab()?.let { viewModel.loadSourceBitmap(it, "Color Lab") }
                    },
                    label = { Text("Color Lab") },
                    leadingIcon = { Icon(Icons.Rounded.Palette, null, modifier = Modifier.size(16.dp), tint = p.mosaicAccent) },
                    colors = chipColors,
                    modifier = Modifier.testTag("motionfx_pull_colorlab")
                )
                FilterChip(
                    selected = false,
                    onClick = { tick(); viewModel.loadSourceBitmap(onPullMosaic(), "Mosaic Poster") },
                    label = { Text("Mosaic") },
                    leadingIcon = { Icon(Icons.Rounded.AutoAwesomeMosaic, null, modifier = Modifier.size(16.dp), tint = p.mosaicAccent) },
                    colors = chipColors,
                    modifier = Modifier.testTag("motionfx_pull_mosaic")
                )
                FilterChip(
                    selected = false,
                    onClick = { tick(); viewModel.loadSourceBitmap(onPullVoxel(), "Voxel 3D") },
                    label = { Text("Voxel") },
                    leadingIcon = { Icon(Icons.Rounded.ViewInAr, null, modifier = Modifier.size(16.dp), tint = p.voxelAccent) },
                    colors = chipColors,
                    modifier = Modifier.testTag("motionfx_pull_voxel")
                )
                FilterChip(
                    selected = false,
                    onClick = { tick(); viewModel.loadSourceBitmap(onPullAtelier(), "Atelier") },
                    label = { Text("Atelier") },
                    leadingIcon = { Icon(Icons.Rounded.Brush, null, modifier = Modifier.size(16.dp), tint = p.coralAccent) },
                    colors = chipColors,
                    modifier = Modifier.testTag("motionfx_pull_atelier")
                )
                FilterChip(
                    selected = false,
                    onClick = {
                        tick()
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    label = { Text("Photo") },
                    leadingIcon = { Icon(Icons.Rounded.AddPhotoAlternate, null, modifier = Modifier.size(16.dp), tint = p.beatsAccent) },
                    colors = chipColors,
                    modifier = Modifier.testTag("motionfx_pull_photo")
                )
            }

            // Live 1:1 Compositor Viewport
            Surface(
                color = p.surface,
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, if (state.isPlaying) p.coralAccent.copy(alpha = 0.55f) else p.bezel),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(22.dp))
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        MotionFxRenderer.drawFrame(
                            canvas = drawContext.canvas.nativeCanvas,
                            width = size.width.toInt(),
                            height = size.height.toInt(),
                            source = state.sourceBitmap,
                            layer = state.layer,
                            progress = state.playhead,
                            beatKick = kickLevel,
                            beatMid = midLevel
                        )
                    }
                    // Timecode badge
                    Surface(
                        color = Color.Black.copy(alpha = 0.58f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.align(Alignment.TopEnd).padding(12.dp)
                    ) {
                        val sec = state.playhead * state.layer.durationSec
                        Text(
                            text = String.format("%.2fs / %.1fs", sec, state.layer.durationSec),
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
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

            // Keyframe Timeline Deck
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
                            "KEYFRAME TIMELINE (${state.layer.keyframes.size})",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = p.coralAccent
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { tick(); viewModel.addOrUpdateKeyframeAtPlayhead() },
                                modifier = Modifier.testTag("motionfx_add_keyframe")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "Drop keyframe", tint = p.beatsAccent)
                            }
                            IconButton(
                                onClick = { tick(); viewModel.deleteSelectedKeyframe() },
                                modifier = Modifier.testTag("motionfx_delete_keyframe")
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete keyframe", tint = p.inkMuted)
                            }
                        }
                    }

                    // Keyframe diamond track
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(32.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(p.well)
                            .padding(horizontal = 12.dp)
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val cy = size.height / 2f
                            drawLine(p.bezel, Offset(0f, cy), Offset(size.width, cy), strokeWidth = 2f)
                            state.layer.keyframes.forEach { kf ->
                                val x = kf.time * size.width
                                val selected = kf.id == state.selectedKeyframeId
                                val r = if (selected) 11f else 8f
                                val diamond = Path().apply {
                                    moveTo(x, cy - r)
                                    lineTo(x + r, cy)
                                    lineTo(x, cy + r)
                                    lineTo(x - r, cy)
                                    close()
                                }
                                drawPath(diamond, color = if (selected) p.beatsAccent else p.coralAccent)
                            }
                            // Playhead vertical line
                            val px = state.playhead * size.width
                            drawLine(Color.White, Offset(px, 0f), Offset(px, size.height), strokeWidth = 3f)
                        }
                    }

                    // Selectable keyframe chips
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        state.layer.keyframes.forEachIndexed { idx, kf ->
                            val selected = kf.id == state.selectedKeyframeId
                            FilterChip(
                                selected = selected,
                                onClick = { tick(); viewModel.selectKeyframe(kf.id) },
                                label = { Text("KF ${idx + 1} · ${(kf.time * 100).toInt()}%", style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = p.well,
                                    selectedContainerColor = p.beatsAccent.copy(alpha = 0.22f),
                                    selectedLabelColor = p.beatsAccent,
                                    labelColor = p.inkSecondary
                                )
                            )
                        }
                    }

                    // Scrubber + play
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { tick(); viewModel.togglePlaying() },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (state.isPlaying) p.coralAccent else p.surfaceElevated,
                                contentColor = if (state.isPlaying) Color.White else p.inkPrimary
                            ),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Slider(
                            value = state.playhead,
                            onValueChange = { viewModel.setPlayhead(it) },
                            valueRange = 0f..1f,
                            colors = SliderDefaults.colors(thumbColor = p.coralAccent, activeTrackColor = p.coralAccent, inactiveTrackColor = p.surfaceHigh),
                            modifier = Modifier.weight(1f).testTag("motionfx_scrubber")
                        )
                    }

                    // Selected Keyframe Property Inspector
                    if (selectedKf != null) {
                        Text(
                            "SELECTED KEYFRAME (${(selectedKf.time * 100).toInt()}%) · EASING",
                            style = MaterialTheme.typography.labelSmall,
                            color = p.inkMuted
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FxEasing.entries.forEach { easing ->
                                FilterChip(
                                    selected = selectedKf.easing == easing,
                                    onClick = { tick(); viewModel.updateSelectedKeyframe { it.copy(easing = easing) } },
                                    label = { Text(easing.label, style = MaterialTheme.typography.labelSmall) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = p.well,
                                        selectedContainerColor = p.coralAccent.copy(alpha = 0.2f),
                                        selectedLabelColor = p.coralAccent,
                                        labelColor = p.inkSecondary
                                    )
                                )
                            }
                        }
                        FxSlider("Scale", selectedKf.scale, 0.5f..1.6f, String.format("%.2fx", selectedKf.scale), p.beatsAccent) { v ->
                            viewModel.updateSelectedKeyframe { it.copy(scale = v) }
                        }
                        FxSlider("Rotation", selectedKf.rotation, -30f..30f, "${selectedKf.rotation.toInt()}°", p.beatsAccent) { v ->
                            viewModel.updateSelectedKeyframe { it.copy(rotation = v) }
                        }
                        FxSlider("Opacity", selectedKf.opacity, 0.1f..1f, "${(selectedKf.opacity * 100).toInt()}%", p.beatsAccent) { v ->
                            viewModel.updateSelectedKeyframe { it.copy(opacity = v) }
                        }
                        FxSlider("Pos Y", selectedKf.posY, -0.25f..0.25f, String.format("%.2f", selectedKf.posY), p.beatsAccent) { v ->
                            viewModel.updateSelectedKeyframe { it.copy(posY = v) }
                        }
                    }
                }
            }

            // Kinetic Title & Particle Controls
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
                        Text("TITLE & PARTICLES", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = p.beatsAccent)
                        Switch(
                            checked = state.layer.showTitleOverlay,
                            onCheckedChange = { on -> viewModel.updateLayer { it.copy(showTitleOverlay = on) } },
                            colors = SwitchDefaults.colors(checkedTrackColor = p.beatsAccent)
                        )
                    }
                    OutlinedTextField(
                        value = state.layer.titleText,
                        onValueChange = { txt -> viewModel.updateLayer { it.copy(titleText = txt.take(24)) } },
                        label = { Text("Headline") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = p.beatsAccent,
                            unfocusedBorderColor = p.bezel,
                            focusedTextColor = p.inkPrimary,
                            unfocusedTextColor = p.inkPrimary
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("motionfx_title_input")
                    )
                    OutlinedTextField(
                        value = state.layer.subtitleText,
                        onValueChange = { txt -> viewModel.updateLayer { it.copy(subtitleText = txt.take(36)) } },
                        label = { Text("Subtitle") },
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
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        MOTION_FX_SAMPLE_TITLES.forEach { (h, s) ->
                            FilterChip(
                                selected = state.layer.titleText == h,
                                onClick = { tick(); viewModel.updateLayer { it.copy(titleText = h, subtitleText = s) } },
                                label = { Text(h, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(containerColor = p.well, labelColor = p.inkSecondary)
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FxParticleStyle.entries.forEach { style ->
                            FilterChip(
                                selected = state.layer.particleStyle == style,
                                onClick = { tick(); viewModel.updateLayer { it.copy(particleStyle = style) } },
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
                    FxSlider("Particle Density", state.layer.particleAmount, 0f..1f, "${(state.layer.particleAmount * 100).toInt()}%", p.mosaicAccent) { v ->
                        viewModel.updateLayer { it.copy(particleAmount = v) }
                    }
                }
            }

            // FX Stack Card
            Surface(
                color = p.surface,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, p.bezel),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("FX STACK", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = p.voxelAccent)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("Neon", "CRT", "Cinema", "Pop").forEach { look ->
                            FilterChip(
                                selected = false,
                                onClick = { tick(); viewModel.applyPresetStyle(look) },
                                label = { Text(look) },
                                colors = FilterChipDefaults.filterChipColors(containerColor = p.well, labelColor = p.inkPrimary)
                            )
                        }
                    }
                    FxSlider("Chromatic RGB Split", state.layer.chromaticSplit, 0f..1f, "${(state.layer.chromaticSplit * 100).toInt()}%", p.voxelAccent) { v ->
                        viewModel.updateLayer { it.copy(chromaticSplit = v) }
                    }
                    FxSlider("CRT Scanlines", state.layer.scanlines, 0f..1f, "${(state.layer.scanlines * 100).toInt()}%", p.voxelAccent) { v ->
                        viewModel.updateLayer { it.copy(scanlines = v) }
                    }
                    FxSlider("VHS Jitter", state.layer.vhsJitter, 0f..1f, "${(state.layer.vhsJitter * 100).toInt()}%", p.voxelAccent) { v ->
                        viewModel.updateLayer { it.copy(vhsJitter = v) }
                    }
                    FxSlider("Halation Glow", state.layer.halationGlow, 0f..1f, "${(state.layer.halationGlow * 100).toInt()}%", p.voxelAccent) { v ->
                        viewModel.updateLayer { it.copy(halationGlow = v) }
                    }
                    FxSlider("Vignette", state.layer.vignette, 0f..1f, "${(state.layer.vignette * 100).toInt()}%", p.voxelAccent) { v ->
                        viewModel.updateLayer { it.copy(vignette = v) }
                    }
                    FxSlider("Loop Length", state.layer.durationSec, 2f..8f, String.format("%.1fs", state.layer.durationSec), p.beatsAccent) { v ->
                        viewModel.updateLayer { it.copy(durationSec = v) }
                    }
                }
            }

            // Beat Sync Mini Beat Bar
            Surface(
                color = p.surface,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, if (telemetry.isLoopPlaying) p.beatsAccent.copy(alpha = 0.55f) else p.bezel),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("BEAT SYNC REACTOR", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = p.beatsAccent)
                        Switch(
                            checked = state.layer.beatReactive,
                            onCheckedChange = { on -> viewModel.updateLayer { it.copy(beatReactive = on) } },
                            colors = SwitchDefaults.colors(checkedTrackColor = p.beatsAccent)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = { tick(); onToggleBeatLoop() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (telemetry.isLoopPlaying) p.coralAccent else p.surfaceElevated,
                                contentColor = if (telemetry.isLoopPlaying) Color.White else p.inkPrimary
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Rounded.GraphicEq, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (telemetry.isLoopPlaying) "Stop" else "Beat")
                        }
                        listOf("Kick" to 0, "Snare" to 1, "Synth" to 4).forEach { (label, idx) ->
                            Surface(
                                onClick = { tick(); onTriggerBeatPad(idx) },
                                color = p.well,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, p.bezel),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(label, style = MaterialTheme.typography.labelSmall, color = p.inkPrimary)
                                }
                            }
                        }
                    }
                }
            }

            // Export + Pipeline Row
            if (state.isRecordingVideo) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    LinearProgressIndicator(
                        progress = { state.videoProgress },
                        color = p.coralAccent,
                        trackColor = p.surfaceHigh,
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp))
                    )
                    Text(
                        "Encoding Motion FX MP4… ${(state.videoProgress * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = p.inkMuted
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        tick()
                        viewModel.exportMp4(
                            context = context,
                            fps = exportFps,
                            audioPcm = onBuildAudioPcm?.invoke(state.layer.durationSec)
                        )
                    },
                    enabled = !state.isRecordingVideo,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = p.coralAccent, contentColor = Color.White),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("motionfx_export_mp4")
                ) {
                    Icon(Icons.Rounded.MovieCreation, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Export MP4")
                }
                OutlinedButton(
                    onClick = {
                        tick()
                        onSendToReelCut(viewModel.renderCurrentFrameBitmap(640), state.layer.titleText.ifBlank { "Motion FX" })
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("motionfx_send_reelcut")
                ) {
                    Icon(Icons.Rounded.VideoLibrary, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Reel Cut")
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

@Composable
private fun FxSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    readout: String,
    accent: Color,
    onChange: (Float) -> Unit
) {
    val p = PixelDeckTheme.palette
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = p.inkSecondary)
            Text(readout, fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelSmall, color = accent)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = p.surfaceHigh
            )
        )
    }
}
