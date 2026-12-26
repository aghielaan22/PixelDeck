package com.example.ui

import android.graphics.Bitmap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesomeMosaic
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.ViewInAr
import androidx.compose.material.icons.rounded.AutoAwesomeMosaic
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.data.local.PostVaultKind
import com.example.data.prefs.StudioSettings
import com.example.di.AppContainer
import com.example.ui.atelier.AtelierScreen
import com.example.ui.atelier.AtelierViewModel
import com.example.ui.beats.BeatsScreen
import com.example.ui.beats.BeatsViewModel
import com.example.ui.camera.CameraDeckScreen
import com.example.ui.colorlab.ColorLabScreen
import com.example.ui.colorlab.ColorLabViewModel
import com.example.ui.guide.GuideScreen
import com.example.ui.hub.HubScreen
import com.example.ui.hub.HubViewModel
import com.example.ui.hub.VaultItem
import com.example.ui.mosaic.MosaicScreen
import com.example.ui.mosaic.MosaicViewModel
import com.example.ui.mosaic.StampCanvasRenderer
import com.example.ui.motionfx.MotionFxScreen
import com.example.ui.motionfx.MotionFxViewModel
import com.example.ui.reelcut.ReelCutScreen
import com.example.ui.reelcut.ReelCutViewModel
import com.example.ui.sampler.SamplerScreen
import com.example.ui.sampler.SamplerViewModel
import com.example.ui.settings.SettingsScreen
import com.example.ui.stage.StageScreen
import com.example.ui.theme.LocalLiquidGlass
import com.example.ui.theme.PixelDeckTheme
import com.example.ui.typelab.TypeLabScreen
import com.example.ui.typelab.TypeLabViewModel
import com.example.ui.visualizer.VisualizerScreen
import com.example.ui.visualizer.VisualizerViewModel
import com.example.ui.voxel.VoxelCanvasRenderer
import com.example.ui.voxel.VoxelScreen
import com.example.ui.voxel.VoxelViewModel
import com.example.ui.zine.ZineScreen
import com.example.ui.zine.ZineViewModel

const val ROUTE_HUB = "hub"
const val ROUTE_BEATS = "beats"
const val ROUTE_MOSAIC = "mosaic"
const val ROUTE_VOXEL = "voxel"
const val ROUTE_ATELIER = "atelier"
const val ROUTE_STAGE = "stage"
const val ROUTE_CAMERA = "camera"
const val ROUTE_COLOR_LAB = "color_lab"
const val ROUTE_MOTION_FX = "motion_fx"
const val ROUTE_REEL_CUT = "reel_cut"
const val ROUTE_ZINE = "zine"
const val ROUTE_TYPE_LAB = "type_lab"
const val ROUTE_SAMPLER = "sampler"
const val ROUTE_VISUALIZER = "visualizer"
const val ROUTE_GUIDE = "guide"
const val ROUTE_SETTINGS = "settings"

private val FULLSCREEN_ROUTES = setOf(
    ROUTE_STAGE,
    ROUTE_CAMERA,
    ROUTE_COLOR_LAB,
    ROUTE_MOTION_FX,
    ROUTE_REEL_CUT,
    ROUTE_ZINE,
    ROUTE_TYPE_LAB,
    ROUTE_SAMPLER,
    ROUTE_VISUALIZER
)

private data class StudioTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val accent: Color
)

@Composable
fun PixelDeckApp(
    container: AppContainer,
    settings: StudioSettings
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_HUB
    val appContext = LocalContext.current.applicationContext
    val p = PixelDeckTheme.palette
    val glass = LocalLiquidGlass.current
    val onAccent = if (p.isDark) Color(0xFF070A0F) else Color.White

    val hubViewModel: HubViewModel = viewModel(factory = HubViewModel.provideFactory(container.repository))
    val beatsViewModel: BeatsViewModel = viewModel(
        factory = BeatsViewModel.provideFactory(container.aiService, container.synthEngine, container.repository)
    )
    val mosaicViewModel: MosaicViewModel = viewModel(
        factory = MosaicViewModel.provideFactory(container.repository, container.aiService)
    )
    val voxelViewModel: VoxelViewModel = viewModel(
        factory = VoxelViewModel.provideFactory(appContext, container.aiService, container.repository)
    )
    val atelierViewModel: AtelierViewModel = viewModel(
        factory = AtelierViewModel.provideFactory(container.aiService, container.repository)
    )
    val colorLabViewModel: ColorLabViewModel = viewModel(
        factory = ColorLabViewModel.provideFactory(container.aiService, container.repository)
    )
    val motionFxViewModel: MotionFxViewModel = viewModel(
        factory = MotionFxViewModel.provideFactory(container.repository)
    )
    val reelCutViewModel: ReelCutViewModel = viewModel(
        factory = ReelCutViewModel.provideFactory(container.repository)
    )
    val zineViewModel: ZineViewModel = viewModel(factory = ZineViewModel.provideFactory(container.repository))
    val typeLabViewModel: TypeLabViewModel = viewModel(factory = TypeLabViewModel.provideFactory())
    val samplerViewModel: SamplerViewModel = viewModel(factory = SamplerViewModel.provideFactory(container.synthEngine))
    val visualizerViewModel: VisualizerViewModel = viewModel(factory = VisualizerViewModel.provideFactory())

    LaunchedEffect(settings.masterVolume) {
        container.synthEngine.setMasterVolume(settings.masterVolume)
    }

    LaunchedEffect(settings) {
        beatsViewModel.applyDefaultBitMode(settings.defaultBitMode)
        mosaicViewModel.applyDefaultPerforated(settings.mosaicPerforatedDefault)
        voxelViewModel.applySettingsDefaults(settings)
    }

    val studioTabs = listOf(
        StudioTab(ROUTE_HUB, R.string.nav_hub, Icons.Rounded.Dashboard, Icons.Outlined.Dashboard, p.beatsAccent),
        StudioTab(ROUTE_BEATS, R.string.nav_beats, Icons.Rounded.GraphicEq, Icons.Outlined.GraphicEq, p.beatsAccent),
        StudioTab(ROUTE_MOSAIC, R.string.nav_mosaic, Icons.Rounded.AutoAwesomeMosaic, Icons.Outlined.AutoAwesomeMosaic, p.mosaicAccent),
        StudioTab(ROUTE_VOXEL, R.string.nav_voxel, Icons.Rounded.ViewInAr, Icons.Outlined.ViewInAr, p.voxelAccent),
        StudioTab(ROUTE_ATELIER, R.string.nav_atelier, Icons.Rounded.Brush, Icons.Outlined.Brush, p.coralAccent)
    )

    val navContainerColor = if (glass.enabled) {
        if (p.isDark) Color(0xFF131926).copy(alpha = 0.78f) else Color.White.copy(alpha = 0.80f)
    } else {
        p.surface
    }

    fun navigateTo(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(p.chassis)
    ) {
        val isExpanded = maxWidth >= 840.dp
        val showChrome = currentRoute !in FULLSCREEN_ROUTES

        if (isExpanded) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
            ) {
                if (showChrome) {
                    NavigationRail(containerColor = navContainerColor) {
                        studioTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(tab.route) },
                                icon = {
                                    Icon(
                                        if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = onAccent,
                                    selectedTextColor = tab.accent,
                                    indicatorColor = tab.accent,
                                    unselectedIconColor = p.inkMuted,
                                    unselectedTextColor = p.inkMuted
                                ),
                                modifier = Modifier.testTag("nav_${tab.route}")
                            )
                        }
                    }
                }
                PixelDeckNavHost(
                    navController = navController,
                    isExpanded = true,
                    container = container,
                    settings = settings,
                    hubViewModel = hubViewModel,
                    beatsViewModel = beatsViewModel,
                    mosaicViewModel = mosaicViewModel,
                    voxelViewModel = voxelViewModel,
                    atelierViewModel = atelierViewModel,
                    colorLabViewModel = colorLabViewModel,
                    motionFxViewModel = motionFxViewModel,
                    reelCutViewModel = reelCutViewModel,
                    zineViewModel = zineViewModel,
                    typeLabViewModel = typeLabViewModel,
                    samplerViewModel = samplerViewModel,
                    visualizerViewModel = visualizerViewModel,
                    onNavigate = ::navigateTo,
                    modifier = Modifier.weight(1f)
                )
            }
        } else {
            Scaffold(
                containerColor = p.chassis,
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    if (showChrome) {
                        NavigationBar(containerColor = navContainerColor) {
                            studioTabs.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTo(tab.route) },
                                    icon = {
                                        Icon(
                                            if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes)
                                        )
                                    },
                                    label = { Text(stringResource(tab.labelRes)) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = onAccent,
                                        selectedTextColor = tab.accent,
                                        indicatorColor = tab.accent,
                                        unselectedIconColor = p.inkMuted,
                                        unselectedTextColor = p.inkMuted
                                    ),
                                    modifier = Modifier.testTag("nav_${tab.route}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                PixelDeckNavHost(
                    navController = navController,
                    isExpanded = false,
                    container = container,
                    settings = settings,
                    hubViewModel = hubViewModel,
                    beatsViewModel = beatsViewModel,
                    mosaicViewModel = mosaicViewModel,
                    voxelViewModel = voxelViewModel,
                    atelierViewModel = atelierViewModel,
                    colorLabViewModel = colorLabViewModel,
                    motionFxViewModel = motionFxViewModel,
                    reelCutViewModel = reelCutViewModel,
                    zineViewModel = zineViewModel,
                    typeLabViewModel = typeLabViewModel,
                    samplerViewModel = samplerViewModel,
                    visualizerViewModel = visualizerViewModel,
                    onNavigate = ::navigateTo,
                    modifier = Modifier.padding(innerPadding)
                )
            }
        }
    }
}

@Composable
private fun PixelDeckNavHost(
    navController: NavHostController,
    isExpanded: Boolean,
    container: AppContainer,
    settings: StudioSettings,
    hubViewModel: HubViewModel,
    beatsViewModel: BeatsViewModel,
    mosaicViewModel: MosaicViewModel,
    voxelViewModel: VoxelViewModel,
    atelierViewModel: AtelierViewModel,
    colorLabViewModel: ColorLabViewModel,
    motionFxViewModel: MotionFxViewModel,
    reelCutViewModel: ReelCutViewModel,
    zineViewModel: ZineViewModel,
    typeLabViewModel: TypeLabViewModel,
    samplerViewModel: SamplerViewModel,
    visualizerViewModel: VisualizerViewModel,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val hubState by hubViewModel.uiState.collectAsStateWithLifecycle()
    val synthTelemetry by container.synthEngine.telemetry.collectAsStateWithLifecycle()
    val beatsSnapshot by beatsViewModel.uiState.collectAsStateWithLifecycle()

    fun pullMosaicBitmap(): Bitmap {
        val m = mosaicViewModel.uiState.value
        return StampCanvasRenderer.renderPosterBitmap(
            tiles = m.tiles,
            rows = m.rows,
            cols = m.cols,
            perforated = m.perforatedBorders,
            paletteId = m.paletteId,
            masterSeed = m.masterSeed,
            customPalette = m.customPalette,
            postmarkStyle = m.postmarkStyle,
            paperGrain = m.paperGrain
        )
    }

    fun pullVoxelBitmap(): Bitmap {
        val v = voxelViewModel.uiState.value
        return VoxelCanvasRenderer.renderThumbnail(v.boxes, v.lightingMood, 512)
    }

    fun pullAtelierBitmap(): Bitmap = atelierViewModel.renderForVoxelBridge()

    fun buildAudioIfEnabled(durationSec: Float): ShortArray? =
        if (settings.autoBakeAudioInMp4) beatsViewModel.renderActiveKitPcm(durationSec) else null

    NavHost(
        navController = navController,
        startDestination = ROUTE_HUB,
        enterTransition = { fadeIn(animationSpec = tween(180)) },
        exitTransition = { fadeOut(animationSpec = tween(140)) },
        modifier = modifier
    ) {
        composable(ROUTE_HUB) {
            HubScreen(
                viewModel = hubViewModel,
                isExpanded = isExpanded,
                showBadges = settings.showHubBadges,
                compactCards = settings.compactHubCards,
                onOpenBeats = { onNavigate(ROUTE_BEATS) },
                onOpenMosaic = { onNavigate(ROUTE_MOSAIC) },
                onOpenVoxel = { onNavigate(ROUTE_VOXEL) },
                onOpenAtelier = { onNavigate(ROUTE_ATELIER) },
                onOpenStage = { onNavigate(ROUTE_STAGE) },
                onOpenCamera = { onNavigate(ROUTE_CAMERA) },
                onOpenColorLab = { onNavigate(ROUTE_COLOR_LAB) },
                onOpenMotionFx = { onNavigate(ROUTE_MOTION_FX) },
                onOpenReelCut = { onNavigate(ROUTE_REEL_CUT) },
                onOpenZine = { onNavigate(ROUTE_ZINE) },
                onOpenTypeLab = { onNavigate(ROUTE_TYPE_LAB) },
                onOpenSampler = { onNavigate(ROUTE_SAMPLER) },
                onOpenVisualizer = { onNavigate(ROUTE_VISUALIZER) },
                onApplyRemix = { tpl ->
                    beatsViewModel.applyRemixRecipe(tpl.beatKitName, tpl.beatPrompt, tpl.beatBitMode, tpl.beatBpm, tpl.beatSwing)
                    mosaicViewModel.applyRemixRecipe(tpl.mosaicPaletteId, tpl.mosaicSeed, tpl.mosaicPostmark)
                    voxelViewModel.onLightingMoodSelected(tpl.voxelMood)
                    colorLabViewModel.applyPresetById(tpl.colorLabPresetId)
                    motionFxViewModel.applyRemixRecipe(tpl.motionFxStyleName, tpl.motionFxTitle, tpl.motionFxSubtitle, tpl.accentHex)
                    zineViewModel.applyRemixRecipe(tpl.zineTitle, tpl.zineSubtitle, tpl.zineCatalogTag, tpl.zinePaperHex, tpl.zineInkHex, tpl.zineAccentHex)
                    visualizerViewModel.selectModeByName(tpl.visualizerMode)
                    visualizerViewModel.setPrimaryHex(tpl.accentHex)
                    visualizerViewModel.setSecondaryHex(tpl.secondaryHex)
                },
                onOpenGuide = { onNavigate(ROUTE_GUIDE) },
                onOpenSettings = { onNavigate(ROUTE_SETTINGS) },
                onOpenVaultItem = { item ->
                    when (item) {
                        is VaultItem.BeatKit -> {
                            beatsViewModel.loadSavedKit(item.entity)
                            onNavigate(ROUTE_BEATS)
                        }
                        is VaultItem.MosaicPoster -> {
                            mosaicViewModel.loadPreset(item.entity)
                            onNavigate(ROUTE_MOSAIC)
                        }
                        is VaultItem.VoxelDiorama -> {
                            voxelViewModel.loadSavedScene(item.entity)
                            onNavigate(ROUTE_VOXEL)
                        }
                        is VaultItem.AtelierArtwork -> {
                            atelierViewModel.loadSavedArtwork(item.entity)
                            onNavigate(ROUTE_ATELIER)
                        }
                        is VaultItem.PostAsset -> {
                            when (item.entity.kind) {
                                PostVaultKind.COLOR_LAB -> {
                                    colorLabViewModel.loadFromPayload(item.entity.payloadJson)
                                    onNavigate(ROUTE_COLOR_LAB)
                                }
                                PostVaultKind.MOTION_FX -> {
                                    motionFxViewModel.loadFromPayload(item.entity.payloadJson)
                                    onNavigate(ROUTE_MOTION_FX)
                                }
                                PostVaultKind.REEL_CUT -> {
                                    reelCutViewModel.loadFromPayload(item.entity.payloadJson)
                                    onNavigate(ROUTE_REEL_CUT)
                                }
                                PostVaultKind.ZINE -> {
                                    zineViewModel.loadFromPayload(item.entity.payloadJson)
                                    onNavigate(ROUTE_ZINE)
                                }
                            }
                        }
                    }
                }
            )
        }
        composable(ROUTE_BEATS) {
            BeatsScreen(viewModel = beatsViewModel, isExpanded = isExpanded)
        }
        composable(ROUTE_MOSAIC) {
            MosaicScreen(
                viewModel = mosaicViewModel,
                isExpanded = isExpanded,
                telemetry = synthTelemetry,
                onToggleBeatLoop = beatsViewModel::toggleLoop,
                onTriggerBeatPad = beatsViewModel::triggerPad,
                onSendToVoxel = { bitmap, seed ->
                    voxelViewModel.importMosaicPoster(bitmap, seed)
                    onNavigate(ROUTE_VOXEL)
                },
                exportFps = settings.videoExportFps,
                onBuildAudioPcm = ::buildAudioIfEnabled
            )
        }
        composable(ROUTE_VOXEL) {
            VoxelScreen(
                viewModel = voxelViewModel,
                isExpanded = isExpanded,
                telemetry = synthTelemetry,
                onToggleBeatLoop = beatsViewModel::toggleLoop,
                onTriggerBeatPad = beatsViewModel::triggerPad,
                exportFps = settings.videoExportFps,
                onBuildAudioPcm = ::buildAudioIfEnabled
            )
        }
        composable(ROUTE_ATELIER) {
            AtelierScreen(
                viewModel = atelierViewModel,
                isExpanded = isExpanded,
                telemetry = synthTelemetry,
                onToggleBeatLoop = beatsViewModel::toggleLoop,
                onTriggerBeatPad = beatsViewModel::triggerPad,
                onSendToVoxel = { bitmap, title ->
                    voxelViewModel.importMosaicPoster(bitmap, title)
                    onNavigate(ROUTE_VOXEL)
                },
                exportFps = settings.videoExportFps,
                onBuildAudioPcm = ::buildAudioIfEnabled
            )
        }
        composable(ROUTE_STAGE) {
            val mosaicState by mosaicViewModel.uiState.collectAsStateWithLifecycle()
            val voxelState by voxelViewModel.uiState.collectAsStateWithLifecycle()
            val atelierState by atelierViewModel.uiState.collectAsStateWithLifecycle()
            StageScreen(
                kit = beatsSnapshot.activeKit,
                telemetry = synthTelemetry,
                mosaicState = mosaicState,
                voxelState = voxelState,
                atelierState = atelierState,
                onToggleLoop = beatsViewModel::toggleLoop,
                onToggleRecord = beatsViewModel::toggleRecording,
                onTriggerPad = beatsViewModel::triggerPad,
                onSetXyFx = beatsViewModel::setXyFx,
                onBack = { navController.popBackStack() }
            )
        }
        composable(ROUTE_CAMERA) {
            CameraDeckScreen(
                onSendToColorLab = { bmp, label ->
                    colorLabViewModel.loadSourceBitmap(bmp, label)
                    onNavigate(ROUTE_COLOR_LAB)
                },
                onSendToMosaic = { bmp ->
                    mosaicViewModel.applyPaletteFromBitmap(bmp, "Camera")
                    onNavigate(ROUTE_MOSAIC)
                },
                onSendToVoxel = { bmp, label ->
                    voxelViewModel.importMosaicPoster(bmp, label)
                    onNavigate(ROUTE_VOXEL)
                },
                onSendToReelCut = { bmp, label ->
                    reelCutViewModel.addClip(bmp, label, "CAMERA", accentHex = "#5B9DFF")
                    onNavigate(ROUTE_REEL_CUT)
                },
                onBack = { navController.popBackStack() }
            )
        }
        composable(ROUTE_COLOR_LAB) {
            ColorLabScreen(
                viewModel = colorLabViewModel,
                onPullMosaic = ::pullMosaicBitmap,
                onPullVoxel = ::pullVoxelBitmap,
                onPullAtelier = ::pullAtelierBitmap,
                onSendToMotionFx = { bmp, label ->
                    motionFxViewModel.loadSourceBitmap(bmp, label)
                    onNavigate(ROUTE_MOTION_FX)
                },
                onSendToReelCut = { bmp, label ->
                    reelCutViewModel.addClip(bmp, label, "COLOR LAB", accentHex = "#F5A623")
                    onNavigate(ROUTE_REEL_CUT)
                },
                onBack = { navController.popBackStack() }
            )
        }
        composable(ROUTE_MOTION_FX) {
            MotionFxScreen(
                viewModel = motionFxViewModel,
                telemetry = synthTelemetry,
                onToggleBeatLoop = beatsViewModel::toggleLoop,
                onTriggerBeatPad = beatsViewModel::triggerPad,
                onPullColorLab = { colorLabViewModel.latestGradedBitmap() },
                onPullMosaic = ::pullMosaicBitmap,
                onPullVoxel = ::pullVoxelBitmap,
                onPullAtelier = ::pullAtelierBitmap,
                onSendToReelCut = { bmp, label ->
                    reelCutViewModel.addClip(bmp, label, "MOTION FX", accentHex = "#FF6B6B")
                    onNavigate(ROUTE_REEL_CUT)
                },
                exportFps = settings.videoExportFps,
                onBuildAudioPcm = ::buildAudioIfEnabled,
                onBack = { navController.popBackStack() }
            )
        }
        composable(ROUTE_REEL_CUT) {
            ReelCutScreen(
                viewModel = reelCutViewModel,
                beatBpm = beatsSnapshot.activeKit.bpm,
                beatKitName = beatsSnapshot.activeKit.name,
                telemetry = synthTelemetry,
                onToggleBeatLoop = beatsViewModel::toggleLoop,
                onPullMosaic = ::pullMosaicBitmap,
                onPullVoxel = ::pullVoxelBitmap,
                onPullAtelier = ::pullAtelierBitmap,
                onPullColorLab = { colorLabViewModel.latestGradedBitmap() },
                onPullMotionFx = { motionFxViewModel.renderCurrentFrameBitmap(640) },
                exportFps = settings.videoExportFps,
                onBuildAudioPcm = ::buildAudioIfEnabled,
                onBack = { navController.popBackStack() }
            )
        }
        composable(ROUTE_ZINE) {
            ZineScreen(
                viewModel = zineViewModel,
                onPullMosaic = ::pullMosaicBitmap,
                onPullVoxel = ::pullVoxelBitmap,
                onPullAtelier = ::pullAtelierBitmap,
                onPullColorLab = { colorLabViewModel.latestGradedBitmap() },
                onSendToReelCut = { bmp, label ->
                    reelCutViewModel.addClip(bmp, label, "ZINE", accentHex = "#F5C451")
                    onNavigate(ROUTE_REEL_CUT)
                },
                onBack = { navController.popBackStack() }
            )
        }
        composable(ROUTE_TYPE_LAB) {
            TypeLabScreen(
                viewModel = typeLabViewModel,
                telemetry = synthTelemetry,
                onToggleBeatLoop = beatsViewModel::toggleLoop,
                onExportMp4WithAudio = ::buildAudioIfEnabled,
                exportFps = settings.videoExportFps,
                onSendToMotionFx = { bmp, label ->
                    motionFxViewModel.loadSourceBitmap(bmp, label)
                    onNavigate(ROUTE_MOTION_FX)
                },
                onSendToReelCut = { bmp, label ->
                    reelCutViewModel.addClip(bmp, label, "TYPE LAB", accentHex = "#35F2B8")
                    onNavigate(ROUTE_REEL_CUT)
                },
                onBack = { navController.popBackStack() }
            )
        }
        composable(ROUTE_SAMPLER) {
            SamplerScreen(
                viewModel = samplerViewModel,
                activeKit = beatsSnapshot.activeKit,
                onBack = { navController.popBackStack() }
            )
        }
        composable(ROUTE_VISUALIZER) {
            VisualizerScreen(
                viewModel = visualizerViewModel,
                telemetry = synthTelemetry,
                beatBpm = beatsSnapshot.activeKit.bpm,
                onToggleBeatLoop = beatsViewModel::toggleLoop,
                onTriggerBeatPad = beatsViewModel::triggerPad,
                exportFps = settings.videoExportFps,
                onBuildAudioPcm = ::buildAudioIfEnabled,
                onSendToReelCut = { bmp, label ->
                    reelCutViewModel.addClip(bmp, label, "VJ LAB", accentHex = "#35F2B8")
                    onNavigate(ROUTE_REEL_CUT)
                },
                onBack = { navController.popBackStack() }
            )
        }
        composable(ROUTE_GUIDE) {
            GuideScreen(
                isExpanded = isExpanded,
                onBack = { navController.popBackStack() },
                onOpenBeats = { onNavigate(ROUTE_BEATS) },
                onOpenMosaic = { onNavigate(ROUTE_MOSAIC) },
                onOpenVoxel = { onNavigate(ROUTE_VOXEL) },
                onOpenAtelier = { onNavigate(ROUTE_ATELIER) },
                onOpenSettings = { onNavigate(ROUTE_SETTINGS) }
            )
        }
        composable(ROUTE_SETTINGS) {
            SettingsScreen(
                settings = settings,
                vaultState = hubState,
                settingsRepository = container.settingsRepository,
                onClearVault = { hubViewModel.clearAllVault() },
                onResetDefaults = { container.settingsRepository.resetAll() },
                onBack = { navController.popBackStack() }
            )
        }
    }
}
