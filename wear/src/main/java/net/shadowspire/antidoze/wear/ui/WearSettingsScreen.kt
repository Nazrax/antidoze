package net.shadowspire.antidoze.wear.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.material.Button
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Text
import net.shadowspire.antidoze.shared.IntervalOptions
import net.shadowspire.antidoze.shared.Settings

@Composable
fun WearSettingsScreen(
    settings: Settings,
    syncEnabled: Boolean,
    onPickMinInterval: () -> Unit,
    onPickMaxInterval: () -> Unit,
    onPickBuzzPattern: () -> Unit,
    onToggleSync: (Boolean) -> Unit,
    onStart: () -> Unit,
) {
    ScalingLazyColumn(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item {
            Text(text = "Antidoze", style = MaterialTheme.typography.title2)
        }
        item {
            SettingChip(
                label = "Min",
                value = IntervalOptions.format(settings.minIntervalMs),
                onClick = onPickMinInterval,
            )
        }
        item {
            SettingChip(
                label = "Max",
                value = IntervalOptions.format(settings.maxIntervalMs),
                onClick = onPickMaxInterval,
            )
        }
        item {
            SettingChip(
                label = "Pattern",
                value = settings.buzzPattern.name,
                onClick = onPickBuzzPattern,
            )
        }
        item {
            Chip(
                onClick = { onToggleSync(!syncEnabled) },
                label = { Text("Sync") },
                secondaryLabel = { Text(if (syncEnabled) "On" else "Off") },
                colors = if (syncEnabled) ChipDefaults.primaryChipColors()
                         else ChipDefaults.secondaryChipColors(),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item {
            Button(
                onClick = onStart,
                modifier = Modifier.fillMaxWidth(0.6f),
            ) {
                Text("Start")
            }
        }
    }
}

@Composable
private fun SettingChip(label: String, value: String, onClick: () -> Unit) {
    Chip(
        onClick = onClick,
        label = { Text(label) },
        secondaryLabel = { Text(value) },
        colors = ChipDefaults.primaryChipColors(),
        modifier = Modifier.fillMaxWidth(),
    )
}
