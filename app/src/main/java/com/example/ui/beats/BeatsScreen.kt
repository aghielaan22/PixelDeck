package com.example.ui.beats

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Stop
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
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
import com.example.data.model.SynthKit
import com.example.data.model.SynthPadConfig
import com.example.data.model.parseHexColor
import com.example.ui.theme.ArcadeMint
import com.example.ui.theme.ConsoleBezel
import com.example.ui.theme.ConsoleChassis
import com.example.ui.theme.ConsoleSurface
import com.example.ui.theme.ConsoleSurfaceElevated
import com.example.ui.theme.ConsoleWell
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.StatusError
import com.example.ui.theme.SynthCoral
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BeatsScreen(
    viewModel: BeatsViewModel,
    isExpanded: Boolean,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.statusMessage) {
        val msg = state.statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeMessages()
        }
    }

    Box(modifier = modifier.fillMaxSize().background(ConsoleChassis)) {
        if (isExpanded) {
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
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    BeatsHeaderCard(state, viewModel)
                    BeatsPromptConsole(state, viewModel)
                    BeatsTransportDeck(state, telemetry, viewModel, onExportWav = { viewModel.exportWav(context) })
                }
                Column(
                    modifier = Modifier
                        .weight(0.58f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    BeatsPadGrid(
                        kit = state.activeKit,
                        telemetry = telemetry,
                        columns = 4,
                        onPadTap = { viewModel.triggerPad(it) }
                    )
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
                BeatsHeaderCard(state, viewModel)
                BeatsErrorBanner(state.errorMessage, viewModel::dismissError)
                BeatsTransportDeck(state, telemetry, viewModel, onExportWav = { viewModel.exportWav(context) })
                BeatsPadGrid(
                    kit = state.activeKit,
                    telemetry = telemetry,
                    columns = 2,
                    onPadTap = { viewModel.triggerPad(it) }
                )
                BeatsPromptConsole(state, viewModel)
                Spacer(Modifier.height(12.dp))
            }
        }

        if (isExpanded) {
            Box(modifier = Modifier.align(Alignment.TopCenter).padding(top = 12.dp)) {
                BeatsErrorBanner(state.errorMessage, viewModel::dismissError)
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 12.dp)
        )
    }

    if (state.showSequencerSheet) {
        ModalBottomSheet(
            onDismissRequest = { viewModel.setSequencerSheetVisible(false) },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = ConsoleSurface,
            contentColor = InkPrimary
        ) {
            StepSequencerSheetContent(
                kit = state.activeKit,
                currentStep = telemetry.currentStep,
                onToggleStep = viewModel::toggleStep,
                onClear = viewModel::clearPattern,
                onClose = { viewModel.setSequencerSheetVisible(false) }
            )
        }
    }
}

@Composable
private fun BeatsHeaderCard(
    state: BeatsUiState,
    viewModel: BeatsViewModel
) {
    Surface(
        color = ConsoleSurface,
        shape = RoundedCornerShape(18.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, ConsoleBezel),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (state.isLoopPlaying) ArcadeMint else InkMuted)
                    )
                    Text(
                        text = state.activeKit.bitMode,
                        style = MaterialTheme.typography.labelSmall,
                        color = ArcadeMint
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = state.activeKit.name,
                    style = MaterialTheme.typography.titleLarge,
                    color = InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { viewModel.adjustBpm(-4) },
                    modifier = Modifier.testTag("bpm_minus_button")
                ) {
                    Icon(Icons.Rounded.Remove, contentDescription = "Decrease BPM", tint = InkSecondary)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "${state.activeKit.bpm}",
                        style = MaterialTheme.typography.labelLarge,
                        color = ArcadeMint
                    )
                    Text(
                        text = "BPM",
                        style = MaterialTheme.typography.labelSmall,
                        color = InkMuted
                    )
                }
                IconButton(
                    onClick = { viewModel.adjustBpm(4) },
                    modifier = Modifier.testTag("bpm_plus_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Increase BPM", tint = InkSecondary)
                }
                FilledTonalIconButton(
                    onClick = viewModel::saveCurrentKit,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = ConsoleSurfaceElevated,
                        contentColor = ArcadeMint
                    ),
                    modifier = Modifier.testTag("save_kit_button")
                ) {
                    Icon(
                        Icons.Rounded.BookmarkAdd,
                        contentDescription = stringResource(R.string.cd_save)
                    )
                }
            }
        }
    }
}

@Composable
private fun BeatsErrorBanner(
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
private fun BeatsTransportDeck(
    state: BeatsUiState,
    telemetry: PadTelemetry,
    viewModel: BeatsViewModel,
    onExportWav: () -> Unit
) {
    Surface(
        color = ConsoleSurface,
        shape = RoundedCornerShape(18.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, ConsoleBezel),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = viewModel::toggleLoop,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (state.isLoopPlaying) ArcadeMint else ConsoleSurfaceElevated,
                        contentColor = if (state.isLoopPlaying) ConsoleWell else InkPrimary
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("toggle_loop_button")
                ) {
                    Icon(
                        if (state.isLoopPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(R.string.cd_play_loop),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(if (state.isLoopPlaying) "Loop On" else "Loop", maxLines = 1)
                }

                OutlinedButton(
                    onClick = viewModel::stopAll,
                    shape = RoundedCornerShape(12.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, ConsoleBezel),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("stop_playback_button")
                ) {
                    Icon(
                        Icons.Rounded.Stop,
                        contentDescription = stringResource(R.string.cd_stop),
                        tint = InkSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Button(
                    onClick = viewModel::toggleRecording,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (telemetry.isRecording) StatusError else ConsoleSurfaceElevated,
                        contentColor = if (telemetry.isRecording) Color.White else SynthCoral
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("record_audio_button")
                ) {
                    Icon(
                        Icons.Rounded.FiberManualRecord,
                        contentDescription = stringResource(R.string.cd_record),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    val label = if (telemetry.isRecording) {
                        String.format(Locale.US, "%.1fs", telemetry.recordedSeconds)
                    } else {
                        "Rec"
                    }
                    Text(label, maxLines = 1)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = { viewModel.setSequencerSheetVisible(true) },
                    shape = RoundedCornerShape(12.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, ConsoleBezel),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("open_sequencer_button")
                ) {
                    Icon(Icons.Rounded.GridOn, contentDescription = null, tint = ArcadeMint, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("16-Step Grid", color = InkPrimary, maxLines = 1)
                }

                Button(
                    onClick = onExportWav,
                    enabled = telemetry.hasRecording && !state.isExportingWav,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SynthCoral,
                        contentColor = ConsoleWell,
                        disabledContainerColor = ConsoleSurfaceElevated,
                        disabledContentColor = InkMuted
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("export_wav_button")
                ) {
                    if (state.isExportingWav) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = ConsoleWell)
                    } else {
                        Icon(Icons.Rounded.Download, contentDescription = stringResource(R.string.cd_export), modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(6.dp))
                    Text("Export WAV", maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun BeatsPadGrid(
    kit: SynthKit,
    telemetry: PadTelemetry,
    columns: Int,
    onPadTap: (Int) -> Unit
) {
    val rows = kit.pads.chunked(columns)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        rows.forEach { rowPads ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                rowPads.forEach { pad ->
                    val colLevels = telemetry.columns.getOrNull(pad.index) ?: FloatArray(8)
                    val peak = telemetry.levels.getOrNull(pad.index) ?: 0f
                    ArcadeSynthPadCard(
                        pad = pad,
                        columnLevels = colLevels,
                        peakLevel = peak,
                        onTap = { onPadTap(pad.index) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun ArcadeSynthPadCard(
    pad: SynthPadConfig,
    columnLevels: FloatArray,
    peakLevel: Float,
    onTap: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = remember(pad.colorHex) { parseHexColor(pad.colorHex) }
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.96f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "padScale"
    )
    val glowAlpha = (peakLevel * 0.55f).coerceIn(0f, 0.55f)

    Box(
        modifier = modifier
            .scale(scale)
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.verticalGradient(
                    listOf(
                        accent.copy(alpha = 0.08f + glowAlpha * 0.25f),
                        ConsoleWell
                    )
                )
            )
            .border(
                width = if (peakLevel > 0.25f || isPressed) 1.5.dp else 1.dp,
                color = if (peakLevel > 0.25f || isPressed) accent else ConsoleBezel,
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(color = accent)
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onTap()
            }
            .padding(10.dp)
            .testTag("synth_pad_${pad.index}")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = pad.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = InkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${pad.waveform.name.replace("_", " ")} · ${pad.baseFreqHz.toInt()}Hz",
                        style = MaterialTheme.typography.labelSmall,
                        color = InkMuted,
                        maxLines = 1
                    )
                }
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(if (peakLevel > 0.1f) accent else accent.copy(alpha = 0.3f))
                )
            }

            // Recessed 8x20 LED pixel-grid visualizer
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(ConsoleWell)
                    .border(1.dp, ConsoleBezel.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                    .padding(6.dp)
            ) {
                PixelGridVisualizer(
                    columnLevels = columnLevels,
                    accentColor = accent
                )
            }
        }
    }
}

@Composable
private fun BeatsPromptConsole(
    state: BeatsUiState,
    viewModel: BeatsViewModel
) {
    Surface(
        color = ConsoleSurface,
        shape = RoundedCornerShape(18.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, ConsoleBezel),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "AI Synth Kit Generator",
                    style = MaterialTheme.typography.titleMedium,
                    color = InkPrimary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("8-BIT", "16-BIT").forEach { mode ->
                        FilterChip(
                            selected = state.selectedBitMode == mode,
                            onClick = { viewModel.onBitModeSelected(mode) },
                            label = { Text(mode, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ArcadeMint.copy(alpha = 0.2f),
                                selectedLabelColor = ArcadeMint
                            ),
                            modifier = Modifier.testTag("bit_mode_$mode")
                        )
                    }
                }
            }

            OutlinedTextField(
                value = state.promptInput,
                onValueChange = viewModel::onPromptChange,
                label = { Text("Genre or arcade mood") },
                placeholder = { Text("e.g. Haunted castle synth boss") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ArcadeMint,
                    unfocusedBorderColor = ConsoleBezel,
                    focusedContainerColor = ConsoleWell,
                    unfocusedContainerColor = ConsoleWell,
                    focusedTextColor = InkPrimary,
                    unfocusedTextColor = InkPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("beats_prompt_input")
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SynthKit.QUICK_MOOD_PROMPTS.forEach { preset ->
                    FilterChip(
                        selected = state.promptInput.equals(preset, ignoreCase = true),
                        onClick = { viewModel.generateKit(preset) },
                        label = { Text(preset, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = ConsoleSurfaceElevated,
                            selectedContainerColor = ArcadeMint.copy(alpha = 0.2f),
                            selectedLabelColor = ArcadeMint,
                            labelColor = InkSecondary
                        )
                    )
                }
            }

            Button(
                onClick = { viewModel.generateKit() },
                enabled = !state.isGeneratingKit,
                colors = ButtonDefaults.buttonColors(
                    containerColor = ArcadeMint,
                    contentColor = ConsoleWell
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("generate_kit_button")
            ) {
                if (state.isGeneratingKit) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = ConsoleWell
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Synthesizing kit with Gemini...")
                } else {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Generate Arcade Kit")
                }
            }
        }
    }
}

@Composable
private fun StepSequencerSheetContent(
    kit: SynthKit,
    currentStep: Int,
    onToggleStep: (Int, Int) -> Unit,
    onClear: () -> Unit,
    onClose: () -> Unit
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
                Text("16-Step Loop Sequencer", style = MaterialTheme.typography.titleLarge, color = InkPrimary)
                Text("${kit.bpm} BPM · Tap cells to toggle hits", style = MaterialTheme.typography.bodySmall, color = InkMuted)
            }
            Row {
                IconButton(onClick = onClear) {
                    Icon(Icons.Rounded.DeleteSweep, contentDescription = "Clear pattern", tint = SynthCoral)
                }
                IconButton(onClick = onClose) {
                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_close), tint = InkSecondary)
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            kit.pads.forEachIndexed { pIdx, pad ->
                val accent = parseHexColor(pad.colorHex)
                val rowSteps = kit.pattern.getOrNull(pIdx) ?: List(16) { false }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = pad.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        maxLines = 1,
                        modifier = Modifier.width(68.dp)
                    )
                    rowSteps.forEachIndexed { sIdx, active ->
                        val isPlayhead = currentStep == sIdx
                        Box(
                            modifier = Modifier
                                .size(width = 34.dp, height = 38.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(
                                    when {
                                        active -> accent
                                        sIdx % 4 == 0 -> ConsoleSurfaceElevated
                                        else -> ConsoleWell
                                    }
                                )
                                .border(
                                    width = if (isPlayhead) 2.dp else 1.dp,
                                    color = if (isPlayhead) Color.White else ConsoleBezel,
                                    shape = RoundedCornerShape(6.dp)
                                )
                                .clickable { onToggleStep(pIdx, sIdx) }
                        )
                    }
                }
            }
        }
    }
}
