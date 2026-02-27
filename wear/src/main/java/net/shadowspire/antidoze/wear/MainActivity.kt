package net.shadowspire.antidoze.wear

import android.app.AlarmManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.navigation.SwipeDismissableNavHost
import androidx.wear.compose.navigation.composable
import androidx.wear.compose.navigation.rememberSwipeDismissableNavController
import net.shadowspire.antidoze.wear.ui.BuzzPatternPickerScreen
import net.shadowspire.antidoze.wear.ui.IntervalPickerScreen
import net.shadowspire.antidoze.wear.ui.WearRunningScreen
import net.shadowspire.antidoze.wear.ui.WearSettingsScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestExactAlarmPermissionIfNeeded()
        setContent {
            WearApp()
        }
    }

    private fun requestExactAlarmPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val alarmManager = getSystemService(AlarmManager::class.java)
            if (!alarmManager.canScheduleExactAlarms()) {
                startActivity(
                    Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                        data = Uri.fromParts("package", packageName, null)
                    }
                )
            }
        }
    }
}

@Composable
fun WearApp(vm: WearViewModel = viewModel()) {
    MaterialTheme {
        if (vm.session.isRunning) {
            WearRunningScreen(
                session = vm.session,
                onStop = vm::stop,
            )
        } else {
            WearSettingsNavHost(vm)
        }
    }
}

@Composable
private fun WearSettingsNavHost(vm: WearViewModel) {
    val navController = rememberSwipeDismissableNavController()
    SwipeDismissableNavHost(
        navController = navController,
        startDestination = "settings",
    ) {
        composable("settings") {
            WearSettingsScreen(
                settings = vm.settings,
                syncEnabled = vm.syncEnabled,
                onPickMinInterval = { navController.navigate("pick_min") },
                onPickMaxInterval = { navController.navigate("pick_max") },
                onPickBuzzPattern = { navController.navigate("pick_pattern") },
                onToggleSync = vm::toggleSync,
                onStart = vm::start,
            )
        }
        composable("pick_min") {
            IntervalPickerScreen(
                label = "Min interval",
                currentMs = vm.settings.minIntervalMs,
                onSelect = vm::updateMinInterval,
                onBack = { navController.popBackStack() },
            )
        }
        composable("pick_max") {
            IntervalPickerScreen(
                label = "Max interval",
                currentMs = vm.settings.maxIntervalMs,
                onSelect = vm::updateMaxInterval,
                onBack = { navController.popBackStack() },
            )
        }
        composable("pick_pattern") {
            BuzzPatternPickerScreen(
                current = vm.settings.buzzPattern,
                onSelect = vm::updateBuzzPattern,
                onBack = { navController.popBackStack() },
            )
        }
    }
}
