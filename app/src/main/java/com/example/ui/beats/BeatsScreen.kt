package com.example.ui.beats

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.TouchApp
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
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ripple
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
import com.example.ui.theme.LiquidGlassBackdrop
import com.example.ui.theme.LocalHapticsEnabled
import com.example.ui.theme.PixelDeckTheme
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
    val p = PixelDeckTheme.palette
    val haptic = LocalHapticFeedback.current
    val hapticsOn = LocalHapticsEnabled.current

    fun tick() {
        if (hapticsOn) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    LaunchedEffect(state.statusMessage) {
        val msg = state.statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeMessages()
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        LiquidGlassBackdrop()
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
                    BeatsHeaderCard(state, viewModel, ::tick)
                    BeatsPromptConsole(state, viewModel, ::tick)
                    BeatsTransportDeck(state, telemetry, viewModel, ::tick, onExportWav = { viewModel.exportWav(context) })
                    BeatsSongChainCard(
                        state = state,
                        telemetry = telemetry,
                        viewModel = viewModel,
                        onHapticTick = ::tick,
                        onExportSongWav = { viewModel.exportSongWav(context) },
                        onExportStems = { viewModel.exportPadStems(context) }
                    )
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
                        hapticsOn = hapticsOn,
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
                BeatsHeaderCard(state, viewModel, ::tick)
                BeatsErrorBanner(state.errorMessage, viewModel::dismissError)
                BeatsTransportDeck(state, telemetry, viewModel, ::tick, onExportWav = { viewModel.exportWav(context) })
                BeatsSongChainCard(
                    state = state,
                    telemetry = telemetry,
                    viewModel = viewModel,
                    onHapticTick = ::tick,
                    onExportSongWav = { viewModel.exportSongWav(context) },
                    onExportStems = { viewModel.exportPadStems(context) }
                )
                BeatsPadGrid(
                    kit = state.activeKit,
                    telemetry = telemetry,
                    columns = 2,
                    hapticsOn = hapticsOn,
                    onPadTap = { viewModel.triggerPad(it) }
                )
                BeatsPromptConsole(state, viewModel, ::tick)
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
            containerColor = p.surface,
            contentColor = p.inkPrimary
        ) {
            StepSequencerSheetContent(
                kit = state.activeKit,
                currentStep = telemetry.currentStep,
                playingBankIndex = telemetry.activeBankIndex,
                isLoopPlaying = telemetry.isLoopPlaying,
                onSelectBank = { idx -> tick(); viewModel.selectBank(idx) },
                onToggleStep = { pad, step -> tick(); viewModel.toggleStep(pad, step) },
                onRandomize = { tick(); viewModel.randomizePattern() },
                onClear = { tick(); viewModel.clearPattern() },
                onClose = { viewModel.setSequencerSheetVisible(false) }
            )
        }
    }
}

@Composable
private fun BeatsHeaderCard(
    state: BeatsUiState,
    viewModel: BeatsViewModel,
    onHapticTick: () -> Unit
) {
    val p = PixelDeckTheme.palette
    Surface(
        color = p.surface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, p.bezel),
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
                            .background(if (state.isLoopPlaying) p.beatsAccent else p.inkMuted)
                    )
                    Text(
                        text = "${state.activeKit.bitMode} · ${if (state.isLoopPlaying) "LIVE" else "READY"}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = p.beatsAccent
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = state.activeKit.name,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = p.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { onHapticTick(); viewModel.adjustBpm(-4) },
                    modifier = Modifier.testTag("bpm_minus_button")
                ) {
                    Icon(Icons.Rounded.Remove, contentDescription = "Decrease BPM", tint = p.inkSecondary)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "${state.activeKit.bpm}",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = p.beatsAccent
                    )
                    Text(
                        text = "BPM",
                        style = MaterialTheme.typography.labelSmall,
                        color = p.inkMuted
                    )
                }
                IconButton(
                    onClick = { onHapticTick(); viewModel.adjustBpm(4) },
                    modifier = Modifier.testTag("bpm_plus_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Increase BPM", tint = p.inkSecondary)
                }
                FilledTonalIconButton(
                    onClick = { onHapticTick(); viewModel.tapTempo() },
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = p.surfaceElevated,
                        contentColor = p.inkPrimary
                    ),
                    modifier = Modifier.testTag("bpm_tap_button")
                ) {
                    Icon(
                        Icons.Rounded.TouchApp,
                        contentDescription = "Tap tempo"
                    )
                }
                Spacer(Modifier.width(4.dp))
                FilledTonalIconButton(
                    onClick = { onHapticTick(); viewModel.tapGrooveToPattern() },
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = p.beatsAccent.copy(alpha = 0.2f),
                        contentColor = p.beatsAccent
                    ),
                    modifier = Modifier.testTag("tap_groove_button")
                ) {
                    Icon(
                        Icons.Rounded.MusicNote,
                        contentDescription = "Tap groove into Kick pattern"
                    )
                }
                Spacer(Modifier.width(4.dp))
                FilledTonalIconButton(
                    onClick = { onHapticTick(); viewModel.saveCurrentKit() },
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = p.surfaceElevated,
                        contentColor = p.beatsAccent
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
    onHapticTick: () -> Unit,
    onExportWav: () -> Unit
) {
    val p = PixelDeckTheme.palette
    val onAccent = if (p.isDark) Color(0xFF070A0F) else Color.White

    Surface(
        color = p.surface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, p.bezel),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = { onHapticTick(); viewModel.toggleLoop() },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (state.isLoopPlaying) p.beatsAccent else p.surfaceElevated,
                        contentColor = if (state.isLoopPlaying) onAccent else p.inkPrimary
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
                    onClick = { onHapticTick(); viewModel.stopAll() },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, p.bezel),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("stop_playback_button")
                ) {
                    Icon(
                        Icons.Rounded.Stop,
                        contentDescription = stringResource(R.string.cd_stop),
                        tint = p.inkSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Button(
                    onClick = { onHapticTick(); viewModel.toggleRecording() },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (telemetry.isRecording) p.error else p.surfaceElevated,
                        contentColor = if (telemetry.isRecording) Color.White else p.coralAccent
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
                    onClick = { onHapticTick(); viewModel.setSequencerSheetVisible(true) },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, p.bezel),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("open_sequencer_button")
                ) {
                    Icon(Icons.Rounded.GridOn, contentDescription = null, tint = p.beatsAccent, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("16-Step Grid", color = p.inkPrimary, maxLines = 1)
                }

                FilledTonalIconButton(
                    onClick = { onHapticTick(); viewModel.randomizePattern() },
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = p.surfaceElevated,
                        contentColor = p.beatsAccent
                    ),
                    modifier = Modifier.testTag("beats_randomize_pattern_button")
                ) {
                    Icon(Icons.Rounded.Casino, contentDescription = "Randomize beat pattern")
                }

                Button(
                    onClick = { onHapticTick(); onExportWav() },
                    enabled = telemetry.hasRecording && !state.isExportingWav,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = p.coralAccent,
                        contentColor = onAccent,
                        disabledContainerColor = p.surfaceElevated,
                        disabledContentColor = p.inkMuted
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("export_wav_button")
                ) {
                    if (state.isExportingWav) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = onAccent)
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
private fun BeatsSongChainCard(
    state: BeatsUiState,
    telemetry: PadTelemetry,
    viewModel: BeatsViewModel,
    onHapticTick: () -> Unit,
    onExportSongWav: () -> Unit,
    onExportStems: () -> Unit
) {
    val p = PixelDeckTheme.palette
    val onAccent = if (p.isDark) Color(0xFF070A0F) else Color.White
    val kit = state.activeKit
    val labels = SynthKit.BANK_LABELS
    val activeBank = kit.activeBankIndex.coerceIn(0, 3)

    Surface(
        color = p.surface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (kit.chainModeEnabled) p.beatsAccent.copy(alpha = 0.55f) else p.bezel
        ),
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        Icons.Rounded.QueueMusic,
                        contentDescription = null,
                        tint = p.beatsAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = "PATTERN BANKS & SONG CHAIN",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = p.beatsAccent
                        )
                        val liveText = if (kit.chainModeEnabled && telemetry.isLoopPlaying && telemetry.chainSlotIndex >= 0) {
                            "Playing bar ${telemetry.chainSlotIndex + 1}/${kit.songChain.size} · Bank ${labels.getOrElse(telemetry.activeBankIndex) { "A" }}"
                        } else if (kit.chainModeEnabled) {
                            "Chain ready · ${kit.songChain.size} bars"
                        } else {
                            "Editing Bank ${labels[activeBank]} · Single loop"
                        }
                        Text(
                            text = liveText,
                            style = MaterialTheme.typography.labelSmall,
                            color = p.inkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("Chain", style = MaterialTheme.typography.labelSmall, color = p.inkSecondary)
                    Switch(
                        checked = kit.chainModeEnabled,
                        onCheckedChange = { onHapticTick(); viewModel.toggleChainMode() },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = onAccent,
                            checkedTrackColor = p.beatsAccent,
                            uncheckedThumbColor = p.inkMuted,
                            uncheckedTrackColor = p.well
                        ),
                        modifier = Modifier.testTag("chain_mode_toggle")
                    )
                }
            }

            // 4 Bank chips A / B / C / D + Copy to next bank
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                labels.forEachIndexed { idx, label ->
                    val isSelected = activeBank == idx
                    val isPlayingHere = telemetry.isLoopPlaying && telemetry.activeBankIndex == idx
                    Surface(
                        onClick = { onHapticTick(); viewModel.selectBank(idx) },
                        color = when {
                            isSelected -> p.beatsAccent
                            isPlayingHere -> p.beatsAccent.copy(alpha = 0.18f)
                            else -> p.well
                        },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            width = if (isPlayingHere) 1.8.dp else 1.dp,
                            color = if (isPlayingHere || isSelected) p.beatsAccent else p.bezel
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("bank_chip_$label")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        ) {
                            if (isPlayingHere) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(if (isSelected) onAccent else p.beatsAccent)
                                )
                                Spacer(Modifier.width(5.dp))
                            }
                            Text(
                                text = label,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (isSelected) onAccent else p.inkPrimary
                            )
                        }
                    }
                }
                FilledTonalIconButton(
                    onClick = { onHapticTick(); viewModel.copyActiveBankToNext() },
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = p.surfaceElevated,
                        contentColor = p.beatsAccent
                    ),
                    modifier = Modifier.testTag("copy_bank_next_button")
                ) {
                    Icon(
                        Icons.Rounded.ContentCopy,
                        contentDescription = "Copy bank to next"
                    )
                }
            }

            // Song Chain bar pills
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(p.well)
                    .border(1.dp, p.bezel.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                kit.songChain.forEachIndexed { slotIdx, bankIdx ->
                    val playingSlot = kit.chainModeEnabled && telemetry.isLoopPlaying && telemetry.chainSlotIndex == slotIdx
                    Surface(
                        color = when {
                            playingSlot -> p.beatsAccent
                            kit.chainModeEnabled -> p.surfaceElevated
                            else -> p.surface
                        },
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(
                            1.dp,
                            if (playingSlot) p.beatsAccent else p.bezel
                        )
                    ) {
                        Text(
                            text = labels.getOrElse(bankIdx) { "A" },
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (playingSlot) onAccent else p.inkPrimary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            // Quick add / backspace / reset chain controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    labels.forEachIndexed { idx, label ->
                        Surface(
                            onClick = { onHapticTick(); viewModel.appendBankToChain(idx) },
                            color = p.surfaceElevated,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, p.bezel),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("chain_add_$label")
                        ) {
                            Text(
                                text = "+$label",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = p.beatsAccent,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { onHapticTick(); viewModel.removeLastFromChain() },
                        enabled = kit.songChain.size > 1,
                        modifier = Modifier.testTag("chain_undo_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.Backspace,
                            contentDescription = "Remove last bar from chain",
                            tint = if (kit.songChain.size > 1) p.inkSecondary else p.inkMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = { onHapticTick(); viewModel.resetChain() },
                        modifier = Modifier.testTag("chain_reset_button")
                    ) {
                        Icon(
                            Icons.Rounded.RestartAlt,
                            contentDescription = "Reset song chain",
                            tint = p.inkSecondary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }

            // Swing slider
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Swing", style = MaterialTheme.typography.labelSmall, color = p.inkSecondary)
                Slider(
                    value = kit.swing,
                    onValueChange = viewModel::onSwingChange,
                    valueRange = 0f..0.42f,
                    colors = SliderDefaults.colors(
                        thumbColor = p.beatsAccent,
                        activeTrackColor = p.beatsAccent,
                        inactiveTrackColor = p.surfaceHigh
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("beats_swing_slider")
                )
                Text(
                    text = "${(kit.swing * 100).toInt()}%",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = p.beatsAccent
                )
            }

            // Offline full Song Chain WAV export
            OutlinedButton(
                onClick = { onHapticTick(); onExportSongWav() },
                enabled = !state.isExportingSongWav,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, p.beatsAccent.copy(alpha = 0.6f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("export_song_wav_button")
            ) {
                if (state.isExportingSongWav) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = p.beatsAccent
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Rendering ${kit.songChain.size}-bar WAV...", color = p.beatsAccent)
                } else {
                    Icon(
                        Icons.Rounded.LibraryMusic,
                        contentDescription = null,
                        tint = p.beatsAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Export Song Chain WAV (${kit.songChain.size} bars)", color = p.inkPrimary)
                }
            }

            // Per-pad isolated WAV stem export
            OutlinedButton(
                onClick = { onHapticTick(); onExportStems() },
                enabled = !state.isExportingStems,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, p.coralAccent.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("export_pad_stems_button")
            ) {
                if (state.isExportingStems) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = p.coralAccent
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Rendering pad stems...", color = p.coralAccent)
                } else {
                    Icon(
                        Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = p.coralAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Export Per-Pad WAV Stems", color = p.inkPrimary)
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
    hapticsOn: Boolean,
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
                        hapticsOn = hapticsOn,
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
    hapticsOn: Boolean,
    onTap: () -> Unit,
    modifier: Modifier = Modifier
) {
    val p = PixelDeckTheme.palette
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
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.verticalGradient(
                    listOf(
                        accent.copy(alpha = (if (p.isDark) 0.10f else 0.12f) + glowAlpha * 0.25f),
                        p.surface
                    )
                )
            )
            .border(
                width = if (peakLevel > 0.25f || isPressed) 1.8.dp else 1.dp,
                color = if (peakLevel > 0.25f || isPressed) accent else p.bezel,
                shape = RoundedCornerShape(18.dp)
            )
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = accent)
            ) {
                if (hapticsOn) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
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
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = p.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${pad.waveform.name.replace("_", " ")} · ${pad.baseFreqHz.toInt()}Hz",
                        style = MaterialTheme.typography.labelSmall,
                        color = p.inkMuted,
                        maxLines = 1
                    )
                }
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(if (peakLevel > 0.1f) accent else accent.copy(alpha = 0.35f))
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(p.well)
                    .border(1.dp, p.bezel.copy(alpha = 0.7f), RoundedCornerShape(11.dp))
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
    viewModel: BeatsViewModel,
    onHapticTick: () -> Unit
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
                Text(
                    text = "AI Synth Kit Generator",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = p.inkPrimary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("8-BIT", "16-BIT").forEach { mode ->
                        FilterChip(
                            selected = state.selectedBitMode == mode,
                            onClick = { onHapticTick(); viewModel.onBitModeSelected(mode) },
                            label = { Text(mode, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = p.surfaceElevated,
                                selectedContainerColor = p.beatsAccent.copy(alpha = 0.2f),
                                selectedLabelColor = p.beatsAccent,
                                labelColor = p.inkSecondary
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
                    focusedBorderColor = p.beatsAccent,
                    unfocusedBorderColor = p.bezel,
                    focusedContainerColor = p.well,
                    unfocusedContainerColor = p.well,
                    focusedTextColor = p.inkPrimary,
                    unfocusedTextColor = p.inkPrimary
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
                        onClick = { onHapticTick(); viewModel.generateKit(preset) },
                        label = { Text(preset, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = p.surfaceElevated,
                            selectedContainerColor = p.beatsAccent.copy(alpha = 0.2f),
                            selectedLabelColor = p.beatsAccent,
                            labelColor = p.inkSecondary
                        )
                    )
                }
            }

            Button(
                onClick = { onHapticTick(); viewModel.generateKit() },
                enabled = !state.isGeneratingKit,
                colors = ButtonDefaults.buttonColors(
                    containerColor = p.beatsAccent,
                    contentColor = onAccent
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
                        color = onAccent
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
    playingBankIndex: Int,
    isLoopPlaying: Boolean,
    onSelectBank: (Int) -> Unit,
    onToggleStep: (Int, Int) -> Unit,
    onRandomize: () -> Unit,
    onClear: () -> Unit,
    onClose: () -> Unit
) {
    val p = PixelDeckTheme.palette
    val onAccent = if (p.isDark) Color(0xFF070A0F) else Color.White
    val labels = SynthKit.BANK_LABELS
    val activeBank = kit.activeBankIndex.coerceIn(0, 3)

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
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "16-Step Sequencer · Bank ${labels[activeBank]}",
                    style = MaterialTheme.typography.titleLarge,
                    color = p.inkPrimary
                )
                Text(
                    "${kit.bpm} BPM · Swing ${(kit.swing * 100).toInt()}% · Tap cells to toggle",
                    style = MaterialTheme.typography.bodySmall,
                    color = p.inkMuted
                )
            }
            Row {
                IconButton(onClick = onRandomize) {
                    Icon(Icons.Rounded.Casino, contentDescription = "Randomize pattern", tint = p.beatsAccent)
                }
                IconButton(onClick = onClear) {
                    Icon(Icons.Rounded.DeleteSweep, contentDescription = "Clear pattern", tint = p.coralAccent)
                }
                IconButton(onClick = onClose) {
                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_close), tint = p.inkSecondary)
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            labels.forEachIndexed { idx, label ->
                val isSelected = activeBank == idx
                val playingHere = isLoopPlaying && playingBankIndex == idx
                Surface(
                    onClick = { onSelectBank(idx) },
                    color = if (isSelected) p.beatsAccent else p.well,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(
                        if (playingHere) 1.8.dp else 1.dp,
                        if (playingHere || isSelected) p.beatsAccent else p.bezel
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "Bank $label",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (isSelected) onAccent else p.inkPrimary
                        )
                    }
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
                                        sIdx % 4 == 0 -> p.surfaceElevated
                                        else -> p.well
                                    }
                                )
                                .border(
                                    width = if (isPlayhead) 2.dp else 1.dp,
                                    color = if (isPlayhead) p.inkPrimary else p.bezel,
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
