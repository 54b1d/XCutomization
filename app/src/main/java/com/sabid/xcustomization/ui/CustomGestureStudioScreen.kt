package com.sabid.xcustomization.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.OutlinedFlag
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sabid.xcustomization.actions.BackTapAction
import com.sabid.xcustomization.engine.DetectionMode
import com.sabid.xcustomization.gesture.CustomGesture
import com.sabid.xcustomization.gesture.CustomGestureMatch
import com.sabid.xcustomization.gesture.FalseFlagRecord
import com.sabid.xcustomization.gesture.GestureSampleRecord
import com.sabid.xcustomization.gesture.GestureWindow
import com.sabid.xcustomization.gesture.TriggerLogRecord
import com.sabid.xcustomization.ui.theme.XCutomizationTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun CustomGestureStudioScreen(
    viewModel: MainViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val customGestures by viewModel.customGestures.collectAsStateWithLifecycle()
    val falseFlags by viewModel.falseFlags.collectAsStateWithLifecycle()
    val triggerLogs by viewModel.triggerLogs.collectAsStateWithLifecycle()
    val isRecording by viewModel.isRecording.collectAsStateWithLifecycle()
    val isCapturingMotion by viewModel.isCapturingMotion.collectAsStateWithLifecycle()
    val recordedSamples by viewModel.recordedSamples.collectAsStateWithLifecycle()
    val liveEnergy by viewModel.liveCustomEnergy.collectAsStateWithLifecycle()
    val lastMatch by viewModel.lastCustomMatch.collectAsStateWithLifecycle()
    val lastRejectionReason by viewModel.lastCustomRejectionReason.collectAsStateWithLifecycle()

    DisposableEffect(Unit) {
        onDispose {
            if (viewModel.isRecording.value) {
                viewModel.stopGestureRecording()
            }
        }
    }

    CustomGestureStudioContent(
        detectionMode = settings.detectionMode,
        customGestures = customGestures,
        falseFlags = falseFlags,
        triggerLogs = triggerLogs,
        isRecording = isRecording,
        isCapturingMotion = isCapturingMotion,
        recordedSamples = recordedSamples,
        liveEnergy = liveEnergy,
        lastMatch = lastMatch,
        lastRejectionReason = lastRejectionReason,
        onNavigateBack = onNavigateBack,
        onActivateCustomEngine = { viewModel.setDetectionMode(DetectionMode.CUSTOM_GESTURES) },
        onStartRecording = { viewModel.startGestureRecording() },
        onStopRecording = { viewModel.stopGestureRecording() },
        onRemoveRecordedSample = { viewModel.removeRecordedSample(it) },
        onClearRecordedSamples = { viewModel.clearRecordedSamples() },
        onSaveRecordedGesture = { name, action, strictness ->
            viewModel.saveRecordedGesture(name, action, strictness)
        },
        onToggleGestureEnabled = { id, enabled -> viewModel.setCustomGestureEnabled(id, enabled) },
        onStrictnessChanged = { id, strictness -> viewModel.setCustomGestureStrictness(id, strictness) },
        onUpdateGestureAction = { id, action -> viewModel.updateCustomGestureAction(id, action) },
        onDeleteGesture = { viewModel.deleteCustomGesture(it) },
        onTagFalseFlag = { viewModel.tagTriggerAsFalseFlag(it) },
        onDeleteFalseFlag = { viewModel.deleteFalseFlag(it) },
        onClearFalseFlags = { viewModel.clearFalseFlags() },
        onClearTriggerLogs = { viewModel.clearTriggerLogs() },
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CustomGestureStudioContent(
    detectionMode: DetectionMode,
    customGestures: List<CustomGesture>,
    falseFlags: List<FalseFlagRecord>,
    triggerLogs: List<TriggerLogRecord>,
    isRecording: Boolean,
    isCapturingMotion: Boolean,
    recordedSamples: List<GestureWindow>,
    liveEnergy: Float,
    lastMatch: CustomGestureMatch?,
    lastRejectionReason: String?,
    onNavigateBack: () -> Unit,
    onActivateCustomEngine: () -> Unit,
    onStartRecording: () -> Unit,
    onStopRecording: () -> Unit,
    onRemoveRecordedSample: (Int) -> Unit,
    onClearRecordedSamples: () -> Unit,
    onSaveRecordedGesture: (String, BackTapAction, Float) -> Unit,
    onToggleGestureEnabled: (String, Boolean) -> Unit,
    onStrictnessChanged: (String, Float) -> Unit,
    onUpdateGestureAction: (String, BackTapAction) -> Unit,
    onDeleteGesture: (String) -> Unit,
    onTagFalseFlag: (Long) -> Unit,
    onDeleteFalseFlag: (Long) -> Unit,
    onClearFalseFlags: () -> Unit,
    onClearTriggerLogs: () -> Unit,
    modifier: Modifier = Modifier
) {
    var gestureName by remember { mutableStateOf("") }
    var selectedAction by remember { mutableStateOf(BackTapAction.SCREENSHOT) }
    var initialStrictness by remember { mutableFloatStateOf(1.0f) }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Custom Gesture Studio",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = "Record gestures & tag false flags",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back"
                        )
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
                .consumeWindowInsets(innerPadding)
                .imePadding(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = innerPadding.calculateBottomPadding() + 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (detectionMode != DetectionMode.CUSTOM_GESTURES) {
                item {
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
                                    text = "Classic Back Tap is currently active",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                                Text(
                                    text = "Switch the active engine to Custom Recorded Gestures so your recorded motions trigger actions.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            FilledTonalButton(onClick = onActivateCustomEngine) {
                                Text("Activate")
                            }
                        }
                    }
                }
            }

            item {
                GestureRecorderCard(
                    gestureName = gestureName,
                    onGestureNameChange = { gestureName = it },
                    selectedAction = selectedAction,
                    onActionSelected = { selectedAction = it },
                    strictness = initialStrictness,
                    onStrictnessChange = { initialStrictness = it },
                    isRecording = isRecording,
                    isCapturingMotion = isCapturingMotion,
                    liveEnergy = liveEnergy,
                    recordedSamples = recordedSamples,
                    onStartRecording = onStartRecording,
                    onStopRecording = onStopRecording,
                    onRemoveSample = onRemoveRecordedSample,
                    onClearSamples = onClearRecordedSamples,
                    onSave = {
                        onSaveRecordedGesture(
                            gestureName.ifBlank { "${selectedAction.title} Gesture" },
                            selectedAction,
                            initialStrictness
                        )
                        gestureName = ""
                        initialStrictness = 1.0f
                    }
                )
            }

            if (lastMatch != null || lastRejectionReason != null) {
                item {
                    LiveDetectionStatusCard(
                        lastMatch = lastMatch,
                        lastRejectionReason = lastRejectionReason
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Saved Gestures (${customGestures.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            if (customGestures.isEmpty()) {
                item {
                    OutlinedCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Gesture,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(32.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "No custom gestures recorded yet",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Tap Start Recording above, perform your gesture 2–3 times, then save it.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(customGestures, key = { it.id }) { gesture ->
                    SavedGestureCard(
                        gesture = gesture,
                        falseFlagCount = falseFlags.count { it.gestureId == gesture.id },
                        onToggleEnabled = { onToggleGestureEnabled(gesture.id, it) },
                        onStrictnessChange = { onStrictnessChanged(gesture.id, it) },
                        onActionSelected = { onUpdateGestureAction(gesture.id, it) },
                        onDelete = { onDeleteGesture(gesture.id) }
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Recent Triggers (Tag False Flags)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (triggerLogs.isNotEmpty()) {
                        TextButton(onClick = onClearTriggerLogs) {
                            Text("Clear")
                        }
                    }
                }
            }

            if (triggerLogs.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                        )
                    ) {
                        Text(
                            text = "When a custom gesture triggers, it appears here so you can tag accidental detections as False Flags.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(triggerLogs, key = { "log_${it.id}" }) { log ->
                    TriggerLogCard(
                        log = log,
                        onTagFalseFlag = { onTagFalseFlag(log.id) }
                    )
                }
            }

            if (falseFlags.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Flag,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Learned False Flags (${falseFlags.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        TextButton(onClick = onClearFalseFlags) {
                            Text("Clear All")
                        }
                    }
                }

                items(falseFlags, key = { "ff_${it.id}" }) { ff ->
                    FalseFlagItemCard(
                        record = ff,
                        onDelete = { onDeleteFalseFlag(ff.id) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GestureRecorderCard(
    gestureName: String,
    onGestureNameChange: (String) -> Unit,
    selectedAction: BackTapAction,
    onActionSelected: (BackTapAction) -> Unit,
    strictness: Float,
    onStrictnessChange: (Float) -> Unit,
    isRecording: Boolean,
    isCapturingMotion: Boolean,
    liveEnergy: Float,
    recordedSamples: List<GestureWindow>,
    onStartRecording: () -> Unit,
    onStopRecording: () -> Unit,
    onRemoveSample: (Int) -> Unit,
    onClearSamples: () -> Unit,
    onSave: () -> Unit
) {
    var actionMenuExpanded by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(
                            if (isRecording) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.primary
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isRecording) Icons.Rounded.FiberManualRecord else Icons.Rounded.Add,
                        contentDescription = null,
                        tint = if (isRecording) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isRecording) "Recording Gesture Samples..." else "Record New Gesture",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isCapturingMotion) {
                            "Capturing motion burst..."
                        } else if (isRecording) {
                            "Perform your motion 2–3 times with a short pause between repeats"
                        } else {
                            "Teach the detector your own motion (knock, flick, chop, tap pattern)"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isCapturingMotion) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Live IMU energy indicator
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Live IMU Motion Energy",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = String.format(Locale.US, "%.1f", liveEnergy),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (liveEnergy >= 2.2f) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { (liveEnergy / 15f).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = if (isCapturingMotion) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
            )

            Spacer(modifier = Modifier.height(14.dp))

            OutlinedTextField(
                value = gestureName,
                onValueChange = onGestureNameChange,
                label = { Text("Gesture Name") },
                placeholder = { Text("e.g. Quick Wrist Flick or Side Knock") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Action dropdown selector
            Box {
                OutlinedCard(
                    onClick = { actionMenuExpanded = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = iconForAction(selectedAction),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Trigger Action",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = selectedAction.title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ArrowDropDown,
                            contentDescription = "Choose action"
                        )
                    }
                }

                DropdownMenu(
                    expanded = actionMenuExpanded,
                    onDismissRequest = { actionMenuExpanded = false }
                ) {
                    BackTapAction.entries
                        .filter { it != BackTapAction.NONE && it != BackTapAction.LAUNCH_APP }
                        .forEach { action ->
                            DropdownMenuItem(
                                text = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = iconForAction(action),
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(action.title)
                                    }
                                },
                                onClick = {
                                    onActionSelected(action)
                                    actionMenuExpanded = false
                                }
                            )
                        }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Match Strictness",
                    style = MaterialTheme.typography.labelMedium
                )
                Text(
                    text = String.format(Locale.US, "%.2fx", strictness),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Slider(
                value = strictness,
                onValueChange = onStrictnessChange,
                valueRange = 0.65f..1.40f
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!isRecording) {
                    Button(
                        onClick = onStartRecording,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FiberManualRecord,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Start Recording")
                    }
                } else {
                    Button(
                        onClick = onStopRecording,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Stop,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Stop Recording")
                    }
                }

                FilledTonalButton(
                    onClick = onSave,
                    enabled = recordedSamples.isNotEmpty(),
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Save,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Save (${recordedSamples.size})")
                }
            }

            AnimatedVisibility(visible = recordedSamples.isNotEmpty()) {
                Column(modifier = Modifier.padding(top = 12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Captured Samples (${recordedSamples.size})",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        TextButton(onClick = onClearSamples) {
                            Text("Clear Samples")
                        }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        recordedSamples.forEachIndexed { index, sample ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "#${index + 1} • ${sample.durationMs}ms • ${String.format(Locale.US, "%.1f", sample.peakAccel)}m/s²",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    IconButton(
                                        onClick = { onRemoveSample(index) },
                                        modifier = Modifier.size(22.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Remove sample",
                                            modifier = Modifier.size(14.dp),
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveDetectionStatusCard(
    lastMatch: CustomGestureMatch?,
    lastRejectionReason: String?
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (lastRejectionReason != null) {
                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (lastRejectionReason != null) Icons.Rounded.Flag else Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = if (lastRejectionReason != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                if (lastRejectionReason != null) {
                    Text(
                        text = lastRejectionReason,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold
                    )
                } else if (lastMatch != null) {
                    val confidence = ((1f - lastMatch.normalizedScore) * 100).toInt().coerceIn(0, 100)
                    Text(
                        text = "Last matched: ${lastMatch.gesture.name} -> ${lastMatch.gesture.action.title}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Confidence: $confidence% • Duration: ${lastMatch.window.durationMs}ms",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun SavedGestureCard(
    gesture: CustomGesture,
    falseFlagCount: Int,
    onToggleEnabled: (Boolean) -> Unit,
    onStrictnessChange: (Float) -> Unit,
    onActionSelected: (BackTapAction) -> Unit,
    onDelete: () -> Unit
) {
    var actionMenuExpanded by remember { mutableStateOf(false) }

    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = iconForAction(gesture.action),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = gesture.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "${gesture.samples.size} samples • ${gesture.action.title}" +
                            if (falseFlagCount > 0) " • $falseFlagCount false flags" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = gesture.enabled,
                    onCheckedChange = onToggleEnabled
                )
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = "Delete gesture",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box {
                    TextButton(onClick = { actionMenuExpanded = true }) {
                        Text("Action: ${gesture.action.title}")
                        Icon(Icons.Rounded.ArrowDropDown, contentDescription = null)
                    }
                    DropdownMenu(
                        expanded = actionMenuExpanded,
                        onDismissRequest = { actionMenuExpanded = false }
                    ) {
                        BackTapAction.entries
                            .filter { it != BackTapAction.NONE && it != BackTapAction.LAUNCH_APP }
                            .forEach { action ->
                                DropdownMenuItem(
                                    text = { Text(action.title) },
                                    onClick = {
                                        onActionSelected(action)
                                        actionMenuExpanded = false
                                    }
                                )
                            }
                    }
                }

                Text(
                    text = "Strictness ${String.format(Locale.US, "%.2fx", gesture.strictness)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Slider(
                value = gesture.strictness,
                onValueChange = onStrictnessChange,
                valueRange = 0.65f..1.40f
            )
        }
    }
}

@Composable
private fun TriggerLogCard(
    log: TriggerLogRecord,
    onTagFalseFlag: () -> Unit
) {
    val timeText = remember(log.triggeredAt) {
        SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(log.triggeredAt))
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (log.isTaggedFalseFlag) {
                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${log.gestureName} -> ${log.action.title}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "$timeText • ${log.window.durationMs}ms • Accel ${String.format(Locale.US, "%.1f", log.window.peakAccel)} • Gyro ${String.format(Locale.US, "%.1f", log.window.peakGyro)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            if (log.isTaggedFalseFlag) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.errorContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Flag,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "False Flag",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            } else {
                OutlinedButton(
                    onClick = onTagFalseFlag,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.OutlinedFlag,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "False Flag",
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }
    }
}

@Composable
private fun FalseFlagItemCard(
    record: FalseFlagRecord,
    onDelete: () -> Unit
) {
    val timeText = remember(record.createdAt) {
        SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(record.createdAt))
    }

    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Flag,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Ignored pattern for ${record.gestureName}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "$timeText • ${record.window.durationMs}ms • Energy ${String.format(Locale.US, "%.1f", record.window.energyScore)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Rounded.Delete,
                    contentDescription = "Remove false flag",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Preview(name = "Custom Gesture Studio", showBackground = true)
@Composable
private fun CustomGestureStudioPreview() {
    val sampleWindow = GestureWindow(
        durationMs = 240L,
        frames = FloatArray(GestureWindow.TOTAL_FLOATS),
        peakAccel = 6.8f,
        peakGyro = 1.9f,
        energyScore = 9.1f
    )
    XCutomizationTheme(darkTheme = false) {
        CustomGestureStudioContent(
            detectionMode = DetectionMode.CUSTOM_GESTURES,
            customGestures = listOf(
                CustomGesture(
                    id = "1",
                    name = "Side Double Knock",
                    action = BackTapAction.FLASHLIGHT,
                    samples = listOf(
                        GestureSampleRecord(1L, "1", sampleWindow),
                        GestureSampleRecord(2L, "1", sampleWindow)
                    )
                )
            ),
            falseFlags = listOf(
                FalseFlagRecord(
                    id = 1L,
                    gestureId = "1",
                    gestureName = "Side Double Knock",
                    action = BackTapAction.FLASHLIGHT,
                    window = sampleWindow
                )
            ),
            triggerLogs = listOf(
                TriggerLogRecord(
                    id = 10L,
                    gestureId = "1",
                    gestureName = "Side Double Knock",
                    action = BackTapAction.FLASHLIGHT,
                    matchScore = 0.32f,
                    window = sampleWindow,
                    isTaggedFalseFlag = false
                )
            ),
            isRecording = false,
            isCapturingMotion = false,
            recordedSamples = listOf(sampleWindow),
            liveEnergy = 3.2f,
            lastMatch = null,
            lastRejectionReason = null,
            onNavigateBack = {},
            onActivateCustomEngine = {},
            onStartRecording = {},
            onStopRecording = {},
            onRemoveRecordedSample = {},
            onClearRecordedSamples = {},
            onSaveRecordedGesture = { _, _, _ -> },
            onToggleGestureEnabled = { _, _ -> },
            onStrictnessChanged = { _, _ -> },
            onUpdateGestureAction = { _, _ -> },
            onDeleteGesture = {},
            onTagFalseFlag = {},
            onDeleteFalseFlag = {},
            onClearFalseFlags = {},
            onClearTriggerLogs = {}
        )
    }
}
