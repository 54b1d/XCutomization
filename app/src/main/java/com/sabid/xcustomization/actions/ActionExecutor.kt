package com.sabid.xcustomization.actions

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Build
import android.util.Log

open class ActionExecutor(private val context: Context) {

    @Volatile
    internal var isTorchOn = false
        private set

    @Volatile
    internal var isTorchCallbackRegistered = false
        private set

    internal val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            super.onTorchModeChanged(cameraId, enabled)
            isTorchOn = enabled
            Log.d(TAG, "Torch mode changed: cameraId=$cameraId, enabled=$enabled")
        }
    }

    init {
        registerTorchCallbackFromContext(context)
    }

    private fun registerTorchCallbackFromContext(context: Context) {
        val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
        if (cameraManager != null) {
            registerTorchCallback(cameraManager)
        }
    }

    internal fun registerTorchCallback(cameraManager: CameraManager) {
        if (isTorchCallbackRegistered) return
        try {
            cameraManager.registerTorchCallback(torchCallback, null)
            isTorchCallbackRegistered = true
        } catch (e: Exception) {
            Log.w(TAG, "Failed to register torch callback: ${e.message}")
        }
    }

    open fun execute(
        action: BackTapAction,
        packageName: String? = null,
        service: AccessibilityService? = null
    ): Boolean {
        Log.d(TAG, "Executing action: $action with package: $packageName")
        return when (action) {
            BackTapAction.NONE -> false

            BackTapAction.SCREENSHOT -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    service?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT) ?: false
                } else {
                    Log.w(TAG, "Screenshot action requires API 28+")
                    false
                }
            }

            BackTapAction.HOME -> {
                val handled = service?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME) ?: false
                if (!handled) {
                    launchHomeFallback(context)
                } else true
            }

            BackTapAction.RECENTS -> {
                service?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_RECENTS) ?: false
            }

            BackTapAction.NOTIFICATIONS -> {
                val handled = service?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS) ?: false
                if (!handled) {
                    expandNotificationsFallback(context)
                } else true
            }

            BackTapAction.QUICK_SETTINGS -> {
                service?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS) ?: false
            }

            BackTapAction.FLASHLIGHT -> {
                toggleFlashlight(context)
            }

            BackTapAction.LOCK_SCREEN -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    service?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN) ?: false
                } else {
                    Log.w(TAG, "Lock screen action requires API 28+")
                    false
                }
            }

            BackTapAction.LAUNCH_APP -> {
                launchApp(context, packageName)
            }
        }
    }

    fun toggleFlashlight(context: Context): Boolean {
        return try {
            val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
                ?: run {
                    Log.w(TAG, "CameraManager not available")
                    return false
                }

            registerTorchCallback(cameraManager)

            val cameraId = cameraManager.cameraIdList.firstOrNull { id ->
                val characteristics = cameraManager.getCameraCharacteristics(id)
                val hasFlash = characteristics.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val facing = characteristics.get(CameraCharacteristics.LENS_FACING)
                hasFlash && facing == CameraCharacteristics.LENS_FACING_BACK
            } ?: cameraManager.cameraIdList.firstOrNull { id ->
                cameraManager.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: run {
                Log.w(TAG, "No camera with flash available")
                return false
            }

            val targetTorchState = !isTorchOn
            cameraManager.setTorchMode(cameraId, targetTorchState)
            true
        } catch (e: CameraAccessException) {
            Log.e(TAG, "CameraAccessException toggling flashlight: ${e.message}", e)
            false
        } catch (e: SecurityException) {
            Log.e(TAG, "SecurityException toggling flashlight: ${e.message}", e)
            false
        } catch (e: IllegalArgumentException) {
            Log.e(TAG, "IllegalArgumentException toggling flashlight: ${e.message}", e)
            false
        } catch (e: Exception) {
            Log.e(TAG, "Error toggling flashlight: ${e.message}", e)
            false
        }
    }

    fun launchApp(context: Context, packageName: String?): Boolean {
        if (packageName.isNullOrBlank()) return false
        return try {
            val pm = context.packageManager
            val intent = pm.getLaunchIntentForPackage(packageName)
            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                true
            } else {
                Log.w(TAG, "No launch intent found for package: $packageName")
                false
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error launching app $packageName: ${e.message}", e)
            false
        }
    }

    private fun launchHomeFallback(context: Context): Boolean {
        return try {
            val intent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_HOME)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            Log.e(TAG, "Error launching home fallback: ${e.message}")
            false
        }
    }

    private fun expandNotificationsFallback(context: Context): Boolean {
        return try {
            @Suppress("WrongConstant")
            val statusBarService = context.getSystemService("statusbar")
            val statusBarManagerClass = Class.forName("android.app.StatusBarManager")
            val expandMethod = statusBarManagerClass.getMethod("expandNotificationsPanel")
            expandMethod.invoke(statusBarService)
            true
        } catch (e: Exception) {
            Log.w(TAG, "Notifications fallback reflection failed: ${e.message}")
            false
        }
    }

    companion object {
        private const val TAG = "ActionExecutor"
    }
}
