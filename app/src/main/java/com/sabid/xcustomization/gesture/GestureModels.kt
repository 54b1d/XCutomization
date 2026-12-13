package com.sabid.xcustomization.gesture

import com.sabid.xcustomization.actions.BackTapAction
import java.util.Locale

/**
 * Single 6-axis IMU reading (linear acceleration m/s² + gyroscope rad/s).
 */
data class ImuSample(
    val tOffsetMs: Long,
    val ax: Float,
    val ay: Float,
    val az: Float,
    val gx: Float,
    val gy: Float,
    val gz: Float
)

/**
 * Fixed-length normalized motion window used for template matching and false-flag comparison.
 */
data class GestureWindow(
    val durationMs: Long,
    val frames: FloatArray, // Flattened FRAME_COUNT * CHANNELS (32 * 6 = 192 floats)
    val peakAccel: Float,
    val peakGyro: Float,
    val energyScore: Float
) {
    fun encodeFrames(): String {
        return frames.joinToString(separator = ",") { value ->
            String.format(Locale.US, "%.4f", value)
        }
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is GestureWindow) return false
        return durationMs == other.durationMs &&
            peakAccel == other.peakAccel &&
            peakGyro == other.peakGyro &&
            energyScore == other.energyScore &&
            frames.contentEquals(other.frames)
    }

    override fun hashCode(): Int {
        var result = durationMs.hashCode()
        result = 31 * result + frames.contentHashCode()
        result = 31 * result + peakAccel.hashCode()
        result = 31 * result + peakGyro.hashCode()
        result = 31 * result + energyScore.hashCode()
        return result
    }

    companion object {
        const val FRAME_COUNT = 32
        const val CHANNELS = 6
        const val TOTAL_FLOATS = FRAME_COUNT * CHANNELS

        fun decodeFrames(encoded: String): FloatArray {
            if (encoded.isBlank()) return FloatArray(TOTAL_FLOATS)
            val parts = encoded.split(",")
            val result = FloatArray(TOTAL_FLOATS)
            val count = minOf(parts.size, TOTAL_FLOATS)
            for (i in 0 until count) {
                result[i] = parts[i].toFloatOrNull() ?: 0f
            }
            return result
        }
    }
}

data class GestureSampleRecord(
    val id: Long = 0L,
    val gestureId: String,
    val window: GestureWindow,
    val createdAt: Long = System.currentTimeMillis()
)

data class CustomGesture(
    val id: String,
    val name: String,
    val action: BackTapAction,
    val appPackage: String = "",
    val enabled: Boolean = true,
    val strictness: Float = 1.0f, // 0.6f (looser) .. 1.4f (stricter), default 1.0f
    val samples: List<GestureSampleRecord> = emptyList(),
    val createdAt: Long = System.currentTimeMillis()
)

data class FalseFlagRecord(
    val id: Long = 0L,
    val gestureId: String?,
    val gestureName: String,
    val action: BackTapAction,
    val window: GestureWindow,
    val createdAt: Long = System.currentTimeMillis()
)

data class TriggerLogRecord(
    val id: Long = 0L,
    val gestureId: String,
    val gestureName: String,
    val action: BackTapAction,
    val matchScore: Float, // 0.0 (exact match) .. 1.0 (threshold boundary)
    val window: GestureWindow,
    val triggeredAt: Long = System.currentTimeMillis(),
    val isTaggedFalseFlag: Boolean = false
)

data class CustomGestureMatch(
    val gesture: CustomGesture,
    val distance: Float,
    val normalizedScore: Float,
    val window: GestureWindow,
    val timestampMs: Long
)
