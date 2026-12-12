package com.sabid.xcustomization.gating

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.PowerManager
import android.telephony.TelephonyManager
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

open class GatingManager(private val context: Context) {

    private val _isGated = MutableStateFlow(false)
    val isGated: StateFlow<Boolean> = _isGated.asStateFlow()

    @Volatile
    var gateScreenOff: Boolean = true
        set(value) {
            field = value
            updateGatingState()
        }

    @Volatile
    var gateInCall: Boolean = true
        set(value) {
            field = value
            updateGatingState()
        }

    @Volatile
    var isScreenOff: Boolean = false
        private set

    @Volatile
    var isInCall: Boolean = false
        private set

    private var isRegistered = false

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent == null) return
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    Log.d(TAG, "Screen OFF broadcast received")
                    isScreenOff = true
                    updateGatingState()
                }
                Intent.ACTION_SCREEN_ON, Intent.ACTION_USER_PRESENT -> {
                    Log.d(TAG, "Screen ON / User Present broadcast received")
                    isScreenOff = false
                    updateGatingState()
                }
                TelephonyManager.ACTION_PHONE_STATE_CHANGED -> {
                    val stateStr = intent.getStringExtra(TelephonyManager.EXTRA_STATE)
                    Log.d(TAG, "Phone state changed broadcast: $stateStr")
                    isInCall = stateStr == TelephonyManager.EXTRA_STATE_OFFHOOK ||
                            stateStr == TelephonyManager.EXTRA_STATE_RINGING
                    updateGatingState()
                }
            }
        }
    }

    init {
        checkInitialState()
    }

    fun checkInitialState() {
        try {
            val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            if (powerManager != null) {
                isScreenOff = !powerManager.isInteractive
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Error checking power manager interactive state: ${t.message}")
        }

        try {
            val telephonyManager = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
            if (telephonyManager != null) {
                @Suppress("DEPRECATION")
                val callState = telephonyManager.callState
                isInCall = callState != TelephonyManager.CALL_STATE_IDLE
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Error checking telephony call state: ${t.message}")
        }

        updateGatingState()
    }

    fun register() {
        if (isRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(TelephonyManager.ACTION_PHONE_STATE_CHANGED)
        }
        try {
            context.registerReceiver(receiver, filter)
            isRegistered = true
            Log.d(TAG, "GatingManager receivers registered")
        } catch (e: Exception) {
            Log.e(TAG, "Error registering gating receiver: ${e.message}")
        }
    }

    fun unregister() {
        if (!isRegistered) return
        try {
            context.unregisterReceiver(receiver)
            isRegistered = false
            Log.d(TAG, "GatingManager receivers unregistered")
        } catch (e: Exception) {
            Log.e(TAG, "Error unregistering gating receiver: ${e.message}")
        }
    }

    fun setScreenOffState(screenOff: Boolean) {
        isScreenOff = screenOff
        updateGatingState()
    }

    fun setInCallState(inCall: Boolean) {
        isInCall = inCall
        updateGatingState()
    }

    private fun updateGatingState() {
        val gated = (gateScreenOff && isScreenOff) || (gateInCall && isInCall)
        Log.d(TAG, "Gating state updated: isGated=$gated (gateScreenOff=$gateScreenOff, isScreenOff=$isScreenOff, gateInCall=$gateInCall, isInCall=$isInCall)")
        _isGated.value = gated
    }

    companion object {
        private const val TAG = "GatingManager"
    }
}
