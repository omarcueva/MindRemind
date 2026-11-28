package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.scheduler.TimeWindowCalculator
import java.time.Instant
import java.time.ZoneId

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActiveWindowCard(
    startMinuteOfDay: Int,
    endMinuteOfDay: Int,
    nowMillis: Long,
    isInsideWindow: Boolean,
    onUpdateWindow: (Int, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    var editingStart by remember { mutableStateOf<Boolean?>(null) }

    val activeMins = TimeWindowCalculator.activeDurationMinutes(startMinuteOfDay, endMinuteOfDay)
    val activeHours = activeMins / 60
    val activeRemMins = activeMins % 60
    val durationLabel = if (activeMins == 1440) {
        "24h all-day active"
    } else if (activeRemMins == 0) {
        "${activeHours}h active daily"
    } else {
        "${activeHours}h ${activeRemMins}m active daily"
    }

    val currentZdt = remember(nowMillis) {
        Instant.ofEpochMilli(nowMillis).atZone(ZoneId.systemDefault())
    }
    val currentMinuteOfDay = currentZdt.hour * 60 + currentZdt.minute

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = colors.surface),
        border = BorderStroke(1.dp, colors.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("active_window_card")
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
                        imageVector = Icons.Outlined.WbSunny,
                        contentDescription = "Daily active hours",
                        tint = colors.secondary,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text(
                            text = "Daily Active Window",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.onSurface
                        )
                        Text(
                            text = durationLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isInsideWindow) colors.secondaryContainer else colors.surfaceVariant
                ) {
                    Text(
                        text = if (isInsideWindow) "IN WINDOW" else "QUIET HOURS",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isInsideWindow) colors.onSecondaryContainer else colors.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            // 24-hour visual timeline bar
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(26.dp)
                ) {
                    val trackHeight = 12.dp.toPx()
                    val trackTop = (size.height - trackHeight) / 2f
                    val corner = CornerRadius(trackHeight / 2f, trackHeight / 2f)

                    drawRoundRect(
                        color = colors.surfaceVariant,
                        topLeft = Offset(0f, trackTop),
                        size = Size(size.width, trackHeight),
                        cornerRadius = corner
                    )

                    val activeBrush = Brush.horizontalGradient(
                        listOf(colors.primary, colors.secondary)
                    )
                    val startFrac = startMinuteOfDay / 1440f
                    val endFrac = endMinuteOfDay / 1440f

                    if (startMinuteOfDay == endMinuteOfDay) {
                        drawRoundRect(
                            brush = activeBrush,
                            topLeft = Offset(0f, trackTop),
                            size = Size(size.width, trackHeight),
                            cornerRadius = corner
                        )
                    } else if (startMinuteOfDay < endMinuteOfDay) {
                        val x0 = startFrac * size.width
                        val w = ((endFrac - startFrac) * size.width).coerceAtLeast(4f)
                        drawRoundRect(
                            brush = activeBrush,
                            topLeft = Offset(x0, trackTop),
                            size = Size(w, trackHeight),
                            cornerRadius = corner
                        )
                    } else {
                        // Overnight wrap-around: [start..24h] + [0h..end]
                        val xStart = startFrac * size.width
                        drawRoundRect(
                            brush = activeBrush,
                            topLeft = Offset(xStart, trackTop),
                            size = Size((size.width - xStart).coerceAtLeast(4f), trackHeight),
                            cornerRadius = corner
                        )
                        val xEnd = endFrac * size.width
                        if (xEnd > 2f) {
                            drawRoundRect(
                                brush = activeBrush,
                                topLeft = Offset(0f, trackTop),
                                size = Size(xEnd, trackHeight),
                                cornerRadius = corner
                            )
                        }
                    }

                    // Current time marker dot
                    val nowX = (currentMinuteOfDay / 1440f) * size.width
                    drawCircle(
                        color = colors.onSurface,
                        radius = 7.dp.toPx(),
                        center = Offset(nowX, size.height / 2f)
                    )
                    drawCircle(
                        color = if (isInsideWindow) colors.secondary else colors.primary,
                        radius = 4.dp.toPx(),
                        center = Offset(nowX, size.height / 2f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("12 AM", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                    Text("6 AM", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                    Text("12 PM", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                    Text("6 PM", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                    Text("12 AM", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                }
            }

            // Start & End Time Picker Pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TimeSlotPill(
                    label = "STARTS AT",
                    timeText = TimeWindowCalculator.formatTimeOfDay(startMinuteOfDay),
                    onClick = { editingStart = true },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("window_start_button")
                )
                TimeSlotPill(
                    label = "STOPS AT",
                    timeText = TimeWindowCalculator.formatTimeOfDay(endMinuteOfDay),
                    onClick = { editingStart = false },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("window_end_button")
                )
            }
        }
    }

    editingStart?.let { isStart ->
        val initialMinute = if (isStart) startMinuteOfDay else endMinuteOfDay
        val pickerState = rememberTimePickerState(
            initialHour = initialMinute / 60,
            initialMinute = initialMinute % 60,
            is24Hour = false
        )
        AlertDialog(
            onDismissRequest = { editingStart = null },
            title = {
                Text(if (isStart) "Active Window Start" else "Active Window End")
            },
            text = {
                TimePicker(state = pickerState)
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val chosen = pickerState.hour * 60 + pickerState.minute
                        if (isStart) {
                            onUpdateWindow(chosen, endMinuteOfDay)
                        } else {
                            onUpdateWindow(startMinuteOfDay, chosen)
                        }
                        editingStart = null
                    },
                    modifier = Modifier.testTag("time_picker_confirm_button")
                ) {
                    Text("Confirm")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingStart = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun TimeSlotPill(
    label: String,
    timeText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = colors.surfaceVariant.copy(alpha = 0.7f),
        border = BorderStroke(1.dp, colors.outlineVariant),
        modifier = modifier
            .height(68.dp)
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant
            )
            Text(
                text = timeText,
                style = MaterialTheme.typography.titleLarge,
                color = colors.onSurface
            )
        }
    }
}
