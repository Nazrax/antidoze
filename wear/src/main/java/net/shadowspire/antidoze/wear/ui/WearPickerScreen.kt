package net.shadowspire.antidoze.wear.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.ScalingLazyListScope
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Text
import net.shadowspire.antidoze.shared.BuzzPattern
import net.shadowspire.antidoze.shared.BuzzPatterns
import net.shadowspire.antidoze.shared.IntervalOptions

@Composable
fun IntervalPickerScreen(
    label: String,
    currentMs: Long,
    onSelect: (Long) -> Unit,
    onBack: () -> Unit,
) {
    PickerList(label = label) {
        IntervalOptions.all.forEach { ms ->
            item {
                PickerChip(
                    text = IntervalOptions.format(ms),
                    selected = ms == currentMs,
                    onClick = { onSelect(ms); onBack() },
                )
            }
        }
    }
}

@Composable
fun BuzzPatternPickerScreen(
    current: BuzzPattern,
    onSelect: (BuzzPattern) -> Unit,
    onBack: () -> Unit,
) {
    PickerList(label = "Buzz pattern") {
        BuzzPatterns.all.forEach { pattern ->
            item {
                PickerChip(
                    text = pattern.name,
                    selected = pattern == current,
                    onClick = { onSelect(pattern); onBack() },
                )
            }
        }
    }
}

@Composable
private fun PickerList(
    label: String,
    content: ScalingLazyListScope.() -> Unit,
) {
    ScalingLazyColumn(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item {
            Text(text = label, style = MaterialTheme.typography.caption1)
        }
        content()
    }
}

@Composable
private fun PickerChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Chip(
        onClick = onClick,
        label = { Text(text) },
        colors = if (selected) ChipDefaults.primaryChipColors() else ChipDefaults.secondaryChipColors(),
        modifier = Modifier.fillMaxWidth(),
    )
}
