package com.sabid.xcustomization.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
        assertTrue(settings.hapticFeedbackEnabled)
        assertTrue(settings.gateScreenOff)
        assertTrue(settings.gateInCall)
        assertTrue(settings.autostartOnBoot)
        assertTrue(settings.serviceEnabled)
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
    fun `test updateSettings atomically`() = testScope.runTest {
        val newSettings = BackTapSettings(
            hapticFeedbackEnabled = false,
            gateScreenOff = false,
            gateInCall = true,
            autostartOnBoot = false,
            serviceEnabled = false
        )
        repository.updateSettings(newSettings)

        val retrieved = repository.settingsFlow.first()
        assertFalse(retrieved.hapticFeedbackEnabled)
        assertFalse(retrieved.gateScreenOff)
        assertTrue(retrieved.gateInCall)
        assertFalse(retrieved.autostartOnBoot)
        assertFalse(retrieved.serviceEnabled)
    }
}
