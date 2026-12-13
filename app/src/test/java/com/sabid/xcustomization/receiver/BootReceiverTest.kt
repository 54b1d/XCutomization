package com.sabid.xcustomization.receiver

import android.content.ContextWrapper
import android.content.Intent
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import com.sabid.xcustomization.repository.BackTapSettings
import com.sabid.xcustomization.repository.BackTapSettingsRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

@OptIn(ExperimentalCoroutinesApi::class)
class BootReceiverTest {

    private class DummyDataStore : DataStore<Preferences> {
        override val data = emptyFlow<Preferences>()
        override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences {
            return androidx.datastore.preferences.core.emptyPreferences()
        }
    }

    @Test
    fun `test handleIntent handles BOOT_COMPLETED intent action`() = runTest {
        val called = AtomicBoolean(false)
        val repository = object : BackTapSettingsRepository(DummyDataStore()) {
            override val settingsFlow = MutableStateFlow(BackTapSettings(autostartOnBoot = true, serviceEnabled = true))
        }

        val receiver = BootReceiver(
            scope = this,
            repositoryProvider = {
                called.set(true)
                repository
            }
        )

        val dummyContext = object : ContextWrapper(null) {}
        receiver.handleIntent(dummyContext, Intent.ACTION_BOOT_COMPLETED)
        testScheduler.advanceUntilIdle()

        assertTrue(called.get())
    }

    @Test
    fun `test handleIntent handles LOCKED_BOOT_COMPLETED and MY_PACKAGE_REPLACED intents`() = runTest {
        val count = AtomicInteger(0)
        val repository = object : BackTapSettingsRepository(DummyDataStore()) {
            override val settingsFlow = MutableStateFlow(BackTapSettings())
        }

        val receiver = BootReceiver(
            scope = this,
            repositoryProvider = {
                count.incrementAndGet()
                repository
            }
        )

        val dummyContext = object : ContextWrapper(null) {}

        receiver.handleIntent(dummyContext, "android.intent.action.LOCKED_BOOT_COMPLETED")
        testScheduler.advanceUntilIdle()

        receiver.handleIntent(dummyContext, Intent.ACTION_MY_PACKAGE_REPLACED)
        testScheduler.advanceUntilIdle()

        assertEquals(2, count.get())
    }

    @Test
    fun `test handleIntent ignores unknown action`() = runTest {
        val called = AtomicBoolean(false)
        val receiver = BootReceiver(
            scope = this,
            repositoryProvider = {
                called.set(true)
                object : BackTapSettingsRepository(DummyDataStore()) {}
            }
        )

        val dummyContext = object : ContextWrapper(null) {}
        receiver.handleIntent(dummyContext, Intent.ACTION_AIRPLANE_MODE_CHANGED)
        testScheduler.advanceUntilIdle()

        assertFalse(called.get())
    }
}
