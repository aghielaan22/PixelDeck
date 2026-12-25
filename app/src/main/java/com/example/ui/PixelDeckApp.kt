package com.example.ui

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
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.ViewInAr
import androidx.compose.material.icons.rounded.AutoAwesomeMosaic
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
import com.example.data.prefs.StudioSettings
import com.example.di.AppContainer
import com.example.ui.beats.BeatsScreen
import com.example.ui.beats.BeatsViewModel
import com.example.ui.hub.HubScreen
import com.example.ui.hub.HubViewModel
import com.example.ui.hub.VaultItem
import com.example.ui.mosaic.MosaicScreen
import com.example.ui.mosaic.MosaicViewModel
import com.example.ui.settings.SettingsScreen
import com.example.ui.theme.PixelDeckTheme
import com.example.ui.voxel.VoxelScreen
import com.example.ui.voxel.VoxelViewModel

const val ROUTE_HUB = "hub"
const val ROUTE_BEATS = "beats"
const val ROUTE_MOSAIC = "mosaic"
const val ROUTE_VOXEL = "voxel"
const val ROUTE_SETTINGS = "settings"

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

    // Keep global synth audio volume synced live
    LaunchedEffect(settings.masterVolume) {
        container.synthEngine.setMasterVolume(settings.masterVolume)
    }

    // Apply initial studio defaults once preferences emit
    LaunchedEffect(settings) {
        beatsViewModel.applyDefaultBitMode(settings.defaultBitMode)
        mosaicViewModel.applyDefaultPerforated(settings.mosaicPerforatedDefault)
        voxelViewModel.applySettingsDefaults(settings)
    }

    val studioTabs = listOf(
        StudioTab(ROUTE_HUB, R.string.nav_hub, Icons.Rounded.Dashboard, Icons.Outlined.Dashboard, p.beatsAccent),
        StudioTab(ROUTE_BEATS, R.string.nav_beats, Icons.Rounded.GraphicEq, Icons.Outlined.GraphicEq, p.beatsAccent),
        StudioTab(ROUTE_MOSAIC, R.string.nav_mosaic, Icons.Rounded.AutoAwesomeMosaic, Icons.Outlined.AutoAwesomeMosaic, p.mosaicAccent),
        StudioTab(ROUTE_VOXEL, R.string.nav_voxel, Icons.Rounded.ViewInAr, Icons.Outlined.ViewInAr, p.voxelAccent)
    )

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

        if (isExpanded) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
            ) {
                NavigationRail(containerColor = p.surface) {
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
                PixelDeckNavHost(
                    navController = navController,
                    isExpanded = true,
                    container = container,
                    settings = settings,
                    hubViewModel = hubViewModel,
                    beatsViewModel = beatsViewModel,
                    mosaicViewModel = mosaicViewModel,
                    voxelViewModel = voxelViewModel,
                    onNavigate = ::navigateTo,
                    modifier = Modifier.weight(1f)
                )
            }
        } else {
            Scaffold(
                containerColor = p.chassis,
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    NavigationBar(containerColor = p.surface) {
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
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val hubState by hubViewModel.uiState.collectAsStateWithLifecycle()
    val synthTelemetry by container.synthEngine.telemetry.collectAsStateWithLifecycle()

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
                onOpenBeats = { onNavigate(ROUTE_BEATS) },
                onOpenMosaic = { onNavigate(ROUTE_MOSAIC) },
                onOpenVoxel = { onNavigate(ROUTE_VOXEL) },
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
                }
            )
        }
        composable(ROUTE_VOXEL) {
            VoxelScreen(
                viewModel = voxelViewModel,
                isExpanded = isExpanded,
                telemetry = synthTelemetry,
                onToggleBeatLoop = beatsViewModel::toggleLoop,
                onTriggerBeatPad = beatsViewModel::triggerPad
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
