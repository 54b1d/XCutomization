package com.sabid.xcustomization.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AppShortcut
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CropFree
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.ScreenLockPortrait
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sabid.xcustomization.actions.BackTapAction
import com.sabid.xcustomization.engine.BackTapEvent
import com.sabid.xcustomization.engine.DetectionMode
import com.sabid.xcustomization.engine.Sensitivity
import com.sabid.xcustomization.engine.TapType
import com.sabid.xcustomization.repository.BackTapSettings
import com.sabid.xcustomization.ui.theme.XCutomizationTheme

@Composable
fun DashboardScreen(
    viewModel: MainViewModel,
    onNavigateBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val isServiceRunning by viewModel.isAccessibilityServiceEnabled.collectAsStateWithLifecycle()
    val liveForce by viewModel.liveForce.collectAsStateWithLifecycle()
    val isPressed by viewModel.isPressed.collectAsStateWithLifecycle()
    val lastGesture by viewModel.lastGesture.collectAsStateWithLifecycle()
    val tapCount by viewModel.tapCount.collectAsStateWithLifecycle()

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.checkAccessibilityServiceStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    DashboardContent(
        settings = settings,
        isServiceRunning = isServiceRunning,
        liveForce = liveForce,
        isPressed = isPressed,
        lastGesture = lastGesture,
        tapCount = tapCount,
        onOpenAccessibilitySettings = { viewModel.openAccessibilitySettings(context) },
        onServiceEnabledChange = { viewModel.setServiceEnabled(it) },
        onDoubleTapActionChange = { viewModel.setDoubleTapAction(it) },
        onTripleTapActionChange = { viewModel.setTripleTapAction(it) },
        onSensitivityChange = { viewModel.setSensitivity(it) },
        onGateScreenOffChange = { viewModel.setGateScreenOff(it) },
        onGateInCallChange = { viewModel.setGateInCall(it) },
        onAutostartOnBootChange = { viewModel.setAutostartOnBoot(it) },
        onHapticFeedbackChange = { viewModel.setHapticFeedbackEnabled(it) },
        onActivateClassicMode = { viewModel.setDetectionMode(DetectionMode.CLASSIC_BACK_TAP) },
        onNavigateBack = onNavigateBack,
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardContent(
    settings: BackTapSettings,
    isServiceRunning: Boolean,
    onOpenAccessibilitySettings: () -> Unit,
    onServiceEnabledChange: (Boolean) -> Unit,
    onDoubleTapActionChange: (BackTapAction) -> Unit,
    onTripleTapActionChange: (BackTapAction) -> Unit,
    onSensitivityChange: (Sensitivity) -> Unit,
    onGateScreenOffChange: (Boolean) -> Unit,
    onGateInCallChange: (Boolean) -> Unit,
    onHapticFeedbackChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    onAutostartOnBootChange: (Boolean) -> Unit = {},
    onActivateClassicMode: () -> Unit = {},
    onNavigateBack: (() -> Unit)? = null,
    liveForce: Float = 0f,
    isPressed: Boolean = false,
    lastGesture: BackTapEvent.TapDetected? = null,
    tapCount: Int = 0
) {
    val scrollState = rememberScrollState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.TouchApp,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Classic Back Tap",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleLarge
                        )
                    }
                },
                navigationIcon = {
                    if (onNavigateBack != null) {
                        IconButton(onClick = onNavigateBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back"
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        modifier = modifier
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
                .verticalScroll(scrollState),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Spacer(modifier = Modifier.height(4.dp))

            if (settings.detectionMode != DetectionMode.CLASSIC_BACK_TAP) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Custom Recorded Gestures active",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            Text(
                                text = "Activate Classic Back Tap to use predefined double/triple tap detection.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        FilledTonalButton(onClick = onActivateClassicMode) {
                            Text("Activate")
                        }
                    }
                }
            }

            ServiceStatusCard(
                isServiceRunning = isServiceRunning,
                serviceEnabledInSettings = settings.serviceEnabled,
                onOpenAccessibilitySettings = onOpenAccessibilitySettings,
                onServiceEnabledChange = onServiceEnabledChange
            )

            TapStrengthIndicatorCard(
                sensitivity = settings.sensitivity,
                liveForce = liveForce,
                isPressed = isPressed,
                lastGesture = lastGesture,
                tapCount = tapCount
            )

            Text(
                text = "Gesture Actions",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 8.dp)
            )

            ActionSelectionCard(
                title = "Double Tap",
                subtitle = "Action executed on quick double back tap",
                selectedAction = settings.doubleTapAction,
                onActionSelected = onDoubleTapActionChange
            )

            ActionSelectionCard(
                title = "Triple Tap",
                subtitle = "Action executed on quick triple back tap",
                selectedAction = settings.tripleTapAction,
                onActionSelected = onTripleTapActionChange
            )

            Text(
                text = "Engine Settings",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 8.dp)
            )

            SensitivityCard(
                sensitivity = settings.sensitivity,
                onSensitivitySelected = onSensitivityChange
            )

            GatingCard(
                gateScreenOff = settings.gateScreenOff,
                gateInCall = settings.gateInCall,
                autostartOnBoot = settings.autostartOnBoot,
                onGateScreenOffChanged = onGateScreenOffChange,
                onGateInCallChanged = onGateInCallChange,
                onAutostartOnBootChanged = onAutostartOnBootChange
            )

            FeedbackCard(
                hapticEnabled = settings.hapticFeedbackEnabled,
                onHapticChanged = onHapticFeedbackChange
            )

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
fun TapStrengthIndicatorCard(
    sensitivity: Sensitivity,
    liveForce: Float,
    isPressed: Boolean,
    lastGesture: BackTapEvent.TapDetected?,
    modifier: Modifier = Modifier,
    tapCount: Int = 0
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        )
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            // Header Row: Icon, Title & Animated Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(
                            if (isPressed) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceContainerHigh
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Speed,
                        contentDescription = null,
                        tint = if (isPressed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Tap Strength Indicator",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Live force meter & overshoot preview",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                val badgeText = when {
                    isPressed && lastGesture?.type == TapType.TRIPLE_TAP -> "TRIPLE TAP!"
                    isPressed && lastGesture?.type == TapType.DOUBLE_TAP -> "DOUBLE TAP!"
                    isPressed -> "PRESSED!"
                    else -> "Ready"
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (isPressed) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                        )
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (isPressed) {
                            Icon(
                                imageVector = Icons.Rounded.TouchApp,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isPressed) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Prominent Live Tap Counter Section
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.8f)
                )
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    val effectiveTapCount = when {
                        tapCount > 0 -> tapCount
                        isPressed && lastGesture?.type == TapType.DOUBLE_TAP -> 2
                        isPressed && lastGesture?.type == TapType.TRIPLE_TAP -> 3
                        else -> 0
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.TouchApp,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Live Tap Counter",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (effectiveTapCount > 0) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "Taps Counted: $effectiveTapCount",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (effectiveTapCount > 0) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    val isTap1Active = effectiveTapCount >= 1
                    val isTap2Active = effectiveTapCount >= 2
                    val isTap3Active = effectiveTapCount >= 3

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TapStepIndicator(step = 1, label = "Tap 1", isActive = isTap1Active)
                        HorizontalDivider(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 8.dp),
                            thickness = 2.dp,
                            color = if (isTap2Active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        )
                        TapStepIndicator(step = 2, label = "Tap 2", isActive = isTap2Active)
                        HorizontalDivider(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 8.dp),
                            thickness = 2.dp,
                            color = if (isTap3Active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        )
                        TapStepIndicator(step = 3, label = "Tap 3", isActive = isTap3Active)
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    val statusMessage = when {
                        effectiveTapCount == 1 -> "1st Tap Detected..."
                        effectiveTapCount == 2 -> "2nd Tap (DOUBLE TAP TRIGGERED!)"
                        effectiveTapCount >= 3 -> "3rd Tap (TRIPLE TAP TRIGGERED!)"
                        else -> "Waiting for tap..."
                    }

                    Text(
                        text = statusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = if (effectiveTapCount > 0) FontWeight.Bold else FontWeight.Normal,
                        color = if (effectiveTapCount > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Sensitivity text & Live force value
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Sensitivity: ${sensitivity.name.lowercase().replaceFirstChar { it.uppercase() }} (${sensitivity.threshold} m/s²)",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = String.format(java.util.Locale.US, "%.2fx force", liveForce),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = if (liveForce >= 1.0f) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Visual Tap Strength Meter with Overshoot & Vertical Threshold Marker
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp)
            ) {
                val totalWidth = maxWidth
                val thresholdFraction = 1.0f / 1.5f // 0.667
                val thresholdOffset = totalWidth * thresholdFraction

                // Track container
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(17.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                ) {
                    // Standard target zone (0.0 to 1.0)
                    Box(
                        modifier = Modifier
                            .width(thresholdOffset)
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    )
                    // Overshoot region (1.0 to 1.5+)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.35f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Overshoot",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.6f),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                // Dynamic Live Force Level Fill
                val fillFraction = (liveForce / 1.5f).coerceIn(0f, 1f)
                if (fillFraction > 0f) {
                    Box(
                        modifier = Modifier
                            .width(totalWidth * fillFraction)
                            .fillMaxSize()
                            .clip(RoundedCornerShape(17.dp))
                            .background(
                                if (liveForce >= 1.0f) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                            )
                    )
                }

                // Vertical Threshold Marker Line
                Box(
                    modifier = Modifier
                        .padding(start = thresholdOffset - 1.5.dp)
                        .width(3.dp)
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.onSurface)
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Labels below meter
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "0.0",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "1.0 (Threshold)",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "1.5+ (Overshoot)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun ServiceStatusCard(
    isServiceRunning: Boolean,
    serviceEnabledInSettings: Boolean,
    onOpenAccessibilitySettings: () -> Unit,
    onServiceEnabledChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val isActive = isServiceRunning && serviceEnabledInSettings

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isActive)
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
            else
                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f)
        )
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(
                            if (isActive) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.error
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isActive) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                        contentDescription = null,
                        tint = if (isActive) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onError,
                        modifier = Modifier.size(26.dp)
                    )
                }

                Spacer(modifier = Modifier.width(16.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isActive) "Service Active" else "Service Inactive",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (isActive) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onErrorContainer
                    )
                    Text(
                        text = if (isActive)
                            "Back tap detection is running"
                        else if (!isServiceRunning)
                            "Accessibility Service required"
                        else
                            "Back tap paused in settings",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Switch(
                    checked = serviceEnabledInSettings,
                    onCheckedChange = onServiceEnabledChange
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Helpful text badge explaining reboot autostart behavior
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (isActive)
                            MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)
                        else
                            MaterialTheme.colorScheme.surface.copy(alpha = 0.5f)
                    )
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.RestartAlt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Accessibility Services autostart on system reboot once granted.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            AnimatedVisibility(
                visible = !isServiceRunning,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Column {
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "Back Tap requires the Accessibility Service to detect tap gestures and trigger system actions.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = onOpenAccessibilitySettings,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Enable in Accessibility Settings",
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ActionSelectionCard(
    title: String,
    subtitle: String,
    selectedAction: BackTapAction,
    onActionSelected: (BackTapAction) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    OutlinedCard(
        onClick = { expanded = true },
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp)
    ) {
        Box {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = iconForAction(selectedAction),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Spacer(modifier = Modifier.width(16.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = selectedAction.title,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                }

                Icon(
                    imageVector = Icons.Rounded.ArrowDropDown,
                    contentDescription = "Select Action",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                BackTapAction.entries.filter { it != BackTapAction.LAUNCH_APP }.forEach { action ->
                    DropdownMenuItem(
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = iconForAction(action),
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                    tint = if (action == selectedAction) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = action.title,
                                    fontWeight = if (action == selectedAction) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        },
                        onClick = {
                            onActionSelected(action)
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun SensitivityCard(
    sensitivity: Sensitivity,
    onSensitivitySelected: (Sensitivity) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Speed,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "Tap Sensitivity",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = when (sensitivity) {
                    Sensitivity.LOW -> "Low - Firm taps required to trigger gesture"
                    Sensitivity.MEDIUM -> "Medium - Balanced tap detection sensitivity"
                    Sensitivity.HIGH -> "High - Light taps detected, maximum responsiveness"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Sensitivity.entries.forEach { sens ->
                    val isSelected = sens == sensitivity
                    FilterChip(
                        selected = isSelected,
                        onClick = { onSensitivitySelected(sens) },
                        label = {
                            Text(
                                text = sens.name.lowercase().replaceFirstChar { it.uppercase() },
                                modifier = Modifier.fillMaxWidth(),
                                textAlign = TextAlign.Center,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
fun GatingCard(
    gateScreenOff: Boolean,
    gateInCall: Boolean,
    autostartOnBoot: Boolean = true,
    onGateScreenOffChanged: (Boolean) -> Unit,
    onGateInCallChanged: (Boolean) -> Unit,
    onAutostartOnBootChanged: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "Gating & System Options",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            SettingSwitchRow(
                title = "Start on device boot",
                subtitle = "Automatically initialize Back Tap service after device reboot",
                icon = Icons.Rounded.RestartAlt,
                checked = autostartOnBoot,
                onCheckedChange = onAutostartOnBootChanged
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

            SettingSwitchRow(
                title = "Pause when screen off",
                subtitle = "Stop listening when display turns off to save battery",
                icon = Icons.Rounded.ScreenLockPortrait,
                checked = gateScreenOff,
                onCheckedChange = onGateScreenOffChanged
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

            SettingSwitchRow(
                title = "Pause during phone calls",
                subtitle = "Prevent accidental triggers during active calls",
                icon = Icons.Rounded.PhoneInTalk,
                checked = gateInCall,
                onCheckedChange = onGateInCallChanged
            )
        }
    }
}

@Composable
fun FeedbackCard(
    hapticEnabled: Boolean,
    onHapticChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Vibration,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "Feedback",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            SettingSwitchRow(
                title = "Haptic feedback",
                subtitle = "Vibrate briefly when double or triple tap is detected",
                icon = Icons.Rounded.Vibration,
                checked = hapticEnabled,
                onCheckedChange = onHapticChanged
            )
        }
    }
}

@Composable
fun SettingSwitchRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
private fun TapStepIndicator(
    step: Int,
    label: String,
    isActive: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(
                    if (isActive) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.surfaceVariant
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "$step",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (isActive) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
            color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

fun iconForAction(action: BackTapAction): ImageVector {
    return when (action) {
        BackTapAction.NONE -> Icons.Rounded.Block
        BackTapAction.SCREENSHOT -> Icons.Rounded.CropFree
        BackTapAction.HOME -> Icons.Rounded.Home
        BackTapAction.RECENTS -> Icons.Rounded.Apps
        BackTapAction.NOTIFICATIONS -> Icons.Rounded.Notifications
        BackTapAction.QUICK_SETTINGS -> Icons.Rounded.Tune
        BackTapAction.FLASHLIGHT -> Icons.Rounded.FlashlightOn
        BackTapAction.LOCK_SCREEN -> Icons.Rounded.Lock
        BackTapAction.LAUNCH_APP -> Icons.Rounded.AppShortcut
    }
}

@Preview(name = "Dashboard - Light Mode", showBackground = true)
@Composable
fun DashboardLightPreview() {
    XCutomizationTheme(darkTheme = false) {
        DashboardContent(
            settings = BackTapSettings(),
            isServiceRunning = true,
            liveForce = 1.15f,
            isPressed = true,
            lastGesture = BackTapEvent.TapDetected(TapType.DOUBLE_TAP, System.currentTimeMillis()),
            onOpenAccessibilitySettings = {},
            onServiceEnabledChange = {},
            onDoubleTapActionChange = {},
            onTripleTapActionChange = {},
            onSensitivityChange = {},
            onGateScreenOffChange = {},
            onGateInCallChange = {},
            onHapticFeedbackChange = {}
        )
    }
}

@Preview(name = "Dashboard - Dark Mode", showBackground = true)
@Composable
fun DashboardDarkPreview() {
    XCutomizationTheme(darkTheme = true) {
        DashboardContent(
            settings = BackTapSettings(),
            isServiceRunning = true,
            liveForce = 0.5f,
            isPressed = false,
            lastGesture = null,
            onOpenAccessibilitySettings = {},
            onServiceEnabledChange = {},
            onDoubleTapActionChange = {},
            onTripleTapActionChange = {},
            onSensitivityChange = {},
            onGateScreenOffChange = {},
            onGateInCallChange = {},
            onHapticFeedbackChange = {}
        )
    }
}

@Preview(name = "Dashboard - Service Disabled", showBackground = true)
@Composable
fun DashboardServiceDisabledPreview() {
    XCutomizationTheme(darkTheme = false) {
        DashboardContent(
            settings = BackTapSettings(serviceEnabled = false),
            isServiceRunning = false,
            liveForce = 0.0f,
            isPressed = false,
            lastGesture = null,
            onOpenAccessibilitySettings = {},
            onServiceEnabledChange = {},
            onDoubleTapActionChange = {},
            onTripleTapActionChange = {},
            onSensitivityChange = {},
            onGateScreenOffChange = {},
            onGateInCallChange = {},
            onHapticFeedbackChange = {}
        )
    }
}
