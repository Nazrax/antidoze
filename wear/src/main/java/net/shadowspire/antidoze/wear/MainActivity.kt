package net.shadowspire.antidoze.wear

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import net.shadowspire.antidoze.wear.ui.WearRunningScreen
import net.shadowspire.antidoze.wear.ui.WearSettingsScreen
import androidx.wear.compose.material.MaterialTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            WearApp()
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
            WearSettingsScreen(
                settings = vm.settings,
                onUpdateMinInterval = vm::updateMinInterval,
                onUpdateMaxInterval = vm::updateMaxInterval,
                onUpdateBuzzPattern = vm::updateBuzzPattern,
                onStart = vm::start,
            )
        }
    }
}
