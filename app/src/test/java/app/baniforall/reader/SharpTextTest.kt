package app.baniforall.reader

import app.baniforall.data.ReaderSettings
import app.baniforall.ui.components.lineBottom
import app.baniforall.ui.components.lineTop
import app.baniforall.ui.components.sharpText
import kotlin.math.abs
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Sant Lipi's top line sits on whole pixels, so its joins don't show (see [sharpText]). */
class SharpTextTest {
    private fun offPixel(px: Float) = abs(px - px.roundToInt())

    @Test
    fun `the top line's edges land on whole pixels at every size and thickness`() {
        for (density in listOf(2f, 2.625f, 2.8125f, 3f, 3.5f)) {
            // Down to 13sp: the teeka at the smallest reader size.
            for (size in 13..ReaderSettings.MAX_SIZE.toInt()) {
                for (weight in ReaderSettings.MIN_WEIGHT..ReaderSettings.MAX_WEIGHT step 50) {
                    val px = size * density
                    val sharp = sharpText(px, weight)
                    val at = "size $size, weight $weight, density $density: $sharp"
                    assertTrue(at, offPixel(sharp.sizePx * lineTop(sharp.weight)) < 0.01f)
                    assertTrue(at, offPixel(sharp.sizePx * lineBottom(sharp.weight)) < 0.02f)
                    // Within half a pixel of what was picked (one, for the few
                    // tiny, thick texts the font has no such weight for).
                    val thickness = { p: Float, w: Int -> p * (lineTop(w) - lineBottom(w)) }
                    assertTrue(at, abs(sharp.sizePx * lineTop(sharp.weight) - px * lineTop(weight)) <= 0.51f)
                    assertTrue(at, abs(thickness(sharp.sizePx, sharp.weight) - thickness(px, weight)) <= if (px < 60f) 1f else 0.52f)
                }
            }
        }
    }

    @Test
    fun `a thicker setting never looks thinner`() {
        for (size in 18..48) {
            val px = (300..800 step 50).map { w ->
                val sharp = sharpText(size * 2.8125f, w)
                sharp.sizePx * (lineTop(sharp.weight) - lineBottom(sharp.weight))
            }
            px.zipWithNext { a, b -> assertTrue("size $size: $px", b >= a - 0.05f) }
        }
    }

    @Test
    fun `the line heights match the font's outlines`() {
        assertEquals(0.577f, lineTop(100), 0.0001f)
        assertEquals(0.597f, lineTop(900), 0.0001f)
        assertEquals(0.539f, lineBottom(100), 0.0001f)
        assertEquals(0.494f, lineBottom(900), 0.0001f)
    }
}
