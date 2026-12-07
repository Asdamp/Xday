package com.asdamp.x_day.ui

import android.view.View
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding

/**
 * targetSdk 35+ forces edge-to-edge: pad this view so its content stays clear of the
 * status bar, navigation bar, display cutout and keyboard. Keeps the view's own padding.
 */
fun View.applySystemInsetsAsPadding() {
    val start = paddingStart
    val top = paddingTop
    val end = paddingEnd
    val bottom = paddingBottom
    ViewCompat.setOnApplyWindowInsetsListener(this) { view, windowInsets ->
        val bars = windowInsets.getInsets(
            WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
        )
        val ime = windowInsets.getInsets(WindowInsetsCompat.Type.ime())
        val isRtl = view.layoutDirection == View.LAYOUT_DIRECTION_RTL
        view.updatePadding(
            left = (if (isRtl) end else start) + bars.left,
            top = top + bars.top,
            right = (if (isRtl) start else end) + bars.right,
            bottom = bottom + maxOf(bars.bottom, ime.bottom),
        )
        WindowInsetsCompat.CONSUMED
    }
}
