package com.sabid.xcustomization.actions

import android.content.ContextWrapper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ActionExecutorTest {

    @Test
    fun `test BackTapAction fromId mapping`() {
        assertEquals(BackTapAction.NONE, BackTapAction.fromId("none"))
        assertEquals(BackTapAction.SCREENSHOT, BackTapAction.fromId("screenshot"))
        assertEquals(BackTapAction.HOME, BackTapAction.fromId("home"))
        assertEquals(BackTapAction.RECENTS, BackTapAction.fromId("recents"))
        assertEquals(BackTapAction.NOTIFICATIONS, BackTapAction.fromId("notifications"))
        assertEquals(BackTapAction.QUICK_SETTINGS, BackTapAction.fromId("quick_settings"))
        assertEquals(BackTapAction.FLASHLIGHT, BackTapAction.fromId("flashlight"))
        assertEquals(BackTapAction.LOCK_SCREEN, BackTapAction.fromId("lock_screen"))
        assertEquals(BackTapAction.LAUNCH_APP, BackTapAction.fromId("launch_app"))
        assertEquals(BackTapAction.NONE, BackTapAction.fromId("unknown_action_id"))
    }

    @Test
    fun `test launchApp with blank package returns false`() {
        val dummyContext = object : ContextWrapper(null) {
            override fun getSystemService(name: String): Any? = null
        }
        val executor = ActionExecutor(dummyContext)
        assertFalse(executor.launchApp(dummyContext, null))
        assertFalse(executor.launchApp(dummyContext, ""))
        assertFalse(executor.launchApp(dummyContext, "   "))
    }

    @Test
    fun `test execute returns false for NONE action`() {
        val dummyContext = object : ContextWrapper(null) {
            override fun getSystemService(name: String): Any? = null
        }
        val executor = ActionExecutor(dummyContext)
        assertFalse(executor.execute(BackTapAction.NONE))
    }

    @Test
    fun `test torch callback updates isTorchOn state`() {
        val dummyContext = object : ContextWrapper(null) {
            override fun getSystemService(name: String): Any? = null
        }
        val executor = ActionExecutor(dummyContext)

        assertFalse(executor.isTorchOn)

        executor.torchCallback.onTorchModeChanged("0", true)
        assertTrue(executor.isTorchOn)

        executor.torchCallback.onTorchModeChanged("0", false)
        assertFalse(executor.isTorchOn)
    }

    @Test
    fun `test toggleFlashlight returns false when CameraManager is null`() {
        val dummyContext = object : ContextWrapper(null) {
            override fun getSystemService(name: String): Any? = null
        }
        val executor = ActionExecutor(dummyContext)
        assertFalse(executor.toggleFlashlight(dummyContext))
    }

    @Test
    fun `test execute FLASHLIGHT action delegates to toggleFlashlight`() {
        val dummyContext = object : ContextWrapper(null) {
            override fun getSystemService(name: String): Any? = null
        }
        val executor = ActionExecutor(dummyContext)
        assertFalse(executor.execute(BackTapAction.FLASHLIGHT))
    }
}
