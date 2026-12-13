package com.sabid.xcustomization.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

val Context.backTapDataStore: DataStore<Preferences> by preferencesDataStore(name = "back_tap_settings")

data class BackTapSettings(
    val hapticFeedbackEnabled: Boolean = true,
    val gateScreenOff: Boolean = true,
    val gateInCall: Boolean = true,
    val autostartOnBoot: Boolean = true,
    val serviceEnabled: Boolean = true,
    val vibrateDefaultDurationMinutes: Int = 30,
    val vibrateIncrementMinutes: Int = 5
)

object BackTapPreferenceKeys {
    val HAPTIC_FEEDBACK_ENABLED = booleanPreferencesKey("haptic_feedback_enabled")
    val GATE_SCREEN_OFF = booleanPreferencesKey("gate_screen_off")
    val GATE_IN_CALL = booleanPreferencesKey("gate_in_call")
    val AUTOSTART_ON_BOOT = booleanPreferencesKey("autostart_on_boot")
    val SERVICE_ENABLED = booleanPreferencesKey("service_enabled")
    val VIBRATE_DEFAULT_DURATION_MINUTES = intPreferencesKey("vibrate_default_duration_minutes")
    val VIBRATE_INCREMENT_MINUTES = intPreferencesKey("vibrate_increment_minutes")
}

open class BackTapSettingsRepository(private val dataStore: DataStore<Preferences>) {

    open val settingsFlow: Flow<BackTapSettings> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            BackTapSettings(
                hapticFeedbackEnabled = prefs[BackTapPreferenceKeys.HAPTIC_FEEDBACK_ENABLED] ?: true,
                gateScreenOff = prefs[BackTapPreferenceKeys.GATE_SCREEN_OFF] ?: true,
                gateInCall = prefs[BackTapPreferenceKeys.GATE_IN_CALL] ?: true,
                autostartOnBoot = prefs[BackTapPreferenceKeys.AUTOSTART_ON_BOOT] ?: true,
                serviceEnabled = prefs[BackTapPreferenceKeys.SERVICE_ENABLED] ?: true,
                vibrateDefaultDurationMinutes = prefs[BackTapPreferenceKeys.VIBRATE_DEFAULT_DURATION_MINUTES] ?: 30,
                vibrateIncrementMinutes = prefs[BackTapPreferenceKeys.VIBRATE_INCREMENT_MINUTES] ?: 5
            )
        }

    open suspend fun setHapticFeedbackEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[BackTapPreferenceKeys.HAPTIC_FEEDBACK_ENABLED] = enabled
        }
    }

    open suspend fun setGateScreenOff(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[BackTapPreferenceKeys.GATE_SCREEN_OFF] = enabled
        }
    }

    open suspend fun setGateInCall(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[BackTapPreferenceKeys.GATE_IN_CALL] = enabled
        }
    }

    open suspend fun setAutostartOnBoot(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[BackTapPreferenceKeys.AUTOSTART_ON_BOOT] = enabled
        }
    }

    open suspend fun setServiceEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[BackTapPreferenceKeys.SERVICE_ENABLED] = enabled
        }
    }

    open suspend fun setVibrateDefaultDurationMinutes(minutes: Int) {
        dataStore.edit { prefs ->
            prefs[BackTapPreferenceKeys.VIBRATE_DEFAULT_DURATION_MINUTES] = minutes.coerceIn(1, 480)
        }
    }

    open suspend fun setVibrateIncrementMinutes(minutes: Int) {
        dataStore.edit { prefs ->
            prefs[BackTapPreferenceKeys.VIBRATE_INCREMENT_MINUTES] = minutes.coerceIn(1, 60)
        }
    }

    open suspend fun updateSettings(settings: BackTapSettings) {
        dataStore.edit { prefs ->
            prefs[BackTapPreferenceKeys.HAPTIC_FEEDBACK_ENABLED] = settings.hapticFeedbackEnabled
            prefs[BackTapPreferenceKeys.GATE_SCREEN_OFF] = settings.gateScreenOff
            prefs[BackTapPreferenceKeys.GATE_IN_CALL] = settings.gateInCall
            prefs[BackTapPreferenceKeys.AUTOSTART_ON_BOOT] = settings.autostartOnBoot
            prefs[BackTapPreferenceKeys.SERVICE_ENABLED] = settings.serviceEnabled
            prefs[BackTapPreferenceKeys.VIBRATE_DEFAULT_DURATION_MINUTES] = settings.vibrateDefaultDurationMinutes.coerceIn(1, 480)
            prefs[BackTapPreferenceKeys.VIBRATE_INCREMENT_MINUTES] = settings.vibrateIncrementMinutes.coerceIn(1, 60)
        }
    }
}
