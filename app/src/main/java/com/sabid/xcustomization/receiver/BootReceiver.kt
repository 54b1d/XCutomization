package com.sabid.xcustomization.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.sabid.xcustomization.repository.BackTapSettingsRepository
import com.sabid.xcustomization.repository.backTapDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BootReceiver(
    private val repositoryProvider: ((Context) -> BackTapSettingsRepository)? = null
) : BroadcastReceiver() {

    override fun onReceive(context: Context?, intent: Intent?) {
        if (context == null || intent == null) return

        val action = intent.action
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == "android.intent.action.LOCKED_BOOT_COMPLETED" ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            Log.d(TAG, "Received boot/package intent: $action")
            val pendingResult = try { goAsync() } catch (_: Exception) { null }
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val repository = repositoryProvider?.invoke(context)
                        ?: BackTapSettingsRepository(context.backTapDataStore)
                    val settings = repository.settingsFlow.first()
                    Log.i(
                        TAG,
                        "Boot completed initialization. autostartOnBoot=${settings.autostartOnBoot}, serviceEnabled=${settings.serviceEnabled}"
                    )
                } catch (e: Exception) {
                    Log.e(TAG, "Error handling boot broadcast", e)
                } finally {
                    try {
                        pendingResult?.finish()
                    } catch (_: Exception) {
                        // Safe cleanup for test environments
                    }
                }
            }
        }
    }

    companion object {
        private const val TAG = "BootReceiver"
    }
}
