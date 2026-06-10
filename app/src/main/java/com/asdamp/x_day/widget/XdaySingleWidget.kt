package com.asdamp.x_day.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Column
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.asdamp.x_day.model.DateModel
import com.asdamp.x_day.preferences.AppPreferences
import com.asdamp.x_day.repository.DateRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.first

class XdaySingleWidget : GlanceAppWidget() {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface WidgetEntryPoint {
        fun dateRepository(): DateRepository
        fun appPreferences(): AppPreferences
    }

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val entryPoint = EntryPointAccessors.fromApplication(
            context.applicationContext,
            WidgetEntryPoint::class.java,
        )
        val appWidgetId = id.hashCode()
        val dateId = entryPoint.appPreferences().widgetDateId(appWidgetId).first()
        val date = if (dateId > 0) {
            entryPoint.dateRepository().getDateById(dateId).first()
        } else null

        provideContent {
            SingleWidgetContent(date)
        }
    }

    @Composable
    private fun SingleWidgetContent(date: DateModel?) {
        Column(
            modifier = GlanceModifier.fillMaxSize().padding(8.dp),
        ) {
            if (date == null) {
                Text(
                    text = "Tap to configure",
                    style = TextStyle(fontSize = 14.sp),
                )
            } else {
                val tc = date.computeTimeComponents()
                val parts = buildList {
                    if (date.showYears && tc.years > 0) add("${tc.years}y")
                    if (date.showMonths && tc.months > 0) add("${tc.months}m")
                    if (date.showWeeks && tc.weeks > 0) add("${tc.weeks}w")
                    if (date.showDays && tc.days > 0) add("${tc.days}d")
                    if (date.showHours && tc.hours > 0) add("${tc.hours}h")
                    if (date.showMinutes && tc.minutes > 0) add("${tc.minutes}min")
                    if (date.showSeconds) add("${tc.seconds}s")
                }
                Text(
                    text = date.description,
                    style = TextStyle(fontWeight = FontWeight.Bold, fontSize = 14.sp),
                )
                Text(
                    text = parts.joinToString(" "),
                    style = TextStyle(fontSize = 12.sp),
                )
            }
        }
    }
}
