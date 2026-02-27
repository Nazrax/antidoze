package net.shadowspire.antidoze

import android.app.AlarmManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import net.shadowspire.antidoze.ui.AntidozeTheme
import net.shadowspire.antidoze.ui.RunningScreen
import net.shadowspire.antidoze.ui.SettingsScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestExactAlarmPermissionIfNeeded()
        enableEdgeToEdge()
        setContent {
            AntidozeTheme {
                AntidozeApp()
            }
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
fun AntidozeApp(vm: AntidozeViewModel = viewModel()) {
    Scaffold(modifier = Modifier.fillMaxSize()) { padding ->
        if (vm.session.isRunning) {
            RunningScreen(
                session = vm.session,
                onStop = vm::stop,
                modifier = Modifier.padding(padding),
            )
        } else {
            SettingsScreen(
                settings = vm.settings,
                syncEnabled = vm.syncEnabled,
                onUpdateMinInterval = vm::updateMinInterval,
                onUpdateMaxInterval = vm::updateMaxInterval,
                onUpdateBuzzPattern = vm::updateBuzzPattern,
                onToggleSync = vm::toggleSync,
                onStart = vm::start,
                modifier = Modifier.padding(padding),
            )
        }
    }
}
