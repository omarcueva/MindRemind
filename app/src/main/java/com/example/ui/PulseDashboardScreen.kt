package com.example.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.components.ActiveWindowCard
import com.example.ui.components.AudioSourceCard
import com.example.ui.components.FrequencyCard
import com.example.ui.components.PulseHeaderAndHero
import com.example.ui.components.VolumeEnvelopeCard

@Composable
fun PulseDashboardScreen(
    viewModel: PulseViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val colors = MaterialTheme.colorScheme

    var hasNotificationPermission by remember {
        mutableStateOf(checkNotificationPermission(context))
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
    }

    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.onCustomAudioPicked(uri)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasNotificationPermission = checkNotificationPermission(context)
                viewModel.refreshSystemStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val onToggleWithPermissionCheck: () -> Unit = {
        if (!uiState.config.isEnabled &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !hasNotificationPermission
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        viewModel.toggleSchedule()
    }

    val onRequestExactAlarms: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val intent = Intent(
                Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                Uri.parse("package:${context.packageName}")
            )
            try {
                context.startActivity(intent)
            } catch (_: Exception) {
            }
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = colors.background
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            colors.background,
                            colors.surfaceVariant.copy(alpha = 0.25f),
                            colors.background
                        )
                    )
                )
                .padding(innerPadding)
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val isExpanded = maxWidth >= 840.dp
                if (isExpanded) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 24.dp, vertical = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            PulseHeaderAndHero(
                                uiState = uiState,
                                hasNotificationPermission = hasNotificationPermission,
                                onToggleSchedule = onToggleWithPermissionCheck,
                                onTestSound = viewModel::testSoundNow,
                                onStopSound = viewModel::stopSoundNow,
                                onRequestNotificationPermission = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                },
                                onRequestExactAlarmPermission = onRequestExactAlarms
                            )
                            FrequencyCard(
                                minMinutes = uiState.config.minIntervalMinutes,
                                maxMinutes = uiState.config.maxIntervalMinutes,
                                onUpdateBounds = viewModel::updateFrequencyBounds
                            )
                            ActiveWindowCard(
                                startMinuteOfDay = uiState.config.windowStartMinutesOfDay,
                                endMinuteOfDay = uiState.config.windowEndMinutesOfDay,
                                nowMillis = uiState.nowMillis,
                                isInsideWindow = uiState.isInsideActiveWindow,
                                onUpdateWindow = viewModel::updateTimeWindow
                            )
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            AudioSourceCard(
                                selectedSource = uiState.config.audioSourceType,
                                customAudioName = uiState.config.customAudioName,
                                onSelectSource = viewModel::selectAudioSource,
                                onPickCustomFile = { audioPickerLauncher.launch(arrayOf("audio/*")) }
                            )
                            VolumeEnvelopeCard(
                                rampSeconds = uiState.config.rampDurationSeconds,
                                maxVolumePercent = uiState.config.maxVolumePercent,
                                playDurationSeconds = uiState.config.playDurationSeconds,
                                playback = uiState.playback,
                                onUpdateEnvelope = viewModel::updateEnvelope
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("dashboard_list"),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        item(key = "hero") {
                            PulseHeaderAndHero(
                                uiState = uiState,
                                hasNotificationPermission = hasNotificationPermission,
                                onToggleSchedule = onToggleWithPermissionCheck,
                                onTestSound = viewModel::testSoundNow,
                                onStopSound = viewModel::stopSoundNow,
                                onRequestNotificationPermission = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                },
                                onRequestExactAlarmPermission = onRequestExactAlarms,
                                modifier = Modifier.widthIn(max = 600.dp)
                            )
                        }
                        item(key = "frequency") {
                            FrequencyCard(
                                minMinutes = uiState.config.minIntervalMinutes,
                                maxMinutes = uiState.config.maxIntervalMinutes,
                                onUpdateBounds = viewModel::updateFrequencyBounds,
                                modifier = Modifier.widthIn(max = 600.dp)
                            )
                        }
                        item(key = "window") {
                            ActiveWindowCard(
                                startMinuteOfDay = uiState.config.windowStartMinutesOfDay,
                                endMinuteOfDay = uiState.config.windowEndMinutesOfDay,
                                nowMillis = uiState.nowMillis,
                                isInsideWindow = uiState.isInsideActiveWindow,
                                onUpdateWindow = viewModel::updateTimeWindow,
                                modifier = Modifier.widthIn(max = 600.dp)
                            )
                        }
                        item(key = "audio") {
                            AudioSourceCard(
                                selectedSource = uiState.config.audioSourceType,
                                customAudioName = uiState.config.customAudioName,
                                onSelectSource = viewModel::selectAudioSource,
                                onPickCustomFile = { audioPickerLauncher.launch(arrayOf("audio/*")) },
                                modifier = Modifier.widthIn(max = 600.dp)
                            )
                        }
                        item(key = "envelope") {
                            VolumeEnvelopeCard(
                                rampSeconds = uiState.config.rampDurationSeconds,
                                maxVolumePercent = uiState.config.maxVolumePercent,
                                playDurationSeconds = uiState.config.playDurationSeconds,
                                playback = uiState.playback,
                                onUpdateEnvelope = viewModel::updateEnvelope,
                                modifier = Modifier.widthIn(max = 600.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun checkNotificationPermission(context: android.content.Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    } else {
        true
    }
}
