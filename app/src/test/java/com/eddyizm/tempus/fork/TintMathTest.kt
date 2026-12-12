package com.eddyizm.tempus.fork

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TintMathTest {
    // Material 3 baseline onSurface colours, the base of the grey subtitles (75 % opaque).
    private val onSurfaceDark = 0xFFE6E0E9.toInt()
    private val onSurfaceLight = 0xFF1D1B20.toInt()

    private fun covers(): List<Int> = (0 until 360 step 3).flatMap { h ->
        listOf(0.2f, 0.5f, 1f).flatMap { s -> listOf(0.15f, 0.5f, 0.85f).map { l -> TintMath.fromHsl(h.toFloat(), s, l) } }
    }

    @Test
    fun greyTextKeepsContrastOnEveryDarkTint() {
        for (cover in covers()) {
            val top = TintMath.gradientTop(cover, darkTheme = true)
            val grey = TintMath.blend(onSurfaceDark, top, 0.75f)
            assertTrue("cover %08x".format(cover), TintMath.contrast(grey, top) >= 4.5)
        }
    }

    @Test
    fun greyTextKeepsContrastOnEveryLightTint() {
        for (cover in covers()) {
            val top = TintMath.gradientTop(cover, darkTheme = false)
            val grey = TintMath.blend(onSurfaceLight, top, 0.75f)
            assertTrue("cover %08x".format(cover), TintMath.contrast(grey, top) >= 4.5)
        }
    }

    @Test
    fun dullCoversGiveTheNeutralBackground() {
        assertTrue(TintMath.isDull(0xFF808080.toInt()))
        assertTrue(TintMath.isDull(0xFF050505.toInt()))
        assertTrue(TintMath.isDull(0xFFFAFAFA.toInt()))
        assertFalse(TintMath.isDull(0xFFD03030.toInt()))
        assertFalse(TintMath.isDull(0xFF2050C0.toInt()))
    }

    @Test
    fun hslRoundTripKeepsTheColour() {
        for (rgb in listOf(0xFFD03030.toInt(), 0xFF2050C0.toInt(), 0xFF30A050.toInt(), 0xFFE0C020.toInt())) {
            val (h, s, l) = TintMath.toHsl(rgb)
            val back = TintMath.fromHsl(h, s, l)
            for (shift in listOf(16, 8, 0)) {
                assertTrue(Math.abs((rgb shr shift and 0xFF) - (back shr shift and 0xFF)) <= 2)
            }
        }
    }

    @Test
    fun contrastOfBlackOnWhiteIs21() {
        assertEquals(21.0, TintMath.contrast(0xFF000000.toInt(), 0xFFFFFFFF.toInt()), 0.01)
    }
}
