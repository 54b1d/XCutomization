package com.sabid.xcustomization.gesture

import com.sabid.xcustomization.actions.BackTapAction
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import kotlin.math.sin

@OptIn(ExperimentalCoroutinesApi::class)
class CustomGestureEngineTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private val testScope = TestScope(testDispatcher)
    private var currentTime = 1000L
    private lateinit var engine: CustomGestureEngine

    @Before
    fun setUp() {
        currentTime = 1000L
        engine = CustomGestureEngine(timeProvider = { currentTime })
    }

    private fun feedWristFlick(
        targetEngine: CustomGestureEngine,
        startTimeMs: Long,
        amplitude: Float = 6.0f,
        durationSteps: Int = 20
    ): Long {
        var t = startTimeMs
        // Calm pre-roll
        for (i in 0 until 4) {
            currentTime = t
            targetEngine.processImuSample(0.05f, 0.05f, 0.05f, 0f, 0f, 0f, t)
            t += 15L
        }
        // Distinctive gyro + X/Z impulse
        for (i in 0 until durationSteps) {
            val phase = (i.toFloat() / durationSteps) * Math.PI.toFloat()
            val env = sin(phase.toDouble()).toFloat()
            currentTime = t
            targetEngine.processImuSample(
                ax = amplitude * env,
                ay = 0.8f * env,
                az = 2.2f * env,
                gx = 0.5f * env,
                gy = 3.5f * env,
                gz = -1.2f * env,
                timestampMs = t
            )
            t += 15L
        }
        // Trailing silence > silenceTailMs (200ms)
        for (i in 0 until 16) {
            currentTime = t
            targetEngine.processImuSample(0.02f, 0.02f, 0.02f, 0f, 0f, 0f, t)
            t += 20L
        }
        return t
    }

    private fun feedVerticalShake(
        targetEngine: CustomGestureEngine,
        startTimeMs: Long
    ): Long {
        var t = startTimeMs
        for (i in 0 until 24) {
            val dir = if (i % 2 == 0) 1f else -1f
            currentTime = t
            targetEngine.processImuSample(
                ax = 0.3f * dir,
                ay = 7.5f * dir,
                az = 0.4f * dir,
                gx = 0.1f,
                gy = 0.1f,
                gz = 0.1f,
                timestampMs = t
            )
            t += 15L
        }
        for (i in 0 until 16) {
            currentTime = t
            targetEngine.processImuSample(0f, 0f, 0f, 0f, 0f, 0f, t)
            t += 20L
        }
        return t
    }

    @Test
    fun `test GestureWindow frame encode and decode roundtrip`() {
        val frames = FloatArray(GestureWindow.TOTAL_FLOATS) { idx -> (idx % 12) * 0.25f - 1.0f }
        val window = GestureWindow(
            durationMs = 260L,
            frames = frames,
            peakAccel = 6.5f,
            peakGyro = 3.2f,
            energyScore = 10.3f
        )

        val encoded = window.encodeFrames()
        val decoded = GestureWindow.decodeFrames(encoded)

        assertEquals(GestureWindow.TOTAL_FLOATS, decoded.size)
        for (i in frames.indices) {
            assertEquals(frames[i], decoded[i], 0.001f)
        }
    }

    @Test
    fun `test Recording mode captures window and passive mode matches it`() = testScope.runTest {
        val recorded = mutableListOf<GestureWindow>()
        val recJob = launch {
            engine.recordedWindows.collect { recorded.add(it) }
        }

        engine.startRecordingMode()
        var nextTime = feedWristFlick(engine, 1000L, amplitude = 6.0f)
        assertEquals(1, recorded.size)

        nextTime = feedWristFlick(engine, nextTime + 200L, amplitude = 6.2f)
        assertEquals(2, recorded.size)

        engine.stopRecordingMode()
        recJob.cancel()

        val customGesture = CustomGesture(
            id = "flick-1",
            name = "Wrist Flick",
            action = BackTapAction.FLASHLIGHT,
            enabled = true,
            strictness = 1.0f,
            samples = recorded.mapIndexed { idx, w ->
                GestureSampleRecord(id = idx.toLong() + 1, gestureId = "flick-1", window = w)
            }
        )
        engine.registeredGestures = listOf(customGesture)

        val matches = mutableListOf<CustomGestureMatch>()
        val matchJob = launch {
            engine.matches.collect { matches.add(it) }
        }

        // Perform similar flick
        nextTime = feedWristFlick(engine, nextTime + 600L, amplitude = 5.9f)
        assertEquals(1, matches.size)
        assertEquals("flick-1", matches[0].gesture.id)
        assertEquals(BackTapAction.FLASHLIGHT, matches[0].gesture.action)

        // Perform completely different vertical shake -> should not match
        feedVerticalShake(engine, nextTime + 600L)
        assertEquals(1, matches.size)

        matchJob.cancel()
    }

    @Test
    fun `test Tagged false flag suppresses matching similar accidental motion`() = testScope.runTest {
        val recorded = mutableListOf<GestureWindow>()
        val recJob = launch {
            engine.recordedWindows.collect { recorded.add(it) }
        }

        engine.startRecordingMode()
        var nextTime = feedWristFlick(engine, 1000L, amplitude = 6.0f)
        engine.stopRecordingMode()
        recJob.cancel()

        assertEquals(1, recorded.size)
        val templateWindow = recorded[0]

        val customGesture = CustomGesture(
            id = "flick-1",
            name = "Wrist Flick",
            action = BackTapAction.SCREENSHOT,
            enabled = true,
            strictness = 1.0f,
            samples = listOf(GestureSampleRecord(1L, "flick-1", templateWindow))
        )
        engine.registeredGestures = listOf(customGesture)

        // Before tagging false flag: candidate matches
        val beforeMatch = engine.evaluateWindow(templateWindow, nextTime + 500L)
        assertNotNull(beforeMatch)

        // User tags that accidental motion as a false flag
        engine.falseFlags = listOf(
            FalseFlagRecord(
                id = 1L,
                gestureId = "flick-1",
                gestureName = "Wrist Flick",
                action = BackTapAction.SCREENSHOT,
                window = templateWindow
            )
        )

        // After tagging false flag: identical accidental motion is suppressed
        val afterMatch = engine.evaluateWindow(templateWindow, nextTime + 1000L)
        assertNull(afterMatch)
        assertTrue(engine.lastRejectionReason.value?.contains("false-flag") == true)
    }
}
