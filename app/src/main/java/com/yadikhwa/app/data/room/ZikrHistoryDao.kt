package com.yadikhwa.app.data.room

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

data class TriggerCountTuple(
    val triggerType: String,
    val count: Int
)

data class ZikrStatTuple(
    val zikrId: String,
    val count: Int
)

@Dao
interface ZikrHistoryDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(entry: ZikrHistoryEntity)

    @Query("SELECT COUNT(*) FROM zikr_history WHERE timestamp >= :startTimeMs")
    fun observeTotalCountSince(startTimeMs: Long): Flow<Int>

    @Query(
        "SELECT triggerType, COUNT(*) AS count FROM zikr_history " +
            "WHERE timestamp >= :startTimeMs GROUP BY triggerType"
    )
    fun observeTriggerBreakdownSince(startTimeMs: Long): Flow<List<TriggerCountTuple>>

    @Query(
        "SELECT zikrId, COUNT(*) AS count FROM zikr_history " +
            "WHERE timestamp >= :startTimeMs GROUP BY zikrId ORDER BY count DESC"
    )
    fun observePerZikrCountsSince(startTimeMs: Long): Flow<List<ZikrStatTuple>>

    @Query("SELECT COUNT(*) FROM zikr_history WHERE timestamp >= :startTimeMs")
    suspend fun getCountSinceOnce(startTimeMs: Long): Int
}
