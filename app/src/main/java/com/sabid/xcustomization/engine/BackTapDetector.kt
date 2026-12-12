package com.sabid.xcustomization.engine

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt

class BackTapDetector(
    private val scope: CoroutineScope = CoroutineScope(Dispatchers.Default + SupervisorJob()),
    private val timeProvider: () -> Long = { SystemClock.elapsedRealtime() }
) : SensorEventListener {

    private val _events = MutableSharedFlow<BackTapEvent>(
        extraBufferCapacity = 64
    )
    val events: SharedFlow<BackTapEvent> = _events.asSharedFlow()

    private val _currentTapForce = MutableStateFlow(0f)
    val currentTapForce: StateFlow<Float> = _currentTapForce.asStateFlow()

    private val _lastDetectedTapEvent = MutableStateFlow<BackTapEvent.TapDetected?>(null)
    val lastDetectedTapEvent: StateFlow<BackTapEvent.TapDetected?> = _lastDetectedTapEvent.asStateFlow()

    private val _tapCount = MutableStateFlow(0)
    val tapCount: StateFlow<Int> = _tapCount.asStateFlow()

    @Volatile
    var sensitivity: Sensitivity = Sensitivity.MEDIUM

    @Volatile
    var customThreshold: Float? = null

    val currentThreshold: Float
        get() = customThreshold ?: sensitivity.threshold

    @Volatile
    var isEnabled: Boolean = true

    private val isListening = AtomicBoolean(false)

    // Low pass / high pass filter state for accelerometer
    private val gravity = FloatArray(3)
    private val linearAccel = FloatArray(3)
    val gravityAlpha = 0.8f

    @Volatile
    private var lastLinearAccelTimeMs: Long = 0L

    // False positive rejection thresholds and parameters
    @Volatile
    var gyroMagnitude: Float = 0f

    @Volatile
    var gyroRejectionThreshold: Float = 5.8f // Maximum gyroscope rotational velocity threshold (rad/s)

    @Volatile
    var zDominanceRatio: Float = 0.75f // Relaxed Z-axis acceleration peak ratio relative to horizontal X/Y movement

    @Volatile
    var maxImpulseWidthMs: Long = 90L // Maximum duration (< 90ms) for a sharp back tap impulse

    @Volatile
    var shakeLockoutDurationMs: Long = 300L // Cool-down / lockout window (~300ms) after shake detection

    @Volatile
    private var shakeLockoutUntilMs: Long = 0L

    // Impulse tracking state
    @Volatile
    private var elevatedStartTimeMs: Long = 0L

    @Volatile
    private var lastSampleTimeMs: Long = 0L

    // Tap timing state
    @Volatile
    private var lastTapTimestampMs: Long = 0L
    private var timerJob: Job? = null

    // Timing windows (ms)
    var minTapIntervalMs = 120L // Minimum debounce time between distinct tap impacts
    var tapAccumulationWindowMs = 450L // Tap accumulation window (~450ms)
    var doubleTapTimeoutMs: Long
        get() = tapAccumulationWindowMs
        set(value) {
            tapAccumulationWindowMs = value
        }
    var tripleTapWindowMs = 280L // Legacy alias parameter

    fun startListening(sensorManager: SensorManager): Boolean {
        if (isListening.compareAndSet(false, true)) {
            val linearAccelSensor = sensorManager.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)
            val accelSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            val gyroSensor = sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)

            val linearRegistered = linearAccelSensor?.let {
                sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_FASTEST)
            } ?: false

            val accelRegistered = accelSensor?.let {
                sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_FASTEST)
            } ?: false

            gyroSensor?.let {
                sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_FASTEST)
            }

            return linearRegistered || accelRegistered
        }
        return true
    }

    fun stopListening(sensorManager: SensorManager) {
        if (isListening.compareAndSet(true, false)) {
            sensorManager.unregisterListener(this)
            reset(includeLockout = true)
        }
    }

    fun reset(includeLockout: Boolean = false) {
        synchronized(this) {
            timerJob?.cancel()
            timerJob = null
            elevatedStartTimeMs = 0L
            lastSampleTimeMs = 0L
            lastTapTimestampMs = 0L
            _currentTapForce.value = 0f
            _tapCount.value = 0
            if (includeLockout) {
                shakeLockoutUntilMs = 0L
            }
        }
    }

    fun triggerShakeLockout(nowMs: Long = timeProvider()) {
        shakeLockoutUntilMs = max(shakeLockoutUntilMs, nowMs + shakeLockoutDurationMs)
        reset()
    }

    fun isLockedOut(nowMs: Long = timeProvider()): Boolean {
        if (shakeLockoutUntilMs > 0L && nowMs >= shakeLockoutUntilMs) {
            shakeLockoutUntilMs = 0L
        }
        return nowMs < shakeLockoutUntilMs
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event == null || !isEnabled) return

        val nowMs = timeProvider()

        when (event.sensor.type) {
            Sensor.TYPE_GYROSCOPE -> {
                val gx = event.values[0]
                val gy = event.values[1]
                val gz = event.values[2]
                gyroMagnitude = sqrt(gx * gx + gy * gy + gz * gz)
                if (gyroMagnitude > gyroRejectionThreshold) {
                    triggerShakeLockout(nowMs)
                }
            }

            Sensor.TYPE_LINEAR_ACCELERATION -> {
                lastLinearAccelTimeMs = nowMs
                val lx = event.values[0]
                val ly = event.values[1]
                val lz = event.values[2]
                processAccelData(lx, ly, lz, gyroMagnitude, nowMs)
            }

            Sensor.TYPE_ACCELEROMETER -> {
                // High pass filter to extract linear acceleration
                gravity[0] = gravityAlpha * gravity[0] + (1f - gravityAlpha) * event.values[0]
                gravity[1] = gravityAlpha * gravity[1] + (1f - gravityAlpha) * event.values[1]
                gravity[2] = gravityAlpha * gravity[2] + (1f - gravityAlpha) * event.values[2]

                linearAccel[0] = event.values[0] - gravity[0]
                linearAccel[1] = event.values[1] - gravity[1]
                linearAccel[2] = event.values[2] - gravity[2]

                // Fall back to accelerometer data if linear acceleration sensor is missing or inactive
                val isLinearAccelInactive = (nowMs - lastLinearAccelTimeMs) > 500L
                if (isLinearAccelInactive) {
                    processAccelData(linearAccel[0], linearAccel[1], linearAccel[2], gyroMagnitude, nowMs)
                }
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        // No-op
    }

    fun processAccelData(
        lx: Float,
        ly: Float,
        lz: Float,
        gyro: Float = gyroMagnitude,
        timestampMs: Long = timeProvider()
    ) {
        if (!isEnabled) {
            _currentTapForce.value = 0f
            return
        }

        val zMag = abs(lz)
        val xyMag = sqrt(lx * lx + ly * ly)
        val magnitude = sqrt(lx * lx + ly * ly + lz * lz)

        // Peak acceleration magnitude normalized 0.0f to 1.5f+ (allowing overshoot visualization)
        val normalizedForce = magnitude / currentThreshold
        _currentTapForce.value = normalizedForce

        // 1. Shake Lockout Check
        if (isLockedOut(timestampMs)) {
            // Extend lockout only if actual significant shaking motion (high rotation or high horizontal accel) continues
            if (gyro > gyroRejectionThreshold || xyMag >= currentThreshold * 0.5f) {
                triggerShakeLockout(timestampMs)
            }
            return
        }

        // 2. Gyroscope Rotational Velocity Threshold Check
        if (gyro > gyroRejectionThreshold) {
            triggerShakeLockout(timestampMs)
            return
        }

        val elevatedThreshold = currentThreshold * 0.45f

        // 3. Impulse Width & Damping Check
        if (timestampMs - lastSampleTimeMs > maxImpulseWidthMs) {
            elevatedStartTimeMs = if (magnitude >= elevatedThreshold) timestampMs else 0L
        } else {
            if (magnitude >= elevatedThreshold) {
                if (elevatedStartTimeMs == 0L) {
                    elevatedStartTimeMs = timestampMs
                }
                val impulseDuration = timestampMs - elevatedStartTimeMs
                if (impulseDuration > maxImpulseWidthMs) {
                    triggerShakeLockout(timestampMs)
                    return
                }
            } else {
                elevatedStartTimeMs = 0L
            }
        }
        lastSampleTimeMs = timestampMs

        // 4. Multi-axis horizontal movement check (shaking along X/Y axes)
        if (xyMag >= currentThreshold * 0.75f && zMag < zDominanceRatio * xyMag) {
            triggerShakeLockout(timestampMs)
            return
        }

        // 5. Peak Detection & Z-Axis Dominance Check
        if (magnitude >= currentThreshold) {
            if (zMag >= zDominanceRatio * xyMag) {
                onPeakDetected(timestampMs)
            } else {
                // Peak detected but Z-axis acceleration does not dominate -> shaking
                triggerShakeLockout(timestampMs)
            }
        }
    }

    fun onPeakDetected(nowMs: Long = timeProvider()) {
        synchronized(this) {
            // Debounce check
            if (lastTapTimestampMs > 0L && (nowMs - lastTapTimestampMs) < minTapIntervalMs) {
                return
            }

            lastTapTimestampMs = nowMs
            val newCount = _tapCount.value + 1
            _tapCount.value = newCount

            timerJob?.cancel()
            timerJob = null

            if (newCount >= 3) {
                _tapCount.value = 0
                val event = BackTapEvent.TapDetected(TapType.TRIPLE_TAP, nowMs)
                _lastDetectedTapEvent.value = event
                _events.tryEmit(event)
            } else {
                timerJob = scope.launch {
                    delay(tapAccumulationWindowMs)
                    evaluateAccumulatedTaps()
                }
            }
        }
    }

    private fun evaluateAccumulatedTaps() {
        synchronized(this) {
            val count = _tapCount.value
            val nowMs = timeProvider()
            if (count == 2) {
                val event = BackTapEvent.TapDetected(TapType.DOUBLE_TAP, nowMs)
                _lastDetectedTapEvent.value = event
                _events.tryEmit(event)
            } else if (count >= 3) {
                val event = BackTapEvent.TapDetected(TapType.TRIPLE_TAP, nowMs)
                _lastDetectedTapEvent.value = event
                _events.tryEmit(event)
            }
            timerJob?.cancel()
            timerJob = null
            _tapCount.value = 0
        }
    }
}

