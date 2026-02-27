package net.shadowspire.antidoze

import android.os.Bundle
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
        enableEdgeToEdge()
        setContent {
            AntidozeTheme {
                AntidozeApp()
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
                onUpdateMinInterval = vm::updateMinInterval,
                onUpdateMaxInterval = vm::updateMaxInterval,
                onUpdateBuzzPattern = vm::updateBuzzPattern,
                onStart = vm::start,
                modifier = Modifier.padding(padding),
            )
        }
    }
}
