package com.sabid.xcustomization.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import com.sabid.xcustomization.actions.BackTapAction
import com.sabid.xcustomization.engine.DetectionMode
import com.sabid.xcustomization.engine.Sensitivity
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class BackTapSettingsRepositoryTest {

    @get:Rule
    val tmpFolder = TemporaryFolder()

    private val testDispatcher = UnconfinedTestDispatcher()
    private val testScope = TestScope(testDispatcher)

    private lateinit var dataStore: DataStore<Preferences>
    private lateinit var repository: BackTapSettingsRepository

    @Before
    fun setUp() {
        val file = tmpFolder.newFile("test_back_tap_settings.preferences_pb")
        dataStore = PreferenceDataStoreFactory.create(
            scope = testScope,
            produceFile = { file }
        )
        repository = BackTapSettingsRepository(dataStore)
    }

    @Test
    fun `test default settings`() = testScope.runTest {
        val settings = repository.settingsFlow.first()
        assertEquals(BackTapAction.SCREENSHOT, settings.doubleTapAction)
        assertEquals("", settings.doubleTapAppPackage)
        assertEquals(BackTapAction.NOTIFICATIONS, settings.tripleTapAction)
        assertEquals("", settings.tripleTapAppPackage)
        assertEquals(Sensitivity.MEDIUM, settings.sensitivity)
        assertEquals(DetectionMode.CLASSIC_BACK_TAP, settings.detectionMode)
        assertNull(settings.customThreshold)
        assertTrue(settings.hapticFeedbackEnabled)
        assertTrue(settings.gateScreenOff)
        assertTrue(settings.gateInCall)
        assertTrue(settings.autostartOnBoot)
        assertTrue(settings.serviceEnabled)
    }

    @Test
    fun `test updating double tap action`() = testScope.runTest {
        repository.setDoubleTapAction(BackTapAction.HOME)
        var settings = repository.settingsFlow.first()
        assertEquals(BackTapAction.HOME, settings.doubleTapAction)

        repository.setDoubleTapAction(BackTapAction.LAUNCH_APP, "com.example.app")
        settings = repository.settingsFlow.first()
        assertEquals(BackTapAction.LAUNCH_APP, settings.doubleTapAction)
        assertEquals("com.example.app", settings.doubleTapAppPackage)
    }

    @Test
    fun `test updating triple tap action`() = testScope.runTest {
        repository.setTripleTapAction(BackTapAction.FLASHLIGHT)
        val settings = repository.settingsFlow.first()
        assertEquals(BackTapAction.FLASHLIGHT, settings.tripleTapAction)
    }

    @Test
    fun `test updating sensitivity and custom threshold`() = testScope.runTest {
        repository.setSensitivity(Sensitivity.HIGH)
        var settings = repository.settingsFlow.first()
        assertEquals(Sensitivity.HIGH, settings.sensitivity)

        repository.setCustomThreshold(7.5f)
        settings = repository.settingsFlow.first()
        assertEquals(7.5f, settings.customThreshold!!, 0.001f)

        repository.setCustomThreshold(null)
        settings = repository.settingsFlow.first()
        assertNull(settings.customThreshold)
    }

    @Test
    fun `test updating gating options`() = testScope.runTest {
        repository.setGateScreenOff(false)
        repository.setGateInCall(false)
        val settings = repository.settingsFlow.first()
        assertFalse(settings.gateScreenOff)
        assertFalse(settings.gateInCall)
    }

    @Test
    fun `test updating autostartOnBoot`() = testScope.runTest {
        repository.setAutostartOnBoot(false)
        val settings = repository.settingsFlow.first()
        assertFalse(settings.autostartOnBoot)
    }

    @Test
    fun `test updating detectionMode`() = testScope.runTest {
        repository.setDetectionMode(DetectionMode.CUSTOM_GESTURES)
        val settings = repository.settingsFlow.first()
        assertEquals(DetectionMode.CUSTOM_GESTURES, settings.detectionMode)
    }

    @Test
    fun `test updateSettings atomically`() = testScope.runTest {
        val newSettings = BackTapSettings(
            doubleTapAction = BackTapAction.QUICK_SETTINGS,
            tripleTapAction = BackTapAction.LOCK_SCREEN,
            sensitivity = Sensitivity.LOW,
            customThreshold = 12.0f,
            hapticFeedbackEnabled = false,
            gateScreenOff = false,
            gateInCall = true,
            autostartOnBoot = false,
            serviceEnabled = false,
            detectionMode = DetectionMode.CUSTOM_GESTURES
        )
        repository.updateSettings(newSettings)

        val retrieved = repository.settingsFlow.first()
        assertEquals(BackTapAction.QUICK_SETTINGS, retrieved.doubleTapAction)
        assertEquals(BackTapAction.LOCK_SCREEN, retrieved.tripleTapAction)
        assertEquals(Sensitivity.LOW, retrieved.sensitivity)
        assertEquals(12.0f, retrieved.customThreshold!!, 0.001f)
        assertFalse(retrieved.hapticFeedbackEnabled)
        assertFalse(retrieved.gateScreenOff)
        assertTrue(retrieved.gateInCall)
        assertFalse(retrieved.autostartOnBoot)
        assertFalse(retrieved.serviceEnabled)
        assertEquals(DetectionMode.CUSTOM_GESTURES, retrieved.detectionMode)
    }
}
