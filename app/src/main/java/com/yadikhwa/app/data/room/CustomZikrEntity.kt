package com.yadikhwa.app.data.room

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "custom_azkar")
data class CustomZikrEntity(
    @PrimaryKey val id: String,
    val text: String,
    val meaning: String,
    val createdAt: Long,
    val section: String = "SHORT"
)
