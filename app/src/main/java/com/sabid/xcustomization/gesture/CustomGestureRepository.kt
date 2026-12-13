package com.sabid.xcustomization.gesture

import com.sabid.xcustomization.actions.BackTapAction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

open class CustomGestureRepository(
    private val dao: CustomGestureDao
) {
    open val gesturesFlow: Flow<List<CustomGesture>> = dao.observeGesturesWithSamples().map { list ->
        list.map { it.toDomain() }
    }

    open val falseFlagsFlow: Flow<List<FalseFlagRecord>> = dao.observeFalseFlags().map { list ->
        list.map { it.toDomain() }
    }

    open val triggerLogsFlow: Flow<List<TriggerLogRecord>> = dao.observeTriggerLogs().map { list ->
        list.map { it.toDomain() }
    }

    open suspend fun saveCustomGesture(
        name: String,
        action: BackTapAction,
        samples: List<GestureWindow>,
        appPackage: String = "",
        strictness: Float = 1.0f,
        existingId: String? = null
    ): String {
        val id = existingId ?: UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        val gestureEntity = CustomGestureEntity(
            id = id,
            name = name.trim().ifEmpty { "Custom Gesture" },
            actionId = action.id,
            appPackage = appPackage,
            enabled = true,
            strictness = strictness.coerceIn(0.6f, 1.5f),
            createdAt = now
        )
        val sampleEntities = samples.map { window ->
            GestureSampleEntity(
                gestureId = id,
                durationMs = window.durationMs,
                peakAccel = window.peakAccel,
                peakGyro = window.peakGyro,
                energyScore = window.energyScore,
                encodedFrames = window.encodeFrames(),
                createdAt = now
            )
        }
        dao.saveGestureWithSamples(gestureEntity, sampleEntities)
        return id
    }

    open suspend fun setGestureEnabled(gestureId: String, enabled: Boolean) {
        dao.setGestureEnabled(gestureId, enabled)
    }

    open suspend fun setGestureStrictness(gestureId: String, strictness: Float) {
        dao.setGestureStrictness(gestureId, strictness.coerceIn(0.6f, 1.5f))
    }

    open suspend fun updateGestureAction(gestureId: String, action: BackTapAction, appPackage: String = "") {
        dao.updateGestureAction(gestureId, action.id, appPackage)
    }

    open suspend fun deleteGesture(gestureId: String) {
        dao.deleteGestureById(gestureId)
    }

    open suspend fun recordTriggerEvent(match: CustomGestureMatch): Long {
        return dao.insertTriggerLog(
            TriggerLogEntity(
                gestureId = match.gesture.id,
                gestureName = match.gesture.name,
                actionId = match.gesture.action.id,
                matchScore = match.normalizedScore,
                durationMs = match.window.durationMs,
                peakAccel = match.window.peakAccel,
                peakGyro = match.window.peakGyro,
                energyScore = match.window.energyScore,
                encodedFrames = match.window.encodeFrames(),
                triggeredAt = System.currentTimeMillis(),
                isTaggedFalseFlag = false
            )
        )
    }

    open suspend fun tagTriggerAsFalseFlag(triggerId: Long): Boolean {
        return dao.tagTriggerAsFalseFlag(triggerId)
    }

    open suspend fun addDirectFalseFlag(
        gestureId: String?,
        gestureName: String,
        action: BackTapAction,
        window: GestureWindow
    ): Long {
        return dao.insertFalseFlag(
            FalseFlagEntity(
                gestureId = gestureId,
                gestureName = gestureName,
                actionId = action.id,
                durationMs = window.durationMs,
                peakAccel = window.peakAccel,
                peakGyro = window.peakGyro,
                energyScore = window.energyScore,
                encodedFrames = window.encodeFrames(),
                createdAt = System.currentTimeMillis()
            )
        )
    }

    open suspend fun deleteFalseFlag(falseFlagId: Long) {
        dao.deleteFalseFlagById(falseFlagId)
    }

    open suspend fun clearFalseFlags() {
        dao.clearFalseFlags()
    }

    open suspend fun clearTriggerLogs() {
        dao.clearTriggerLogs()
    }

    private fun CustomGestureWithSamples.toDomain(): CustomGesture {
        return CustomGesture(
            id = gesture.id,
            name = gesture.name,
            action = BackTapAction.fromId(gesture.actionId),
            appPackage = gesture.appPackage,
            enabled = gesture.enabled,
            strictness = gesture.strictness,
            samples = samples.map { s ->
                GestureSampleRecord(
                    id = s.id,
                    gestureId = s.gestureId,
                    window = GestureWindow(
                        durationMs = s.durationMs,
                        frames = GestureWindow.decodeFrames(s.encodedFrames),
                        peakAccel = s.peakAccel,
                        peakGyro = s.peakGyro,
                        energyScore = s.energyScore
                    ),
                    createdAt = s.createdAt
                )
            },
            createdAt = gesture.createdAt
        )
    }

    private fun FalseFlagEntity.toDomain(): FalseFlagRecord {
        return FalseFlagRecord(
            id = id,
            gestureId = gestureId,
            gestureName = gestureName,
            action = BackTapAction.fromId(actionId),
            window = GestureWindow(
                durationMs = durationMs,
                frames = GestureWindow.decodeFrames(encodedFrames),
                peakAccel = peakAccel,
                peakGyro = peakGyro,
                energyScore = energyScore
            ),
            createdAt = createdAt
        )
    }

    private fun TriggerLogEntity.toDomain(): TriggerLogRecord {
        return TriggerLogRecord(
            id = id,
            gestureId = gestureId,
            gestureName = gestureName,
            action = BackTapAction.fromId(actionId),
            matchScore = matchScore,
            window = GestureWindow(
                durationMs = durationMs,
                frames = GestureWindow.decodeFrames(encodedFrames),
                peakAccel = peakAccel,
                peakGyro = peakGyro,
                energyScore = energyScore
            ),
            triggeredAt = triggeredAt,
            isTaggedFalseFlag = isTaggedFalseFlag
        )
    }
}
