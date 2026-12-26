package com.example.ui.guide

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesomeMosaic
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.GlassCard
import com.example.ui.theme.LiquidGlassBackdrop
import com.example.ui.theme.LocalHapticsEnabled
import com.example.ui.theme.PixelDeckTheme

enum class GuideCategory(val label: String) {
    ALL("All"),
    BEATS("Beats"),
    MOSAIC("Mosaic"),
    VOXEL("Voxel"),
    ATELIER("Atelier"),
    TIPS("Pro Tips")
}

private enum class GuideDestination {
    BEATS, MOSAIC, VOXEL, ATELIER, SETTINGS
}

private data class GuideCardItem(
    val id: String,
    val category: GuideCategory,
    val badge: String,
    val title: String,
    val summary: String,
    val steps: List<String>,
    val tip: String? = null,
    val actionLabel: String? = null,
    val destination: GuideDestination? = null
)

private val GUIDE_ITEMS = listOf(
    GuideCardItem(
        id = "beats_quickstart",
        category = GuideCategory.BEATS,
        badge = "STUDIO 01",
        title = "Arcade Beats — Synth & Sequencer",
        summary = "Design retro 8-bit and 16-bit drum & synth kits, jam on live LED pads, and chain multi-bar songs.",
        steps = listOf(
            "Enter a mood or genre prompt and tap Generate Kit to craft 8 custom pads with matching BPM and a starter loop.",
            "Tap the 8×20 LED pads to play live, or toggle steps across the 16-step sequencer grid below.",
            "Switch between Pattern Banks A, B, C, and D, copy patterns forward, and arrange them in the Song Chain row.",
            "Use Tap Tempo, the Tap Groove note button (quantizes live taps straight into Kick), and the Swing slider, then export a take or Song Chain WAV."
        ),
        tip = "Leave a loop playing when switching to Mosaic, Voxel, Atelier, or VJ Visualizer — the live audio telemetry drives real-time visuals across the whole console!",
        actionLabel = "Open Arcade Beats",
        destination = GuideDestination.BEATS
    ),
    GuideCardItem(
        id = "mosaic_quickstart",
        category = GuideCategory.MOSAIC,
        badge = "STUDIO 02",
        title = "Mosaic Stamps — Kinetic Print Studio",
        summary = "Generate deterministic mid-century stamp grids, animate them to music, and export print-ready stamp sheets.",
        steps = listOf(
            "Pick a curated collection, type a theme prompt for Gemini, or pull a 5-color palette from any device photo.",
            "Tap Shuffle to explore deterministic seeds, or tap individual stamps to swap across 13 motifs, rotate 90°, shift colors, and set postmark marks.",
            "Editing a stamp automatically locks it so future shuffles keep your favorite tiles intact.",
            "Export Poster PNGs, 9:20 phone wallpapers, 16:10 banners, seamless 1024×1024 tiles, 720×720 icons, or a US Letter Printable Stamp Sheet PDF."
        ),
        tip = "Toggle Kinetic mode to animate your poster with Pulse, Spin, Ripple, or Color Shift synced directly to Arcade Beats.",
        actionLabel = "Open Mosaic Stamps",
        destination = GuideDestination.MOSAIC
    ),
    GuideCardItem(
        id = "voxel_quickstart",
        category = GuideCategory.VOXEL,
        badge = "STUDIO 03",
        title = "Voxel Studio — 3D Sculpture Playground",
        summary = "Explore, generate, morph, and hand-edit 3D block sculptures in a smooth native 60fps viewport.",
        steps = listOf(
            "Start with any built-in model (Sakura Shrine, Coastal Lighthouse, Synth Arcade Bot, Alpine Cabin) and drag to orbit or pinch to zoom.",
            "Open the Prompt modal to build a brand-new sculpture or choose Rebuild Same Blocks to morph your existing blocks into a new shape.",
            "Switch tools between Orbit, Paint, Add, and Erase to sculpt directly on the 3D surface with Glow and Mirror X symmetry.",
            "Use the Data modal to inspect or copy JSON, import custom JSON scenes, export standalone Three.js HTML, or save Wavefront .OBJ meshes."
        ),
        tip = "Try sending a Mosaic poster or Atelier painting straight into Voxel Studio to extrude your 2D art into a 3D relief.",
        actionLabel = "Open Voxel Studio",
        destination = GuideDestination.VOXEL
    ),
    GuideCardItem(
        id = "atelier_quickstart",
        category = GuideCategory.ATELIER,
        badge = "STUDIO 04",
        title = "Motion Atelier — Smart Art & Animation",
        summary = "Draw with vector-assisted brushes, recreate art in iconic movement styles, animate Trim Paths, and export crisp SVG files.",
        steps = listOf(
            "Sketch freely on the 1:1 canvas using 6 brush engines: Pen, Impasto, Spray, Marker, Ribbon, and 4-Way Symmetry.",
            "Manage Backdrop, Subject, and Highlights layers with visibility toggles, Undo/Redo, Smart Shape snap, and Vector Node overlays.",
            "Pick an iconic movement style (Van Gogh, Basquiat, Monet, Kandinsky, Haring, Ukiyo-e, Bauhaus, or Neon) and ask AI to paint a fresh piece or transform your sketch.",
            "Use the Motion & Trim Paths timeline to scrub draw-on animation or run Breathe, Orbit, and Beat Pulse synced to Arcade Beats."
        ),
        tip = "Export your layered artwork directly as an Illustrator-ready .SVG vector file, a high-res PNG, or send it to 3D Voxel Studio.",
        actionLabel = "Open Motion Atelier",
        destination = GuideDestination.ATELIER
    ),
    GuideCardItem(
        id = "pro_cross_studio",
        category = GuideCategory.TIPS,
        badge = "WORKFLOW",
        title = "Cross-Studio Pipelines",
        summary = "PixelDeck is built like a connected hardware rack — outputs from one studio feed straight into the next.",
        steps = listOf(
            "Audio-Reactive Art: Start a groove in Arcade Beats, then jump to Mosaic (Kinetic), Voxel (Audio Reactor), or Atelier (Beat Pulse) to control visuals with the Mini Beat Bar.",
            "2D-to-3D Reliefs: Export or send any Mosaic poster or Atelier painting straight into Voxel Studio to sculpt it as a 3D diorama.",
            "Print & Vector Craft: Save Mosaic stamp sheet PDFs to Documents/PixelDeck/ and Atelier .SVG files for crisp editing in Illustrator or Inkscape."
        )
    ),
    GuideCardItem(
        id = "pro_live_stage",
        category = GuideCategory.TIPS,
        badge = "PERFORMANCE",
        title = "Live Stage Deck & Video Export",
        summary = "Perform all four studios together fullscreen, sweep live synth FX, and export looping MP4 reels straight to your gallery.",
        steps = listOf(
            "Tap the Live Stage banner in the Hub to launch the fullscreen deck with Quad, Mosaic, Voxel, and Atelier scenes.",
            "Drag across the XY Synth FX pad to sweep Filter Cutoff (left/right) and Arcade Drive (up/down) live — toggle Hold FX to lock the tone.",
            "Tap Export Looping MP4 in Mosaic, Voxel, or Atelier to encode a shareable 30fps-ready video clip into Movies/PixelDeck/.",
            "In Arcade Beats, tap Export Per-Pad WAV Stems to save isolated tracks for every active drum and synth pad into Music/PixelDeck/Stems/."
        ),
        tip = "Save your Mosaic, Voxel, and Atelier creations to the Vault to browse them with real visual artwork thumbnails."
    ),
    GuideCardItem(
        id = "pro_post_suite",
        category = GuideCategory.TIPS,
        badge = "POST SUITE",
        title = "Color Lab, Motion FX & Reel Cut",
        summary = "Finish your visuals inside the three-deck Post Suite rack directly under the Live Stage banner in the Hub.",
        steps = listOf(
            "Color Lab: Grade studio renders or device photos with 8 LUT presets, live RGB histogram, draggable Before/After split bar, and AI Mood Grade prompts.",
            "Motion FX: Animate layers on a real keyframe timeline with Linear, Smooth, Bounce, or Elastic easing, kinetic typography, particles, CRT scanlines, RGB split, VHS jitter, and Beat Sync.",
            "Reel Cut: Arrange clips from every studio on a multi-track timeline, trim/split/reorder, tweak speed and transitions, tap Auto-Cut to match your active BPM, and export a final MP4 reel to Movies/PixelDeck/."
        ),
        tip = "Chain them in order: Mosaic / Voxel / Atelier → Color Lab → Motion FX → Reel Cut for polished, music-synced reels!"
    ),
    GuideCardItem(
        id = "pro_labs_glass",
        category = GuideCategory.TIPS,
        badge = "NEW LABS & GLASS",
        title = "Sampler, Zine, Type Lab & Liquid Glass",
        summary = "Open the Labs & Post tab in the Hub for six connected pro tools, or flip on animated Liquid Glass in Settings.",
        steps = listOf(
            "Mic Sampler: Record real microphone audio or chop your active Beat Kit into 8 pitched/reversed pads, and tap P1–P8 to send any slice straight into Arcade Beats.",
            "Zine & Cover: Design vinyl sleeves, posters, and print spreads with bleed/crop marks, risograph grain, PNG/PDF export, and Vault saving.",
            "Type Lab, Camera Deck & VJ Visualizer: Animate kinetic headlines, extract 5-color Mosaic palettes straight from the Camera Deck, or run 5 real-time audio/mic-reactive VJ visualizer modes.",
            "Post Vault & Audio-Baked MP4s: Bookmark Color Lab grades, Motion FX comps, and Reel Cut recipes to the Vault; Mosaic, Voxel, Atelier, Motion FX, Type Lab, Reel Cut, and VJ Visualizer all bake Beats audio into MP4s."
        ),
        tip = "Try the 1-Tap Remix Recipes strip on the Hub Studios tab (Lo-Fi Vinyl, Tokyo Neon, Kyoto Print, Synth Boss) to restyle the whole console instantly, and toggle Liquid Glass in Settings for animated frosted cards everywhere."
    ),
    GuideCardItem(
        id = "pro_themes_vault",
        category = GuideCategory.TIPS,
        badge = "CUSTOMIZE",
        title = "Saved Vault & Live Themes",
        summary = "Keep every kit, poster, diorama, and layered painting organized locally and tune the console's look anytime.",
        steps = listOf(
            "Pull down on the Hub to refresh your Saved Vault, tap the search icon to filter by title, or tap the trash icon for instant removal with Undo.",
            "Tap the gear icon in the Hub header to switch between Obsidian, Warm Paper, Midnight Neon, and Mono Slate themes live.",
            "Adjust accent colors, corner geometry, master synth volume, haptics, and default studio behaviors right inside Settings."
        ),
        actionLabel = "Open Settings",
        destination = GuideDestination.SETTINGS
    )
)

@Composable
fun GuideScreen(
    isExpanded: Boolean,
    onBack: () -> Unit,
    onOpenBeats: () -> Unit,
    onOpenMosaic: () -> Unit,
    onOpenVoxel: () -> Unit,
    onOpenAtelier: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val p = PixelDeckTheme.palette
    val haptic = LocalHapticFeedback.current
    val hapticsOn = LocalHapticsEnabled.current
    var selectedCategory by remember { mutableStateOf(GuideCategory.ALL) }

    fun tick() {
        if (hapticsOn) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    val filteredItems = remember(selectedCategory) {
        if (selectedCategory == GuideCategory.ALL) {
            GUIDE_ITEMS
        } else {
            GUIDE_ITEMS.filter { it.category == selectedCategory }
        }
    }

    fun navigateFor(dest: GuideDestination) {
        when (dest) {
            GuideDestination.BEATS -> onOpenBeats()
            GuideDestination.MOSAIC -> onOpenMosaic()
            GuideDestination.VOXEL -> onOpenVoxel()
            GuideDestination.ATELIER -> onOpenAtelier()
            GuideDestination.SETTINGS -> onOpenSettings()
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LiquidGlassBackdrop()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = if (isExpanded) 880.dp else 640.dp)
                .padding(horizontal = if (isExpanded) 24.dp else 16.dp)
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = { tick(); onBack() },
                    modifier = Modifier.testTag("guide_back_button")
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back),
                        tint = p.inkPrimary
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.guide_title),
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = p.inkPrimary
                    )
                    Text(
                        text = stringResource(R.string.guide_subtitle),
                        style = MaterialTheme.typography.labelSmall,
                        color = p.inkMuted
                    )
                }
                Surface(
                    color = p.mosaicAccent.copy(alpha = if (p.isDark) 0.16f else 0.12f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, p.mosaicAccent.copy(alpha = 0.35f))
                ) {
                    Text(
                        text = "4 + POST",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = p.mosaicAccent,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            // Filter Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GuideCategory.entries.forEach { cat ->
                    val selected = selectedCategory == cat
                    val accent = categoryAccent(cat)
                    FilterChip(
                        selected = selected,
                        onClick = { tick(); selectedCategory = cat },
                        label = {
                            Text(cat.label, style = MaterialTheme.typography.labelSmall)
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = p.surface,
                            selectedContainerColor = accent.copy(alpha = if (p.isDark) 0.2f else 0.14f),
                            selectedLabelColor = accent,
                            labelColor = p.inkSecondary
                        ),
                        modifier = Modifier.testTag("guide_filter_${cat.name}")
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 6.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (selectedCategory == GuideCategory.ALL) {
                    item(key = "pipeline_overview") {
                        PipelineHeroCard()
                    }
                }

                items(filteredItems, key = { it.id }) { item ->
                    val accent = categoryAccent(item.category)
                    val icon = categoryIcon(item.category)
                    GuideSectionCard(
                        item = item,
                        accent = accent,
                        icon = icon,
                        onActionClick = {
                            item.destination?.let {
                                tick()
                                navigateFor(it)
                            }
                        }
                    )
                }

                item { Spacer(Modifier.height(12.dp)) }
            }
        }
    }
}

@Composable
private fun PipelineHeroCard() {
    val p = PixelDeckTheme.palette
    Surface(
        color = p.surface,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, p.bezel),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.linearGradient(
                        listOf(
                            p.beatsAccent.copy(alpha = if (p.isDark) 0.12f else 0.08f),
                            p.coralAccent.copy(alpha = if (p.isDark) 0.08f else 0.05f),
                            Color.Transparent
                        )
                    )
                )
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(p.beatsAccent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.Hub,
                        contentDescription = null,
                        tint = p.beatsAccent,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column {
                    Text(
                        text = "How PixelDeck Connects",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = p.inkPrimary
                    )
                    Text(
                        text = "Every studio speaks to the others in real time",
                        style = MaterialTheme.typography.bodySmall,
                        color = p.inkSecondary
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PipelinePill("Beats Audio", p.beatsAccent, Icons.Rounded.GraphicEq, Modifier.weight(1f))
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, tint = p.inkMuted, modifier = Modifier.size(16.dp))
                PipelinePill("Live Motion", p.coralAccent, Icons.Rounded.PlayArrow, Modifier.weight(1f))
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, tint = p.inkMuted, modifier = Modifier.size(16.dp))
                PipelinePill("3D & Print", p.voxelAccent, Icons.Rounded.ViewInAr, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun PipelinePill(
    label: String,
    accent: Color,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    val p = PixelDeckTheme.palette
    Surface(
        color = p.well,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                color = p.inkPrimary,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun GuideSectionCard(
    item: GuideCardItem,
    accent: Color,
    icon: ImageVector,
    onActionClick: () -> Unit
) {
    val p = PixelDeckTheme.palette
    val onAccent = if (p.isDark) Color(0xFF070A0F) else Color.White

    GlassCard(
        accent = accent,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("guide_card_${item.id}")
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(accent.copy(alpha = if (p.isDark) 0.18f else 0.13f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = item.badge,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = accent
                    )
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = p.inkPrimary
                    )
                }
            }

            Text(
                text = item.summary,
                style = MaterialTheme.typography.bodySmall,
                color = p.inkSecondary
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item.steps.forEachIndexed { idx, step ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(accent.copy(alpha = if (p.isDark) 0.2f else 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${idx + 1}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = accent
                            )
                        }
                        Text(
                            text = step,
                            style = MaterialTheme.typography.bodySmall,
                            color = p.inkPrimary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            if (!item.tip.isNullOrBlank()) {
                Surface(
                    color = p.well,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.28f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            Icons.Rounded.Lightbulb,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = item.tip,
                            style = MaterialTheme.typography.labelSmall,
                            color = p.inkSecondary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            if (item.actionLabel != null && item.destination != null) {
                Button(
                    onClick = onActionClick,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = onAccent
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("guide_open_${item.destination.name.lowercase()}")
                ) {
                    Text(
                        text = item.actionLabel,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Spacer(Modifier.size(8.dp))
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun categoryAccent(category: GuideCategory): Color {
    val p = PixelDeckTheme.palette
    return when (category) {
        GuideCategory.ALL -> p.beatsAccent
        GuideCategory.BEATS -> p.beatsAccent
        GuideCategory.MOSAIC -> p.mosaicAccent
        GuideCategory.VOXEL -> p.voxelAccent
        GuideCategory.ATELIER -> p.coralAccent
        GuideCategory.TIPS -> p.mosaicAccent
    }
}

private fun categoryIcon(category: GuideCategory): ImageVector = when (category) {
    GuideCategory.ALL -> Icons.Rounded.Hub
    GuideCategory.BEATS -> Icons.Rounded.GraphicEq
    GuideCategory.MOSAIC -> Icons.Rounded.AutoAwesomeMosaic
    GuideCategory.VOXEL -> Icons.Rounded.ViewInAr
    GuideCategory.ATELIER -> Icons.Rounded.Brush
    GuideCategory.TIPS -> Icons.Rounded.Palette
}
