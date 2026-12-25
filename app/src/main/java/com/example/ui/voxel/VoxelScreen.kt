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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.VOXEL_SAMPLE_PROMPTS
import com.example.data.model.VOXEL_STARTER_SAMPLES
import com.example.data.model.VoxelLightingMood
import com.example.data.model.VoxelRenderMode
import com.example.ui.theme.ConsoleBezel
import com.example.ui.theme.ConsoleChassis
import com.example.ui.theme.ConsoleSurface
import com.example.ui.theme.ConsoleSurfaceElevated
import com.example.ui.theme.ConsoleWell
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.VoxelCobalt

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

    Box(modifier = modifier.fillMaxSize().background(ConsoleChassis)) {
        if (state.isExpandedPreview && state.generatedHtml != null) {
            VoxelPreviewStage(
                state = state,
                viewModel = viewModel,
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
                        .weight(0.44f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    VoxelErrorBanner(state.errorMessage, viewModel::dismissError)
                    VoxelModeControlsCard(
                        state = state,
                        viewModel = viewModel,
                        onUploadPhoto = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                    )
                    VoxelStarterCarousel(state, viewModel)
                }
                Column(
                    modifier = Modifier
                        .weight(0.56f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    VoxelPreviewStage(
                        state = state,
                        viewModel = viewModel,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(440.dp)
                    )
                    VoxelRigControlsCard(state, viewModel)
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
                VoxelErrorBanner(state.errorMessage, viewModel::dismissError)
                VoxelPreviewStage(
                    state = state,
                    viewModel = viewModel,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(315.dp)
                )
                VoxelRigControlsCard(state, viewModel)
                VoxelModeControlsCard(
                    state = state,
                    viewModel = viewModel,
                    onUploadPhoto = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                )
                VoxelStarterCarousel(state, viewModel)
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
            containerColor = ConsoleSurface,
            contentColor = InkPrimary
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
                    Text("Runnable HTML / Three.js", style = MaterialTheme.typography.titleLarge, color = InkPrimary)
                    Row {
                        IconButton(
                            onClick = {
                                clipboardManager.setText(AnnotatedString(state.generatedHtml.orEmpty()))
                                viewModel.setCodeSheetVisible(false)
                            },
                            modifier = Modifier.testTag("voxel_copy_code_button")
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = stringResource(R.string.cd_copy_code), tint = VoxelCobalt)
                        }
                        IconButton(onClick = { viewModel.setCodeSheetVisible(false) }) {
                            Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_close), tint = InkSecondary)
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(ConsoleWell)
                        .border(1.dp, ConsoleBezel, RoundedCornerShape(12.dp))
                        .verticalScroll(rememberScrollState())
                        .padding(12.dp)
                ) {
                    Text(
                        text = state.generatedHtml.orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        color = InkSecondary
                    )
                }
            }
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
    modifier: Modifier = Modifier
) {
    Surface(
        color = ConsoleWell,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, if (state.generatedHtml != null) VoxelCobalt.copy(alpha = 0.6f) else ConsoleBezel),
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
                        CircularProgressIndicator(color = VoxelCobalt)
                        Text(
                            text = "Designing 3D Voxel Blueprint...",
                            style = MaterialTheme.typography.titleMedium,
                            color = InkPrimary
                        )
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(0.75f).clip(CircleShape),
                            color = VoxelCobalt,
                            trackColor = ConsoleSurfaceElevated
                        )
                        Text(
                            text = "${state.streamedChars} chars streamed from Gemini (free tier)",
                            style = MaterialTheme.typography.labelSmall,
                            color = VoxelCobalt
                        )
                    }
                }
                state.generatedHtml != null -> {
                    VoxelWebViewPreview(
                        html = state.generatedHtml,
                        autoRotate = state.autoRotate,
                        mood = state.lightingMood,
                        explodeAmount = state.explodeAmount,
                        resetNonce = state.cameraResetNonce,
                        onError = viewModel::onWebViewError,
                        modifier = Modifier.fillMaxSize()
                    )
                    // Floating control toolbar
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(ConsoleWell.copy(alpha = 0.84f))
                            .border(1.dp, ConsoleBezel, RoundedCornerShape(14.dp)),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = viewModel::triggerCameraReset,
                            modifier = Modifier.testTag("voxel_reset_camera_button")
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.cd_reset_camera), tint = InkPrimary)
                        }
                        IconButton(
                            onClick = viewModel::toggleAutoRotate,
                            modifier = Modifier.testTag("voxel_autorotate_button")
                        ) {
                            Icon(
                                Icons.Rounded.Sync,
                                contentDescription = stringResource(R.string.cd_auto_rotate),
                                tint = if (state.autoRotate) VoxelCobalt else InkMuted
                            )
                        }
                        IconButton(
                            onClick = { viewModel.setCodeSheetVisible(true) },
                            modifier = Modifier.testTag("voxel_inspect_code_button")
                        ) {
                            Icon(Icons.Rounded.Code, contentDescription = stringResource(R.string.cd_inspect_code), tint = InkPrimary)
                        }
                        IconButton(
                            onClick = viewModel::saveCurrentScene,
                            modifier = Modifier.testTag("voxel_save_scene_button")
                        ) {
                            Icon(Icons.Rounded.BookmarkAdd, contentDescription = stringResource(R.string.cd_save), tint = VoxelCobalt)
                        }
                        IconButton(
                            onClick = viewModel::toggleExpandedPreview,
                            modifier = Modifier.testTag("voxel_fullscreen_button")
                        ) {
                            Icon(
                                if (state.isExpandedPreview) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                                contentDescription = stringResource(R.string.cd_fullscreen),
                                tint = InkPrimary
                            )
                        }
                    }

                    // Bottom scene badge
                    Surface(
                        color = ConsoleWell.copy(alpha = 0.78f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(10.dp)
                    ) {
                        Text(
                            text = if (!state.webViewError.isNullOrBlank()) {
                                "Preview warning: ${state.webViewError}"
                            } else {
                                "${state.sceneTitle} · ${state.blockCount} blocks"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (!state.webViewError.isNullOrBlank()) {
                                MaterialTheme.colorScheme.error
                            } else {
                                InkSecondary
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
                else -> {
                    Column(
                        modifier = Modifier.align(Alignment.Center).padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.ViewInAr, contentDescription = null, tint = VoxelCobalt, modifier = Modifier.size(34.dp))
                        Text("Interactive 3D Voxel Stage", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                        Text(
                            "Build a free AI diorama or sculpt any photo locally into 3D.",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkMuted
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
    viewModel: VoxelViewModel
) {
    Surface(
        color = ConsoleSurface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, ConsoleBezel),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("LIVE STAGE RIG", style = MaterialTheme.typography.labelSmall, color = VoxelCobalt)
                Text("Drag to orbit · Pinch to zoom", style = MaterialTheme.typography.labelSmall, color = InkMuted)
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
                        onClick = { viewModel.onLightingMoodSelected(mood) },
                        label = { Text(mood.label, style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = ConsoleSurfaceElevated,
                            selectedContainerColor = VoxelCobalt.copy(alpha = 0.22f),
                            selectedLabelColor = VoxelCobalt,
                            labelColor = InkSecondary
                        ),
                        modifier = Modifier.testTag("voxel_mood_${mood.name}")
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Rounded.Layers, contentDescription = null, tint = VoxelCobalt, modifier = Modifier.size(18.dp))
                Text("Explode", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                Slider(
                    value = state.explodeAmount,
                    onValueChange = viewModel::onExplodeChange,
                    valueRange = 0f..1f,
                    colors = SliderDefaults.colors(thumbColor = VoxelCobalt, activeTrackColor = VoxelCobalt),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("voxel_explode_slider")
                )
                Text("${(state.explodeAmount * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = VoxelCobalt)
            }
        }
    }
}

@Composable
private fun VoxelModeControlsCard(
    state: VoxelUiState,
    viewModel: VoxelViewModel,
    onUploadPhoto: () -> Unit
) {
    Surface(
        color = ConsoleSurface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, ConsoleBezel),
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
                            onClick = { viewModel.onModeSelected(mode) },
                            label = { Text(mode.label, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = ConsoleWell,
                                selectedContainerColor = VoxelCobalt.copy(alpha = 0.22f),
                                selectedLabelColor = VoxelCobalt,
                                labelColor = InkSecondary
                            ),
                            modifier = Modifier.testTag("voxel_mode_${mode.name}")
                        )
                    }
                }
                FilledTonalIconButton(
                    onClick = onUploadPhoto,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = ConsoleSurfaceElevated,
                        contentColor = VoxelCobalt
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
                    .background(ConsoleWell)
                    .padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(ConsoleSurfaceElevated),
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
                        Icon(Icons.Rounded.ViewInAr, contentDescription = null, tint = InkMuted)
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = state.referenceSourceLabel,
                        style = MaterialTheme.typography.titleSmall,
                        color = InkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (state.mode == VoxelRenderMode.PHOTO_SCULPT) {
                            "100% local & offline · zero AI cost"
                        } else if (state.useReferenceWithAi) {
                            "Image guides Gemini blueprint"
                        } else {
                            "Text-only Gemini blueprint"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = InkMuted
                    )
                }
                if (state.mode == VoxelRenderMode.AI_DIORAMA && state.referenceBitmap != null) {
                    Switch(
                        checked = state.useReferenceWithAi,
                        onCheckedChange = viewModel::onUseReferenceWithAiToggle,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ConsoleWell,
                            checkedTrackColor = VoxelCobalt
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
                        focusedBorderColor = VoxelCobalt,
                        unfocusedBorderColor = ConsoleBezel,
                        focusedContainerColor = ConsoleWell,
                        unfocusedContainerColor = ConsoleWell,
                        focusedTextColor = InkPrimary,
                        unfocusedTextColor = InkPrimary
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
                            onClick = { viewModel.applySamplePrompt(sample) },
                            label = { Text(sample.take(28) + if (sample.length > 28) "…" else "", style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = ConsoleSurfaceElevated,
                                selectedContainerColor = VoxelCobalt.copy(alpha = 0.2f),
                                selectedLabelColor = VoxelCobalt,
                                labelColor = InkSecondary
                            )
                        )
                    }
                }

                Button(
                    onClick = viewModel::buildAiDiorama,
                    enabled = !state.isSynthesizingScene,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VoxelCobalt,
                        contentColor = ConsoleWell
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("voxel_build_scene_button")
                ) {
                    if (state.isSynthesizingScene) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = ConsoleWell)
                        Spacer(Modifier.width(8.dp))
                        Text("Building Voxel Blueprint...")
                    } else {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Build AI 3D Diorama (Free)")
                    }
                }
            } else {
                // Instant local Photo Sculpt sliders
                Column {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Grid Resolution", style = MaterialTheme.typography.labelSmall, color = InkMuted)
                        Text("${state.sculptGridSize}×${state.sculptGridSize}", style = MaterialTheme.typography.labelSmall, color = VoxelCobalt)
                    }
                    Slider(
                        value = state.sculptGridSize.toFloat(),
                        onValueChange = { viewModel.onSculptGridSizeChange(it.toInt()) },
                        valueRange = 12f..24f,
                        steps = 5,
                        colors = SliderDefaults.colors(thumbColor = VoxelCobalt, activeTrackColor = VoxelCobalt)
                    )
                }
                Column {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Relief Extrusion Depth", style = MaterialTheme.typography.labelSmall, color = InkMuted)
                        Text("${state.sculptDepth} layers", style = MaterialTheme.typography.labelSmall, color = VoxelCobalt)
                    }
                    Slider(
                        value = state.sculptDepth.toFloat(),
                        onValueChange = { viewModel.onSculptDepthChange(it.toInt()) },
                        valueRange = 3f..10f,
                        steps = 6,
                        colors = SliderDefaults.colors(thumbColor = VoxelCobalt, activeTrackColor = VoxelCobalt)
                    )
                }
                Button(
                    onClick = { viewModel.sculptFromReference(silent = false) },
                    enabled = state.referenceBitmap != null,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VoxelCobalt,
                        contentColor = ConsoleWell
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("voxel_sculpt_now_button")
                ) {
                    Icon(Icons.Rounded.ViewInAr, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Sculpt Photo to 3D (Instant)")
                }
            }
        }
    }
}

@Composable
private fun VoxelStarterCarousel(
    state: VoxelUiState,
    viewModel: VoxelViewModel
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "STARTER EXAMPLES (TAP TO SCULPT OR REMIX)",
            style = MaterialTheme.typography.labelSmall,
            color = InkMuted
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
                    color = ConsoleSurface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) VoxelCobalt else ConsoleBezel
                    ),
                    modifier = Modifier
                        .width(142.dp)
                        .clickable { viewModel.selectStarterSample(sample, autoSculpt = true) }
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
                            color = if (selected) VoxelCobalt else InkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
