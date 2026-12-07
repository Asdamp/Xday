package com.asdamp.widget

import androidx.glance.appwidget.GlanceAppWidgetReceiver
import com.asdamp.x_day.widget.XdayListWidget
import com.asdamp.x_day.widget.XdaySingleWidget

/*
 * Widgets already on users' home screens are bound to the component names of the pre-2.0
 * app. These receivers keep those exact class names so the widgets survive the update and
 * render with the new Glance UI. They are hidden from the widget picker (API 28+); new
 * widgets use XdayListWidgetReceiver / XdaySingleWidgetReceiver. Do not rename or move.
 */

/** Legacy "Xday (3x3)" list widget. */
class XdayWidgetProvider : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = XdayListWidget()
}

/** Legacy "Xday (4x1)" single-date widget. */
class XdayWidgetSingleDateProvider : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = XdaySingleWidget()
}
