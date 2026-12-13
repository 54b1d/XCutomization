package com.sabid.xcustomization.gesture

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

enum class GestureEngineMode {
    PASSIVE_DETECTION,
    RECORDING_SAMPLE
}

class CustomGestureEngine(
    private val timeProvider: () -> Long = { SystemClock.elapsedRealtime() }
) : SensorEventListener {

    private val _matches = MutableSharedFlow<CustomGestureMatch>(extraBufferCapacity = 32)
    val matches: SharedFlow<CustomGestureMatch> = _matches.asSharedFlow()

    private val _recordedWindows = MutableSharedFlow<GestureWindow>(extraBufferCapacity = 16)
    val recordedWindows: SharedFlow<GestureWindow> = _recordedWindows.asSharedFlow()

    private val _liveEnergy = MutableStateFlow(0f)
    val liveEnergy: StateFlow<Float> = _liveEnergy.asStateFlow()

    private val _isCapturingMotion = MutableStateFlow(false)
    val isCapturingMotion: StateFlow<Boolean> = _isCapturingMotion.asStateFlow()

    private val _lastRejectionReason = MutableStateFlow<String?>(null)
    val lastRejectionReason: StateFlow<String?> = _lastRejectionReason.asStateFlow()

    @Volatile
    var isEnabled: Boolean = true

    @Volatile
    var engineMode: GestureEngineMode = GestureEngineMode.PASSIVE_DETECTION

    @Volatile
    var registeredGestures: List<CustomGesture> = emptyList()

    @Volatile
    var falseFlags: List<FalseFlagRecord> = emptyList()

    // Segmentation thresholds
    @Volatile
    var startEnergyThreshold: Float = 2.2f

    @Volatile
    var continueEnergyThreshold: Float = 1.15f

    @Volatile
    var silenceTailMs: Long = 200L

    @Volatile
    var maxSegmentDurationMs: Long = 1200L

    @Volatile
    var minSegmentDurationMs: Long = 30L

    @Volatile
    var minSampleCount: Int = 4

    @Volatile
    var matchCooldownMs: Long = 450L

    private val isListening = AtomicBoolean(false)

    // Fallback high-pass filter state
    private val gravity = FloatArray(3)
    private val linearAccel = FloatArray(3)
    private val gravityAlpha = 0.8f

    @Volatile
    private var lastLinearAccelTimeMs: Long = 0L

    @Volatile
    private var latestGx: Float = 0f

    @Volatile
    private var latestGy: Float = 0f

    @Volatile
    private var latestGz: Float = 0f

    // Pre-roll ring buffer (stores recent idle samples so onset slope isn't clipped)
    private val preRollBuffer = ArrayDeque<ImuSample>(32)
    private val preRollWindowMs = 110L

    // Active segment capture buffer
    private val activeBuffer = mutableListOf<ImuSample>()
    private var segmentActive = false
    private var segmentStartMs = 0L
    private var lastHighEnergyMs = 0L
    private var lastMatchTimestampMs = 0L

    fun startListening(sensorManager: SensorManager): Boolean {
        if (isListening.compareAndSet(false, true)) {
            val linearAccelSensor = sensorManager.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)
            val accelSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            val gyroSensor = sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)

            val linearReg = linearAccelSensor?.let {
                sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_FASTEST)
            } ?: false
            val accelReg = accelSensor?.let {
                sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_FASTEST)
            } ?: false
            gyroSensor?.let {
                sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_FASTEST)
            }
            return linearReg || accelReg
        }
        return true
    }

    fun stopListening(sensorManager: SensorManager) {
        if (isListening.compareAndSet(true, false)) {
            sensorManager.unregisterListener(this)
            resetState()
        }
    }

    fun startRecordingMode() {
        synchronized(this) {
            engineMode = GestureEngineMode.RECORDING_SAMPLE
            resetBuffersLocked()
        }
    }

    fun stopRecordingMode() {
        synchronized(this) {
            engineMode = GestureEngineMode.PASSIVE_DETECTION
            resetBuffersLocked()
        }
    }

    fun resetState() {
        synchronized(this) {
            resetBuffersLocked()
            lastMatchTimestampMs = 0L
            _liveEnergy.value = 0f
            _lastRejectionReason.value = null
        }
    }

    private fun resetBuffersLocked() {
        preRollBuffer.clear()
        activeBuffer.clear()
        segmentActive = false
        segmentStartMs = 0L
        lastHighEnergyMs = 0L
        _isCapturingMotion.value = false
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event == null || !isEnabled) return
        val nowMs = timeProvider()

        when (event.sensor.type) {
            Sensor.TYPE_GYROSCOPE -> {
                latestGx = event.values[0]
                latestGy = event.values[1]
                latestGz = event.values[2]
            }

            Sensor.TYPE_LINEAR_ACCELERATION -> {
                lastLinearAccelTimeMs = nowMs
                processImuSample(
                    ax = event.values[0],
                    ay = event.values[1],
                    az = event.values[2],
                    gx = latestGx,
                    gy = latestGy,
                    gz = latestGz,
                    timestampMs = nowMs
                )
            }

            Sensor.TYPE_ACCELEROMETER -> {
                gravity[0] = gravityAlpha * gravity[0] + (1f - gravityAlpha) * event.values[0]
                gravity[1] = gravityAlpha * gravity[1] + (1f - gravityAlpha) * event.values[1]
                gravity[2] = gravityAlpha * gravity[2] + (1f - gravityAlpha) * event.values[2]

                linearAccel[0] = event.values[0] - gravity[0]
                linearAccel[1] = event.values[1] - gravity[1]
                linearAccel[2] = event.values[2] - gravity[2]

                val isLinearInactive = (nowMs - lastLinearAccelTimeMs) > 500L
                if (isLinearInactive) {
                    processImuSample(
                        ax = linearAccel[0],
                        ay = linearAccel[1],
                        az = linearAccel[2],
                        gx = latestGx,
                        gy = latestGy,
                        gz = latestGz,
                        timestampMs = nowMs
                    )
                }
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        // No-op
    }

    fun processImuSample(
        ax: Float,
        ay: Float,
        az: Float,
        gx: Float = 0f,
        gy: Float = 0f,
        gz: Float = 0f,
        timestampMs: Long = timeProvider()
    ) {
        if (!isEnabled) {
            _liveEnergy.value = 0f
            return
        }

        val accelMag = sqrt(ax * ax + ay * ay + az * az)
        val gyroMag = sqrt(gx * gx + gy * gy + gz * gz)
        val energy = accelMag + 1.2f * gyroMag
        _liveEnergy.value = energy

        var completedSamples: List<ImuSample>? = null

        synchronized(this) {
            val sample = ImuSample(timestampMs, ax, ay, az, gx, gy, gz)

            if (!segmentActive) {
                // Keep rolling pre-roll buffer
                preRollBuffer.addLast(sample)
                while (preRollBuffer.isNotEmpty() &&
                    (timestampMs - preRollBuffer.first().tOffsetMs) > preRollWindowMs
                ) {
                    preRollBuffer.removeFirst()
                }

                // Trigger segmentation when energy crosses start threshold
                val inCooldown = engineMode == GestureEngineMode.PASSIVE_DETECTION &&
                    lastMatchTimestampMs > 0L &&
                    (timestampMs - lastMatchTimestampMs) < matchCooldownMs

                if (!inCooldown && energy >= startEnergyThreshold) {
                    segmentActive = true
                    _isCapturingMotion.value = true
                    activeBuffer.clear()
                    activeBuffer.addAll(preRollBuffer)
                    segmentStartMs = activeBuffer.firstOrNull()?.tOffsetMs ?: timestampMs
                    lastHighEnergyMs = timestampMs
                }
            } else {
                activeBuffer.add(sample)
                if (energy >= continueEnergyThreshold) {
                    lastHighEnergyMs = timestampMs
                }

                val silenceElapsed = timestampMs - lastHighEnergyMs
                val totalElapsed = timestampMs - segmentStartMs

                if (silenceElapsed >= silenceTailMs || totalElapsed >= maxSegmentDurationMs) {
                    completedSamples = trimTrailingSilence(activeBuffer, lastHighEnergyMs + 40L)
                    resetBuffersLocked()
                }
            }
        }

        completedSamples?.let { raw ->
            finalizeAndDispatchSegment(raw, timestampMs)
        }
    }

    /**
     * Forces completion of any in-progress motion segment (useful when user stops recording early
     * or at the end of a test stream).
     */
    fun flushActiveSegment(nowMs: Long = timeProvider()) {
        val raw = synchronized(this) {
            if (!segmentActive || activeBuffer.isEmpty()) return
            val copy = trimTrailingSilence(activeBuffer, lastHighEnergyMs + 40L)
            resetBuffersLocked()
            copy
        }
        finalizeAndDispatchSegment(raw, nowMs)
    }

    private fun trimTrailingSilence(
        samples: List<ImuSample>,
        cutoffTimestampMs: Long
    ): List<ImuSample> {
        val trimmed = samples.filter { it.tOffsetMs <= cutoffTimestampMs }
        return if (trimmed.size >= minSampleCount) trimmed else samples.toList()
    }

    private fun finalizeAndDispatchSegment(rawSamples: List<ImuSample>, timestampMs: Long) {
        if (rawSamples.size < minSampleCount) return
        val duration = rawSamples.last().tOffsetMs - rawSamples.first().tOffsetMs
        if (duration < minSegmentDurationMs) return

        val window = buildGestureWindow(rawSamples)
        if (window.energyScore < startEnergyThreshold * 0.75f) return

        if (engineMode == GestureEngineMode.RECORDING_SAMPLE) {
            _recordedWindows.tryEmit(window)
            return
        }

        val match = evaluateWindow(window, timestampMs)
        if (match != null) {
            synchronized(this) {
                lastMatchTimestampMs = timestampMs
            }
            _lastRejectionReason.value = null
            _matches.tryEmit(match)
        }
    }

    fun evaluateWindow(
        candidate: GestureWindow,
        timestampMs: Long = timeProvider()
    ): CustomGestureMatch? {
        val enabledGestures = registeredGestures.filter { it.enabled && it.samples.isNotEmpty() }
        if (enabledGestures.isEmpty()) return null

        val currentFalseFlags = falseFlags
        var bestFalseFlagDistance = Float.MAX_VALUE
        for (ff in currentFalseFlags) {
            val d = computeDistance(candidate, ff.window)
            if (d < bestFalseFlagDistance) {
                bestFalseFlagDistance = d
            }
        }

        var bestMatch: CustomGestureMatch? = null

        for (gesture in enabledGestures) {
            var minSampleDist = Float.MAX_VALUE
            for (sample in gesture.samples) {
                val d = computeDistance(candidate, sample.window)
                if (d < minSampleDist) {
                    minSampleDist = d
                }
            }

            val gestureFalseFlagCount = currentFalseFlags.count { it.gestureId == gesture.id }
            val threshold = computeEffectiveThreshold(gesture, gestureFalseFlagCount)

            if (minSampleDist <= threshold) {
                // False-flag suppression:
                // 1) Reject if candidate closely matches any tagged false flag
                // 2) Reject if candidate is closer (within 15% margin) to a tagged false flag than to this gesture
                val gestureSpecificFalseFlagDist = currentFalseFlags
                    .filter { it.gestureId == null || it.gestureId == gesture.id }
                    .minOfOrNull { computeDistance(candidate, it.window) }
                    ?: Float.MAX_VALUE

                val isNearFalseFlag = bestFalseFlagDistance < FALSE_FLAG_HARD_RADIUS ||
                    gestureSpecificFalseFlagDist <= minSampleDist * FALSE_FLAG_MARGIN

                if (isNearFalseFlag) {
                    _lastRejectionReason.value =
                        "Suppressed '${gesture.name}' (matched false-flag pattern)"
                    continue
                }

                val normalizedScore = (minSampleDist / threshold).coerceIn(0f, 1f)
                if (bestMatch == null || minSampleDist < bestMatch.distance) {
                    bestMatch = CustomGestureMatch(
                        gesture = gesture,
                        distance = minSampleDist,
                        normalizedScore = normalizedScore,
                        window = candidate,
                        timestampMs = timestampMs
                    )
                }
            }
        }

        return bestMatch
    }

    companion object {
        private const val BASE_MATCH_THRESHOLD = 0.58f
        private const val MIN_MATCH_THRESHOLD = 0.28f
        private const val MAX_MATCH_THRESHOLD = 0.92f
        private const val FALSE_FLAG_HARD_RADIUS = 0.34f
        private const val FALSE_FLAG_MARGIN = 1.15f
        private const val DTW_BAND = 5

        /**
         * Resamples variable-length IMU samples into a fixed-length 32x6 [GestureWindow].
         */
        fun buildGestureWindow(rawSamples: List<ImuSample>): GestureWindow {
            val frameCount = GestureWindow.FRAME_COUNT
            val channels = GestureWindow.CHANNELS
            val frames = FloatArray(frameCount * channels)

            if (rawSamples.isEmpty()) {
                return GestureWindow(0L, frames, 0f, 0f, 0f)
            }

            val tStart = rawSamples.first().tOffsetMs
            val tEnd = rawSamples.last().tOffsetMs
            val durationMs = max(1L, tEnd - tStart)

            var peakAccel = 0f
            var peakGyro = 0f
            var peakEnergy = 0f

            for (s in rawSamples) {
                val aMag = sqrt(s.ax * s.ax + s.ay * s.ay + s.az * s.az)
                val gMag = sqrt(s.gx * s.gx + s.gy * s.gy + s.gz * s.gz)
                val e = aMag + 1.2f * gMag
                if (aMag > peakAccel) peakAccel = aMag
                if (gMag > peakGyro) peakGyro = gMag
                if (e > peakEnergy) peakEnergy = e
            }

            var srcIdx = 0
            for (i in 0 until frameCount) {
                val targetT = tStart.toDouble() + (durationMs.toDouble() * i / (frameCount - 1))
                while (srcIdx < rawSamples.size - 2 && rawSamples[srcIdx + 1].tOffsetMs < targetT) {
                    srcIdx++
                }
                val s0 = rawSamples[srcIdx]
                val s1 = rawSamples[min(srcIdx + 1, rawSamples.size - 1)]
                val span = (s1.tOffsetMs - s0.tOffsetMs).toDouble()
                val alpha = if (span > 0.0) {
                    ((targetT - s0.tOffsetMs) / span).toFloat().coerceIn(0f, 1f)
                } else {
                    0f
                }

                val base = i * channels
                frames[base + 0] = lerp(s0.ax, s1.ax, alpha)
                frames[base + 1] = lerp(s0.ay, s1.ay, alpha)
                frames[base + 2] = lerp(s0.az, s1.az, alpha)
                frames[base + 3] = lerp(s0.gx, s1.gx, alpha)
                frames[base + 4] = lerp(s0.gy, s1.gy, alpha)
                frames[base + 5] = lerp(s0.gz, s1.gz, alpha)
            }

            return GestureWindow(
                durationMs = durationMs,
                frames = frames,
                peakAccel = peakAccel,
                peakGyro = peakGyro,
                energyScore = peakEnergy
            )
        }

        private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

        /**
         * Computes adaptive threshold based on intra-sample variance, user strictness, and false-flag count.
         */
        fun computeEffectiveThreshold(gesture: CustomGesture, gestureFalseFlagCount: Int = 0): Float {
            var spread = 0f
            if (gesture.samples.size >= 2) {
                var sum = 0f
                var pairs = 0
                for (i in gesture.samples.indices) {
                    for (j in i + 1 until gesture.samples.size) {
                        sum += computeDistance(gesture.samples[i].window, gesture.samples[j].window)
                        pairs++
                    }
                }
                if (pairs > 0) {
                    spread = sum / pairs
                }
            }

            val base = BASE_MATCH_THRESHOLD + 0.45f * spread
            // Slightly tighten threshold when user has tagged false flags for this gesture
            val falseFlagTightening = 1f / (1f + 0.08f * gestureFalseFlagCount.coerceAtMost(5))
            val adjusted = (base * falseFlagTightening) / gesture.strictness.coerceIn(0.6f, 1.5f)
            return adjusted.coerceIn(MIN_MATCH_THRESHOLD, MAX_MATCH_THRESHOLD)
        }

        /**
         * Multivariate DTW distance with Sakoe-Chiba band + duration & energy similarity penalties.
         */
        fun computeDistance(a: GestureWindow, b: GestureWindow): Float {
            val n = GestureWindow.FRAME_COUNT
            val c = GestureWindow.CHANNELS

            val scaleA = max(1.0f, rmsScale(a.frames))
            val scaleB = max(1.0f, rmsScale(b.frames))

            val normA = FloatArray(n * c)
            val normB = FloatArray(n * c)
            for (i in 0 until n) {
                val base = i * c
                for (ch in 0 until c) {
                    val weight = if (ch >= 3) 1.2f else 1.0f
                    normA[base + ch] = (a.frames[base + ch] * weight) / scaleA
                    normB[base + ch] = (b.frames[base + ch] * weight) / scaleB
                }
            }

            val inf = 1e9f
            val dp = Array(n + 1) { FloatArray(n + 1) { inf } }
            dp[0][0] = 0f

            for (i in 1..n) {
                val jStart = max(1, i - DTW_BAND)
                val jEnd = min(n, i + DTW_BAND)
                for (j in jStart..jEnd) {
                    val cost = frameDistance(normA, (i - 1) * c, normB, (j - 1) * c, c)
                    val prev = min(
                        dp[i - 1][j],
                        min(dp[i][j - 1], dp[i - 1][j - 1])
                    )
                    dp[i][j] = cost + prev
                }
            }

            val dtwAvg = dp[n][n] / n.toFloat()

            // Duration similarity penalty
            val durA = max(80f, a.durationMs.toFloat())
            val durB = max(80f, b.durationMs.toFloat())
            val durPenalty = 0.25f * abs(ln(durA / durB))

            // Overall intensity similarity penalty
            val eA = max(1.0f, a.energyScore)
            val eB = max(1.0f, b.energyScore)
            val energyPenalty = 0.22f * abs(ln(eA / eB))

            return dtwAvg + durPenalty + energyPenalty
        }

        private fun rmsScale(frames: FloatArray): Float {
            val n = GestureWindow.FRAME_COUNT
            val c = GestureWindow.CHANNELS
            var sumSq = 0f
            for (i in 0 until n) {
                val base = i * c
                for (ch in 0 until c) {
                    val weight = if (ch >= 3) 1.2f else 1.0f
                    val v = frames[base + ch] * weight
                    sumSq += v * v
                }
            }
            return sqrt(sumSq / n.toFloat())
        }

        private fun frameDistance(
            a: FloatArray,
            offsetA: Int,
            b: FloatArray,
            offsetB: Int,
            channels: Int
        ): Float {
            var sumSq = 0f
            for (ch in 0 until channels) {
                val diff = a[offsetA + ch] - b[offsetB + ch]
                sumSq += diff * diff
            }
            return sqrt(sumSq)
        }
    }
}
