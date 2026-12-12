package com.sabid.xcustomization.engine

sealed interface BackTapEvent {
    data class TapDetected(
        val type: TapType,
        val timestamp: Long = System.currentTimeMillis()
    ) : BackTapEvent
}
