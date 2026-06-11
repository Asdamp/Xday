package com.asdamp.x_day.notification

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.asdamp.x_day.model.DateModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NotificationScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    fun schedule(model: DateModel) {
        if (!model.notificationEnabled) {
            cancel(model)
            return
        }
        // Don't schedule alarms in the past
        if (model.targetMs <= System.currentTimeMillis()) return

        val pendingIntent = buildPendingIntent(model.id) ?: return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
            // Exact alarms not permitted by user — fall back to inexact (fires within ~15 min window)
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, model.targetMs, pendingIntent)
        } else {
            // Fires at exact time even while device is in Doze mode
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, model.targetMs, pendingIntent)
        }
    }

    fun cancel(model: DateModel) {
        buildPendingIntent(model.id, noCreate = true)?.let { alarmManager.cancel(it) }
    }

    private fun buildPendingIntent(dateId: Int, noCreate: Boolean = false): PendingIntent? {
        val intent = Intent(context, NotificationReceiver::class.java).apply {
            putExtra("dateId", dateId)
        }
        val flags = (if (noCreate) PendingIntent.FLAG_NO_CREATE else PendingIntent.FLAG_UPDATE_CURRENT) or
                PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getBroadcast(context, dateId, intent, flags)
    }
}
