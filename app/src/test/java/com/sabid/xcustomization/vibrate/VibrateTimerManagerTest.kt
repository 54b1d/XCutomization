package com.sabid.xcustomization.vibrate

import android.content.ContextWrapper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class VibrateTimerManagerTest {

    private lateinit var manager: VibrateTimerManager

    @Before
    fun setUp() {
        val dummyContext = object : ContextWrapper(null) {
            override fun getApplicationContext() = this
            override fun getSystemService(name: String): Any? = null
        }
        manager = VibrateTimerManager.getInstance(dummyContext)
        manager.stopTimer()
    }

    @Test
    fun `test initial timer state is inactive`() {
        val state = manager.timerState.value
        assertFalse(state.isActive)
        assertEquals(0L, state.remainingTimeMs)
    }

    @Test
    fun `test startTimer updates active state and total duration`() {
        manager.startTimer(20)
        val state = manager.timerState.value

        assertTrue(state.isActive)
        assertEquals(20, state.totalDurationMinutes)
    }

    @Test
    fun `test custom incrementMinutes adjusts remaining time by custom step`() {
        manager.setIncrementMinutes(10)
        manager.startTimer(30)

        val initialRemaining = manager.timerState.value.remainingTimeMs

        manager.addMinutes() // Uses configured step 10
        val addedRemaining = manager.timerState.value.remainingTimeMs
        assertEquals(10 * 60 * 1000L, addedRemaining - initialRemaining)

        manager.subtractMinutes() // Uses configured step 10
        val finalRemaining = manager.timerState.value.remainingTimeMs
        assertEquals(initialRemaining, finalRemaining)
    }

    @Test
    fun `test stopTimer resets active state`() {
        manager.startTimer(15)
        assertTrue(manager.timerState.value.isActive)

        manager.stopTimer()
        val state = manager.timerState.value
        assertFalse(state.isActive)
    }
}
