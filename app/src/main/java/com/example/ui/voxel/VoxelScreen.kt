package com.example.ui.voxel

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sync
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
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.VOXEL_SAMPLE_PROMPTS
import com.example.data.model.VOXEL_STARTER_SAMPLES
import com.example.data.model.VoxelLightingMood
import com.example.data.model.VoxelRenderMode
import com.example.ui.theme.LocalHapticsEnabled
import com.example.ui.theme.PixelDeckTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoxelScreen(
    viewModel: VoxelViewModel,
    isExpanded: Boolean,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val clipboardManager = LocalClipboardManager.current
    val p = PixelDeckTheme.palette
    val haptic = LocalHapticFeedback.current
    val hapticsOn = LocalHapticsEnabled.current

    fun tick() {
        if (hapticsOn) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    if (state.isExpandedPreview) {
        BackHandler { viewModel.toggleExpandedPreview() }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.onPhotoPicked(uri)
        }
    }

    LaunchedEffect(state.statusMessage) {
        val msg = state.statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeMessage()
        }
    }

    Box(modifier = modifier.fillMaxSize().background(p.chassis)) {
        if (state.isExpandedPreview && state.boxes.isNotEmpty()) {
            VoxelPreviewStage(
                state = state,
                viewModel = viewModel,
                onHapticTick = ::tick,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp)
            )
        } else if (isExpanded) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(0.42f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    VoxelStudioHeader(state = state)
                    VoxelErrorBanner(state.errorMessage, viewModel::dismissError)
                    VoxelModeControlsCard(
                        state = state,
                        viewModel = viewModel,
                        onHapticTick = ::tick,
                        onUploadPhoto = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                    )
                    VoxelStarterCarousel(state, viewModel, ::tick)
                }
                Column(
                    modifier = Modifier
                        .weight(0.58f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    VoxelPreviewStage(
                        state = state,
                        viewModel = viewModel,
                        onHapticTick = ::tick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(450.dp)
                    )
                    VoxelRigControlsCard(state, viewModel, ::tick)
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
                VoxelStudioHeader(state = state)
                VoxelErrorBanner(state.errorMessage, viewModel::dismissError)
                VoxelPreviewStage(
                    state = state,
                    viewModel = viewModel,
                    onHapticTick = ::tick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(330.dp)
                )
                VoxelRigControlsCard(state, viewModel, ::tick)
                VoxelModeControlsCard(
                    state = state,
                    viewModel = viewModel,
                    onHapticTick = ::tick,
                    onUploadPhoto = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                )
                VoxelStarterCarousel(state, viewModel, ::tick)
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

    if (state.showCodeSheet && state.generatedHtml != null) {
        ModalBottomSheet(
            onDismissRequest = { viewModel.setCodeSheetVisible(false) },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = p.surface,
            contentColor = p.inkPrimary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Standalone HTML / Three.js", style = MaterialTheme.typography.titleLarge, color = p.inkPrimary)
                        Text("Share or open this diorama in any desktop browser", style = MaterialTheme.typography.bodySmall, color = p.inkMuted)
                    }
                    Row {
                        IconButton(
                            onClick = {
                                tick()
                                clipboardManager.setText(AnnotatedString(state.generatedHtml.orEmpty()))
                                viewModel.setCodeSheetVisible(false)
                            },
                            modifier = Modifier.testTag("voxel_copy_code_button")
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = stringResource(R.string.cd_copy_code), tint = p.voxelAccent)
                        }
                        IconButton(onClick = { viewModel.setCodeSheetVisible(false) }) {
                            Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_close), tint = p.inkSecondary)
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(320.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(p.well)
                        .border(1.dp, p.bezel, RoundedCornerShape(14.dp))
                        .verticalScroll(rememberScrollState())
                        .padding(12.dp)
                ) {
                    Text(
                        text = state.generatedHtml.orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        color = p.inkSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun VoxelStudioHeader(state: VoxelUiState) {
    val p = PixelDeckTheme.palette
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(p.voxelAccent)
                )
                Text(
                    text = "VOXEL STUDIO · ${state.lightingMood.label.uppercase()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = p.voxelAccent
                )
            }
            Text(
                text = state.sceneTitle.ifBlank { "Untitled Diorama" },
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                color = p.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Surface(
            color = p.voxelAccent.copy(alpha = 0.14f),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, p.voxelAccent.copy(alpha = 0.35f))
        ) {
            Text(
                text = "${state.blockCount} VOX",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = p.voxelAccent,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
private fun VoxelErrorBanner(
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
private fun VoxelPreviewStage(
    state: VoxelUiState,
    viewModel: VoxelViewModel,
    onHapticTick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val p = PixelDeckTheme.palette
    val overlayBg = Color(0xFF0A0E16).copy(alpha = 0.78f)
    val overlayBorder = Color.White.copy(alpha = 0.14f)

    Surface(
        color = p.well,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (state.boxes.isNotEmpty()) p.voxelAccent.copy(alpha = 0.55f) else p.bezel
        ),
        modifier = modifier
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            when {
                state.isSynthesizingScene -> {
                    Column(
                        modifier = Modifier.align(Alignment.Center).padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(color = p.voxelAccent)
                        Text(
                            text = "Architecting 3D Diorama...",
                            style = MaterialTheme.typography.titleMedium,
                            color = p.inkPrimary
                        )
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(0.75f).clip(CircleShape),
                            color = p.voxelAccent,
                            trackColor = p.surfaceElevated
                        )
                        Text(
                            text = "${state.streamedChars} chars received from Gemini",
                            style = MaterialTheme.typography.labelSmall,
                            color = p.voxelAccent
                        )
                    }
                }
                state.boxes.isNotEmpty() -> {
                    NativeVoxelCanvas(
                        boxes = state.boxes,
                        mood = state.lightingMood,
                        autoRotate = state.autoRotate,
                        showWireframe = state.showWireframe,
                        explodeAmount = state.explodeAmount,
                        resetNonce = state.cameraResetNonce,
                        modifier = Modifier.fillMaxSize()
                    )

                    // Floating Nomad/Spline-style top-right viewport toolbar
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(overlayBg)
                            .border(1.dp, overlayBorder, RoundedCornerShape(14.dp)),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { onHapticTick(); viewModel.triggerCameraReset() },
                            modifier = Modifier.testTag("voxel_reset_camera_button")
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.cd_reset_camera), tint = Color.White)
                        }
                        IconButton(
                            onClick = { onHapticTick(); viewModel.toggleWireframe() },
                            modifier = Modifier.testTag("voxel_wireframe_button")
                        ) {
                            Icon(
                                Icons.Rounded.GridOn,
                                contentDescription = "Toggle wireframe edges",
                                tint = if (state.showWireframe) p.voxelAccent else Color.White.copy(alpha = 0.55f)
                            )
                        }
                        IconButton(
                            onClick = { onHapticTick(); viewModel.toggleAutoRotate() },
                            modifier = Modifier.testTag("voxel_autorotate_button")
                        ) {
                            Icon(
                                Icons.Rounded.Sync,
                                contentDescription = stringResource(R.string.cd_auto_rotate),
                                tint = if (state.autoRotate) p.voxelAccent else Color.White.copy(alpha = 0.55f)
                            )
                        }
                        IconButton(
                            onClick = { onHapticTick(); viewModel.setCodeSheetVisible(true) },
                            modifier = Modifier.testTag("voxel_inspect_code_button")
                        ) {
                            Icon(Icons.Rounded.Code, contentDescription = stringResource(R.string.cd_inspect_code), tint = Color.White)
                        }
                        IconButton(
                            onClick = { onHapticTick(); viewModel.saveCurrentScene() },
                            modifier = Modifier.testTag("voxel_save_scene_button")
                        ) {
                            Icon(Icons.Rounded.BookmarkAdd, contentDescription = stringResource(R.string.cd_save), tint = p.voxelAccent)
                        }
                        IconButton(
                            onClick = { onHapticTick(); viewModel.toggleExpandedPreview() },
                            modifier = Modifier.testTag("voxel_fullscreen_button")
                        ) {
                            Icon(
                                if (state.isExpandedPreview) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                                contentDescription = stringResource(R.string.cd_fullscreen),
                                tint = Color.White
                            )
                        }
                    }

                    // Bottom scene info pill
                    Surface(
                        color = overlayBg,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, overlayBorder),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(10.dp)
                    ) {
                        Text(
                            text = "Native 60fps · Drag to orbit · Pinch to zoom",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
                else -> {
                    Column(
                        modifier = Modifier.align(Alignment.Center).padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.ViewInAr, contentDescription = null, tint = p.voxelAccent, modifier = Modifier.size(36.dp))
                        Text("Interactive 3D Voxel Stage", style = MaterialTheme.typography.titleMedium, color = p.inkPrimary)
                        Text(
                            "Build an AI diorama or sculpt any photo locally into 3D.",
                            style = MaterialTheme.typography.bodySmall,
                            color = p.inkMuted
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VoxelRigControlsCard(
    state: VoxelUiState,
    viewModel: VoxelViewModel,
    onHapticTick: () -> Unit
) {
    val p = PixelDeckTheme.palette
    Surface(
        color = p.surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, p.bezel),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("LIGHTING & STAGE RIG", style = MaterialTheme.typography.labelSmall, color = p.voxelAccent)
                Text(
                    text = if (state.showWireframe) "Edges On" else "Edges Off",
                    style = MaterialTheme.typography.labelSmall,
                    color = p.inkMuted
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                VoxelLightingMood.entries.forEach { mood ->
                    FilterChip(
                        selected = state.lightingMood == mood,
                        onClick = { onHapticTick(); viewModel.onLightingMoodSelected(mood) },
                        label = { Text(mood.label, style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = p.surfaceElevated,
                            selectedContainerColor = p.voxelAccent.copy(alpha = 0.22f),
                            selectedLabelColor = p.voxelAccent,
                            labelColor = p.inkSecondary
                        ),
                        modifier = Modifier.testTag("voxel_mood_${mood.name}")
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Rounded.Layers, contentDescription = null, tint = p.voxelAccent, modifier = Modifier.size(18.dp))
                Text("Explode", style = MaterialTheme.typography.labelSmall, color = p.inkSecondary)
                Slider(
                    value = state.explodeAmount,
                    onValueChange = viewModel::onExplodeChange,
                    valueRange = 0f..1f,
                    colors = SliderDefaults.colors(
                        thumbColor = p.voxelAccent,
                        activeTrackColor = p.voxelAccent,
                        inactiveTrackColor = p.surfaceHigh
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("voxel_explode_slider")
                )
                Text("${(state.explodeAmount * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = p.voxelAccent)
            }
        }
    }
}

@Composable
private fun VoxelModeControlsCard(
    state: VoxelUiState,
    viewModel: VoxelViewModel,
    onHapticTick: () -> Unit,
    onUploadPhoto: () -> Unit
) {
    val p = PixelDeckTheme.palette
    val onAccent = if (p.isDark) Color(0xFF070A0F) else Color.White

    Surface(
        color = p.surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, p.bezel),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    VoxelRenderMode.entries.forEach { mode ->
                        FilterChip(
                            selected = state.mode == mode,
                            onClick = { onHapticTick(); viewModel.onModeSelected(mode) },
                            label = { Text(mode.label, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = p.well,
                                selectedContainerColor = p.voxelAccent.copy(alpha = 0.22f),
                                selectedLabelColor = p.voxelAccent,
                                labelColor = p.inkSecondary
                            ),
                            modifier = Modifier.testTag("voxel_mode_${mode.name}")
                        )
                    }
                }
                FilledTonalIconButton(
                    onClick = { onHapticTick(); onUploadPhoto() },
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = p.surfaceElevated,
                        contentColor = p.voxelAccent
                    ),
                    modifier = Modifier.testTag("voxel_upload_photo_button")
                ) {
                    Icon(
                        Icons.Rounded.AddPhotoAlternate,
                        contentDescription = stringResource(R.string.cd_upload_photo)
                    )
                }
            }

            // Reference thumbnail bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(p.well)
                    .border(1.dp, p.bezel.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                    .padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(p.surfaceElevated),
                    contentAlignment = Alignment.Center
                ) {
                    if (state.referenceBitmap != null) {
                        Image(
                            bitmap = state.referenceBitmap.asImageBitmap(),
                            contentDescription = "Active reference image",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(Icons.Rounded.ViewInAr, contentDescription = null, tint = p.inkMuted)
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = state.referenceSourceLabel,
                        style = MaterialTheme.typography.titleSmall,
                        color = p.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (state.mode == VoxelRenderMode.PHOTO_SCULPT) {
                            "Instant on-device heightmap sculpt"
                        } else if (state.useReferenceWithAi) {
                            "Reference guides Gemini blueprint"
                        } else {
                            "Text-only Gemini blueprint"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = p.inkMuted
                    )
                }
                if (state.mode == VoxelRenderMode.AI_DIORAMA && state.referenceBitmap != null) {
                    Switch(
                        checked = state.useReferenceWithAi,
                        onCheckedChange = viewModel::onUseReferenceWithAiToggle,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = onAccent,
                            checkedTrackColor = p.voxelAccent
                        )
                    )
                }
            }

            if (state.mode == VoxelRenderMode.AI_DIORAMA) {
                OutlinedTextField(
                    value = state.promptInput,
                    onValueChange = viewModel::onPromptChange,
                    label = { Text("Describe your 3D voxel diorama") },
                    maxLines = 3,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = p.voxelAccent,
                        unfocusedBorderColor = p.bezel,
                        focusedContainerColor = p.well,
                        unfocusedContainerColor = p.well,
                        focusedTextColor = p.inkPrimary,
                        unfocusedTextColor = p.inkPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("voxel_prompt_input")
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VOXEL_SAMPLE_PROMPTS.forEach { sample ->
                        FilterChip(
                            selected = state.promptInput == sample,
                            onClick = { onHapticTick(); viewModel.applySamplePrompt(sample) },
                            label = {
                                Text(
                                    sample.take(28) + if (sample.length > 28) "…" else "",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = p.surfaceElevated,
                                selectedContainerColor = p.voxelAccent.copy(alpha = 0.2f),
                                selectedLabelColor = p.voxelAccent,
                                labelColor = p.inkSecondary
                            )
                        )
                    }
                }

                Button(
                    onClick = { onHapticTick(); viewModel.buildAiDiorama() },
                    enabled = !state.isSynthesizingScene,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = p.voxelAccent,
                        contentColor = onAccent
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("voxel_build_scene_button")
                ) {
                    if (state.isSynthesizingScene) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = onAccent)
                        Spacer(Modifier.width(8.dp))
                        Text("Building Diorama...")
                    } else {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Build AI 3D Diorama")
                    }
                }
            } else {
                Column {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Grid Resolution", style = MaterialTheme.typography.labelSmall, color = p.inkMuted)
                        Text("${state.sculptGridSize}×${state.sculptGridSize}", style = MaterialTheme.typography.labelSmall, color = p.voxelAccent)
                    }
                    Slider(
                        value = state.sculptGridSize.toFloat(),
                        onValueChange = { viewModel.onSculptGridSizeChange(it.toInt()) },
                        valueRange = 12f..24f,
                        steps = 5,
                        colors = SliderDefaults.colors(
                            thumbColor = p.voxelAccent,
                            activeTrackColor = p.voxelAccent,
                            inactiveTrackColor = p.surfaceHigh
                        )
                    )
                }
                Column {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Relief Extrusion Depth", style = MaterialTheme.typography.labelSmall, color = p.inkMuted)
                        Text("${state.sculptDepth} layers", style = MaterialTheme.typography.labelSmall, color = p.voxelAccent)
                    }
                    Slider(
                        value = state.sculptDepth.toFloat(),
                        onValueChange = { viewModel.onSculptDepthChange(it.toInt()) },
                        valueRange = 3f..10f,
                        steps = 6,
                        colors = SliderDefaults.colors(
                            thumbColor = p.voxelAccent,
                            activeTrackColor = p.voxelAccent,
                            inactiveTrackColor = p.surfaceHigh
                        )
                    )
                }
                Button(
                    onClick = { onHapticTick(); viewModel.sculptFromReference(silent = false) },
                    enabled = state.referenceBitmap != null,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = p.voxelAccent,
                        contentColor = onAccent
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("voxel_sculpt_now_button")
                ) {
                    Icon(Icons.Rounded.ViewInAr, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Sculpt Photo to 3D")
                }
            }
        }
    }
}

@Composable
private fun VoxelStarterCarousel(
    state: VoxelUiState,
    viewModel: VoxelViewModel,
    onHapticTick: () -> Unit
) {
    val p = PixelDeckTheme.palette
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "STARTER EXAMPLES · TAP TO SCULPT OR REMIX",
            style = MaterialTheme.typography.labelSmall,
            color = p.inkMuted
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            VOXEL_STARTER_SAMPLES.forEach { sample ->
                val selected = state.selectedStarterId == sample.id
                val previewPainter = if (LocalInspectionMode.current) {
                    painterResource(sample.drawableRes)
                } else {
                    null
                }
                Surface(
                    color = p.surface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) p.voxelAccent else p.bezel
                    ),
                    modifier = Modifier
                        .width(142.dp)
                        .clickable { onHapticTick(); viewModel.selectStarterSample(sample, autoSculpt = true) }
                        .testTag("voxel_starter_${sample.id}")
                ) {
                    Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        AsyncImage(
                            model = sample.drawableRes,
                            contentDescription = sample.title,
                            placeholder = previewPainter,
                            error = previewPainter,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(4f / 3f)
                                .clip(RoundedCornerShape(8.dp))
                        )
                        Text(
                            text = sample.title,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) p.voxelAccent else p.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
