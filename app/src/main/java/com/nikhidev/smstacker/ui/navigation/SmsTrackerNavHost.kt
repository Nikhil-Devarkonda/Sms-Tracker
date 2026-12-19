package com.nikhidev.smstacker.ui.navigation

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.nikhidev.smstacker.data.DataStoreSettingsRepository
import com.nikhidev.smstacker.data.SqliteActivityLogRepository
import com.nikhidev.smstacker.ui.about.AboutScreen
import com.nikhidev.smstacker.ui.home.HomeScreen
import com.nikhidev.smstacker.ui.home.HomeViewModel
import com.nikhidev.smstacker.ui.logs.LogsScreen
import com.nikhidev.smstacker.ui.logs.LogsViewModel
import com.nikhidev.smstacker.ui.simulator.SimulatorScreen
import com.nikhidev.smstacker.ui.simulator.SimulatorViewModel
import com.nikhidev.smstacker.ui.simulator.readDeviceReadiness
import com.nikhidev.smstacker.ui.splash.SplashScreen
import com.nikhidev.smstacker.ui.wallpaper.SetWallpaperScreen
import com.nikhidev.smstacker.ui.wallpaper.WallpaperPreviewScreen
import com.nikhidev.smstacker.ui.wallpaper.WallpaperViewModel
import com.nikhidev.smstacker.utils.WallpaperGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object Routes {
    const val SPLASH = "splash"
    const val HOME = "home"
    const val SET_WALLPAPER = "set_wallpaper"
    const val WALLPAPER_PREVIEW = "wallpaper_preview?message={message}"
    const val ABOUT = "about"
    const val LOGS = "logs"
    const val SIMULATOR = "simulator"

    fun wallpaperPreview(message: String): String =
        "wallpaper_preview?message=${Uri.encode(message)}"
}

@Composable
fun SmsTrackerNavHost(
    repository: DataStoreSettingsRepository? = null,
    isDarkTheme: Boolean = false,
    onToggleTheme: () -> Unit = {}
) {
    val navController = rememberNavController()
    val context = LocalContext.current.applicationContext
    val settingsRepository = remember(repository) { repository ?: DataStoreSettingsRepository(context) }
    val logRepository = remember { SqliteActivityLogRepository.getInstance(context) }

    NavHost(
        navController = navController,
        startDestination = Routes.SPLASH
    ) {
        composable(Routes.SPLASH) {
            SplashScreen(
                onTimeout = {
                    navController.navigate(Routes.HOME) {
                        popUpTo(Routes.SPLASH) { inclusive = true }
                    }
                }
            )
        }

        composable(Routes.HOME) {
            val homeViewModel: HomeViewModel = viewModel(
                factory = HomeViewModel.Factory(settingsRepository, logRepository)
            )
            HomeScreen(
                viewModel = homeViewModel,
                onNavigateToSetWallpaper = { navController.navigate(Routes.SET_WALLPAPER) },
                onNavigateToAbout = { navController.navigate(Routes.ABOUT) },
                onNavigateToLogs = { navController.navigate(Routes.LOGS) },
                onNavigateToSimulator = { navController.navigate(Routes.SIMULATOR) },
                isDarkTheme = isDarkTheme,
                onToggleTheme = onToggleTheme
            )
        }

        composable(Routes.SET_WALLPAPER) {
            val wallpaperViewModel: WallpaperViewModel = viewModel(
                factory = WallpaperViewModel.Factory(settingsRepository, logRepository) { msg, file ->
                    withContext(Dispatchers.IO) {
                        WallpaperGenerator.generateAndSave(context, msg, file)
                    }
                }
            )
            SetWallpaperScreen(
                viewModel = wallpaperViewModel,
                onPreview = { msg -> navController.navigate(Routes.wallpaperPreview(msg)) },
                onBack = { navController.popBackStack() }
            )
        }

        composable(
            route = Routes.WALLPAPER_PREVIEW,
            arguments = listOf(
                navArgument("message") {
                    type = NavType.StringType
                    defaultValue = ""
                }
            )
        ) { backStackEntry ->
            val message = backStackEntry.arguments?.getString("message").orEmpty()
            WallpaperPreviewScreen(
                message = Uri.decode(message),
                onDismiss = { navController.popBackStack() }
            )
        }

        composable(Routes.ABOUT) {
            AboutScreen(onBack = { navController.popBackStack() })
        }

        composable(Routes.LOGS) {
            val logsViewModel: LogsViewModel = viewModel(
                factory = LogsViewModel.Factory(logRepository)
            )
            LogsScreen(
                viewModel = logsViewModel,
                onBack = { navController.popBackStack() },
                isDarkTheme = isDarkTheme,
                onToggleTheme = onToggleTheme
            )
        }

        composable(Routes.SIMULATOR) {
            val simulatorViewModel: SimulatorViewModel = viewModel(
                factory = SimulatorViewModel.Factory(
                    context = context,
                    settingsRepository = settingsRepository,
                    logRepository = logRepository,
                    readinessProvider = { readDeviceReadiness(context, settingsRepository) }
                )
            )
            SimulatorScreen(
                viewModel = simulatorViewModel,
                onBack = { navController.popBackStack() },
                onNavigateToLogs = { navController.navigate(Routes.LOGS) },
                onNavigateToSetWallpaper = { navController.navigate(Routes.SET_WALLPAPER) },
                isDarkTheme = isDarkTheme,
                onToggleTheme = onToggleTheme
            )
        }
    }
}
