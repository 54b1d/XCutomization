package com.sabid.xcustomization.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.sabid.xcustomization.actions.BackTapAction
import com.sabid.xcustomization.engine.DetectionMode
import com.sabid.xcustomization.engine.Sensitivity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

val Context.backTapDataStore: DataStore<Preferences> by preferencesDataStore(name = "back_tap_settings")

data class BackTapSettings(
    val doubleTapAction: BackTapAction = BackTapAction.SCREENSHOT,
    val doubleTapAppPackage: String = "",
    val tripleTapAction: BackTapAction = BackTapAction.NOTIFICATIONS,
    val tripleTapAppPackage: String = "",
    val sensitivity: Sensitivity = Sensitivity.MEDIUM,
    val customThreshold: Float? = null,
    val hapticFeedbackEnabled: Boolean = true,
    val gateScreenOff: Boolean = true,
    val gateInCall: Boolean = true,
    val autostartOnBoot: Boolean = true,
    val serviceEnabled: Boolean = true,
    val detectionMode: DetectionMode = DetectionMode.CLASSIC_BACK_TAP
)

object BackTapPreferenceKeys {
    val DOUBLE_TAP_ACTION = stringPreferencesKey("double_tap_action")
    val DOUBLE_TAP_APP_PACKAGE = stringPreferencesKey("double_tap_app_package")
    val TRIPLE_TAP_ACTION = stringPreferencesKey("triple_tap_action")
    val TRIPLE_TAP_APP_PACKAGE = stringPreferencesKey("triple_tap_app_package")
    val SENSITIVITY = stringPreferencesKey("sensitivity")
    val CUSTOM_THRESHOLD = floatPreferencesKey("custom_threshold")
    val HAPTIC_FEEDBACK_ENABLED = booleanPreferencesKey("haptic_feedback_enabled")
    val GATE_SCREEN_OFF = booleanPreferencesKey("gate_screen_off")
    val GATE_IN_CALL = booleanPreferencesKey("gate_in_call")
    val AUTOSTART_ON_BOOT = booleanPreferencesKey("autostart_on_boot")
    val SERVICE_ENABLED = booleanPreferencesKey("service_enabled")
    val DETECTION_MODE = stringPreferencesKey("detection_mode")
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
            val doubleActionId = prefs[BackTapPreferenceKeys.DOUBLE_TAP_ACTION] ?: BackTapAction.SCREENSHOT.id
            val tripleActionId = prefs[BackTapPreferenceKeys.TRIPLE_TAP_ACTION] ?: BackTapAction.NOTIFICATIONS.id
            val sensStr = prefs[BackTapPreferenceKeys.SENSITIVITY] ?: Sensitivity.MEDIUM.name
            val customThresh = prefs[BackTapPreferenceKeys.CUSTOM_THRESHOLD]?.takeIf { it > 0f }
            val modeStr = prefs[BackTapPreferenceKeys.DETECTION_MODE] ?: DetectionMode.CLASSIC_BACK_TAP.name

            BackTapSettings(
                doubleTapAction = BackTapAction.fromId(doubleActionId),
                doubleTapAppPackage = prefs[BackTapPreferenceKeys.DOUBLE_TAP_APP_PACKAGE] ?: "",
                tripleTapAction = BackTapAction.fromId(tripleActionId),
                tripleTapAppPackage = prefs[BackTapPreferenceKeys.TRIPLE_TAP_APP_PACKAGE] ?: "",
                sensitivity = try { Sensitivity.valueOf(sensStr) } catch (_: Exception) { Sensitivity.MEDIUM },
                customThreshold = customThresh,
                hapticFeedbackEnabled = prefs[BackTapPreferenceKeys.HAPTIC_FEEDBACK_ENABLED] ?: true,
                gateScreenOff = prefs[BackTapPreferenceKeys.GATE_SCREEN_OFF] ?: true,
                gateInCall = prefs[BackTapPreferenceKeys.GATE_IN_CALL] ?: true,
                autostartOnBoot = prefs[BackTapPreferenceKeys.AUTOSTART_ON_BOOT] ?: true,
                serviceEnabled = prefs[BackTapPreferenceKeys.SERVICE_ENABLED] ?: true,
                detectionMode = try { DetectionMode.valueOf(modeStr) } catch (_: Exception) { DetectionMode.CLASSIC_BACK_TAP }
            )
        }

    open suspend fun setDoubleTapAction(action: BackTapAction, packageName: String = "") {
        dataStore.edit { prefs ->
            prefs[BackTapPreferenceKeys.DOUBLE_TAP_ACTION] = action.id
            prefs[BackTapPreferenceKeys.DOUBLE_TAP_APP_PACKAGE] = packageName
        }
    }

    open suspend fun setTripleTapAction(action: BackTapAction, packageName: String = "") {
        dataStore.edit { prefs ->
            prefs[BackTapPreferenceKeys.TRIPLE_TAP_ACTION] = action.id
            prefs[BackTapPreferenceKeys.TRIPLE_TAP_APP_PACKAGE] = packageName
        }
    }

    open suspend fun setSensitivity(sensitivity: Sensitivity) {
        dataStore.edit { prefs ->
            prefs[BackTapPreferenceKeys.SENSITIVITY] = sensitivity.name
        }
    }

    open suspend fun setCustomThreshold(threshold: Float?) {
        dataStore.edit { prefs ->
            if (threshold != null && threshold > 0f) {
                prefs[BackTapPreferenceKeys.CUSTOM_THRESHOLD] = threshold
            } else {
                prefs.remove(BackTapPreferenceKeys.CUSTOM_THRESHOLD)
            }
        }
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

    open suspend fun setDetectionMode(mode: DetectionMode) {
        dataStore.edit { prefs ->
            prefs[BackTapPreferenceKeys.DETECTION_MODE] = mode.name
        }
    }

    open suspend fun updateSettings(settings: BackTapSettings) {
        dataStore.edit { prefs ->
            prefs[BackTapPreferenceKeys.DOUBLE_TAP_ACTION] = settings.doubleTapAction.id
            prefs[BackTapPreferenceKeys.DOUBLE_TAP_APP_PACKAGE] = settings.doubleTapAppPackage
            prefs[BackTapPreferenceKeys.TRIPLE_TAP_ACTION] = settings.tripleTapAction.id
            prefs[BackTapPreferenceKeys.TRIPLE_TAP_APP_PACKAGE] = settings.tripleTapAppPackage
            prefs[BackTapPreferenceKeys.SENSITIVITY] = settings.sensitivity.name
            if (settings.customThreshold != null && settings.customThreshold > 0f) {
                prefs[BackTapPreferenceKeys.CUSTOM_THRESHOLD] = settings.customThreshold
            } else {
                prefs.remove(BackTapPreferenceKeys.CUSTOM_THRESHOLD)
            }
            prefs[BackTapPreferenceKeys.HAPTIC_FEEDBACK_ENABLED] = settings.hapticFeedbackEnabled
            prefs[BackTapPreferenceKeys.GATE_SCREEN_OFF] = settings.gateScreenOff
            prefs[BackTapPreferenceKeys.GATE_IN_CALL] = settings.gateInCall
            prefs[BackTapPreferenceKeys.AUTOSTART_ON_BOOT] = settings.autostartOnBoot
            prefs[BackTapPreferenceKeys.SERVICE_ENABLED] = settings.serviceEnabled
            prefs[BackTapPreferenceKeys.DETECTION_MODE] = settings.detectionMode.name
        }
    }
}
