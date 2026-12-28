package com.example.arrowescape.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.arrowescape.presentation.GameViewModel
import com.example.arrowescape.presentation.about.AboutScreen
import com.example.arrowescape.presentation.daily.DailyChallengeScreen
import com.example.arrowescape.presentation.gameplay.GameplayScreen
import com.example.arrowescape.presentation.levels.LevelSelectScreen
import com.example.arrowescape.presentation.menu.MainMenuScreen
import com.example.arrowescape.presentation.modes.GameModesScreen
import com.example.arrowescape.presentation.onboarding.NameOnboardingScreen
import com.example.arrowescape.presentation.settings.SettingsScreen
import com.example.arrowescape.presentation.splash.SplashScreen
import com.example.arrowescape.presentation.statistics.StatisticsScreen
import com.example.arrowescape.presentation.themes.ThemesScreen

object Routes {
    const val SPLASH = "splash"
    const val ONBOARDING = "onboarding"
    const val MENU = "menu"
    const val MODES = "modes"
    const val LEVELS = "levels"
    const val GAMEPLAY = "gameplay"
    const val DAILY = "daily"
    const val STATS = "stats"
    const val THEMES = "themes"
    const val SETTINGS = "settings"
    const val ABOUT = "about"
}

@Composable
fun ArrowEscapeNavHost(viewModel: GameViewModel) {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = Routes.SPLASH,
        enterTransition = { fadeIn(tween(240)) },
        exitTransition = { fadeOut(tween(180)) },
        popEnterTransition = { fadeIn(tween(220)) },
        popExitTransition = { fadeOut(tween(180)) }
    ) {
        composable(Routes.SPLASH) {
            SplashScreen(
                viewModel = viewModel,
                onNavigateToMenu = {
                    navController.navigate(Routes.MENU) {
                        popUpTo(Routes.SPLASH) { inclusive = true }
                    }
                },
                onNavigateToOnboarding = {
                    navController.navigate(Routes.ONBOARDING) {
                        popUpTo(Routes.SPLASH) { inclusive = true }
                    }
                }
            )
        }

        composable(Routes.ONBOARDING) {
            NameOnboardingScreen(
                viewModel = viewModel,
                onComplete = {
                    navController.navigate(Routes.MENU) {
                        popUpTo(Routes.ONBOARDING) { inclusive = true }
                    }
                }
            )
        }

        composable(Routes.MENU) {
            MainMenuScreen(
                viewModel = viewModel,
                onPlay = {
                    viewModel.startLevel(viewModel.progress.value.unlockedLevel)
                    navController.navigate(Routes.GAMEPLAY)
                },
                onContinue = {
                    viewModel.resumeSavedSession()
                    navController.navigate(Routes.GAMEPLAY)
                },
                onOpenModes = { navController.navigate(Routes.MODES) },
                onOpenDaily = { navController.navigate(Routes.DAILY) },
                onOpenLevels = { navController.navigate(Routes.LEVELS) },
                onOpenStats = { navController.navigate(Routes.STATS) },
                onOpenThemes = { navController.navigate(Routes.THEMES) },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) }
            )
        }

        composable(Routes.MODES) {
            GameModesScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                onLaunchMode = { mode ->
                    viewModel.startMode(mode)
                    navController.navigate(Routes.GAMEPLAY)
                }
            )
        }

        composable(Routes.LEVELS) {
            LevelSelectScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                onSelectLevel = { levelNum ->
                    viewModel.startLevel(levelNum)
                    navController.navigate(Routes.GAMEPLAY)
                }
            )
        }

        composable(Routes.DAILY) {
            DailyChallengeScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                onPlayDaily = { dateKey ->
                    viewModel.startDailyChallenge(dateKey)
                    navController.navigate(Routes.GAMEPLAY)
                }
            )
        }

        composable(Routes.GAMEPLAY) {
            GameplayScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) }
            )
        }

        composable(Routes.STATS) {
            StatisticsScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.THEMES) {
            ThemesScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.SETTINGS) {
            SettingsScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                onOpenAbout = { navController.navigate(Routes.ABOUT) }
            )
        }

        composable(Routes.ABOUT) {
            AboutScreen(onBack = { navController.popBackStack() })
        }
    }
}
