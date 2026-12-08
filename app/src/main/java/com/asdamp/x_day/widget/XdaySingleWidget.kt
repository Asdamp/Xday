package com.asdamp.x_day.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import com.asdamp.x_day.R
import androidx.glance.state.GlanceStateDefinition
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.asdamp.x_day.model.DateModel
import com.asdamp.x_day.ui.isDarkTheme
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf

class XdaySingleWidget : GlanceAppWidget() {

    override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val entryPoint = EntryPointAccessors.fromApplication(
            context.applicationContext,
            WidgetEntryPoint::class.java,
        )
        val repo = entryPoint.dateRepository()
        val isDark = context.isDarkTheme()
        adoptLegacyBinding(context, id, entryPoint.legacyWidgetBindings())

        provideContent {
            val size = LocalSize.current
            val isCompact = size.height < 100.dp
            val dateId = currentState(DATE_ID_KEY) ?: -1
            // Collected, not read once: updateAll() only recomposes a live session.
            val date by remember(dateId) {
                if (dateId > 0) {
                    repo.getDateById(dateId).catch { emit(null) }
                } else {
                    flowOf(null)
                }
            }.collectAsState(null)
            SingleWidgetContent(date = date, isDark = isDark, isCompact = isCompact)
        }
    }

    /** A widget placed with the pre-2.0 app has no Glance state: restore its old binding. */
    private suspend fun adoptLegacyBinding(
        context: Context,
        id: GlanceId,
        bindings: LegacyWidgetBindings,
    ) {
        val state = getAppWidgetState(context, PreferencesGlanceStateDefinition, id)
        if (state[DATE_ID_KEY] != null) return
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val dateId = bindings.take(appWidgetId) ?: return
        updateAppWidgetState(context, id) { it[DATE_ID_KEY] = dateId }
    }

    @Composable
    private fun SingleWidgetContent(date: DateModel?, isDark: Boolean, isCompact: Boolean) {
        if (date == null) {
            val tapLabel = LocalContext.current.getString(R.string.widget_tap_to_configure)
            Box(
                modifier = GlanceModifier.fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    text = tapLabel,
                    style = TextStyle(fontSize = if (isCompact) 12.sp else 14.sp),
                )
            }
        } else {
            Box(
                modifier = GlanceModifier.fillMaxSize()
                    .padding(if (isCompact) 4.dp else 8.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                DateWidgetCard(date = date, isDark = isDark, compact = isCompact)
            }
        }
    }

    companion object {
        val DATE_ID_KEY = intPreferencesKey("date_id")
    }
}
