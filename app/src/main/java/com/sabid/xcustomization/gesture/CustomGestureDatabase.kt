package com.sabid.xcustomization.gesture

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "custom_gestures")
data class CustomGestureEntity(
    @PrimaryKey val id: String,
    val name: String,
    val actionId: String,
    val appPackage: String = "",
    val enabled: Boolean = true,
    val strictness: Float = 1.0f,
    val createdAt: Long
)

@Entity(
    tableName = "gesture_samples",
    foreignKeys = [
        ForeignKey(
            entity = CustomGestureEntity::class,
            parentColumns = ["id"],
            childColumns = ["gestureId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["gestureId"])]
)
data class GestureSampleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val gestureId: String,
    val durationMs: Long,
    val peakAccel: Float,
    val peakGyro: Float,
    val energyScore: Float,
    val encodedFrames: String,
    val createdAt: Long
)

@Entity(tableName = "false_flags")
data class FalseFlagEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val gestureId: String?,
    val gestureName: String,
    val actionId: String,
    val durationMs: Long,
    val peakAccel: Float,
    val peakGyro: Float,
    val energyScore: Float,
    val encodedFrames: String,
    val createdAt: Long
)

@Entity(tableName = "trigger_logs")
data class TriggerLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val gestureId: String,
    val gestureName: String,
    val actionId: String,
    val matchScore: Float,
    val durationMs: Long,
    val peakAccel: Float,
    val peakGyro: Float,
    val energyScore: Float,
    val encodedFrames: String,
    val triggeredAt: Long,
    val isTaggedFalseFlag: Boolean = false
)

data class CustomGestureWithSamples(
    @Embedded val gesture: CustomGestureEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "gestureId"
    )
    val samples: List<GestureSampleEntity>
)

@Dao
interface CustomGestureDao {

    @Transaction
    @Query("SELECT * FROM custom_gestures ORDER BY createdAt DESC")
    fun observeGesturesWithSamples(): Flow<List<CustomGestureWithSamples>>

    @Query("SELECT * FROM false_flags ORDER BY createdAt DESC")
    fun observeFalseFlags(): Flow<List<FalseFlagEntity>>

    @Query("SELECT * FROM trigger_logs ORDER BY triggeredAt DESC LIMIT 50")
    fun observeTriggerLogs(): Flow<List<TriggerLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGesture(gesture: CustomGestureEntity)

    @Update
    suspend fun updateGesture(gesture: CustomGestureEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSamples(samples: List<GestureSampleEntity>)

    @Query("DELETE FROM gesture_samples WHERE gestureId = :gestureId")
    suspend fun deleteSamplesForGesture(gestureId: String)

    @Query("DELETE FROM custom_gestures WHERE id = :gestureId")
    suspend fun deleteGestureById(gestureId: String)

    @Query("UPDATE custom_gestures SET enabled = :enabled WHERE id = :gestureId")
    suspend fun setGestureEnabled(gestureId: String, enabled: Boolean)

    @Query("UPDATE custom_gestures SET strictness = :strictness WHERE id = :gestureId")
    suspend fun setGestureStrictness(gestureId: String, strictness: Float)

    @Query("UPDATE custom_gestures SET actionId = :actionId, appPackage = :appPackage WHERE id = :gestureId")
    suspend fun updateGestureAction(gestureId: String, actionId: String, appPackage: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFalseFlag(falseFlag: FalseFlagEntity): Long

    @Query("DELETE FROM false_flags WHERE id = :id")
    suspend fun deleteFalseFlagById(id: Long)

    @Query("DELETE FROM false_flags")
    suspend fun clearFalseFlags()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTriggerLog(log: TriggerLogEntity): Long

    @Query("SELECT * FROM trigger_logs WHERE id = :id LIMIT 1")
    suspend fun getTriggerLogById(id: Long): TriggerLogEntity?

    @Query("UPDATE trigger_logs SET isTaggedFalseFlag = :tagged WHERE id = :id")
    suspend fun setTriggerTaggedFalseFlag(id: Long, tagged: Boolean)

    @Query("DELETE FROM trigger_logs")
    suspend fun clearTriggerLogs()

    @Transaction
    suspend fun saveGestureWithSamples(
        gesture: CustomGestureEntity,
        samples: List<GestureSampleEntity>
    ) {
        insertGesture(gesture)
        deleteSamplesForGesture(gesture.id)
        insertSamples(samples)
    }

    @Transaction
    suspend fun tagTriggerAsFalseFlag(triggerId: Long): Boolean {
        val log = getTriggerLogById(triggerId) ?: return false
        if (log.isTaggedFalseFlag) return true
        setTriggerTaggedFalseFlag(triggerId, true)
        insertFalseFlag(
            FalseFlagEntity(
                gestureId = log.gestureId,
                gestureName = log.gestureName,
                actionId = log.actionId,
                durationMs = log.durationMs,
                peakAccel = log.peakAccel,
                peakGyro = log.peakGyro,
                energyScore = log.energyScore,
                encodedFrames = log.encodedFrames,
                createdAt = System.currentTimeMillis()
            )
        )
        return true
    }
}

@Database(
    entities = [
        CustomGestureEntity::class,
        GestureSampleEntity::class,
        FalseFlagEntity::class,
        TriggerLogEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class CustomGestureDatabase : RoomDatabase() {
    abstract fun dao(): CustomGestureDao

    companion object {
        @Volatile
        private var INSTANCE: CustomGestureDatabase? = null

        fun getInstance(context: Context): CustomGestureDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    CustomGestureDatabase::class.java,
                    "custom_gesture_db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
