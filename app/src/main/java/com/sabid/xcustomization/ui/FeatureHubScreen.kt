package com.sabid.xcustomization.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForwardIos
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sabid.xcustomization.engine.DetectionMode
import com.sabid.xcustomization.repository.BackTapSettings
import com.sabid.xcustomization.ui.theme.XCutomizationTheme

data class FeatureEntryItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val statusBadge: String,
    val isHighlighted: Boolean,
    val icon: ImageVector,
    val onClick: () -> Unit
)

@Composable
fun FeatureHubScreen(
    viewModel: MainViewModel,
    onOpenCustomGestures: () -> Unit,
    onOpenClassicBackTap: () -> Unit,
    onOpenActionShortcuts: () -> Unit,
    onOpenGatingAutomation: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val isServiceRunning by viewModel.isAccessibilityServiceEnabled.collectAsStateWithLifecycle()
    val customGestures by viewModel.customGestures.collectAsStateWithLifecycle()
    val falseFlags by viewModel.falseFlags.collectAsStateWithLifecycle()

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

    FeatureHubContent(
        settings = settings,
        isServiceRunning = isServiceRunning,
        customGestureCount = customGestures.count { it.enabled },
        falseFlagCount = falseFlags.size,
        onOpenAccessibilitySettings = { viewModel.openAccessibilitySettings(context) },
        onServiceEnabledChange = { viewModel.setServiceEnabled(it) },
        onDetectionModeChange = { viewModel.setDetectionMode(it) },
        onOpenCustomGestures = onOpenCustomGestures,
        onOpenClassicBackTap = onOpenClassicBackTap,
        onOpenActionShortcuts = onOpenActionShortcuts,
        onOpenGatingAutomation = onOpenGatingAutomation,
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeatureHubContent(
    settings: BackTapSettings,
    isServiceRunning: Boolean,
    customGestureCount: Int,
    falseFlagCount: Int,
    onOpenAccessibilitySettings: () -> Unit,
    onServiceEnabledChange: (Boolean) -> Unit,
    onDetectionModeChange: (DetectionMode) -> Unit,
    onOpenCustomGestures: () -> Unit,
    onOpenClassicBackTap: () -> Unit,
    onOpenActionShortcuts: () -> Unit,
    onOpenGatingAutomation: () -> Unit,
    modifier: Modifier = Modifier
) {
    val features = listOf(
        FeatureEntryItem(
            id = "custom_gestures",
            title = "Custom Gesture Studio",
            subtitle = "Record your own motion patterns & tag false flags so the detector learns what to ignore",
            statusBadge = "$customGestureCount active • $falseFlagCount false flags",
            isHighlighted = settings.detectionMode == DetectionMode.CUSTOM_GESTURES,
            icon = Icons.Rounded.Gesture,
            onClick = onOpenCustomGestures
        ),
        FeatureEntryItem(
            id = "classic_back_tap",
            title = "Classic Back Tap",
            subtitle = "Predefined double/triple back tap detector with Low/Medium/High sensitivity & live meter",
            statusBadge = "Sens: ${settings.sensitivity.name.lowercase().replaceFirstChar { it.uppercase() }}",
            isHighlighted = settings.detectionMode == DetectionMode.CLASSIC_BACK_TAP,
            icon = Icons.Rounded.TouchApp,
            onClick = onOpenClassicBackTap
        ),
        FeatureEntryItem(
            id = "action_shortcuts",
            title = "Quick System Actions",
            subtitle = "Test & trigger Flashlight, Screenshot, Lock Screen, Notifications, and Quick Settings",
            statusBadge = "8 actions ready",
            isHighlighted = false,
            icon = Icons.Rounded.Bolt,
            onClick = onOpenActionShortcuts
        ),
        FeatureEntryItem(
            id = "gating_automation",
            title = "Smart Gating & System",
            subtitle = "Control screen-off pause, in-call protection, haptic feedback, and boot autostart",
            statusBadge = if (settings.gateScreenOff || settings.gateInCall) "Protection ON" else "Always listening",
            isHighlighted = false,
            icon = Icons.Rounded.Shield,
            onClick = onOpenGatingAutomation
        )
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(26.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "X Customization",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = "Feature Hub",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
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
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .consumeWindowInsets(innerPadding),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = innerPadding.calculateBottomPadding() + 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                ServiceStatusCard(
                    isServiceRunning = isServiceRunning,
                    serviceEnabledInSettings = settings.serviceEnabled,
                    onOpenAccessibilitySettings = onOpenAccessibilitySettings,
                    onServiceEnabledChange = onServiceEnabledChange
                )
            }

            item {
                ActiveEngineSelectorCard(
                    selectedMode = settings.detectionMode,
                    onModeSelected = onDetectionModeChange
                )
            }

            item {
                Text(
                    text = "Features",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            items(features, key = { it.id }) { feature ->
                FeatureListCard(item = feature)
            }
        }
    }
}

@Composable
private fun ActiveEngineSelectorCard(
    selectedMode: DetectionMode,
    onModeSelected: (DetectionMode) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Active Gesture Engine",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = selectedMode.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DetectionMode.entries.forEach { mode ->
                    val isSelected = mode == selectedMode
                    FilterChip(
                        selected = isSelected,
                        onClick = { onModeSelected(mode) },
                        leadingIcon = if (isSelected) {
                            {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        } else null,
                        label = {
                            Text(
                                text = if (mode == DetectionMode.CLASSIC_BACK_TAP) "Classic Tap" else "Custom Recorded",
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
private fun FeatureListCard(item: FeatureEntryItem) {
    OutlinedCard(
        onClick = item.onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(
                        if (item.isHighlighted) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.primaryContainer
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = item.icon,
                    contentDescription = null,
                    tint = if (item.isHighlighted) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(24.dp)
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (item.isHighlighted) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer)
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "ACTIVE",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = item.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = item.statusBadge,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForwardIos,
                contentDescription = "Open ${item.title}",
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Preview(name = "Feature Hub - Light", showBackground = true)
@Composable
private fun FeatureHubPreview() {
    XCutomizationTheme(darkTheme = false) {
        FeatureHubContent(
            settings = BackTapSettings(detectionMode = DetectionMode.CUSTOM_GESTURES),
            isServiceRunning = true,
            customGestureCount = 2,
            falseFlagCount = 3,
            onOpenAccessibilitySettings = {},
            onServiceEnabledChange = {},
            onDetectionModeChange = {},
            onOpenCustomGestures = {},
            onOpenClassicBackTap = {},
            onOpenActionShortcuts = {},
            onOpenGatingAutomation = {}
        )
    }
}
