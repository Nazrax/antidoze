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
import net.shadowspire.antidoze.shared.BuzzPattern
import net.shadowspire.antidoze.shared.BuzzPatterns
import net.shadowspire.antidoze.shared.IntervalOptions
import net.shadowspire.antidoze.shared.Settings

@Composable
fun WearSettingsScreen(
    settings: Settings,
    onUpdateMinInterval: (Long) -> Unit,
    onUpdateMaxInterval: (Long) -> Unit,
    onUpdateBuzzPattern: (BuzzPattern) -> Unit,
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
            OptionChip(
                label = "Min",
                value = IntervalOptions.format(settings.minIntervalMs),
                onClick = {
                    val idx = IntervalOptions.all.indexOf(settings.minIntervalMs).coerceAtLeast(0)
                    onUpdateMinInterval(IntervalOptions.all[(idx + 1) % IntervalOptions.all.size])
                },
            )
        }

        item {
            OptionChip(
                label = "Max",
                value = IntervalOptions.format(settings.maxIntervalMs),
                onClick = {
                    val idx = IntervalOptions.all.indexOf(settings.maxIntervalMs).coerceAtLeast(0)
                    onUpdateMaxInterval(IntervalOptions.all[(idx + 1) % IntervalOptions.all.size])
                },
            )
        }

        item {
            OptionChip(
                label = "Pattern",
                value = settings.buzzPattern.name,
                onClick = {
                    val idx = BuzzPatterns.all.indexOf(settings.buzzPattern).coerceAtLeast(0)
                    onUpdateBuzzPattern(BuzzPatterns.all[(idx + 1) % BuzzPatterns.all.size])
                },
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
private fun OptionChip(label: String, value: String, onClick: () -> Unit) {
    Chip(
        onClick = onClick,
        label = { Text("$label: $value") },
        colors = ChipDefaults.primaryChipColors(),
        modifier = Modifier.fillMaxWidth(),
    )
}
