package com.sabid.xcustomization.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sabid.xcustomization.repository.BackTapSettings
import com.sabid.xcustomization.ui.theme.XCutomizationTheme
import com.sabid.xcustomization.vibrate.VibrateTimerState

@Composable
fun DashboardScreen(
    viewModel: MainViewModel,
    onOpenCustomGestures: () -> Unit,
    onOpenActionShortcuts: () -> Unit,
    onNavigateBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val isServiceRunning by viewModel.isAccessibilityServiceEnabled.collectAsStateWithLifecycle()
    val customGestures by viewModel.customGestures.collectAsStateWithLifecycle()
    val falseFlags by viewModel.falseFlags.collectAsStateWithLifecycle()
    val vibrateState by viewModel.vibrateTimerState.collectAsStateWithLifecycle()
    val hasPolicyAccess = remember(vibrateState) { viewModel.hasNotificationPolicyAccess() }
    val hasNotifPermission = remember { viewModel.hasPostNotificationsPermission(context) }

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
        customGestureCount = customGestures.count { it.enabled },
        falseFlagCount = falseFlags.size,
        vibrateState = vibrateState,
        hasNotificationPolicyAccess = hasPolicyAccess,
        hasPostNotificationsPermission = hasNotifPermission,
        onOpenAccessibilitySettings = { viewModel.openAccessibilitySettings(context) },
        onServiceEnabledChange = { viewModel.setServiceEnabled(it) },
        onGateScreenOffChange = { viewModel.setGateScreenOff(it) },
        onGateInCallChange = { viewModel.setGateInCall(it) },
        onAutostartOnBootChange = { viewModel.setAutostartOnBoot(it) },
        onHapticFeedbackChange = { viewModel.setHapticFeedbackEnabled(it) },
        onStartVibrateTimer = { viewModel.startVibrateTimer(it) },
        onStopVibrateTimer = { viewModel.stopVibrateTimer() },
        onAddStepMin = { viewModel.add5MinutesToVibrateTimer() },
        onSubtractStepMin = { viewModel.subtract5MinutesFromVibrateTimer() },
        onVibrateDurationChanged = { viewModel.setVibrateDefaultDurationMinutes(it) },
        onIncrementChanged = { viewModel.setVibrateIncrementMinutes(it) },
        onOpenPolicySettings = { viewModel.openNotificationPolicySettings(context) },
        onOpenNotificationSettings = { viewModel.openAppNotificationSettings(context) },
        onOpenCustomGestures = onOpenCustomGestures,
        onOpenActionShortcuts = onOpenActionShortcuts,
        onNavigateBack = onNavigateBack,
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardContent(
    settings: BackTapSettings,
    isServiceRunning: Boolean,
    customGestureCount: Int,
    falseFlagCount: Int,
    vibrateState: VibrateTimerState,
    hasNotificationPolicyAccess: Boolean,
    hasPostNotificationsPermission: Boolean,
    onOpenAccessibilitySettings: () -> Unit,
    onServiceEnabledChange: (Boolean) -> Unit,
    onGateScreenOffChange: (Boolean) -> Unit,
    onGateInCallChange: (Boolean) -> Unit,
    onHapticFeedbackChange: (Boolean) -> Unit,
    onStartVibrateTimer: (Int) -> Unit,
    onStopVibrateTimer: () -> Unit,
    onAddStepMin: () -> Unit,
    onSubtractStepMin: () -> Unit,
    onVibrateDurationChanged: (Int) -> Unit,
    onIncrementChanged: (Int) -> Unit,
    onOpenPolicySettings: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onOpenCustomGestures: () -> Unit,
    onOpenActionShortcuts: () -> Unit,
    modifier: Modifier = Modifier,
    onAutostartOnBootChange: (Boolean) -> Unit = {},
    onNavigateBack: (() -> Unit)? = null
) {
    val scrollState = rememberScrollState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Dashboard,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Customization Dashboard",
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

            ServiceStatusCard(
                isServiceRunning = isServiceRunning,
                serviceEnabledInSettings = settings.serviceEnabled,
                onOpenAccessibilitySettings = onOpenAccessibilitySettings,
                onServiceEnabledChange = onServiceEnabledChange
            )

            Text(
                text = "Timed Vibrate Feature",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 4.dp)
            )

            VibrateTimerCard(
                vibrateState = vibrateState,
                hasNotificationPolicyAccess = hasNotificationPolicyAccess,
                hasPostNotificationsPermission = hasPostNotificationsPermission,
                onStartTimer = onStartVibrateTimer,
                onStopTimer = onStopVibrateTimer,
                onAddStepMin = onAddStepMin,
                onSubtractStepMin = onSubtractStepMin,
                onDurationChanged = onVibrateDurationChanged,
                onIncrementChanged = onIncrementChanged,
                onOpenPolicySettings = onOpenPolicySettings,
                onOpenNotificationSettings = onOpenNotificationSettings
            )

            Text(
                text = "Custom Motion Engine",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 4.dp)
            )

            // Custom Gesture Engine Overview Card
            OutlinedCard(
                onClick = onOpenCustomGestures,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Gesture,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Custom Motion Engine",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "$customGestureCount active patterns • $falseFlagCount tagged false flags",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    FilledTonalButton(onClick = onOpenCustomGestures) {
                        Text("Studio")
                    }
                }
            }

            Text(
                text = "System & Protection Settings",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 4.dp)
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

            Text(
                text = "Quick Tools",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 4.dp)
            )

            OutlinedCard(
                onClick = onOpenActionShortcuts,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.secondaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Test Built-in Actions",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Inspect and trigger system actions instantly",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Future Features Placeholder Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.6f)
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AddCircleOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.outline,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column {
                        Text(
                            text = "More Features Coming Soon",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "This dashboard will expand with new customization tools.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.outline
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Preview(name = "Dashboard - Light Mode", showBackground = true)
@Composable
private fun DashboardLightPreview() {
    XCutomizationTheme(darkTheme = false) {
        DashboardContent(
            settings = BackTapSettings(),
            isServiceRunning = true,
            customGestureCount = 3,
            falseFlagCount = 1,
            vibrateState = VibrateTimerState(),
            hasNotificationPolicyAccess = true,
            hasPostNotificationsPermission = true,
            onOpenAccessibilitySettings = {},
            onServiceEnabledChange = {},
            onGateScreenOffChange = {},
            onGateInCallChange = {},
            onHapticFeedbackChange = {},
            onStartVibrateTimer = {},
            onStopVibrateTimer = {},
            onAddStepMin = {},
            onSubtractStepMin = {},
            onVibrateDurationChanged = {},
            onIncrementChanged = {},
            onOpenPolicySettings = {},
            onOpenNotificationSettings = {},
            onOpenCustomGestures = {},
            onOpenActionShortcuts = {}
        )
    }
}
