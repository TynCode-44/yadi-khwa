package com.yadikhwa.app.data.room

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CustomZikrDao {

    @Query("SELECT * FROM custom_azkar ORDER BY createdAt ASC")
    fun observeAll(): Flow<List<CustomZikrEntity>>

    @Query("SELECT * FROM custom_azkar ORDER BY createdAt ASC")
    suspend fun getAllOnce(): List<CustomZikrEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: CustomZikrEntity)

    @Query("DELETE FROM custom_azkar WHERE id = :id")
    suspend fun deleteById(id: String)
}
