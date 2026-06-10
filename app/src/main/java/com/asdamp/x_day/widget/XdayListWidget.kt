package com.asdamp.x_day.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Column
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.asdamp.x_day.model.DateModel
import com.asdamp.x_day.repository.DateRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.first

class XdayListWidget : GlanceAppWidget() {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface WidgetEntryPoint {
        fun dateRepository(): DateRepository
    }

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val entryPoint = EntryPointAccessors.fromApplication(
            context.applicationContext,
            WidgetEntryPoint::class.java,
        )
        val dates = entryPoint.dateRepository().getAllDates().first()

        provideContent {
            WidgetContent(dates)
        }
    }

    @Composable
    private fun WidgetContent(dates: List<DateModel>) {
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .padding(8.dp)
                .background(ColorProvider(Color.White)),
        ) {
            if (dates.isEmpty()) {
                Text(
                    text = "No dates yet",
                    style = TextStyle(fontSize = 14.sp),
                )
            } else {
                dates.take(5).forEach { date ->
                    val tc = date.computeTimeComponents()
                    val parts = buildList {
                        if (date.showYears && tc.years > 0) add("${tc.years}y")
                        if (date.showMonths && tc.months > 0) add("${tc.months}m")
                        if (date.showWeeks && tc.weeks > 0) add("${tc.weeks}w")
                        if (date.showDays && tc.days > 0) add("${tc.days}d")
                        if (date.showHours && tc.hours > 0) add("${tc.hours}h")
                        if (date.showMinutes && tc.minutes > 0) add("${tc.minutes}min")
                    }
                    val countdownText = if (parts.isNotEmpty()) parts.joinToString(" ") else "0d"

                    Column(
                        modifier = GlanceModifier.fillMaxWidth().padding(bottom = 4.dp),
                    ) {
                        Text(
                            text = date.description,
                            style = TextStyle(
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                            ),
                        )
                        Text(
                            text = countdownText,
                            style = TextStyle(fontSize = 11.sp),
                        )
                    }
                }
            }
        }
    }
}
