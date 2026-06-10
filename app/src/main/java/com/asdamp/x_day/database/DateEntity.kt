package com.asdamp.x_day.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "dates")
data class DateEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val targetMs: Long,
    val createdAtMs: Long,
    val description: String,
    val color: Int,
    val notificationEnabled: Boolean,
    val imageUri: String?,
    val showYears: Boolean,
    val showMonths: Boolean,
    val showWeeks: Boolean,
    val showDays: Boolean,
    val showHours: Boolean,
    val showMinutes: Boolean,
    val showSeconds: Boolean,
)
