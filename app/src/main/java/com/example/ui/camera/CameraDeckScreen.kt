package com.example.ui.camera

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesomeMosaic
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Palette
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
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.model.COLOR_LAB_PRESETS
import com.example.ui.colorlab.ColorLabRenderer
import com.example.ui.theme.GlassCard
import com.example.ui.theme.LiquidGlassBackdrop
import com.example.ui.theme.LocalHapticsEnabled
import com.example.ui.theme.PixelDeckTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun CameraDeckScreen(
    onSendToColorLab: (Bitmap, String) -> Unit,
    onSendToMosaic: (Bitmap) -> Unit,
    onSendToVoxel: (Bitmap, String) -> Unit,
    onSendToReelCut: (Bitmap, String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val p = PixelDeckTheme.palette
    val onAccent = if (p.isDark) Color(0xFF070A0F) else Color.White
    val haptic = LocalHapticFeedback.current
    val hapticsOn = LocalHapticsEnabled.current
    val snackbarHostState = remember { SnackbarHostState() }

    var rawBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var selectedPreset by remember { mutableStateOf(COLOR_LAB_PRESETS[1]) } // Tokyo Neon default
    var swatches by remember { mutableStateOf<List<Int>>(emptyList()) }

    fun tick() {
        if (hapticsOn) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    LaunchedEffect(rawBitmap, selectedPreset) {
        val src = rawBitmap ?: return@LaunchedEffect
        val (graded, colors) = withContext(Dispatchers.Default) {
            val g = ColorLabRenderer.renderGradedBitmap(src, selectedPreset.grade, maxDim = 640)
            val cols = extractQuickSwatches(g, 5)
            g to cols
        }
        previewBitmap = graded
        swatches = colors
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bmp ->
        if (bmp != null) {
            rawBitmap = bmp
            scope.launch { snackbarHostState.showSnackbar("Snapshot captured! Pick a LUT or send to any studio.") }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) cameraLauncher.launch(null)
        else scope.launch { snackbarHostState.showSnackbar("Camera permission declined — use Photo Picker anytime.") }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val decoded = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                }
                if (decoded != null) rawBitmap = decoded
            }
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
                IconButton(onClick = { tick(); onBack() }, modifier = Modifier.testTag("camera_back_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back), tint = p.inkPrimary)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Camera Deck", style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), color = p.inkPrimary)
                    Text("Snap, preview LUTs & extract palettes", style = MaterialTheme.typography.labelSmall, color = p.inkMuted)
                }
            }

            // Viewfinder Frame
            GlassCard(accent = p.voxelAccent, modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(p.well),
                    contentAlignment = Alignment.Center
                ) {
                    val bmp = previewBitmap ?: rawBitmap
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Captured frame",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(24.dp)) {
                            Icon(Icons.Rounded.CameraAlt, null, tint = p.voxelAccent, modifier = Modifier.size(48.dp))
                            Text(
                                text = "Snap a frame or pick a photo to test instant LUT grades, extract palettes, or sculpt in 3D.",
                                style = MaterialTheme.typography.bodySmall,
                                color = p.inkSecondary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            // Capture / Pick Row
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = {
                        tick()
                        val ok = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                        if (ok) cameraLauncher.launch(null) else permissionLauncher.launch(Manifest.permission.CAMERA)
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = p.voxelAccent, contentColor = onAccent),
                    modifier = Modifier.weight(1f).heightIn(min = 50.dp).testTag("camera_capture_button")
                ) {
                    Icon(Icons.Rounded.CameraAlt, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Snap Frame")
                }
                OutlinedButton(
                    onClick = {
                        tick()
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 50.dp)
                ) {
                    Icon(Icons.Rounded.AddPhotoAlternate, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("From Gallery")
                }
            }

            // Instant LUT Strip
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                COLOR_LAB_PRESETS.forEach { preset ->
                    FilterChip(
                        selected = selectedPreset.id == preset.id,
                        onClick = { tick(); selectedPreset = preset },
                        label = { Text(preset.label) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = p.mosaicAccent.copy(alpha = 0.24f), selectedLabelColor = p.mosaicAccent)
                    )
                }
            }

            // Extracted Palette Swatches
            if (swatches.isNotEmpty()) {
                GlassCard(accent = p.mosaicAccent, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("EXTRACTED 5-COLOR PALETTE", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = p.mosaicAccent)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            swatches.forEach { argb ->
                                Surface(
                                    color = Color(argb),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                                    modifier = Modifier.weight(1f).height(40.dp)
                                ) {}
                            }
                        }
                    }
                }
            }

            // 1-Tap Cross-Studio Sends
            val sendable = previewBitmap ?: rawBitmap
            if (sendable != null) {
                GlassCard(accent = p.beatsAccent, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("SEND FRAME TO STUDIO", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = p.beatsAccent)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { tick(); onSendToColorLab(sendable, "Camera (${selectedPreset.label})") }, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                                Icon(Icons.Rounded.Palette, null, Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("Grade")
                            }
                            OutlinedButton(onClick = { tick(); onSendToMosaic(sendable) }, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                                Icon(Icons.Rounded.AutoAwesomeMosaic, null, Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("Mosaic")
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { tick(); onSendToVoxel(sendable, "Camera Relief") }, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                                Icon(Icons.Rounded.ViewInAr, null, Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("Voxel 3D")
                            }
                            OutlinedButton(onClick = { tick(); onSendToReelCut(sendable, "Camera Clip") }, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                                Icon(Icons.Rounded.VideoLibrary, null, Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("Reel Cut")
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
        SnackbarHost(hostState = snackbarHostState, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp))
    }
}

private fun extractQuickSwatches(bitmap: Bitmap, count: Int): List<Int> {
    val w = bitmap.width.coerceAtLeast(1)
    val h = bitmap.height.coerceAtLeast(1)
    return List(count) { idx ->
        val px = ((idx + 0.5f) / count * w).toInt().coerceIn(0, w - 1)
        val py = ((0.28f + (idx % 3) * 0.22f) * h).toInt().coerceIn(0, h - 1)
        val c = bitmap.getPixel(px, py)
        AndroidColor.rgb(AndroidColor.red(c), AndroidColor.green(c), AndroidColor.blue(c))
    }
}
