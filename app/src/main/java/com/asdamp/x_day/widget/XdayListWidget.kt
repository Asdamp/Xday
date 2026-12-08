package com.asdamp.x_day.widget

import com.asdamp.x_day.R
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Column
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.asdamp.x_day.model.DateModel
import com.asdamp.x_day.model.SortMode
import com.asdamp.x_day.model.sortedFor
import com.asdamp.x_day.ui.isDarkTheme
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first

class XdayListWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val entryPoint = EntryPointAccessors.fromApplication(
            context.applicationContext,
            WidgetEntryPoint::class.java,
        )
        val prefs = entryPoint.appPreferences()
        // Collected inside the composition: while a Glance session is alive, updateAll()
        // only recomposes it, so data read once here would stay stale.
        val datesFlow = combine(
            entryPoint.dateRepository().getAllDates(),
            prefs.sortMode,
            prefs.sortReversed,
        ) { dates, mode, reversed ->
            dates.sortedFor(SortMode.fromOrdinal(mode), reversed)
        }.catch { emit(emptyList()) }
        val initial = datesFlow.first()
        val isDark = context.isDarkTheme()

        provideContent {
            val dates by datesFlow.collectAsState(initial)
            WidgetContent(dates, isDark)
        }
    }

    @Composable
    private fun WidgetContent(dates: List<DateModel>, isDark: Boolean) {
        if (dates.isEmpty()) {
            Column(modifier = GlanceModifier.fillMaxSize().padding(16.dp)) {
                Text(
                    text = LocalContext.current.getString(R.string.nessunaData_empty_view),
                    style = TextStyle(fontSize = 14.sp),
                )
            }
        } else {
            LazyColumn(modifier = GlanceModifier.fillMaxSize()) {
                items(
                    count = dates.size,
                    itemId = { index -> dates[index].id.toLong() },
                ) { index ->
                    val date = dates[index]
                    Column(modifier = GlanceModifier.fillMaxSize().padding(
                        horizontal = 8.dp, vertical = 4.dp
                    )) {
                        DateWidgetCard(date = date, isDark = isDark)
                    }
                }
            }
        }
    }
}
