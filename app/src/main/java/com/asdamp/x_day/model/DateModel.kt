package com.asdamp.x_day.model

import android.content.res.Resources
import com.asdamp.x_day.R
import com.asdamp.x_day.database.DateEntity
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

data class DateModel(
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
) {
    val isPast: Boolean get() = targetMs < System.currentTimeMillis()

    fun toEntity(): DateEntity = DateEntity(
        id = id,
        targetMs = targetMs,
        createdAtMs = createdAtMs,
        description = description,
        color = color,
        notificationEnabled = notificationEnabled,
        imageUri = imageUri,
        showYears = showYears,
        showMonths = showMonths,
        showWeeks = showWeeks,
        showDays = showDays,
        showHours = showHours,
        showMinutes = showMinutes,
        showSeconds = showSeconds,
    )

    fun computeTimeComponents(): TimeComponents {
        val nowMs = System.currentTimeMillis()
        val diffMs = kotlin.math.abs(targetMs - nowMs)

        val zoneId = ZoneId.systemDefault()
        val nowInstant = Instant.ofEpochMilli(nowMs)
        val targetInstant = Instant.ofEpochMilli(targetMs)
        val nowDate = nowInstant.atZone(zoneId).toLocalDate()
        val targetDate = targetInstant.atZone(zoneId).toLocalDate()

        val earlierDate = if (nowMs <= targetMs) nowDate else targetDate
        val laterDate = if (nowMs <= targetMs) targetDate else nowDate

        var years = 0L
        var months = 0L
        var weeks = 0L
        var days = 0L
        val hours: Long
        val minutes: Long
        val seconds: Long

        var remaining = earlierDate

        if (showYears) {
            years = ChronoUnit.YEARS.between(remaining, laterDate)
            remaining = remaining.plusYears(years)
        }
        if (showMonths) {
            months = ChronoUnit.MONTHS.between(remaining, laterDate)
            remaining = remaining.plusMonths(months)
        }
        if (showWeeks) {
            weeks = ChronoUnit.WEEKS.between(remaining, laterDate)
            remaining = remaining.plusWeeks(weeks)
        }
        if (showDays) {
            days = ChronoUnit.DAYS.between(remaining, laterDate)
        }

        val totalSeconds = diffMs / 1000
        seconds = if (showSeconds) totalSeconds % 60 else 0L
        val totalMinutes = totalSeconds / 60
        minutes = if (showMinutes) totalMinutes % 60 else 0L
        val totalHours = totalMinutes / 60
        hours = if (showHours) totalHours % 24 else 0L

        return TimeComponents(years, months, weeks, days, hours, minutes, seconds)
    }
}

data class TimeComponents(
    val years: Long,
    val months: Long,
    val weeks: Long,
    val days: Long,
    val hours: Long,
    val minutes: Long,
    val seconds: Long,
)

fun DateModel.buildCountdownTexts(res: Resources): Pair<String, String> {
    val tc = computeTimeComponents()
    val parts = mutableListOf<String>()
    if (showYears   && tc.years   > 0) parts.add(res.getQuantityString(R.plurals.Anni,       tc.years.toInt(),   tc.years.toInt()))
    if (showMonths  && tc.months  > 0) parts.add(res.getQuantityString(R.plurals.Mesi,       tc.months.toInt(),  tc.months.toInt()))
    if (showWeeks   && tc.weeks   > 0) parts.add(res.getQuantityString(R.plurals.Settimane,  tc.weeks.toInt(),   tc.weeks.toInt()))
    if (showDays    && tc.days    > 0) parts.add(res.getQuantityString(R.plurals.Giorni,     tc.days.toInt(),    tc.days.toInt()))
    if (showHours)                     parts.add(res.getQuantityString(R.plurals.Ore,        tc.hours.toInt(),   tc.hours.toInt()))
    if (showMinutes)                   parts.add(res.getQuantityString(R.plurals.Minuti,     tc.minutes.toInt(), tc.minutes.toInt()))
    if (showSeconds)                   parts.add(res.getQuantityString(R.plurals.Secondi,    tc.seconds.toInt(), tc.seconds.toInt()))
    val countdown = if (parts.isNotEmpty()) parts[0] else when {
        showSeconds -> res.getQuantityString(R.plurals.Secondi,   0, 0)
        showMinutes -> res.getQuantityString(R.plurals.Minuti,    0, 0)
        showHours   -> res.getQuantityString(R.plurals.Ore,       0, 0)
        showDays    -> res.getQuantityString(R.plurals.Giorni,    0, 0)
        showWeeks   -> res.getQuantityString(R.plurals.Settimane, 0, 0)
        showMonths  -> res.getQuantityString(R.plurals.Mesi,      0, 0)
        else        -> res.getQuantityString(R.plurals.Anni,      0, 0)
    }
    return Pair(countdown, parts.drop(1).joinToString("  ·  "))
}

fun DateEntity.toModel() = DateModel(
    id = id,
    targetMs = targetMs,
    createdAtMs = createdAtMs,
    description = description,
    color = color,
    notificationEnabled = notificationEnabled,
    imageUri = imageUri,
    showYears = showYears,
    showMonths = showMonths,
    showWeeks = showWeeks,
    showDays = showDays,
    showHours = showHours,
    showMinutes = showMinutes,
    showSeconds = showSeconds,
)
