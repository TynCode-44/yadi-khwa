package com.yadikhwa.app.data.room

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "zikr_history",
    indices = [
        Index(value = ["timestamp"]),
        Index(value = ["zikrId", "timestamp"])
    ]
)
data class ZikrHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val zikrId: String,
    val triggerType: String,
    val packageName: String?,
    val timestamp: Long
)
