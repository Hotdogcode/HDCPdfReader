package com.hotdogcode.pdfreader.ui.navigation

import android.os.Build
import android.os.Environment
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.hotdogcode.pdfreader.FocusPdfApplication
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hotdogcode.pdfreader.ui.screens.HomeScreen
import com.hotdogcode.pdfreader.ui.screens.ReaderScreen
import com.hotdogcode.pdfreader.ui.viewmodel.ReaderViewModel
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

object Routes {
    const val HOME = "home"
    const val READER = "reader/{uri}"
    fun reader(uri: String) = "reader/${URLEncoder.encode(uri, StandardCharsets.UTF_8.toString())}"
}

@Composable
fun NavGraph(
    onOpenFilePicker: () -> Unit,
    onRequestAllFilesAccess: () -> Unit,
    onOpenSamplePdf: () -> Unit,
    onToggleDarkMode: () -> Unit,
    isDarkMode: Boolean,
    navController: NavHostController = rememberNavController()
) {
    val context = LocalContext.current
    val app = context.applicationContext as? FocusPdfApplication

    LaunchedEffect(app) {
        app ?: return@LaunchedEffect
        app.pendingUriToNavigate.collect { uri ->
            uri?.let { u ->
                app.clearPendingUriToNavigate()
                navController.navigate(Routes.reader(u)) {
                    launchSingleTop = true
                }
            }
        }
    }

    val requestPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ ->
        onOpenFilePicker()
    }

    NavHost(navController = navController, startDestination = Routes.HOME) {
        composable(Routes.HOME) {
            HomeScreen(
                onOpenPdf = { uri ->
                    navController.navigate(Routes.reader(uri)) {
                        launchSingleTop = true
                    }
                },
                onOpenSamplePdf = onOpenSamplePdf,
                onOpenFilePicker = picker@ {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !Environment.isExternalStorageManager()) {
                        onRequestAllFilesAccess()
                        return@picker
                    }
                    if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.S_V2) {
                        val perm = android.Manifest.permission.READ_EXTERNAL_STORAGE
                        if (ContextCompat.checkSelfPermission(context, perm) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                            requestPermission.launch(perm)
                            return@picker
                        }
                    }
                    onOpenFilePicker()
                }
            )
        }
        composable(
            route = Routes.READER,
            arguments = listOf(navArgument("uri") { type = NavType.StringType })
        ) { backStackEntry: NavBackStackEntry ->
            ReaderScreen(
                onBack = { navController.popBackStack() },
                viewModel = viewModel(backStackEntry),
                onToggleDarkMode = onToggleDarkMode,
                isDarkMode = isDarkMode
            )
        }
    }
}
