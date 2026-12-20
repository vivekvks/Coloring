package com.example.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import android.app.Application
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.currentBackStackEntryAsState
import com.example.audio.MusicMood
import com.example.data.WorldCategory
import com.example.ui.screens.CategoryGalleryScreen
import com.example.ui.screens.ColoringStudioScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.WorldSelectionScreen
import com.example.viewmodel.ColorJoyViewModel
import com.example.viewmodel.ColoringStudioViewModel

object ColorJoyRoutes {
    const val ROUTE_HOME = "home"
    const val ROUTE_WORLD_SELECTION = "world_selection"
    const val ROUTE_GALLERY = "gallery/{worldId}"
    const val ROUTE_SETTINGS = "settings"
    const val ROUTE_COLORING_STUDIO = "studio/{illustrationId}"

    fun galleryRoute(world: WorldCategory): String = "gallery/${world.id}"
    fun studioRoute(illustrationId: String): String = "studio/$illustrationId"
}

@Composable
fun ColorJoyNavGraph(
    viewModel: ColorJoyViewModel,
    navController: NavHostController = rememberNavController()
) {
    val uiStateState = viewModel.uiState.collectAsStateWithLifecycle()
    val navBackStackEntry by navController.currentBackStackEntryAsState()

    LaunchedEffect(navBackStackEntry?.destination?.route) {
        val mood = when (navBackStackEntry?.destination?.route) {
            ColorJoyRoutes.ROUTE_HOME -> MusicMood.HOME
            ColorJoyRoutes.ROUTE_COLORING_STUDIO -> MusicMood.STUDIO
            ColorJoyRoutes.ROUTE_WORLD_SELECTION,
            ColorJoyRoutes.ROUTE_GALLERY -> MusicMood.EXPLORE
            ColorJoyRoutes.ROUTE_SETTINGS -> null
            else -> null
        }
        if (mood != null) {
            viewModel.setMusicMood(mood)
        }
    }

    val popIfCurrent: (androidx.navigation.NavBackStackEntry) -> Unit = { entry ->
        if (entry.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED) &&
            navController.currentBackStackEntry?.id == entry.id &&
            navController.currentDestination?.route != ColorJoyRoutes.ROUTE_HOME &&
            navController.previousBackStackEntry != null
        ) {
            viewModel.onButtonTap()
            navController.popBackStack()
        }
    }

    val navigateIfCurrent: (androidx.navigation.NavBackStackEntry, String, () -> Unit) -> Unit =
        { entry, route, onBeforeNavigate ->
            if (entry.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED) &&
                navController.currentBackStackEntry?.id == entry.id
            ) {
                onBeforeNavigate()
                navController.navigate(route) {
                    launchSingleTop = true
                }
            }
        }

    NavHost(
        navController = navController,
        startDestination = ColorJoyRoutes.ROUTE_HOME,
        enterTransition = {
            slideIntoContainer(
                AnimatedContentTransitionScope.SlideDirection.Start,
                animationSpec = tween(260)
            ) + fadeIn(tween(220))
        },
        exitTransition = {
            fadeOut(tween(180))
        },
        popEnterTransition = {
            slideIntoContainer(
                AnimatedContentTransitionScope.SlideDirection.End,
                animationSpec = tween(260)
            ) + fadeIn(tween(220))
        },
        popExitTransition = {
            slideOutOfContainer(
                AnimatedContentTransitionScope.SlideDirection.End,
                animationSpec = tween(240)
            ) + fadeOut(tween(180))
        }
    ) {
        composable(ColorJoyRoutes.ROUTE_HOME) { backStackEntry ->
            val uiState = uiStateState.value
            LaunchedEffect(backStackEntry) {
                viewModel.refreshArtworkProgress()
            }
            HomeScreen(
                uiState = uiState,
                onPlayClick = {
                    navigateIfCurrent(backStackEntry, ColorJoyRoutes.ROUTE_WORLD_SELECTION) {
                        viewModel.onWorldSelected()
                    }
                },
                onCategoryClick = { world ->
                    navigateIfCurrent(backStackEntry, ColorJoyRoutes.galleryRoute(world)) {
                        viewModel.onWorldSelected()
                    }
                },
                onSettingsClick = {
                    navigateIfCurrent(backStackEntry, ColorJoyRoutes.ROUTE_SETTINGS) {
                        viewModel.onButtonTap()
                    }
                },
                onToggleMusic = { viewModel.toggleMusic() },
                onToggleSound = { viewModel.toggleSound() },
                onLeoClick = { viewModel.onLeoTapped() }
            )
        }

        composable(ColorJoyRoutes.ROUTE_WORLD_SELECTION) { backStackEntry ->
            val uiState = uiStateState.value
            LaunchedEffect(backStackEntry) {
                viewModel.refreshArtworkProgress()
            }
            WorldSelectionScreen(
                uiState = uiState,
                onBackClick = { popIfCurrent(backStackEntry) },
                onWorldClick = { world ->
                    navigateIfCurrent(backStackEntry, ColorJoyRoutes.galleryRoute(world)) {
                        viewModel.onWorldSelected()
                    }
                },
                onSettingsClick = {
                    navigateIfCurrent(backStackEntry, ColorJoyRoutes.ROUTE_SETTINGS) {
                        viewModel.onButtonTap()
                    }
                }
            )
        }

        composable(
            route = ColorJoyRoutes.ROUTE_GALLERY,
            arguments = listOf(navArgument("worldId") { type = NavType.StringType })
        ) { backStackEntry ->
            val uiState = uiStateState.value
            val worldId = backStackEntry.arguments?.getString("worldId")
            val world = WorldCategory.fromId(worldId)
            LaunchedEffect(backStackEntry) {
                viewModel.refreshArtworkProgress()
            }
            CategoryGalleryScreen(
                selectedWorld = world,
                uiState = uiState,
                onBackClick = { popIfCurrent(backStackEntry) },
                onSwitchWorld = { nextWorld ->
                    if (backStackEntry.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED) &&
                        navController.currentBackStackEntry?.id == backStackEntry.id &&
                        nextWorld != world
                    ) {
                        viewModel.onWorldSelected()
                        navController.navigate(ColorJoyRoutes.galleryRoute(nextWorld)) {
                            popUpTo(ColorJoyRoutes.ROUTE_GALLERY) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                },
                onSettingsClick = {
                    navigateIfCurrent(backStackEntry, ColorJoyRoutes.ROUTE_SETTINGS) {
                        viewModel.onButtonTap()
                    }
                },
                onPageSelected = {
                    viewModel.onButtonTap()
                },
                onOpenColoringPage = { illustrationId ->
                    navigateIfCurrent(backStackEntry, ColorJoyRoutes.studioRoute(illustrationId)) {
                        viewModel.onWorldSelected()
                    }
                }
            )
        }

        composable(
            route = ColorJoyRoutes.ROUTE_COLORING_STUDIO,
            arguments = listOf(navArgument("illustrationId") { type = NavType.StringType })
        ) { backStackEntry ->
            val uiState = uiStateState.value
            val illustrationId = backStackEntry.arguments?.getString("illustrationId").orEmpty()
            val app = LocalContext.current.applicationContext as Application
            val studioViewModel: ColoringStudioViewModel = viewModel(
                viewModelStoreOwner = backStackEntry,
                factory = ColoringStudioViewModel.Factory(app, illustrationId)
            )
            ColoringStudioScreen(
                studioViewModel = studioViewModel,
                hapticsEnabled = uiState.settings.hapticsEnabled,
                isMusicEnabled = uiState.settings.isMusicEnabled,
                isSoundEnabled = uiState.settings.isSoundEnabled,
                onBackClick = {
                    viewModel.refreshArtworkProgress()
                    popIfCurrent(backStackEntry)
                },
                onToggleMusic = { viewModel.toggleMusic() },
                onToggleSound = { viewModel.toggleSound() },
                onPlayTapSound = { viewModel.onButtonTap() },
                onPlayColorSelectSound = { swatchIndex -> viewModel.onColorSelected(swatchIndex) },
                onPlayBrushSound = { viewModel.onBrushStrokeSound() },
                onPlayEraserSound = { viewModel.onEraserStrokeSound() },
                onPlayBucketSound = { viewModel.onBucketFilled() },
                onPlayUndoSound = { viewModel.onUndoSound() },
                onPlayRedoSound = { viewModel.onRedoSound() },
                onPlayRegionCompleteSound = { withCharacterReaction ->
                    viewModel.onRegionCompleted(withCharacterReaction = withCharacterReaction)
                },
                onPlaySaveSound = { viewModel.onSaveSuccess() },
                onPlayCelebrationSound = { viewModel.onArtworkCompleted() }
            )
        }

        composable(ColorJoyRoutes.ROUTE_SETTINGS) { backStackEntry ->
            val uiState = uiStateState.value
            SettingsScreen(
                uiState = uiState,
                onBackClick = { popIfCurrent(backStackEntry) },
                onToggleMusic = { viewModel.toggleMusic() },
                onToggleSound = { viewModel.toggleSound() },
                onMusicVolumeChange = { viewModel.previewMusicVolume(it) },
                onSoundVolumeChange = { viewModel.previewSoundVolume(it) },
                onMusicVolumeChangeFinished = { viewModel.setMusicVolume(it) },
                onSoundVolumeChangeFinished = { viewModel.setSoundVolume(it) },
                onTestSoundClick = { viewModel.playTestSound() },
                onToggleHaptics = { viewModel.toggleHaptics() },
                onToggleGuides = { viewModel.toggleGuides() },
                onResetDefaults = { viewModel.resetSettings() }
            )
        }
    }
}
