package com.asdamp.x_day.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.layout.Column
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.state.GlanceStateDefinition
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.asdamp.x_day.model.DateModel
import com.asdamp.x_day.ui.isDarkTheme
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.flow.first

class XdaySingleWidget : GlanceAppWidget() {

    override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val state = getAppWidgetState(context, PreferencesGlanceStateDefinition, id)
        val dateId = state[DATE_ID_KEY] ?: -1

        val date: DateModel? = if (dateId > 0) {
            try {
                val entryPoint = EntryPointAccessors.fromApplication(
                    context.applicationContext,
                    WidgetEntryPoint::class.java,
                )
                entryPoint.dateRepository().getDateById(dateId).first()
            } catch (e: Exception) {
                null
            }
        } else null

        val isDark = context.isDarkTheme()

        provideContent {
            SingleWidgetContent(date = date, isDark = isDark)
        }
    }

    @Composable
    private fun SingleWidgetContent(date: DateModel?, isDark: Boolean) {
        if (date == null) {
            Column(modifier = GlanceModifier.fillMaxSize().padding(16.dp)) {
                Text(
                    text = "Tocca per configurare",
                    style = TextStyle(fontSize = 14.sp),
                )
            }
        } else {
            Column(modifier = GlanceModifier.fillMaxSize().padding(8.dp)) {
                DateWidgetCard(date = date, isDark = isDark)
            }
        }
    }

    companion object {
        val DATE_ID_KEY = intPreferencesKey("date_id")
    }
}
