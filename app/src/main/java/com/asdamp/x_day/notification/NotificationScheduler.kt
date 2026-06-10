package com.asdamp.x_day.notification

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.asdamp.notification.XdayNotification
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
        val intent = notificationIntent(model.id)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            model.id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        alarmManager.setExact(AlarmManager.RTC_WAKEUP, model.targetMs, pendingIntent)
    }

    fun cancel(model: DateModel) {
        val intent = notificationIntent(model.id)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            model.id,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        ) ?: return
        alarmManager.cancel(pendingIntent)
    }

    private fun notificationIntent(dateId: Int): Intent =
        Intent(context, XdayNotification::class.java).apply {
            putExtra("dateId", dateId)
        }
}
