package com.asdamp.x_day.ui

import android.app.Application
import android.graphics.Color
import androidx.core.graphics.ColorUtils
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class ColorPaletteHelperTest {

    @Test
    fun `containerColor light is light`() {
        val seed = Color.RED
        val container = ColorPaletteHelper.containerColor(seed, isDark = false)
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(container, hsl)
        assertTrue("lightness should be > 0.75 for light container", hsl[2] > 0.75f)
    }

    @Test
    fun `containerColor dark is dark`() {
        val seed = Color.RED
        val container = ColorPaletteHelper.containerColor(seed, isDark = true)
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(container, hsl)
        assertTrue("lightness should be < 0.35 for dark container", hsl[2] < 0.35f)
    }

    @Test
    fun `onContainerColor light is dark text`() {
        val seed = Color.RED
        val onContainer = ColorPaletteHelper.onContainerColor(seed, isDark = false)
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(onContainer, hsl)
        assertTrue("on-container text should be dark in light theme", hsl[2] < 0.25f)
    }

    @Test
    fun `onContainerColor dark is light text`() {
        val seed = Color.RED
        val onContainer = ColorPaletteHelper.onContainerColor(seed, isDark = true)
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(onContainer, hsl)
        assertTrue("on-container text should be light in dark theme", hsl[2] > 0.75f)
    }

    @Test
    fun `hue is preserved in container`() {
        val seed = Color.BLUE
        val container = ColorPaletteHelper.containerColor(seed, isDark = false)
        val seedHsl = FloatArray(3)
        val containerHsl = FloatArray(3)
        ColorUtils.colorToHSL(seed, seedHsl)
        ColorUtils.colorToHSL(container, containerHsl)
        assertEquals("hue should be same", seedHsl[0], containerHsl[0], 5f)
    }
}
