package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.audio.VolumeCurve
import com.example.data.PlaybackProgress
import com.example.data.PulseConfig
import kotlin.math.roundToInt

@Composable
fun VolumeEnvelopeCard(
    rampSeconds: Int,
    maxVolumePercent: Int,
    playDurationSeconds: Int,
    playback: PlaybackProgress,
    onUpdateEnvelope: (rampSeconds: Int, maxVolumePercent: Int, playDurationSeconds: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme

    var localRamp by remember(rampSeconds) { mutableIntStateOf(rampSeconds) }
    var localMaxVol by remember(maxVolumePercent) { mutableIntStateOf(maxVolumePercent) }
    var localPlayDur by remember(playDurationSeconds) { mutableIntStateOf(playDurationSeconds) }

    val effectiveRamp = localRamp.coerceIn(0, localPlayDur)

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = colors.surface),
        border = BorderStroke(1.dp, colors.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("volume_envelope_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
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
                        imageVector = Icons.Outlined.GraphicEq,
                        contentDescription = "Progressive volume envelope",
                        tint = colors.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text(
                            text = "Progressive Volume",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.onSurface
                        )
                        Text(
                            text = "Silent -> ${localMaxVol}% over ${effectiveRamp}s • Stops at ${localPlayDur}s",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                }
            }

            // Live Volume Envelope Canvas
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colors.surfaceVariant.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, colors.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(110.dp)
                    ) {
                        val w = size.width
                        val h = size.height
                        val topPad = 10.dp.toPx()
                        val bottomPad = 8.dp.toPx()
                        val usableH = (h - topPad - bottomPad).coerceAtLeast(10f)

                        // Horizontal 50% & 100% guide lines
                        val dashed = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                        drawLine(
                            color = colors.outline.copy(alpha = 0.45f),
                            start = Offset(0f, topPad),
                            end = Offset(w, topPad),
                            strokeWidth = 1.dp.toPx(),
                            pathEffect = dashed
                        )
                        drawLine(
                            color = colors.outline.copy(alpha = 0.3f),
                            start = Offset(0f, topPad + usableH * 0.5f),
                            end = Offset(w, topPad + usableH * 0.5f),
                            strokeWidth = 1.dp.toPx(),
                            pathEffect = dashed
                        )

                        val samples = 72
                        val totalMs = localPlayDur * 1000L
                        val strokePath = Path()
                        val fillPath = Path()

                        for (i in 0..samples) {
                            val frac = i / samples.toFloat()
                            val x = frac * w
                            val tMs = (frac * totalMs).toLong()
                            val gain = VolumeCurve.computeGain(
                                elapsedMillis = tMs,
                                rampDurationSeconds = effectiveRamp,
                                maxVolumePercent = localMaxVol,
                                totalDurationSeconds = localPlayDur
                            )
                            val y = topPad + usableH * (1f - gain)
                            if (i == 0) {
                                strokePath.moveTo(x, topPad + usableH)
                                fillPath.moveTo(x, topPad + usableH)
                                strokePath.lineTo(x, y)
                                fillPath.lineTo(x, y)
                            } else {
                                strokePath.lineTo(x, y)
                                fillPath.lineTo(x, y)
                            }
                        }
                        fillPath.lineTo(w, topPad + usableH)
                        fillPath.close()

                        drawPath(
                            path = fillPath,
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    colors.primary.copy(alpha = 0.35f),
                                    colors.secondary.copy(alpha = 0.04f)
                                )
                            )
                        )

                        drawPath(
                            path = strokePath,
                            brush = Brush.horizontalGradient(
                                listOf(colors.secondary, colors.primary)
                            ),
                            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                        )

                        // Ramp boundary vertical marker
                        if (effectiveRamp in 1 until localPlayDur) {
                            val rampX = (effectiveRamp.toFloat() / localPlayDur.toFloat()) * w
                            drawLine(
                                color = colors.secondary.copy(alpha = 0.6f),
                                start = Offset(rampX, topPad),
                                end = Offset(rampX, topPad + usableH),
                                strokeWidth = 1.5.dp.toPx(),
                                pathEffect = dashed
                            )
                        }

                        // Live playhead when playing
                        if (playback.isPlaying && playback.totalMillis > 0L) {
                            val progressFrac = (playback.elapsedMillis.toFloat() / playback.totalMillis.toFloat())
                                .coerceIn(0f, 1f)
                            val playX = progressFrac * w
                            val playY = topPad + usableH * (1f - playback.currentGain)
                            drawLine(
                                color = colors.onSurface,
                                start = Offset(playX, topPad),
                                end = Offset(playX, topPad + usableH),
                                strokeWidth = 2.dp.toPx()
                            )
                            drawCircle(
                                color = colors.primary,
                                radius = 6.dp.toPx(),
                                center = Offset(playX, playY)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "0s (Silent)",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant
                        )
                        if (effectiveRamp > 0) {
                            Text(
                                text = "Peak at ${effectiveRamp}s",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.secondary
                            )
                        }
                        Text(
                            text = "Stop ${localPlayDur}s",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                }
            }

            if (localRamp > localPlayDur) {
                Text(
                    text = "Ramp period (${localRamp}s) exceeds stop duration (${localPlayDur}s), so it will stop after ${localPlayDur}s.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.primary
                )
            }

            // 1. Ramp-up period (seconds)
            EnvelopeParameterControl(
                title = "Ramp-Up Period",
                valueLabel = "${localRamp}s",
                value = localRamp.toFloat(),
                valueRange = PulseConfig.MIN_RAMP_SECONDS.toFloat()..PulseConfig.MAX_RAMP_SECONDS.toFloat(),
                stepDelta = 1,
                minVal = PulseConfig.MIN_RAMP_SECONDS,
                maxVal = PulseConfig.MAX_RAMP_SECONDS,
                onValueChange = { localRamp = it },
                onCommit = {
                    onUpdateEnvelope(localRamp, localMaxVol, localPlayDur)
                },
                sliderTestTag = "ramp_seconds_slider",
                minusTestTag = "ramp_minus_button",
                plusTestTag = "ramp_plus_button"
            )

            // 2. Maximum Volume Level (%)
            EnvelopeParameterControl(
                title = "Maximum Volume Level",
                valueLabel = "${localMaxVol}%",
                value = localMaxVol.toFloat(),
                valueRange = PulseConfig.MIN_VOLUME_PERCENT.toFloat()..PulseConfig.MAX_VOLUME_PERCENT.toFloat(),
                stepDelta = 5,
                minVal = PulseConfig.MIN_VOLUME_PERCENT,
                maxVal = PulseConfig.MAX_VOLUME_PERCENT,
                onValueChange = { localMaxVol = it },
                onCommit = {
                    onUpdateEnvelope(localRamp, localMaxVol, localPlayDur)
                },
                sliderTestTag = "max_volume_slider",
                minusTestTag = "max_volume_minus_button",
                plusTestTag = "max_volume_plus_button"
            )

            // 3. Stop After Duration (seconds)
            EnvelopeParameterControl(
                title = "Stop After Duration",
                valueLabel = "${localPlayDur}s",
                value = localPlayDur.toFloat(),
                valueRange = PulseConfig.MIN_PLAY_DURATION_SECONDS.toFloat()..PulseConfig.MAX_PLAY_DURATION_SECONDS.toFloat(),
                stepDelta = 5,
                minVal = PulseConfig.MIN_PLAY_DURATION_SECONDS,
                maxVal = PulseConfig.MAX_PLAY_DURATION_SECONDS,
                onValueChange = { localPlayDur = it },
                onCommit = {
                    onUpdateEnvelope(localRamp, localMaxVol, localPlayDur)
                },
                sliderTestTag = "play_duration_slider",
                minusTestTag = "play_duration_minus_button",
                plusTestTag = "play_duration_plus_button"
            )
        }
    }
}

@Composable
private fun EnvelopeParameterControl(
    title: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    stepDelta: Int,
    minVal: Int,
    maxVal: Int,
    onValueChange: (Int) -> Unit,
    onCommit: () -> Unit,
    sliderTestTag: String,
    minusTestTag: String,
    plusTestTag: String
) {
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = colors.onSurface
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalIconButton(
                    onClick = {
                        val next = (value.roundToInt() - stepDelta).coerceIn(minVal, maxVal)
                        onValueChange(next)
                        onCommit()
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag(minusTestTag)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Remove,
                        contentDescription = "Decrease $title",
                        modifier = Modifier.size(18.dp)
                    )
                }

                Text(
                    text = valueLabel,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.primary
                )

                FilledTonalIconButton(
                    onClick = {
                        val next = (value.roundToInt() + stepDelta).coerceIn(minVal, maxVal)
                        onValueChange(next)
                        onCommit()
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag(plusTestTag)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = "Increase $title",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        Slider(
            value = value,
            onValueChange = { onValueChange(it.roundToInt().coerceIn(minVal, maxVal)) },
            onValueChangeFinished = onCommit,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = colors.primary,
                activeTrackColor = colors.primary,
                inactiveTrackColor = colors.surfaceVariant
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(sliderTestTag)
        )
    }
}
