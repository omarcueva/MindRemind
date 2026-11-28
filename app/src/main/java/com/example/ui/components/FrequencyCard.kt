package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.PulseConfig
import kotlin.math.roundToInt

private data class FrequencyPreset(val label: String, val min: Int, val max: Int)

private val PRESETS = listOf(
    FrequencyPreset("1–3m", 1, 3),
    FrequencyPreset("15–30m", 15, 30),
    FrequencyPreset("30–60m", 30, 60),
    FrequencyPreset("60–120m", 60, 120)
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FrequencyCard(
    minMinutes: Int,
    maxMinutes: Int,
    onUpdateBounds: (Int, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    var sliderRange by remember(minMinutes, maxMinutes) {
        mutableStateOf(
            minMinutes.coerceAtMost(180).toFloat()..maxMinutes.coerceAtMost(180).toFloat()
        )
    }
    var showCustomDialog by remember { mutableStateOf(false) }

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = colors.surface),
        border = BorderStroke(1.dp, colors.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("frequency_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Shuffle,
                        contentDescription = "Random interval frequency",
                        tint = colors.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text(
                            text = "Random Frequency",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.onSurface
                        )
                        Text(
                            text = "Randomized delay between chimes",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                }

                TextButton(
                    onClick = { showCustomDialog = true },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("edit_frequency_exact_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = "Enter exact minutes",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Exact")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Text(
                    text = "$minMinutes – $maxMinutes min",
                    style = MaterialTheme.typography.headlineLarge,
                    color = colors.primary,
                    modifier = Modifier.testTag("frequency_bounds_label")
                )
                Text(
                    text = "Avg ${(minMinutes + maxMinutes) / 2} min",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant
                )
            }

            RangeSlider(
                value = sliderRange,
                onValueChange = { newRange ->
                    val start = newRange.start.roundToInt().coerceIn(1, 180)
                    val end = newRange.endInclusive.roundToInt().coerceIn(start, 180)
                    sliderRange = start.toFloat()..end.toFloat()
                },
                onValueChangeFinished = {
                    val start = sliderRange.start.roundToInt().coerceIn(1, 180)
                    val end = sliderRange.endInclusive.roundToInt().coerceIn(start, 180)
                    onUpdateBounds(start, end)
                },
                valueRange = 1f..180f,
                colors = SliderDefaults.colors(
                    thumbColor = colors.primary,
                    activeTrackColor = colors.primary,
                    inactiveTrackColor = colors.surfaceVariant
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("frequency_range_slider")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "1 min",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant
                )
                Text(
                    text = "180 min (3h)",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PRESETS.forEach { preset ->
                    val selected = minMinutes == preset.min && maxMinutes == preset.max
                    FilterChip(
                        selected = selected,
                        onClick = {
                            sliderRange = preset.min.toFloat()..preset.max.toFloat()
                            onUpdateBounds(preset.min, preset.max)
                        },
                        label = {
                            Text(
                                text = preset.label,
                                style = MaterialTheme.typography.labelMedium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = colors.primaryContainer,
                            selectedLabelColor = colors.onPrimaryContainer
                        ),
                        modifier = Modifier
                            .height(40.dp)
                            .testTag("preset_${preset.min}_${preset.max}")
                    )
                }
            }
        }
    }

    if (showCustomDialog) {
        ExactFrequencyDialog(
            initialMin = minMinutes,
            initialMax = maxMinutes,
            onDismiss = { showCustomDialog = false },
            onConfirm = { newMin, newMax ->
                showCustomDialog = false
                sliderRange = newMin.coerceAtMost(180).toFloat()..newMax.coerceAtMost(180).toFloat()
                onUpdateBounds(newMin, newMax)
            }
        )
    }
}

@Composable
private fun ExactFrequencyDialog(
    initialMin: Int,
    initialMax: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int, Int) -> Unit
) {
    var minText by remember { mutableStateOf(initialMin.toString()) }
    var maxText by remember { mutableStateOf(initialMax.toString()) }

    val parsedMin = minText.toIntOrNull()
    val parsedMax = maxText.toIntOrNull()
    val isValid = parsedMin != null && parsedMax != null &&
        parsedMin in PulseConfig.MIN_INTERVAL_BOUND..PulseConfig.MAX_INTERVAL_BOUND &&
        parsedMax in parsedMin..PulseConfig.MAX_INTERVAL_BOUND

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Exact Interval Bounds (min)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Enter minimum and maximum delay in minutes (1–360).",
                    style = MaterialTheme.typography.bodyMedium
                )
                OutlinedTextField(
                    value = minText,
                    onValueChange = { minText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Minimum minutes") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("exact_min_input")
                )
                OutlinedTextField(
                    value = maxText,
                    onValueChange = { maxText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Maximum minutes") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("exact_max_input")
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = isValid,
                onClick = {
                    if (parsedMin != null && parsedMax != null) {
                        onConfirm(parsedMin, parsedMax)
                    }
                },
                modifier = Modifier.testTag("exact_frequency_save_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
