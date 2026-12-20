package com.spooferpro.navigation

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.google.android.gms.maps.model.LatLng
import com.spooferpro.ui.screen.HistoryScreen
import com.spooferpro.ui.screen.MapScreen
import com.spooferpro.ui.screen.SettingsScreen
import com.spooferpro.ui.theme.LocalIosFeelEnabled
import com.spooferpro.ui.theme.LocalReducedMotion
import com.spooferpro.viewmodel.MapViewModel
import com.spooferpro.viewmodel.SpoofViewModel

object Routes {
    const val MAP = "map"
    const val SETTINGS = "settings"
    const val HISTORY = "history"
}

@Composable
fun NavGraph(maskCoordinates: Boolean = false) {
    val navController = rememberNavController()
    val iosFeel = LocalIosFeelEnabled.current
    val reducedMotion = LocalReducedMotion.current
    val appleEase = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)
    val enterDur =
        when {
            reducedMotion -> 0
            iosFeel -> 320
            else -> 220
        }
    val exitDur =
        when {
            reducedMotion -> 0
            iosFeel -> 260
            else -> 180
        }

    NavHost(
        navController = navController,
        startDestination = Routes.MAP,
        enterTransition = {
            if (reducedMotion) {
                fadeIn(tween(0))
            } else {
                slideInHorizontally(tween(enterDur, easing = appleEase)) { it / 3 } +
                    fadeIn(tween(enterDur))
            }
        },
        exitTransition = {
            if (reducedMotion) {
                fadeOut(tween(0))
            } else {
                slideOutHorizontally(tween(exitDur, easing = appleEase)) { -it / 5 } +
                    fadeOut(tween(exitDur))
            }
        },
        popEnterTransition = {
            if (reducedMotion) {
                fadeIn(tween(0))
            } else {
                slideInHorizontally(tween(enterDur, easing = appleEase)) { -it / 5 } +
                    fadeIn(tween(enterDur))
            }
        },
        popExitTransition = {
            if (reducedMotion) {
                fadeOut(tween(0))
            } else {
                slideOutHorizontally(tween(exitDur, easing = appleEase)) { it / 3 } +
                    fadeOut(tween(exitDur))
            }
        },
    ) {
        composable(Routes.MAP) { entry ->
            val mapViewModel: MapViewModel = hiltViewModel()
            val spoofViewModel: SpoofViewModel = hiltViewModel()

            val historyLat = entry.savedStateHandle.get<Double>("history_lat")
            val historyLng = entry.savedStateHandle.get<Double>("history_lng")
            val historyAddr = entry.savedStateHandle.get<String>("history_address")
            LaunchedEffect(historyLat, historyLng) {
                if (historyLat != null && historyLng != null) {
                    mapViewModel.setTarget(LatLng(historyLat, historyLng), addressHint = historyAddr)
                    entry.savedStateHandle.remove<Double>("history_lat")
                    entry.savedStateHandle.remove<Double>("history_lng")
                    entry.savedStateHandle.remove<String>("history_address")
                }
            }

            MapScreen(
                mapViewModel = mapViewModel,
                spoofViewModel = spoofViewModel,
                onNavigateToSettings = { navController.navigate(Routes.SETTINGS) },
                onNavigateToHistory = { navController.navigate(Routes.HISTORY) },
            )
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(
                onBack = { navController.popBackStack() },
            )
        }
        composable(Routes.HISTORY) {
            HistoryScreen(
                onBack = { navController.popBackStack() },
                onSelectEntry = { entry ->
                    navController.previousBackStackEntry
                        ?.savedStateHandle
                        ?.set("history_lat", entry.targetLatitude)
                    navController.previousBackStackEntry
                        ?.savedStateHandle
                        ?.set("history_lng", entry.targetLongitude)
                    navController.previousBackStackEntry
                        ?.savedStateHandle
                        ?.set("history_address", entry.destinationName)
                    navController.popBackStack()
                },
                maskCoordinates = maskCoordinates,
            )
        }
    }
}
