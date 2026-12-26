package com.example.ui.colorlab

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoAwesomeMosaic
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.MovieFilter
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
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
import com.example.data.model.COLOR_LAB_PRESETS
import com.example.data.model.COLOR_LAB_SAMPLE_MOODS
import com.example.data.model.parseHexColor
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LiquidGlassBackdrop
import com.example.ui.theme.LocalHapticsEnabled
import com.example.ui.theme.PixelDeckTheme

@Composable
fun ColorLabScreen(
    viewModel: ColorLabViewModel,
    onPullMosaic: () -> Bitmap,
    onPullVoxel: () -> Bitmap,
    onPullAtelier: () -> Bitmap,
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

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) viewModel.loadFromPhotoUri(context, uri)
    }

    // Seed with Mosaic render if opened empty so user can immediately grade!
    LaunchedEffect(Unit) {
        if (state.sourceBitmap == null) {
            runCatching { onPullMosaic() }.onSuccess { bmp ->
                viewModel.loadSourceBitmap(bmp, "Mosaic Poster")
            }
        }
    }

    LaunchedEffect(state.statusMessage) {
        state.statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.consumeMessage()
        }
    }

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
                IconButton(onClick = { tick(); onBack() }, modifier = Modifier.testTag("colorlab_back_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back), tint = p.inkPrimary)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Color Lab", style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), color = p.inkPrimary)
                    Text("Lightroom-style grading · ${state.sourceLabel}", style = MaterialTheme.typography.labelSmall, color = p.inkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                IconButton(onClick = { tick(); viewModel.saveToVault() }, modifier = Modifier.testTag("colorlab_save_vault")) {
                    Icon(Icons.Rounded.BookmarkAdd, contentDescription = "Save grade to Hub Vault", tint = p.beatsAccent)
                }
                IconButton(onClick = { tick(); viewModel.toggleBeforeAfter() }, modifier = Modifier.testTag("colorlab_compare_toggle")) {
                    Icon(Icons.Rounded.Compare, contentDescription = "Toggle Before/After split", tint = if (state.showBeforeAfter) p.beatsAccent else p.inkMuted)
                }
                IconButton(onClick = { tick(); viewModel.resetGrade() }, modifier = Modifier.testTag("colorlab_reset_button")) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Reset sliders", tint = p.inkSecondary)
                }
            }

            if (!state.errorMessage.isNullOrBlank()) {
                Surface(color = p.error.copy(alpha = 0.14f), shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, p.error.copy(alpha = 0.5f)), modifier = Modifier.fillMaxWidth()) {
                    Text(state.errorMessage.orEmpty(), style = MaterialTheme.typography.bodySmall, color = p.error, modifier = Modifier.padding(12.dp))
                }
            }

            // Source switcher row (Photo Picker + Live Studio pulls)
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = false,
                    onClick = { tick(); photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    leadingIcon = { Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Photo", style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("colorlab_pick_photo")
                )
                FilterChip(
                    selected = state.sourceLabel == "Mosaic Poster",
                    onClick = { tick(); viewModel.loadSourceBitmap(onPullMosaic(), "Mosaic Poster") },
                    leadingIcon = { Icon(Icons.Rounded.AutoAwesomeMosaic, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Mosaic", style = MaterialTheme.typography.labelSmall) }
                )
                FilterChip(
                    selected = state.sourceLabel == "Voxel 3D",
                    onClick = { tick(); viewModel.loadSourceBitmap(onPullVoxel(), "Voxel 3D") },
                    leadingIcon = { Icon(Icons.Rounded.ViewInAr, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Voxel 3D", style = MaterialTheme.typography.labelSmall) }
                )
                FilterChip(
                    selected = state.sourceLabel == "Atelier Art",
                    onClick = { tick(); viewModel.loadSourceBitmap(onPullAtelier(), "Atelier Art") },
                    leadingIcon = { Icon(Icons.Rounded.Brush, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Atelier", style = MaterialTheme.typography.labelSmall) }
                )
            }

            // Interactive Before/After grading preview viewport
            Surface(
                color = p.well,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, p.bezel),
                modifier = Modifier.fillMaxWidth().aspectRatio(1f)
            ) {
                val src = state.sourceBitmap
                val graded = state.gradedBitmap ?: src
                if (src != null && graded != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(state.showBeforeAfter) {
                                if (state.showBeforeAfter) {
                                    detectHorizontalDragGestures { change, _ ->
                                        change.consume()
                                        viewModel.onSplitPosChange(change.position.x / size.width.toFloat())
                                    }
                                }
                            }
                            .testTag("colorlab_viewport")
                    ) {
                        val gradedImg = remember(graded) { graded.asImageBitmap() }
                        val rawImg = remember(src) { src.asImageBitmap() }

                        Image(
                            bitmap = gradedImg,
                            contentDescription = "Graded preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        if (state.showBeforeAfter) {
                            Image(
                                bitmap = rawImg,
                                contentDescription = "Original before image",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .drawWithContent {
                                        clipRect(right = size.width * state.splitPos) {
                                            this@drawWithContent.drawContent()
                                        }
                                    }
                            )
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val x = size.width * state.splitPos
                                drawLine(Color.White, Offset(x, 0f), Offset(x, size.height), strokeWidth = 3f)
                                drawCircle(Color.White, radius = 16f, center = Offset(x, size.height / 2f))
                                drawCircle(Color(0xFF0B0F1A), radius = 10f, center = Offset(x, size.height / 2f))
                            }
                            Surface(
                                color = Color(0xAA070A12),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.align(Alignment.TopStart).padding(10.dp)
                            ) {
                                Text("BEFORE", style = MaterialTheme.typography.labelSmall, color = Color.White, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                            }
                            Surface(
                                color = Color(0xAA070A12),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.align(Alignment.TopEnd).padding(10.dp)
                            ) {
                                Text("AFTER · ${state.grade.name.uppercase()}", style = MaterialTheme.typography.labelSmall, color = p.beatsAccent, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                            }
                        }
                    }
                }
            }

            // Live RGB Histogram Card
            Surface(color = p.surface, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, p.bezel), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("LIVE RGB HISTOGRAM", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = p.inkSecondary)
                        Text("Drag split line on image", style = MaterialTheme.typography.labelSmall, color = p.inkMuted)
                    }
                    RgbHistogramCanvas(state.histogram, modifier = Modifier.fillMaxWidth().height(54.dp))
                }
            }

            // 8 One-tap LUT Presets
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("FILM & CONSOLE LUT PRESETS", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = p.inkMuted)
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    COLOR_LAB_PRESETS.forEach { preset ->
                        val selected = state.selectedPresetId == preset.id
                        val accent = remember(preset.accentHex) { parseHexColor(preset.accentHex) }
                        FilterChip(
                            selected = selected,
                            onClick = { tick(); viewModel.applyPreset(preset) },
                            label = { Text(preset.label, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = p.surface,
                                selectedContainerColor = accent.copy(alpha = 0.22f),
                                selectedLabelColor = accent,
                                labelColor = p.inkSecondary
                            ),
                            modifier = Modifier.testTag("colorlab_preset_${preset.id}")
                        )
                    }
                }
            }

            // AI Auto-Grade Mood Card
            Surface(color = p.surface, shape = RoundedCornerShape(20.dp), border = BorderStroke(1.dp, p.bezel), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("AI MOOD GRADE", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = p.mosaicAccent)
                    OutlinedTextField(
                        value = state.moodPrompt,
                        onValueChange = viewModel::onMoodPromptChange,
                        placeholder = { Text("e.g. Moody rainy Tokyo midnight") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = p.mosaicAccent,
                            unfocusedBorderColor = p.bezel,
                            focusedContainerColor = p.well,
                            unfocusedContainerColor = p.well,
                            focusedTextColor = p.inkPrimary,
                            unfocusedTextColor = p.inkPrimary
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("colorlab_mood_input")
                    )
                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        COLOR_LAB_SAMPLE_MOODS.forEach { sample ->
                            FilterChip(
                                selected = state.moodPrompt == sample,
                                onClick = { tick(); viewModel.onMoodPromptChange(sample) },
                                label = { Text(sample, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                    Button(
                        onClick = { tick(); viewModel.generateAiLook() },
                        enabled = !state.isGeneratingAiLook,
                        colors = ButtonDefaults.buttonColors(containerColor = p.mosaicAccent, contentColor = onAccent),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("colorlab_ai_grade_button")
                    ) {
                        if (state.isGeneratingAiLook) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = onAccent)
                            Spacer(Modifier.width(8.dp))
                            Text("Dialing sliders...")
                        } else {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Auto-Grade with AI")
                        }
                    }
                }
            }

            // Precision Grading Sliders Deck
            Surface(color = p.surface, shape = RoundedCornerShape(20.dp), border = BorderStroke(1.dp, p.bezel), modifier = Modifier.fillMaxWidth()) {
                val g = state.grade
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("COLOR & TEXTURE DECK", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = p.beatsAccent)
                    GradeSlider("Exposure", g.exposure, -1f..1f, p.beatsAccent) { v -> viewModel.updateGrade { it.copy(exposure = v) } }
                    GradeSlider("Contrast", g.contrast, -1f..1f, p.beatsAccent) { v -> viewModel.updateGrade { it.copy(contrast = v) } }
                    GradeSlider("Warmth", g.warmth, -1f..1f, p.mosaicAccent) { v -> viewModel.updateGrade { it.copy(warmth = v) } }
                    GradeSlider("Tint", g.tint, -1f..1f, p.coralAccent) { v -> viewModel.updateGrade { it.copy(tint = v) } }
                    GradeSlider("Saturation", g.saturation, -1f..1f, p.voxelAccent) { v -> viewModel.updateGrade { it.copy(saturation = v) } }
                    GradeSlider("Shadows", g.shadows, -1f..1f, p.inkSecondary) { v -> viewModel.updateGrade { it.copy(shadows = v) } }
                    GradeSlider("Vignette", g.vignette, 0f..1f, p.inkSecondary) { v -> viewModel.updateGrade { it.copy(vignette = v) } }
                    GradeSlider("Film Grain", g.grain, 0f..1f, p.mosaicAccent) { v -> viewModel.updateGrade { it.copy(grain = v) } }
                    GradeSlider("CRT Glow", g.crtGlow, 0f..1f, p.voxelAccent) { v -> viewModel.updateGrade { it.copy(crtGlow = v) } }
                }
            }

            // Export & Cross-Studio Pipeline
            Surface(color = p.surface, shape = RoundedCornerShape(20.dp), border = BorderStroke(1.dp, p.bezel), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("EXPORT & PIPELINE", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = p.coralAccent)
                    Button(
                        onClick = { tick(); viewModel.exportPng(context) },
                        enabled = !state.isExporting && state.sourceBitmap != null,
                        colors = ButtonDefaults.buttonColors(containerColor = p.coralAccent, contentColor = onAccent),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("colorlab_export_png")
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Save Graded PNG")
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                tick()
                                viewModel.latestGradedBitmap()?.let { onSendToMotionFx(it, "Graded ${state.grade.name}") }
                            },
                            enabled = state.sourceBitmap != null,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, p.voxelAccent.copy(alpha = 0.7f)),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("colorlab_send_motionfx")
                        ) {
                            Icon(Icons.Rounded.MovieFilter, contentDescription = null, tint = p.voxelAccent, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Motion FX", color = p.voxelAccent, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                tick()
                                viewModel.latestGradedBitmap()?.let { onSendToReelCut(it, state.grade.name) }
                            },
                            enabled = state.sourceBitmap != null,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, p.beatsAccent.copy(alpha = 0.7f)),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("colorlab_send_reelcut")
                        ) {
                            Icon(Icons.Rounded.VideoLibrary, contentDescription = null, tint = p.beatsAccent, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Reel Cut", color = p.beatsAccent, maxLines = 1)
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }

        SnackbarHost(hostState = snackbarHostState, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp))
    }
}

@Composable
private fun GradeSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    accent: Color,
    onChange: (Float) -> Unit
) {
    val p = PixelDeckTheme.palette
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = p.inkSecondary, modifier = Modifier.width(68.dp), maxLines = 1)
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent, inactiveTrackColor = p.surfaceHigh),
            modifier = Modifier.weight(1f)
        )
        Text(
            text = "${if (value >= 0f && range.start < 0f) "+" else ""}${(value * 100).toInt()}",
            fontFamily = JetBrainsMonoFontFamily,
            style = MaterialTheme.typography.labelSmall,
            color = accent,
            modifier = Modifier.width(36.dp)
        )
    }
}

@Composable
private fun RgbHistogramCanvas(data: RgbHistogramData, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.clip(RoundedCornerShape(10.dp)).background(Color(0xFF0A0E17))) {
        fun drawChannel(bins: FloatArray, color: Color) {
            if (bins.isEmpty()) return
            val path = Path().apply {
                moveTo(0f, size.height)
                bins.forEachIndexed { idx, v ->
                    val x = (idx.toFloat() / (bins.size - 1)) * size.width
                    val y = size.height - v.coerceIn(0f, 1f) * (size.height - 6f)
                    lineTo(x, y)
                }
                lineTo(size.width, size.height)
                close()
            }
            drawPath(path, color.copy(alpha = 0.36f))
        }
        drawChannel(data.r, Color(0xFFFF5E6C))
        drawChannel(data.g, Color(0xFF35F2B8))
        drawChannel(data.b, Color(0xFF5B9DFF))
    }
}
