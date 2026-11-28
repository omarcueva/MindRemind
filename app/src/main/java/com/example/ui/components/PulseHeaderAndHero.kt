package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.VolumeMute
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.scheduler.TimeWindowCalculator
import com.example.ui.PulseUiState
import kotlin.math.roundToInt

@Composable
fun PulseHeaderAndHero(
    uiState: PulseUiState,
    hasNotificationPermission: Boolean,
    onToggleSchedule: () -> Unit,
    onTestSound: () -> Unit,
    onStopSound: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onRequestExactAlarmPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    val config = uiState.config
    val playback = uiState.playback
    val colors = MaterialTheme.colorScheme

    val statusLabel: String
    val statusContainerColor: androidx.compose.ui.graphics.Color
    val statusTextColor: androidx.compose.ui.graphics.Color

    when {
        playback.isPlaying -> {
            statusLabel = if (playback.isTestPreview) "PREVIEWING" else "CHIMING NOW"
            statusContainerColor = colors.primaryContainer
            statusTextColor = colors.onPrimaryContainer
        }
        config.isEnabled && uiState.isInsideActiveWindow -> {
            statusLabel = "ACTIVE"
            statusContainerColor = colors.secondaryContainer
            statusTextColor = colors.onSecondaryContainer
        }
        config.isEnabled -> {
            statusLabel = "STANDBY"
            statusContainerColor = colors.primaryContainer
            statusTextColor = colors.onPrimaryContainer
        }
        else -> {
            statusLabel = "PAUSED"
            statusContainerColor = colors.surfaceVariant
            statusTextColor = colors.onSurfaceVariant
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "pulse_aura")
    val pulsePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (playback.isPlaying) 1400 else 3600,
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_phase"
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Top Brand Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(colors.primary, colors.secondary)
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.NotificationsActive,
                        contentDescription = "PulseBell emblem",
                        tint = colors.onPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column {
                    Text(
                        text = "PulseBell",
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.onBackground
                    )
                    Text(
                        text = "Random progressive chime",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                }
            }

            Surface(
                shape = CircleShape,
                color = statusContainerColor,
                modifier = Modifier.testTag("status_badge")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(statusTextColor)
                    )
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = statusTextColor
                    )
                }
            }
        }

        // Hero Chronometer Card
        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = colors.surface),
            border = BorderStroke(
                width = 1.dp,
                color = if (playback.isPlaying) colors.primary else colors.outlineVariant
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("hero_status_card")
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                // Subtle animated concentric acoustic rings in background
                Canvas(
                    modifier = Modifier
                        .matchParentSize()
                ) {
                    val center = Offset(size.width * 0.86f, size.height * 0.34f)
                    val maxRadius = size.minDimension * 0.85f
                    if (config.isEnabled || playback.isPlaying) {
                        for (i in 0..2) {
                            val progress = (pulsePhase + i / 3f) % 1f
                            val radius = 24f + progress * maxRadius
                            val alpha = (1f - progress) * if (playback.isPlaying) 0.28f else 0.14f
                            val ringColor = if (playback.isPlaying) colors.primary else colors.secondary
                            drawCircle(
                                color = ringColor.copy(alpha = alpha),
                                radius = radius,
                                center = center,
                                style = Stroke(width = if (playback.isPlaying) 3.dp.toPx() else 1.5.dp.toPx())
                            )
                        }
                    } else {
                        drawCircle(
                            color = colors.outline.copy(alpha = 0.15f),
                            radius = maxRadius * 0.55f,
                            center = center,
                            style = Stroke(width = 1.5.dp.toPx())
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    if (playback.isPlaying) {
                        val currentPct = (playback.currentGain * 100f).roundToInt()
                        val elapsedSec = (playback.elapsedMillis / 1000L).toInt()
                        val totalSec = (playback.totalMillis / 1000L).toInt().coerceAtLeast(1)

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "PROGRESSIVE VOLUME ACTIVE",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.primary
                            )
                            Text(
                                text = "$currentPct% Volume",
                                style = MaterialTheme.typography.displayMedium,
                                color = colors.onSurface
                            )
                            Text(
                                text = "Elapsed ${elapsedSec}s of ${totalSec}s • Target ${config.maxVolumePercent}%",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.onSurfaceVariant
                            )
                        }
                    } else if (config.isEnabled) {
                        val nextAt = config.nextTriggerAtMillis
                        val remainingMs = if (nextAt != null) (nextAt - uiState.nowMillis).coerceAtLeast(0L) else 0L
                        val nextClock = nextAt?.let { TimeWindowCalculator.formatClockTimestamp(it) } ?: "--:--"

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = if (uiState.isInsideActiveWindow) {
                                    "NEXT RANDOM NOTIFICATION"
                                } else {
                                    "OUTSIDE DAILY WINDOW • NEXT AT WINDOW OPEN"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.secondary
                            )
                            Text(
                                text = if (nextAt != null) {
                                    "in ${TimeWindowCalculator.formatRemainingDuration(remainingMs)}"
                                } else {
                                    "Scheduling..."
                                },
                                style = MaterialTheme.typography.displayMedium,
                                color = colors.onSurface
                            )
                            Text(
                                text = "Scheduled for $nextClock (${config.minIntervalMinutes}–${config.maxIntervalMinutes} min random range)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.onSurfaceVariant
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "SCHEDULE READY",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurfaceVariant
                            )
                            Text(
                                text = "Notifications Paused",
                                style = MaterialTheme.typography.headlineLarge,
                                color = colors.onSurface
                            )
                            val startText = TimeWindowCalculator.formatTimeOfDay(config.windowStartMinutesOfDay)
                            val endText = TimeWindowCalculator.formatTimeOfDay(config.windowEndMinutesOfDay)
                            Text(
                                text = "Every ${config.minIntervalMinutes}–${config.maxIntervalMinutes} min between $startText and $endText",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.onSurfaceVariant
                            )
                        }
                    }

                    // Action Buttons Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Button(
                            onClick = onToggleSchedule,
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .testTag("toggle_schedule_button"),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (config.isEnabled) colors.surfaceVariant else colors.primary,
                                contentColor = if (config.isEnabled) colors.onSurface else colors.onPrimary
                            ),
                            contentPadding = PaddingValues(horizontal = 16.dp)
                        ) {
                            Icon(
                                imageVector = if (config.isEnabled) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (config.isEnabled) "Pause schedule" else "Start schedule",
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (config.isEnabled) "Pause" else "Start Schedule",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }

                        if (playback.isPlaying) {
                            Button(
                                onClick = onStopSound,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
                                    .testTag("stop_sound_button"),
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.tertiary,
                                    contentColor = colors.onPrimary
                                ),
                                contentPadding = PaddingValues(horizontal = 16.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Stop,
                                    contentDescription = "Stop sound",
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Stop Sound",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        } else {
                            FilledTonalButton(
                                onClick = onTestSound,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
                                    .testTag("test_sound_button"),
                                shape = RoundedCornerShape(16.dp),
                                contentPadding = PaddingValues(horizontal = 16.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.VolumeUp,
                                    contentDescription = "Preview progressive sound",
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Test Sound",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }

                    // Stats / Notice footer
                    if (config.triggerCount > 0 || playback.statusNotice != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (config.triggerCount > 0) {
                                val lastLabel = config.lastTriggeredAtMillis?.let {
                                    "Last pulse ${TimeWindowCalculator.formatClockTimestamp(it)}"
                                } ?: ""
                                Text(
                                    text = "${config.triggerCount} sent • $lastLabel",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.onSurfaceVariant
                                )
                            }
                            playback.statusNotice?.let { notice ->
                                Text(
                                    text = notice,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.primary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Permission & Audio Safeguard Banners
        AnimatedVisibility(visible = !hasNotificationPermission) {
            PermissionBannerCard(
                icon = Icons.Outlined.NotificationsOff,
                title = "Notifications Permission Required",
                description = "Allow notifications so scheduled pulses appear in your shade.",
                actionLabel = "Allow",
                onAction = onRequestNotificationPermission,
                testTag = "grant_notifications_button"
            )
        }

        AnimatedVisibility(visible = !uiState.canScheduleExactAlarms) {
            PermissionBannerCard(
                icon = Icons.Outlined.Alarm,
                title = "Enable Exact Timing",
                description = "Grant exact alarm access for spot-on random minute delivery.",
                actionLabel = "Settings",
                onAction = onRequestExactAlarmPermission,
                testTag = "grant_exact_alarm_button"
            )
        }

        AnimatedVisibility(visible = uiState.isDeviceMediaMuted) {
            Surface(
                shape = MaterialTheme.shapes.small,
                color = colors.tertiaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.VolumeMute,
                        contentDescription = "Media volume muted",
                        tint = colors.onTertiaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Device media volume is currently at 0%. Turn up media volume so progressive chimes are audible.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onTertiaryContainer
                    )
                }
            }
        }
    }
}

@Composable
private fun PermissionBannerCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    description: String,
    actionLabel: String,
    onAction: () -> Unit,
    testTag: String
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = colors.primaryContainer.copy(alpha = 0.7f),
        border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = colors.onPrimaryContainer,
                modifier = Modifier.size(22.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.onPrimaryContainer,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onPrimaryContainer.copy(alpha = 0.85f)
                )
            }
            TextButton(
                onClick = onAction,
                modifier = Modifier
                    .height(48.dp)
                    .testTag(testTag)
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.primary
                )
            }
        }
    }
}
