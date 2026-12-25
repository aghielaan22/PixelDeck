package com.example.ui.zine

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesomeMosaic
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import com.example.ui.theme.GlassCard
import com.example.ui.theme.LiquidGlassBackdrop
import com.example.ui.theme.LocalHapticsEnabled
import com.example.ui.theme.PixelDeckTheme

@Composable
fun ZineScreen(
    viewModel: ZineViewModel,
    onPullMosaic: () -> Bitmap,
    onPullVoxel: () -> Bitmap,
    onPullAtelier: () -> Bitmap,
    onPullColorLab: () -> Bitmap?,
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

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.loadPhotoUri(context, uri)
    }

    LaunchedEffect(Unit) {
        if (state.sourceBitmap == null) {
            runCatching { onPullMosaic() }.onSuccess { viewModel.loadSourceBitmap(it, "Mosaic Poster") }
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
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton(onClick = { tick(); onBack() }, modifier = Modifier.testTag("zine_back_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back), tint = p.inkPrimary)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Zine & Cover", style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), color = p.inkPrimary)
                    Text("Print sleeves, posters & spreads", style = MaterialTheme.typography.labelSmall, color = p.inkMuted)
                }
                IconButton(onClick = { tick(); viewModel.saveToVault() }, modifier = Modifier.testTag("zine_save_vault")) {
                    Icon(Icons.Rounded.BookmarkAdd, contentDescription = "Save to Vault", tint = p.mosaicAccent)
                }
            }

            // Template Picker
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ZineTemplate.entries.forEach { tmpl ->
                    FilterChip(
                        selected = state.template == tmpl,
                        onClick = { tick(); viewModel.update { it.copy(template = tmpl) } },
                        label = { Text(tmpl.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = p.mosaicAccent.copy(alpha = 0.24f),
                            selectedLabelColor = p.mosaicAccent
                        )
                    )
                }
            }

            // Live Print Preview
            GlassCard(accent = p.mosaicAccent, modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp)
                        .aspectRatio(state.template.wRatio / state.template.hRatio)
                        .clip(RoundedCornerShape(10.dp))
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        ZineRenderer.drawCover(drawContext.canvas.nativeCanvas, size.width.toInt(), size.height.toInt(), state)
                    }
                }
            }

            // Pull Artwork Row
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = false, onClick = { tick(); viewModel.loadSourceBitmap(onPullMosaic(), "Mosaic") }, label = { Text("Mosaic") }, leadingIcon = { Icon(Icons.Rounded.AutoAwesomeMosaic, null, Modifier.size(16.dp), p.mosaicAccent) })
                FilterChip(selected = false, onClick = { tick(); viewModel.loadSourceBitmap(onPullVoxel(), "Voxel") }, label = { Text("Voxel") }, leadingIcon = { Icon(Icons.Rounded.ViewInAr, null, Modifier.size(16.dp), p.voxelAccent) })
                FilterChip(selected = false, onClick = { tick(); viewModel.loadSourceBitmap(onPullAtelier(), "Atelier") }, label = { Text("Atelier") }, leadingIcon = { Icon(Icons.Rounded.Brush, null, Modifier.size(16.dp), p.coralAccent) })
                FilterChip(selected = false, onClick = { tick(); onPullColorLab()?.let { viewModel.loadSourceBitmap(it, "Color Lab") } }, label = { Text("Color Lab") }, leadingIcon = { Icon(Icons.Rounded.Palette, null, Modifier.size(16.dp), p.mosaicAccent) })
                FilterChip(selected = false, onClick = { tick(); photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, label = { Text("Photo") }, leadingIcon = { Icon(Icons.Rounded.AddPhotoAlternate, null, Modifier.size(16.dp), p.beatsAccent) })
            }

            // Copy & Stock Controls
            GlassCard(accent = p.bezelBright, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val tfColors = OutlinedTextFieldDefaults.colors(focusedBorderColor = p.mosaicAccent, unfocusedBorderColor = p.bezel, focusedTextColor = p.inkPrimary, unfocusedTextColor = p.inkPrimary)
                    OutlinedTextField(value = state.title, onValueChange = { v -> viewModel.update { it.copy(title = v.take(36)) } }, label = { Text("Headline") }, singleLine = true, colors = tfColors, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = state.subtitle, onValueChange = { v -> viewModel.update { it.copy(subtitle = v.take(40)) } }, label = { Text("Edition / Subtitle") }, singleLine = true, colors = tfColors, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = state.catalogTag, onValueChange = { v -> viewModel.update { it.copy(catalogTag = v.take(26)) } }, label = { Text("Catalog #") }, singleLine = true, colors = tfColors, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = state.creditsLine, onValueChange = { v -> viewModel.update { it.copy(creditsLine = v.take(64)) } }, label = { Text("Tracklist / Credits") }, singleLine = true, colors = tfColors, modifier = Modifier.fillMaxWidth())

                    Text("Paper Stock & Accent", style = MaterialTheme.typography.labelSmall, color = p.inkSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        listOf(
                            Triple("#F4EFE6", "#141820", "#FF6B57"),
                            Triple("#0D111A", "#F5F7FA", "#35F2B8"),
                            Triple("#1E1729", "#FFF8EC", "#F5C451"),
                            Triple("#E5EAF3", "#121826", "#5B9DFF")
                        ).forEach { (paper, ink, acc) ->
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(Color(android.graphics.Color.parseColor(paper)))
                                    .clickable { tick(); viewModel.update { it.copy(paperHex = paper, inkHex = ink, accentHex = acc) } },
                                contentAlignment = Alignment.Center
                            ) {
                                Box(modifier = Modifier.size(16.dp).clip(CircleShape).background(Color(android.graphics.Color.parseColor(acc))))
                            }
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Bleed & Crop Marks", style = MaterialTheme.typography.bodySmall, color = p.inkPrimary)
                        Switch(checked = state.showBleedMarks, onCheckedChange = { on -> viewModel.update { it.copy(showBleedMarks = on) } }, colors = SwitchDefaults.colors(checkedTrackColor = p.mosaicAccent))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Risograph Grain", style = MaterialTheme.typography.labelSmall, color = p.inkSecondary)
                        Text("${(state.grain * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = p.mosaicAccent)
                    }
                    Slider(value = state.grain, onValueChange = { g -> viewModel.update { it.copy(grain = g) } }, valueRange = 0f..1f, colors = SliderDefaults.colors(thumbColor = p.mosaicAccent, activeTrackColor = p.mosaicAccent))
                }
            }

            // Export Row
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { tick(); viewModel.exportPng(context) }, enabled = !state.isExporting, shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = p.mosaicAccent, contentColor = onAccent), modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                    Icon(Icons.Rounded.Download, null, Modifier.size(18.dp)); Spacer(Modifier.width(4.dp)); Text("PNG")
                }
                Button(onClick = { tick(); viewModel.exportPdf(context) }, enabled = !state.isExporting, shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = p.coralAccent, contentColor = Color.White), modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                    Icon(Icons.Rounded.PictureAsPdf, null, Modifier.size(18.dp)); Spacer(Modifier.width(4.dp)); Text("PDF")
                }
                OutlinedButton(onClick = { tick(); onSendToReelCut(viewModel.renderPreviewBitmap(), state.title) }, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                    Icon(Icons.Rounded.VideoLibrary, null, Modifier.size(18.dp)); Spacer(Modifier.width(4.dp)); Text("Reel")
                }
            }
            Spacer(Modifier.height(16.dp))
        }
        SnackbarHost(hostState = snackbarHostState, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp))
    }
}
