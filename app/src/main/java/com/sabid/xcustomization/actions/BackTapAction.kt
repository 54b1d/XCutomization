package com.sabid.xcustomization.actions

enum class BackTapAction(val id: String, val title: String) {
    NONE("none", "None"),
    SCREENSHOT("screenshot", "Take Screenshot"),
    HOME("home", "Home"),
    RECENTS("recents", "Recents"),
    NOTIFICATIONS("notifications", "Notifications"),
    QUICK_SETTINGS("quick_settings", "Quick Settings"),
    FLASHLIGHT("flashlight", "Toggle Flashlight"),
    LOCK_SCREEN("lock_screen", "Lock Screen"),
    LAUNCH_APP("launch_app", "Launch App");

    companion object {
        fun fromId(id: String): BackTapAction {
            return entries.find { it.id == id } ?: NONE
        }
    }
}
