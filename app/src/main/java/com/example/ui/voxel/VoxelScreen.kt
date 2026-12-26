package com.example.ui.voxel

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AddBox
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DataObject
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.Videocam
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
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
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
import com.example.data.audio.PadTelemetry
import com.example.data.model.VOXEL_EDITOR_SWATCHES
import com.example.data.model.VOXEL_REBUILD_PROMPTS
import com.example.data.model.VOXEL_SAMPLE_PROMPTS
import com.example.data.model.VOXEL_STARTER_SAMPLES
import com.example.data.model.VoxelEditTool
import com.example.data.model.VoxelLightingMood
import com.example.data.model.VoxelPromptMode
import com.example.data.model.VoxelRenderMode
import com.example.data.model.parseHexColor
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LiquidGlassBackdrop
import com.example.ui.theme.LocalHapticsEnabled
import com.example.ui.theme.PixelDeckTheme
import com.example.ui.theme.VoxelNunitoTypography
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoxelScreen(
    viewModel: VoxelViewModel,
    isExpanded: Boolean,
    telemetry: PadTelemetry = PadTelemetry(),
    onToggleBeatLoop: () -> Unit = {},
    onTriggerBeatPad: (Int) -> Unit = {},
    exportFps: Int = 24,
    onBuildAudioPcm: ((Float) -> ShortArray?)? = null,
    modifier: Modifier = Modifier
) {
    MaterialTheme(
        colorScheme = MaterialTheme.colorScheme,
        typography = VoxelNunitoTypography,
        shapes = MaterialTheme.shapes
    ) {
        VoxelPlaygroundContent(
            viewModel = viewModel,
            isExpanded = isExpanded,
            telemetry = telemetry,
            onToggleBeatLoop = onToggleBeatLoop,
            onTriggerBeatPad = onTriggerBeatPad,
            exportFps = exportFps,
            onBuildAudioPcm = onBuildAudioPcm,
            modifier = modifier
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VoxelPlaygroundContent(
    viewModel: VoxelViewModel,
    isExpanded: Boolean,
    telemetry: PadTelemetry,
    onToggleBeatLoop: () -> Unit,
    onTriggerBeatPad: (Int) -> Unit,
    exportFps: Int = 24,
    onBuildAudioPcm: ((Float) -> ShortArray?)? = null,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val clipboardManager = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val p = PixelDeckTheme.palette
    val haptic = LocalHapticFeedback.current
    val hapticsOn = LocalHapticsEnabled.current

    fun tick() {
        if (hapticsOn) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    val audioLow = if (state.audioReactorEnabled) {
        maxOf(telemetry.levels.getOrNull(0) ?: 0f, telemetry.levels.getOrNull(3) ?: 0f)
    } else 0f
    val audioMid = if (state.audioReactorEnabled) {
        maxOf(
            telemetry.levels.getOrNull(1) ?: 0f,
            telemetry.levels.getOrNull(4) ?: 0f,
            telemetry.levels.getOrNull(7) ?: 0f
        )
    } else 0f
    val audioHigh = if (state.audioReactorEnabled) {
        maxOf(
            telemetry.levels.getOrNull(2) ?: 0f,
            telemetry.levels.getOrNull(5) ?: 0f,
            telemetry.levels.getOrNull(6) ?: 0f
        )
    } else 0f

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

    Box(modifier = modifier.fillMaxSize()) {
        LiquidGlassBackdrop()
        if (state.isExpandedPreview && state.boxes.isNotEmpty()) {
            VoxelPreviewStage(
                state = state,
                viewModel = viewModel,
                audioLow = audioLow,
                audioMid = audioMid,
                audioHigh = audioHigh,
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
                    VoxelBuiltInGallery(state, viewModel, ::tick)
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
                    VoxelPhotoStarterCarousel(state, viewModel, ::tick)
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
                        audioLow = audioLow,
                        audioMid = audioMid,
                        audioHigh = audioHigh,
                        onHapticTick = ::tick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(460.dp)
                    )
                    VoxelBuilderToolbarCard(state, viewModel, ::tick)
                    AnimatedVisibility(visible = state.audioReactorEnabled) {
                        VoxelAudioReactorCard(
                            state = state,
                            audioLow = audioLow,
                            audioMid = audioMid,
                            audioHigh = audioHigh,
                            isLoopPlaying = telemetry.isLoopPlaying,
                            onToggleBeatLoop = { tick(); onToggleBeatLoop() },
                            onTriggerBeatPad = { idx -> tick(); onTriggerBeatPad(idx) },
                            onIntensityChange = viewModel::onReactorIntensityChange
                        )
                    }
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
                    audioLow = audioLow,
                    audioMid = audioMid,
                    audioHigh = audioHigh,
                    onHapticTick = ::tick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(355.dp)
                )
                VoxelBuilderToolbarCard(state, viewModel, ::tick)
                AnimatedVisibility(visible = state.audioReactorEnabled) {
                    VoxelAudioReactorCard(
                        state = state,
                        audioLow = audioLow,
                        audioMid = audioMid,
                        audioHigh = audioHigh,
                        isLoopPlaying = telemetry.isLoopPlaying,
                        onToggleBeatLoop = { tick(); onToggleBeatLoop() },
                        onTriggerBeatPad = { idx -> tick(); onTriggerBeatPad(idx) },
                        onIntensityChange = viewModel::onReactorIntensityChange
                    )
                }
                VoxelBuiltInGallery(state, viewModel, ::tick)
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
                VoxelPhotoStarterCarousel(state, viewModel, ::tick)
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

    // Prompt Modal (New Sculpture vs Rebuild Same Blocks)
    if (state.showPromptModal) {
        ModalBottomSheet(
            onDismissRequest = viewModel::closePromptModal,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = p.surface,
            contentColor = p.inkPrimary
        ) {
            VoxelPromptModalContent(
                state = state,
                viewModel = viewModel,
                onHapticTick = ::tick
            )
        }
    }

    // JSON Inspect / Export / Import / Three.js HTML Modal
    if (state.showJsonModal) {
        ModalBottomSheet(
            onDismissRequest = viewModel::closeJsonModal,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = p.surface,
            contentColor = p.inkPrimary
        ) {
            VoxelJsonModalContent(
                state = state,
                viewModel = viewModel,
                onHapticTick = ::tick,
                onCopy = { payload, label ->
                    clipboardManager.setText(AnnotatedString(payload))
                    scope.launch { snackbarHostState.showSnackbar("Copied $label to clipboard") }
                },
                exportFps = exportFps,
                onBuildAudioPcm = onBuildAudioPcm
            )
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
                    text = "VOXEL PLAYGROUND · ${state.lightingMood.label.uppercase()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = p.voxelAccent
                )
            }
            Text(
                text = state.sceneTitle.ifBlank { "Untitled Sculpture" },
                style = MaterialTheme.typography.headlineSmall,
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
                text = "${state.blockCount} BLOCKS",
                style = MaterialTheme.typography.labelMedium,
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
    audioLow: Float,
    audioMid: Float,
    audioHigh: Float,
    onHapticTick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val p = PixelDeckTheme.palette
    val overlayBg = Color(0xFF0A0E16).copy(alpha = 0.80f)
    val overlayBorder = Color.White.copy(alpha = 0.15f)

    Surface(
        color = p.well,
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(
            width = if (state.audioReactorEnabled && (audioLow > 0.25f || audioMid > 0.3f)) 1.8.dp else 1.dp,
            color = when {
                state.audioReactorEnabled && audioLow > 0.25f -> p.coralAccent.copy(alpha = 0.85f)
                state.editTool != VoxelEditTool.VIEW -> p.beatsAccent.copy(alpha = 0.7f)
                state.boxes.isNotEmpty() -> p.voxelAccent.copy(alpha = 0.55f)
                else -> p.bezel
            }
        ),
        modifier = modifier
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Live auto-rotating 3D Canvas ALWAYS renders behind overlays
            if (state.boxes.isNotEmpty()) {
                NativeVoxelCanvas(
                    boxes = state.boxes,
                    mood = state.lightingMood,
                    autoRotate = state.autoRotate,
                    showWireframe = state.showWireframe,
                    explodeAmount = state.explodeAmount,
                    resetNonce = state.cameraResetNonce,
                    editTool = state.editTool,
                    audioLow = audioLow,
                    audioMid = audioMid,
                    audioHigh = audioHigh,
                    reactorIntensity = if (state.audioReactorEnabled) state.reactorIntensity else 0f,
                    onFaceTapped = { idx, nx, ny, nz ->
                        onHapticTick()
                        viewModel.onFaceTapped(idx, nx, ny, nz)
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Loading overlay when synthesizing or rebuilding
            if (state.isSynthesizingScene) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF070B12).copy(alpha = 0.72f)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(color = p.voxelAccent)
                        Text(
                            text = state.synthesisLabel,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White
                        )
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(0.7f).clip(CircleShape),
                            color = p.voxelAccent,
                            trackColor = Color.White.copy(alpha = 0.2f)
                        )
                        Text(
                            text = "${state.streamedChars} chars from Gemini",
                            style = MaterialTheme.typography.labelSmall,
                            color = p.voxelAccent
                        )
                    }
                }
            } else {
                // Top-left live block counter pill (+ active tool hint)
                Column(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        color = overlayBg,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, overlayBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Rounded.ViewInAr,
                                contentDescription = null,
                                tint = p.voxelAccent,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "${state.blockCount} blocks",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White
                            )
                        }
                    }
                    AnimatedVisibility(visible = state.editTool != VoxelEditTool.VIEW) {
                        Surface(
                            color = p.beatsAccent.copy(alpha = 0.9f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = "Tap face to ${state.editTool.label}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color(0xFF070A0F),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                // Top-right camera / display toolbar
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
                        Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.cd_reset_camera), tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                    IconButton(
                        onClick = { onHapticTick(); viewModel.toggleWireframe() },
                        modifier = Modifier.testTag("voxel_wireframe_button")
                    ) {
                        Icon(
                            Icons.Rounded.GridOn,
                            contentDescription = "Toggle wireframe edges",
                            tint = if (state.showWireframe) p.voxelAccent else Color.White.copy(alpha = 0.55f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = { onHapticTick(); viewModel.toggleAutoRotate() },
                        modifier = Modifier.testTag("voxel_autorotate_button")
                    ) {
                        Icon(
                            Icons.Rounded.Sync,
                            contentDescription = stringResource(R.string.cd_auto_rotate),
                            tint = if (state.autoRotate) p.voxelAccent else Color.White.copy(alpha = 0.55f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = { onHapticTick(); viewModel.saveCurrentScene() },
                        modifier = Modifier.testTag("voxel_save_scene_button")
                    ) {
                        Icon(Icons.Rounded.BookmarkAdd, contentDescription = stringResource(R.string.cd_save), tint = p.voxelAccent, modifier = Modifier.size(20.dp))
                    }
                    IconButton(
                        onClick = { onHapticTick(); viewModel.toggleExpandedPreview() },
                        modifier = Modifier.testTag("voxel_fullscreen_button")
                    ) {
                        Icon(
                            if (state.isExpandedPreview) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                            contentDescription = stringResource(R.string.cd_fullscreen),
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                // Dismissible Welcome banner overlaid lightly near bottom when launching
                AnimatedVisibility(
                    visible = state.showWelcomeBanner && !state.isExpandedPreview,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 10.dp, vertical = 62.dp)
                ) {
                    Surface(
                        color = Color(0xFF0A0F1A).copy(alpha = 0.88f),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, p.voxelAccent.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Welcome to Voxel Playground",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color.White
                                )
                                Text(
                                    text = "Orbit a starter below, morph its exact blocks, or export JSON.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.78f)
                                )
                            }
                            IconButton(
                                onClick = { onHapticTick(); viewModel.dismissWelcomeBanner() },
                                modifier = Modifier.testTag("voxel_dismiss_welcome_button")
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Dismiss welcome", tint = Color.White)
                            }
                        }
                    }
                }

                // Bottom Floating Control Dock (New · Morph · React · Data)
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 8.dp, vertical = 10.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(overlayBg)
                        .border(1.dp, overlayBorder, RoundedCornerShape(18.dp))
                        .padding(horizontal = 5.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FloatingDockPill(
                        label = "New",
                        icon = Icons.Rounded.AutoAwesome,
                        accent = p.voxelAccent,
                        filled = true,
                        onClick = { onHapticTick(); viewModel.openPromptModal(VoxelPromptMode.NEW_SCULPTURE) },
                        modifier = Modifier.testTag("voxel_dock_new_button")
                    )
                    FloatingDockPill(
                        label = "Morph",
                        icon = Icons.Rounded.AutoFixHigh,
                        accent = p.beatsAccent,
                        filled = false,
                        onClick = { onHapticTick(); viewModel.openPromptModal(VoxelPromptMode.REBUILD_SAME_BLOCKS) },
                        modifier = Modifier.testTag("voxel_dock_rebuild_button")
                    )
                    FloatingDockPill(
                        label = "React",
                        icon = Icons.Rounded.GraphicEq,
                        accent = p.coralAccent,
                        filled = state.audioReactorEnabled,
                        onClick = { onHapticTick(); viewModel.toggleAudioReactor() },
                        modifier = Modifier.testTag("voxel_dock_react_button")
                    )
                    FloatingDockPill(
                        label = "Data",
                        icon = Icons.Rounded.DataObject,
                        accent = p.mosaicAccent,
                        filled = false,
                        onClick = { onHapticTick(); viewModel.openJsonModal(0) },
                        modifier = Modifier.testTag("voxel_dock_json_button")
                    )
                }
            }
        }
    }
}

@Composable
private fun VoxelBuilderToolbarCard(
    state: VoxelUiState,
    viewModel: VoxelViewModel,
    onHapticTick: () -> Unit
) {
    val p = PixelDeckTheme.palette
    val onAccent = if (p.isDark) Color(0xFF070A0F) else Color.White

    Surface(
        color = p.surface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (state.editTool != VoxelEditTool.VIEW) p.beatsAccent.copy(alpha = 0.55f) else p.bezel
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "3D TAP-TO-EDIT BUILDER",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = if (state.editTool != VoxelEditTool.VIEW) p.beatsAccent else p.inkMuted
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { onHapticTick(); viewModel.undo() },
                        enabled = state.canUndo,
                        modifier = Modifier.testTag("voxel_undo_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.Undo,
                            contentDescription = "Undo block edit",
                            tint = if (state.canUndo) p.inkPrimary else p.inkMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = { onHapticTick(); viewModel.redo() },
                        enabled = state.canRedo,
                        modifier = Modifier.testTag("voxel_redo_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.Redo,
                            contentDescription = "Redo block edit",
                            tint = if (state.canRedo) p.inkPrimary else p.inkMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                VoxelEditTool.entries.forEach { tool ->
                    val selected = state.editTool == tool
                    val toolIcon = when (tool) {
                        VoxelEditTool.VIEW -> Icons.Rounded.ViewInAr
                        VoxelEditTool.PAINT -> Icons.Rounded.Brush
                        VoxelEditTool.ADD -> Icons.Rounded.AddBox
                        VoxelEditTool.ERASE -> Icons.Rounded.DeleteOutline
                    }
                    Surface(
                        onClick = { onHapticTick(); viewModel.selectEditTool(tool) },
                        color = if (selected) p.beatsAccent else p.well,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, if (selected) p.beatsAccent else p.bezel),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("voxel_tool_${tool.name}")
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                toolIcon,
                                contentDescription = tool.label,
                                tint = if (selected) onAccent else p.inkSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = tool.label,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (selected) onAccent else p.inkPrimary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(visible = state.editTool != VoxelEditTool.VIEW) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = state.mirrorX,
                            onClick = { onHapticTick(); viewModel.toggleMirrorX() },
                            leadingIcon = {
                                Icon(Icons.Rounded.Flip, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text("Mirror X", style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = p.surfaceElevated,
                                selectedContainerColor = p.beatsAccent.copy(alpha = 0.22f),
                                selectedLabelColor = p.beatsAccent,
                                selectedLeadingIconColor = p.beatsAccent,
                                labelColor = p.inkSecondary
                            ),
                            modifier = Modifier.testTag("voxel_mirror_x_chip")
                        )
                        if (state.editTool == VoxelEditTool.PAINT || state.editTool == VoxelEditTool.ADD) {
                            FilterChip(
                                selected = state.brushGlow,
                                onClick = { onHapticTick(); viewModel.toggleBrushGlow() },
                                leadingIcon = {
                                    Icon(Icons.Rounded.LightMode, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                label = { Text("Glow", style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = p.surfaceElevated,
                                    selectedContainerColor = p.voxelAccent.copy(alpha = 0.22f),
                                    selectedLabelColor = p.voxelAccent,
                                    selectedLeadingIconColor = p.voxelAccent,
                                    labelColor = p.inkSecondary
                                ),
                                modifier = Modifier.testTag("voxel_brush_glow_chip")
                            )
                        }
                    }

                    if (state.editTool == VoxelEditTool.PAINT || state.editTool == VoxelEditTool.ADD) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            VOXEL_EDITOR_SWATCHES.forEach { hex ->
                                val color = remember(hex) { parseHexColor(hex) }
                                val isSelected = state.brushColorHex.equals(hex, ignoreCase = true)
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(CircleShape)
                                        .clickable { onHapticTick(); viewModel.selectBrushColor(hex) }
                                        .padding(4.dp)
                                        .testTag("voxel_swatch_${hex.removePrefix("#")}")
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(if (isSelected) 32.dp else 26.dp)
                                            .clip(CircleShape)
                                            .background(color)
                                            .border(
                                                width = if (isSelected) 2.5.dp else 1.dp,
                                                color = if (isSelected) Color.White else p.bezel,
                                                shape = CircleShape
                                            )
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
private fun VoxelAudioReactorCard(
    state: VoxelUiState,
    audioLow: Float,
    audioMid: Float,
    audioHigh: Float,
    isLoopPlaying: Boolean,
    onToggleBeatLoop: () -> Unit,
    onTriggerBeatPad: (Int) -> Unit,
    onIntensityChange: (Float) -> Unit
) {
    val p = PixelDeckTheme.palette
    val onAccent = if (p.isDark) Color(0xFF070A0F) else Color.White

    Surface(
        color = p.surface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, p.coralAccent.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = p.coralAccent, modifier = Modifier.size(18.dp))
                    Text(
                        text = "VOXEL AUDIO REACTOR",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = p.coralAccent
                    )
                }
                Text(
                    text = if (isLoopPlaying) "LIVE SYNC" else "TAP PADS",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isLoopPlaying) p.beatsAccent else p.inkMuted
                )
            }

            // Live Low / Mid / High energy meters
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ReactorBandMeter("LOW · BOUNCE", audioLow, p.coralAccent, Modifier.weight(1f))
                ReactorBandMeter("MID · EXPAND", audioMid, p.voxelAccent, Modifier.weight(1f))
                ReactorBandMeter("HIGH · GLOW", audioHigh, p.beatsAccent, Modifier.weight(1f))
            }

            // Compact Mini Beat Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onToggleBeatLoop,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isLoopPlaying) p.coralAccent else p.surfaceElevated,
                        contentColor = if (isLoopPlaying) onAccent else p.inkPrimary
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("voxel_mini_loop_button")
                ) {
                    Icon(
                        if (isLoopPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                        contentDescription = if (isLoopPlaying) "Stop beat loop" else "Play beat loop",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(if (isLoopPlaying) "Stop" else "Beat", maxLines = 1)
                }

                listOf("Kick" to 0, "Snare" to 1, "Hat" to 2, "Synth" to 4).forEach { (label, padIdx) ->
                    Surface(
                        onClick = { onTriggerBeatPad(padIdx) },
                        color = p.well,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, p.bezel),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("voxel_mini_pad_$padIdx")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = p.inkPrimary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Intensity", style = MaterialTheme.typography.labelSmall, color = p.inkSecondary)
                Slider(
                    value = state.reactorIntensity,
                    onValueChange = onIntensityChange,
                    valueRange = 0.2f..1f,
                    colors = SliderDefaults.colors(
                        thumbColor = p.coralAccent,
                        activeTrackColor = p.coralAccent,
                        inactiveTrackColor = p.surfaceHigh
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("voxel_reactor_intensity_slider")
                )
                Text(
                    text = "${(state.reactorIntensity * 100).toInt()}%",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = p.coralAccent
                )
            }
        }
    }
}

@Composable
private fun ReactorBandMeter(
    label: String,
    level: Float,
    color: Color,
    modifier: Modifier = Modifier
) {
    val p = PixelDeckTheme.palette
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = p.inkMuted, maxLines = 1)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(CircleShape)
                .background(p.well)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(level.coerceIn(0.05f, 1f))
                    .height(8.dp)
                    .clip(CircleShape)
                    .background(color)
            )
        }
    }
}

@Composable
private fun FloatingDockPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    filled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        color = if (filled) accent else Color.White.copy(alpha = 0.08f),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier.heightIn(min = 42.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                icon,
                contentDescription = label,
                tint = if (filled) Color(0xFF070A0F) else accent,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (filled) Color(0xFF070A0F) else Color.White
            )
        }
    }
}

@Composable
private fun VoxelBuiltInGallery(
    state: VoxelUiState,
    viewModel: VoxelViewModel,
    onHapticTick: () -> Unit
) {
    val p = PixelDeckTheme.palette
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "STARTER 3D SCULPTURES",
                style = MaterialTheme.typography.labelSmall,
                color = p.inkMuted
            )
            Text(
                text = "Instant · Tap to switch",
                style = MaterialTheme.typography.labelSmall,
                color = p.voxelAccent
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            VoxelBuiltIns.all.forEach { model ->
                val selected = state.selectedBuiltInId == model.id
                val accent = remember(model.accentHex) { Color(android.graphics.Color.parseColor(model.accentHex)) }
                Surface(
                    onClick = { onHapticTick(); viewModel.loadBuiltInStarter(model) },
                    color = if (selected) accent.copy(alpha = 0.16f) else p.surface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(if (selected) 1.6.dp else 1.dp, if (selected) accent else p.bezel),
                    modifier = Modifier.width(152.dp).testTag("builtin_${model.id}")
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(accent)
                            )
                            Text(
                                text = "${model.boxes.size} vox",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) accent else p.inkMuted
                            )
                        }
                        Text(
                            text = model.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = p.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = model.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = p.inkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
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
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, p.bezel),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("LIGHTING & EXPLODE RIG", style = MaterialTheme.typography.labelSmall, color = p.voxelAccent)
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

            if (state.mode == VoxelRenderMode.AI_DIORAMA) {
                OutlinedTextField(
                    value = state.promptInput,
                    onValueChange = viewModel::onPromptChange,
                    label = { Text("Describe your 3D voxel sculpture") },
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

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onHapticTick(); viewModel.buildAiDiorama() },
                        enabled = !state.isSynthesizingScene,
                        colors = ButtonDefaults.buttonColors(containerColor = p.voxelAccent, contentColor = onAccent),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("voxel_build_scene_button")
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Build New")
                    }
                    OutlinedButton(
                        onClick = { onHapticTick(); viewModel.openPromptModal(VoxelPromptMode.REBUILD_SAME_BLOCKS) },
                        enabled = !state.isSynthesizingScene && state.boxes.isNotEmpty(),
                        border = BorderStroke(1.dp, p.beatsAccent.copy(alpha = 0.7f)),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("voxel_rebuild_inline_button")
                    ) {
                        Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, tint = p.beatsAccent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Morph Blocks", color = p.beatsAccent)
                    }
                }
            } else {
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
                            text = "Instant on-device heightmap sculpt",
                            style = MaterialTheme.typography.labelSmall,
                            color = p.inkMuted
                        )
                    }
                }
                Column {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Grid Resolution", style = MaterialTheme.typography.labelSmall, color = p.inkMuted)
                        Text("${state.sculptGridSize}×${state.sculptGridSize}", style = MaterialTheme.typography.labelSmall, color = p.voxelAccent)
                    }
                    Slider(
                        value = state.sculptGridSize.toFloat(),
                        onValueChange = { viewModel.onSculptGridSizeChange(it.toInt()) },
                        valueRange = 10f..24f,
                        steps = 6,
                        colors = SliderDefaults.colors(thumbColor = p.voxelAccent, activeTrackColor = p.voxelAccent, inactiveTrackColor = p.surfaceHigh)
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
                        colors = SliderDefaults.colors(thumbColor = p.voxelAccent, activeTrackColor = p.voxelAccent, inactiveTrackColor = p.surfaceHigh)
                    )
                }
                Button(
                    onClick = { onHapticTick(); viewModel.sculptFromReference(silent = false) },
                    enabled = state.referenceBitmap != null,
                    colors = ButtonDefaults.buttonColors(containerColor = p.voxelAccent, contentColor = onAccent),
                    shape = RoundedCornerShape(14.dp),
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
private fun VoxelPhotoStarterCarousel(
    state: VoxelUiState,
    viewModel: VoxelViewModel,
    onHapticTick: () -> Unit
) {
    val p = PixelDeckTheme.palette
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "PHOTO HEIGHTMAP REFERENCES",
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
                    border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) p.voxelAccent else p.bezel),
                    modifier = Modifier
                        .width(138.dp)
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
                            style = MaterialTheme.typography.labelMedium,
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

@Composable
private fun VoxelPromptModalContent(
    state: VoxelUiState,
    viewModel: VoxelViewModel,
    onHapticTick: () -> Unit
) {
    val p = PixelDeckTheme.palette
    val onAccent = if (p.isDark) Color(0xFF070A0F) else Color.White
    val isRebuild = state.promptModalMode == VoxelPromptMode.REBUILD_SAME_BLOCKS
    val suggestions = if (isRebuild) VOXEL_REBUILD_PROMPTS else VOXEL_SAMPLE_PROMPTS
    val accent = if (isRebuild) p.beatsAccent else p.voxelAccent

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isRebuild) "Rebuild Exact Blocks" else "New Voxel Sculpture",
                    style = MaterialTheme.typography.titleLarge,
                    color = p.inkPrimary
                )
                Text(
                    text = if (isRebuild) {
                        "Rearranges the exact ${state.blockCount.coerceAtMost(96)} blocks of \"${state.sceneTitle}\""
                    } else {
                        "Generate a brand-new 3D sculpture from text with Gemini"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = p.inkMuted
                )
            }
            IconButton(onClick = viewModel::closePromptModal) {
                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_close), tint = p.inkSecondary)
            }
        }

        // Mode switcher pills
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            VoxelPromptMode.entries.forEach { mode ->
                val selected = state.promptModalMode == mode
                FilterChip(
                    selected = selected,
                    onClick = { onHapticTick(); viewModel.onPromptModalModeChange(mode) },
                    label = { Text(mode.label, style = MaterialTheme.typography.labelMedium) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = p.well,
                        selectedContainerColor = (if (mode == VoxelPromptMode.REBUILD_SAME_BLOCKS) p.beatsAccent else p.voxelAccent).copy(alpha = 0.2f),
                        selectedLabelColor = if (mode == VoxelPromptMode.REBUILD_SAME_BLOCKS) p.beatsAccent else p.voxelAccent,
                        labelColor = p.inkSecondary
                    ),
                    modifier = Modifier.testTag("prompt_modal_mode_${mode.name}")
                )
            }
        }

        OutlinedTextField(
            value = state.modalPromptText,
            onValueChange = viewModel::onModalPromptTextChange,
            label = {
                Text(if (isRebuild) "What should these blocks become?" else "Describe your voxel sculpture")
            },
            placeholder = {
                Text(if (isRebuild) "e.g. Spaceship cruiser, cute cat, castle..." else "e.g. Floating sakura tea house...")
            },
            minLines = 2,
            maxLines = 4,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = accent,
                unfocusedBorderColor = p.bezel,
                focusedContainerColor = p.well,
                unfocusedContainerColor = p.well,
                focusedTextColor = p.inkPrimary,
                unfocusedTextColor = p.inkPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("voxel_modal_prompt_input")
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            suggestions.forEach { sample ->
                FilterChip(
                    selected = state.modalPromptText == sample,
                    onClick = { onHapticTick(); viewModel.onModalPromptTextChange(sample) },
                    label = {
                        Text(
                            sample.take(28) + if (sample.length > 28) "…" else "",
                            style = MaterialTheme.typography.labelSmall
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = p.surfaceElevated,
                        selectedContainerColor = accent.copy(alpha = 0.2f),
                        selectedLabelColor = accent,
                        labelColor = p.inkSecondary
                    )
                )
            }
        }

        Button(
            onClick = { onHapticTick(); viewModel.submitPromptModal() },
            enabled = state.modalPromptText.isNotBlank() && !state.isSynthesizingScene,
            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = onAccent),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .testTag("voxel_modal_submit_button")
        ) {
            Icon(
                if (isRebuild) Icons.Rounded.AutoFixHigh else Icons.Rounded.AutoAwesome,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                if (isRebuild) "Morph ${state.blockCount.coerceAtMost(96)} Blocks" else "Generate Sculpture",
                style = MaterialTheme.typography.titleSmall
            )
        }
    }
}

@Composable
private fun VoxelJsonModalContent(
    state: VoxelUiState,
    viewModel: VoxelViewModel,
    onHapticTick: () -> Unit,
    onCopy: (String, String) -> Unit,
    exportFps: Int = 24,
    onBuildAudioPcm: ((Float) -> ShortArray?)? = null
) {
    val p = PixelDeckTheme.palette
    val onAccent = if (p.isDark) Color(0xFF070A0F) else Color.White
    val tabs = listOf("JSON", "Import", "HTML", "OBJ")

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
                Text("Voxel Data & Export", style = MaterialTheme.typography.titleLarge, color = p.inkPrimary)
                Text("${state.sceneTitle} · ${state.blockCount} blocks", style = MaterialTheme.typography.bodySmall, color = p.inkMuted)
            }
            IconButton(onClick = viewModel::closeJsonModal) {
                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_close), tint = p.inkSecondary)
            }
        }

        TabRow(
            selectedTabIndex = state.jsonModalTab,
            containerColor = p.well,
            contentColor = p.mosaicAccent,
            indicator = { positions ->
                TabRowDefaults.SecondaryIndicator(
                    modifier = Modifier.tabIndicatorOffset(positions[state.jsonModalTab]),
                    color = p.mosaicAccent
                )
            },
            modifier = Modifier.clip(RoundedCornerShape(12.dp))
        ) {
            tabs.forEachIndexed { idx, label ->
                Tab(
                    selected = state.jsonModalTab == idx,
                    onClick = { onHapticTick(); viewModel.onJsonModalTabChange(idx) },
                    text = {
                        Text(
                            label,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1
                        )
                    }
                )
            }
        }

        val ctx = LocalContext.current
        OutlinedButton(
            onClick = {
                onHapticTick()
                viewModel.exportTurntableVideo(ctx, fps = exportFps, audioPcm = onBuildAudioPcm?.invoke(4f))
            },
            enabled = !state.isRecordingVideo && state.boxes.isNotEmpty(),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, p.coralAccent.copy(alpha = 0.7f)),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("voxel_export_mp4_button")
        ) {
            if (state.isRecordingVideo) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = p.coralAccent)
                Spacer(Modifier.width(8.dp))
                Text("Recording Turntable (${(state.videoProgress * 100).toInt()}%)…", color = p.coralAccent)
            } else {
                Icon(Icons.Rounded.Videocam, contentDescription = null, tint = p.coralAccent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Export 3D Turntable MP4", color = p.coralAccent)
            }
        }
        if (state.isRecordingVideo) {
            LinearProgressIndicator(
                progress = { state.videoProgress },
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)),
                color = p.coralAccent,
                trackColor = p.surfaceHigh
            )
        }

        when (state.jsonModalTab) {
            0 -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(280.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(p.well)
                        .border(1.dp, p.bezel, RoundedCornerShape(14.dp))
                        .verticalScroll(rememberScrollState())
                        .padding(12.dp)
                ) {
                    Text(
                        text = state.exportedJson,
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = p.inkSecondary
                    )
                }
                Button(
                    onClick = { onHapticTick(); onCopy(state.exportedJson, "JSON") },
                    colors = ButtonDefaults.buttonColors(containerColor = p.mosaicAccent, contentColor = onAccent),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("voxel_copy_json_button")
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Copy Sculpture JSON")
                }
            }
            1 -> {
                if (!state.jsonErrorMessage.isNullOrBlank()) {
                    Text(
                        text = state.jsonErrorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = p.error
                    )
                }
                OutlinedTextField(
                    value = state.importJsonText,
                    onValueChange = viewModel::onImportJsonTextChange,
                    placeholder = { Text("Paste sculpture JSON (object with \"boxes\" array or raw array)…") },
                    minLines = 7,
                    maxLines = 12,
                    textStyle = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        color = p.inkPrimary
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = p.mosaicAccent,
                        unfocusedBorderColor = p.bezel,
                        focusedContainerColor = p.well,
                        unfocusedContainerColor = p.well
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("voxel_import_json_input")
                )
                Button(
                    onClick = { onHapticTick(); viewModel.importFromJson() },
                    enabled = state.importJsonText.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = p.mosaicAccent, contentColor = onAccent),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("voxel_import_json_button")
                ) {
                    Icon(Icons.Rounded.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Load JSON Sculpture")
                }
            }
            2 -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(280.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(p.well)
                        .border(1.dp, p.bezel, RoundedCornerShape(14.dp))
                        .verticalScroll(rememberScrollState())
                        .padding(12.dp)
                ) {
                    Text(
                        text = state.generatedHtml.orEmpty(),
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = p.inkSecondary
                    )
                }
                Button(
                    onClick = { onHapticTick(); onCopy(state.generatedHtml.orEmpty(), "Three.js HTML") },
                    colors = ButtonDefaults.buttonColors(containerColor = p.voxelAccent, contentColor = onAccent),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("voxel_copy_code_button")
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Copy Standalone Three.js HTML")
                }
            }
            else -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(280.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(p.well)
                        .border(1.dp, p.bezel, RoundedCornerShape(14.dp))
                        .verticalScroll(rememberScrollState())
                        .padding(12.dp)
                ) {
                    Text(
                        text = state.exportedObj,
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = p.inkSecondary
                    )
                }
                Button(
                    onClick = { onHapticTick(); onCopy(state.exportedObj, "Wavefront .OBJ") },
                    colors = ButtonDefaults.buttonColors(containerColor = p.beatsAccent, contentColor = onAccent),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("voxel_copy_obj_button")
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Copy Wavefront .OBJ Mesh")
                }
            }
        }
    }
}
