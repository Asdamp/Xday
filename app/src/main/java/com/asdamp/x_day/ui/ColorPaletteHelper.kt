package com.asdamp.x_day.ui

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import androidx.core.graphics.ColorUtils
import com.asdamp.x_day.model.DateModel
import com.google.android.material.R as MatR
import com.google.android.material.color.MaterialColors

object ColorPaletteHelper {

    fun containerColor(seed: Int, isDark: Boolean): Int {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(seed, hsl)
        hsl[1] = (hsl[1] * 0.6f).coerceIn(0.1f, 1f)
        hsl[2] = if (isDark) 0.22f else 0.90f
        return ColorUtils.HSLToColor(hsl)
    }

    fun onContainerColor(seed: Int, isDark: Boolean): Int {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(seed, hsl)
        hsl[1] = (hsl[1] * 0.8f).coerceIn(0.1f, 1f)
        hsl[2] = if (isDark) 0.88f else 0.12f
        return ColorUtils.HSLToColor(hsl)
    }
}

fun Context.isDarkTheme() =
    (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

fun DateModel.resolveContainerColor(context: Context): Int {
    if (color == -1) return MaterialColors.getColor(context, MatR.attr.colorPrimaryContainer, Color.LTGRAY)
    return ColorPaletteHelper.containerColor(color, context.isDarkTheme())
}

fun DateModel.resolveOnContainerColor(context: Context): Int {
    if (color == -1) return MaterialColors.getColor(context, MatR.attr.colorOnPrimaryContainer, Color.BLACK)
    return ColorPaletteHelper.onContainerColor(color, context.isDarkTheme())
}
