package com.asdamp.x_day.database

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface DateDao {

    @Query("SELECT * FROM dates")
    fun getAllDates(): Flow<List<DateEntity>>

    @Query("SELECT * FROM dates WHERE id = :id")
    fun getDateById(id: Int): Flow<DateEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: DateEntity): Long

    @Update
    suspend fun update(entity: DateEntity)

    @Delete
    suspend fun delete(entity: DateEntity)
}
