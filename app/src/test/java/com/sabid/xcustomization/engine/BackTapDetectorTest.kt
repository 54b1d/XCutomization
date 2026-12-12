package com.sabid.xcustomization.engine

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BackTapDetectorTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private val testScope = TestScope(testDispatcher)
    private var currentTime = 1000L
    private lateinit var detector: BackTapDetector

    @Before
    fun setUp() {
        currentTime = 1000L
        detector = BackTapDetector(
            scope = testScope,
            timeProvider = { currentTime }
        )
    }

    @Test
    fun `test Sensitivity threshold values`() {
        assertEquals(4.5f, Sensitivity.LOW.threshold, 0.001f)
        assertEquals(3.0f, Sensitivity.MEDIUM.threshold, 0.001f)
        assertEquals(2.0f, Sensitivity.HIGH.threshold, 0.001f)

        detector.sensitivity = Sensitivity.HIGH
        assertEquals(2.0f, detector.currentThreshold, 0.001f)

        detector.customThreshold = 3.5f
        assertEquals(3.5f, detector.currentThreshold, 0.001f)
    }

    @Test
    fun `test Moderate Z taps with normal sensitivity trigger correctly`() = testScope.runTest {
        val events = mutableListOf<BackTapEvent>()
        val job = launch {
            detector.events.collect { events.add(it) }
        }

        detector.sensitivity = Sensitivity.MEDIUM // 3.0 m/s²
        // Moderate Z tap: lz = 3.2m/s², holding tilt lx=1.0m/s², ly=1.0m/s²
        currentTime = 1000L
        detector.processAccelData(1.0f, 1.0f, 3.2f)

        currentTime = 1200L
        detector.processAccelData(1.0f, 1.0f, 3.2f)

        advanceTimeBy(500L)

        assertEquals(1, events.size)
        val event = events[0] as BackTapEvent.TapDetected
        assertEquals(TapType.DOUBLE_TAP, event.type)

        job.cancel()
    }

    @Test
    fun `test Live tap force emissions`() = testScope.runTest {
        detector.sensitivity = Sensitivity.MEDIUM // threshold = 3.0f

        currentTime = 1000L
        detector.processAccelData(0f, 0f, 4.5f) // magnitude 4.5, 4.5 / 3.0 = 1.5f

        assertEquals(1.5f, detector.currentTapForce.value, 0.01f)
    }

    @Test
    fun `test lastDetectedTapEvent updates on tap detection`() = testScope.runTest {
        currentTime = 1000L
        detector.processAccelData(0f, 0f, 5.0f)

        currentTime = 1200L
        detector.processAccelData(0f, 0f, 5.0f)

        advanceTimeBy(500L)

        val lastEvent = detector.lastDetectedTapEvent.value
        assertTrue("lastDetectedTapEvent should be updated", lastEvent != null)
        assertEquals(TapType.DOUBLE_TAP, lastEvent?.type)
    }

    @Test
    fun `test Double Tap Detection`() = testScope.runTest {
        val events = mutableListOf<BackTapEvent>()
        val job = launch {
            detector.events.collect { events.add(it) }
        }

        // Tap 1 at 1000ms
        currentTime = 1000L
        detector.processAccelData(0f, 0f, 5.0f) // exceeds MEDIUM threshold 3.0f

        // Tap 2 at 1200ms (200ms gap, within accumulation window)
        currentTime = 1200L
        detector.processAccelData(0f, 0f, 5.0f)

        // Advance time to allow double tap timeout to elapse without 3rd tap
        advanceTimeBy(500L)

        assertEquals(1, events.size)
        val event = events[0] as BackTapEvent.TapDetected
        assertEquals(TapType.DOUBLE_TAP, event.type)

        job.cancel()
    }

    @Test
    fun `test Triple Tap Detection`() = testScope.runTest {
        val events = mutableListOf<BackTapEvent>()
        val job = launch {
            detector.events.collect { events.add(it) }
        }

        // Tap 1 at 1000ms
        currentTime = 1000L
        detector.processAccelData(0f, 0f, 5.0f)

        // Tap 2 at 1180ms
        currentTime = 1180L
        detector.processAccelData(0f, 0f, 5.0f)

        // Tap 3 at 1350ms
        currentTime = 1350L
        detector.processAccelData(0f, 0f, 5.0f)

        assertEquals(1, events.size)
        val event = events[0] as BackTapEvent.TapDetected
        assertEquals(TapType.TRIPLE_TAP, event.type)

        job.cancel()
    }

    @Test
    fun `test Shortened 120ms debounce window allows rapid tap at 180ms`() = testScope.runTest {
        val events = mutableListOf<BackTapEvent>()
        val job = launch {
            detector.events.collect { events.add(it) }
        }

        // Tap 1 at 1000ms
        currentTime = 1000L
        detector.processAccelData(0f, 0f, 5.0f)
        assertEquals(1, detector.tapCount.value)

        // Rapid Tap 2 at 1180ms (180ms gap >= 120ms debounce window)
        currentTime = 1180L
        detector.processAccelData(0f, 0f, 5.0f)
        assertEquals(2, detector.tapCount.value)

        advanceTimeBy(500L)
        assertEquals(1, events.size)
        assertEquals(TapType.DOUBLE_TAP, (events[0] as BackTapEvent.TapDetected).type)
        assertEquals(0, detector.tapCount.value)

        job.cancel()
    }

    @Test
    fun `test Real-time tapCount emissions for Double Tap and Triple Tap`() = testScope.runTest {
        val tapCounts = mutableListOf<Int>()
        val countJob = launch {
            detector.tapCount.collect { tapCounts.add(it) }
        }

        // Initial count is 0
        assertEquals(0, detector.tapCount.value)

        // Tap 1 at 1000ms
        currentTime = 1000L
        detector.onPeakDetected(currentTime)
        assertEquals(1, detector.tapCount.value)

        // Tap 2 at 1180ms
        currentTime = 1180L
        detector.onPeakDetected(currentTime)
        assertEquals(2, detector.tapCount.value)

        // Tap 3 at 1350ms -> triggers triple tap and resets count to 0
        currentTime = 1350L
        detector.onPeakDetected(currentTime)
        assertEquals(0, detector.tapCount.value)

        countJob.cancel()
    }

    @Test
    fun `test Debounce suppresses tap peaks too close together`() = testScope.runTest {
        val events = mutableListOf<BackTapEvent>()
        val job = launch {
            detector.events.collect { events.add(it) }
        }

        // Tap 1 at 1000ms
        currentTime = 1000L
        detector.processAccelData(0f, 0f, 5.0f)

        // Tap 2 attempted at 1050ms (only 50ms gap, below minTapIntervalMs 120ms)
        currentTime = 1050L
        detector.processAccelData(0f, 0f, 5.0f)

        advanceTimeBy(500L)

        // Should not detect double tap because 2nd tap was debounced
        assertEquals(0, events.size)

        job.cancel()
    }

    @Test
    fun `test Below threshold peaks are ignored`() = testScope.runTest {
        val events = mutableListOf<BackTapEvent>()
        val job = launch {
            detector.events.collect { events.add(it) }
        }

        currentTime = 1000L
        detector.processAccelData(0f, 0f, 1.5f) // Below default 3.0 threshold
        advanceTimeBy(500L)

        assertEquals(0, events.size)

        job.cancel()
    }

    @Test
    fun `test Continuous shaking with high X and Y acceleration emits no tap events`() = testScope.runTest {
        val events = mutableListOf<BackTapEvent>()
        val job = launch {
            detector.events.collect { events.add(it) }
        }

        // Continuous multi-axis shaking with dominant X and Y acceleration over 500ms
        for (time in 1000L..1500L step 10L) {
            currentTime = time
            detector.processAccelData(12.0f, 10.0f, 2.0f)
        }

        advanceTimeBy(1000L)

        assertTrue("Shaking with high X/Y motion must not emit tap events", events.isEmpty())

        job.cancel()
    }

    @Test
    fun `test High gyroscope rotation velocity suppresses tap events and triggers lockout`() = testScope.runTest {
        val events = mutableListOf<BackTapEvent>()
        val job = launch {
            detector.events.collect { events.add(it) }
        }

        currentTime = 1000L
        // High gyro rotation (7.0 rad/s > 5.8 rad/s threshold)
        detector.gyroMagnitude = 7.0f
        detector.processAccelData(0f, 0f, 12.0f)

        advanceTimeBy(500L)

        assertTrue("High rotational velocity must suppress tap detection", events.isEmpty())

        job.cancel()
    }

    @Test
    fun `test Sustained acceleration impulse width over 90ms triggers shake lockout`() = testScope.runTest {
        val events = mutableListOf<BackTapEvent>()
        val job = launch {
            detector.events.collect { events.add(it) }
        }

        // Continuous Z acceleration elevated for > 90ms (1000ms to 1120ms at 10ms intervals)
        for (time in 1000L..1120L step 10L) {
            currentTime = time
            detector.processAccelData(0f, 0f, 10.0f)
        }

        advanceTimeBy(600L)

        assertTrue("Continuous acceleration elevated over 90ms must be rejected as shaking", events.isEmpty())

        job.cancel()
    }

    @Test
    fun `test Shake lockout window blocks subsequent taps during cooldown`() = testScope.runTest {
        val events = mutableListOf<BackTapEvent>()
        val job = launch {
            detector.events.collect { events.add(it) }
        }

        // Trigger shake lockout at t=1000ms via high multi-axis acceleration
        currentTime = 1000L
        detector.processAccelData(15.0f, 12.0f, 2.0f)

        // Attempt sharp Z taps at t=1100ms and t=1200ms (within 300ms lockout window)
        currentTime = 1100L
        detector.processAccelData(0f, 0f, 12.0f)

        currentTime = 1200L
        detector.processAccelData(0f, 0f, 12.0f)

        advanceTimeBy(300L)
        assertTrue("Taps during shake lockout window must be ignored", events.isEmpty())

        // After lockout expires (t > 1300ms), valid sharp Z double tap should succeed
        currentTime = 1400L
        detector.processAccelData(0f, 0f, 12.0f)

        currentTime = 1600L
        detector.processAccelData(0f, 0f, 12.0f)

        advanceTimeBy(500L)

        assertEquals(1, events.size)
        assertEquals(TapType.DOUBLE_TAP, (events[0] as BackTapEvent.TapDetected).type)

        job.cancel()
    }

    @Test
    fun `test Z axis dominance check rejects non Z dominant peaks`() = testScope.runTest {
        val events = mutableListOf<BackTapEvent>()
        val job = launch {
            detector.events.collect { events.add(it) }
        }

        // lx=10.0, ly=10.0, lz=5.0
        // xyMag = 14.14, 0.75 * 14.14 = 10.6, zMag (5.0) < 10.6
        currentTime = 1000L
        detector.processAccelData(10.0f, 10.0f, 5.0f)

        currentTime = 1200L
        detector.processAccelData(10.0f, 10.0f, 5.0f)

        advanceTimeBy(500L)

        assertTrue("Peaks without Z-axis dominance must be rejected", events.isEmpty())

        job.cancel()
    }

    @Test
    fun `test Gravity alpha configuration`() {
        assertEquals(0.8f, detector.gravityAlpha, 0.001f)
    }

    @Test
    fun `test Multiple back-to-back tap sequences trigger reliably after first sequence`() = testScope.runTest {
        val events = mutableListOf<BackTapEvent>()
        val job = launch {
            detector.events.collect { events.add(it) }
        }

        // --- Sequence 1: Double Tap ---
        currentTime = 1000L
        detector.processAccelData(0f, 0f, 5.0f)
        currentTime = 1200L
        detector.processAccelData(0f, 0f, 5.0f)
        advanceTimeBy(500L)

        assertEquals(1, events.size)
        assertEquals(TapType.DOUBLE_TAP, (events[0] as BackTapEvent.TapDetected).type)

        // --- Sequence 2: Double Tap ---
        currentTime = 2000L
        detector.processAccelData(0f, 0f, 5.0f)
        currentTime = 2200L
        detector.processAccelData(0f, 0f, 5.0f)
        advanceTimeBy(500L)

        assertEquals(2, events.size)
        assertEquals(TapType.DOUBLE_TAP, (events[1] as BackTapEvent.TapDetected).type)

        // --- Sequence 3: Triple Tap ---
        currentTime = 3000L
        detector.processAccelData(0f, 0f, 5.0f)
        currentTime = 3180L
        detector.processAccelData(0f, 0f, 5.0f)
        currentTime = 3350L
        detector.processAccelData(0f, 0f, 5.0f)
        advanceTimeBy(500L)

        assertEquals(3, events.size)
        assertEquals(TapType.TRIPLE_TAP, (events[2] as BackTapEvent.TapDetected).type)

        // --- Sequence 4: Double Tap ---
        currentTime = 4500L
        detector.processAccelData(0f, 0f, 5.0f)
        currentTime = 4700L
        detector.processAccelData(0f, 0f, 5.0f)
        advanceTimeBy(500L)

        assertEquals(4, events.size)
        assertEquals(TapType.DOUBLE_TAP, (events[3] as BackTapEvent.TapDetected).type)

        job.cancel()
    }

    @Test
    fun `test Low ambient sensor noise during lockout does not extend lockout indefinitely`() = testScope.runTest {
        val events = mutableListOf<BackTapEvent>()
        val job = launch {
            detector.events.collect { events.add(it) }
        }

        // Trigger lockout at t=1000ms
        currentTime = 1000L
        detector.gyroMagnitude = 7.0f
        detector.processAccelData(0f, 0f, 5.0f)
        detector.gyroMagnitude = 0.0f

        // Ambient micro noise during lockout period (1000ms to 1500ms)
        for (time in 1000L..1500L step 10L) {
            currentTime = time
            detector.processAccelData(0.01f, 0.01f, 0.0f)
        }

        // Valid double tap after lockout window (1600ms & 1800ms)
        currentTime = 1600L
        detector.processAccelData(0f, 0f, 5.0f)
        currentTime = 1800L
        detector.processAccelData(0f, 0f, 5.0f)
        advanceTimeBy(500L)

        assertEquals(1, events.size)
        assertEquals(TapType.DOUBLE_TAP, (events[0] as BackTapEvent.TapDetected).type)

        job.cancel()
    }
}
