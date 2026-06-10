package com.asdamp.x_day.database

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [DateEntity::class],
    version = 9,
    exportSchema = true,
)
abstract class XdayDatabase : RoomDatabase() {
    abstract fun dateDao(): DateDao
}
