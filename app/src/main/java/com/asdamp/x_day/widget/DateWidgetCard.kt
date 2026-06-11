package com.asdamp.x_day.widget

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.asdamp.x_day.model.DateModel
import com.asdamp.x_day.ui.ColorPaletteHelper
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Converts an Android ARGB Int to a Compose Color */
private fun Int.toComposeColor(): Color = Color(
    alpha = android.graphics.Color.alpha(this) / 255f,
    red   = android.graphics.Color.red(this)   / 255f,
    green = android.graphics.Color.green(this) / 255f,
    blue  = android.graphics.Color.blue(this)  / 255f,
)

private val dateFormatter = DateTimeFormatter.ofPattern("d MMM yyyy").withLocale(Locale.getDefault())

@Composable
fun DateWidgetCard(date: DateModel, isDark: Boolean) {
    val containerInt = ColorPaletteHelper.containerColor(
        if (date.color == -1) 0xFF6200EE.toInt() else date.color, isDark
    )
    val onContainerInt = ColorPaletteHelper.onContainerColor(
        if (date.color == -1) 0xFF6200EE.toInt() else date.color, isDark
    )
    val containerColor   = ColorProvider(containerInt.toComposeColor())
    val onContainerCompose = onContainerInt.toComposeColor()
    val onContainerColor = ColorProvider(onContainerCompose)
    val ghostColor       = ColorProvider(onContainerCompose.copy(alpha = 0.12f))
    val dateAlphaColor   = ColorProvider(onContainerCompose.copy(alpha = 0.45f))

    val dateStr = dateFormatter.format(
        Instant.ofEpochMilli(date.targetMs).atZone(ZoneId.systemDefault()).toLocalDate()
    )
    val label = date.description.uppercase(Locale.getDefault())
        .ifBlank { dateStr.uppercase(Locale.getDefault()) }
    val tc = date.computeTimeComponents()

    val suffix = if (date.isPast) " fa" else ""
    val parts = buildList {
        if (date.showYears   && tc.years   > 0) add("${tc.years} anni")
        if (date.showMonths  && tc.months  > 0) add("${tc.months} mesi")
        if (date.showWeeks   && tc.weeks   > 0) add("${tc.weeks} sett.")
        if (date.showDays    && tc.days    > 0) add("${tc.days} gg")
        if (date.showHours)                     add("${tc.hours} ore")
        if (date.showMinutes)                   add("${tc.minutes} min")
        if (date.showSeconds)                   add("${tc.seconds} sec")
    }
    val countdownText = if (parts.isEmpty()) "–" else parts[0] + suffix
    val subtitleText  = parts.drop(1).joinToString("  ·  ")

    val ghostNum = when {
        date.showYears   && tc.years   > 0 -> tc.years.toString()
        date.showMonths  && tc.months  > 0 -> tc.months.toString()
        date.showWeeks   && tc.weeks   > 0 -> tc.weeks.toString()
        date.showDays    && tc.days    > 0 -> tc.days.toString()
        date.showHours   && tc.hours   > 0 -> tc.hours.toString()
        date.showMinutes && tc.minutes > 0 -> tc.minutes.toString()
        date.showSeconds                   -> tc.seconds.toString()
        else -> ""
    }

    Box(
        modifier = GlanceModifier
            .fillMaxWidth()
            .background(containerColor)
            .cornerRadius(20.dp)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        contentAlignment = Alignment.TopStart,
    ) {
        // Text column (padded right so it doesn't run under the ghost number)
        Column(
            modifier = GlanceModifier
                .fillMaxWidth()
                .padding(end = 48.dp),
        ) {
            Text(
                text = label,
                style = TextStyle(
                    color      = onContainerColor,
                    fontSize   = 10.sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
            )
            Text(
                text = countdownText,
                style = TextStyle(
                    color      = onContainerColor,
                    fontSize   = 28.sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
            )
            if (subtitleText.isNotBlank()) {
                Text(
                    text = subtitleText,
                    style = TextStyle(
                        color    = onContainerColor,
                        fontSize = 11.sp,
                    ),
                    maxLines = 1,
                )
            }
            Text(
                text  = dateStr,
                style = TextStyle(
                    color    = dateAlphaColor,
                    fontSize = 12.sp,
                ),
                maxLines = 1,
            )
        }

        // Ghost number anchored top-end
        if (ghostNum.isNotEmpty()) {
            Box(
                modifier = GlanceModifier.fillMaxSize(),
                contentAlignment = Alignment.TopEnd,
            ) {
                Text(
                    text  = ghostNum,
                    style = TextStyle(
                        color      = ghostColor,
                        fontSize   = 52.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
            }
        }
    }
}
