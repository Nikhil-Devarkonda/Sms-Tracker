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
import com.nikhidev.smstacker.ui.about.AboutScreen
import com.nikhidev.smstacker.ui.home.HomeScreen
import com.nikhidev.smstacker.ui.home.HomeViewModel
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

    fun wallpaperPreview(message: String): String =
        "wallpaper_preview?message=${Uri.encode(message)}"
}

@Composable
fun SmsTrackerNavHost() {
    val navController = rememberNavController()
    val context = LocalContext.current.applicationContext
    val repository = remember { DataStoreSettingsRepository(context) }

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
                factory = HomeViewModel.Factory(repository)
            )
            HomeScreen(
                viewModel = homeViewModel,
                onNavigateToSetWallpaper = { navController.navigate(Routes.SET_WALLPAPER) },
                onNavigateToAbout = { navController.navigate(Routes.ABOUT) }
            )
        }

        composable(Routes.SET_WALLPAPER) {
            val wallpaperViewModel: WallpaperViewModel = viewModel(
                factory = WallpaperViewModel.Factory(repository) { msg, file ->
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
    }
}
