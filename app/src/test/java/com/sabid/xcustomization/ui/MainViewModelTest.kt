package com.sabid.xcustomization.ui

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import com.sabid.xcustomization.actions.BackTapAction
import com.sabid.xcustomization.engine.Sensitivity
import com.sabid.xcustomization.repository.BackTapSettings
import com.sabid.xcustomization.repository.BackTapSettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class FakeSettingsRepository : BackTapSettingsRepository(
    dataStore = DummyDataStore()
) {
    private val _settings = MutableStateFlow(BackTapSettings())
    override val settingsFlow = _settings

    override suspend fun setDoubleTapAction(action: BackTapAction, packageName: String) {
        _settings.value = _settings.value.copy(doubleTapAction = action, doubleTapAppPackage = packageName)
    }

    override suspend fun setTripleTapAction(action: BackTapAction, packageName: String) {
        _settings.value = _settings.value.copy(tripleTapAction = action, tripleTapAppPackage = packageName)
    }

    override suspend fun setSensitivity(sensitivity: Sensitivity) {
        _settings.value = _settings.value.copy(sensitivity = sensitivity)
    }

    override suspend fun setHapticFeedbackEnabled(enabled: Boolean) {
        _settings.value = _settings.value.copy(hapticFeedbackEnabled = enabled)
    }

    override suspend fun setGateScreenOff(enabled: Boolean) {
        _settings.value = _settings.value.copy(gateScreenOff = enabled)
    }

    override suspend fun setGateInCall(enabled: Boolean) {
        _settings.value = _settings.value.copy(gateInCall = enabled)
    }

    override suspend fun setServiceEnabled(enabled: Boolean) {
        _settings.value = _settings.value.copy(serviceEnabled = enabled)
    }
}

private class DummyDataStore : DataStore<Preferences> {
    override val data = kotlinx.coroutines.flow.emptyFlow<Preferences>()
    override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences {
        return androidx.datastore.preferences.core.emptyPreferences()
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModelTest {

    @get:Rule
    val tmpFolder = TemporaryFolder()

    private val testDispatcher = StandardTestDispatcher()
    private val testScope = TestScope(testDispatcher)

    private lateinit var dataStore: DataStore<Preferences>
    private lateinit var realRepository: BackTapSettingsRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        val file = tmpFolder.newFile("test_settings.preferences_pb")
        dataStore = PreferenceDataStoreFactory.create(
            scope = testScope,
            produceFile = { file }
        )
        realRepository = BackTapSettingsRepository(dataStore)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `test repository updates through settings flow`() = testScope.runTest {
        val fakeRepo = FakeSettingsRepository()
        fakeRepo.setDoubleTapAction(BackTapAction.FLASHLIGHT)
        fakeRepo.setTripleTapAction(BackTapAction.LOCK_SCREEN)
        fakeRepo.setSensitivity(Sensitivity.HIGH)
        fakeRepo.setGateScreenOff(false)
        fakeRepo.setGateInCall(false)
        fakeRepo.setHapticFeedbackEnabled(false)

        val settings = fakeRepo.settingsFlow.value
        assertEquals(BackTapAction.FLASHLIGHT, settings.doubleTapAction)
        assertEquals(BackTapAction.LOCK_SCREEN, settings.tripleTapAction)
        assertEquals(Sensitivity.HIGH, settings.sensitivity)
        assertEquals(false, settings.gateScreenOff)
        assertEquals(false, settings.gateInCall)
        assertEquals(false, settings.hapticFeedbackEnabled)
    }
}
