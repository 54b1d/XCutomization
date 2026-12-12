package com.sabid.xcustomization.gating

import android.content.ContextWrapper
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class GatingManagerTest {

    private lateinit var gatingManager: GatingManager

    @Before
    fun setUp() {
        val dummyContext = object : ContextWrapper(null) {}
        gatingManager = GatingManager(dummyContext)
        gatingManager.setScreenOffState(false)
        gatingManager.setInCallState(false)
    }

    @Test
    fun `test initial state is not gated`() {
        assertFalse(gatingManager.isGated.value)
    }

    @Test
    fun `test screen off gating`() {
        gatingManager.gateScreenOff = true
        gatingManager.setScreenOffState(true)
        assertTrue(gatingManager.isGated.value)

        gatingManager.setScreenOffState(false)
        assertFalse(gatingManager.isGated.value)

        gatingManager.gateScreenOff = false
        gatingManager.setScreenOffState(true)
        assertFalse(gatingManager.isGated.value)
    }

    @Test
    fun `test in call gating`() {
        gatingManager.gateInCall = true
        gatingManager.setInCallState(true)
        assertTrue(gatingManager.isGated.value)

        gatingManager.setInCallState(false)
        assertFalse(gatingManager.isGated.value)

        gatingManager.gateInCall = false
        gatingManager.setInCallState(true)
        assertFalse(gatingManager.isGated.value)
    }

    @Test
    fun `test combined screen off and in call gating`() {
        gatingManager.gateScreenOff = true
        gatingManager.gateInCall = true

        gatingManager.setScreenOffState(true)
        gatingManager.setInCallState(true)
        assertTrue(gatingManager.isGated.value)

        gatingManager.setScreenOffState(false)
        assertTrue(gatingManager.isGated.value)

        gatingManager.setInCallState(false)
        assertFalse(gatingManager.isGated.value)
    }
}
