package app.baniforall.reader

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp
import app.baniforall.data.ReaderSettings
import app.baniforall.ui.components.ActionsSheet
import app.baniforall.ui.components.AppTextScale
import app.baniforall.ui.components.GurbaniLine
import app.baniforall.ui.components.highlightTrimPx
import app.baniforall.ui.components.lineBottom
import app.baniforall.ui.components.lineTop
import app.baniforall.ui.components.sharpGurmukhi
import app.baniforall.ui.components.sharpText
import app.baniforall.ui.search.InputMode
import app.baniforall.ui.search.QueryField
import app.baniforall.ui.theme.GurmukhiSmallStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.math.abs
import kotlin.math.roundToInt

/** Sant Lipi's top line sits on whole pixels, so its joins don't show (see [sharpText]). */
@RunWith(RobolectricTestRunner::class)
class SharpTextTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `titles and names are sharp at every app text size`() {
        val styles = mutableListOf<Pair<Density, TextStyle>>()
        compose.setContent {
            // Default, Medium and Large on the S25+, and a larger phone font size.
            for (scale in listOf(1f, 1.15f, 1.3f, 1.5f)) {
                val density = Density(2.8125f, scale)
                CompositionLocalProvider(LocalDensity provides density) {
                    for (size in listOf(14, 16, 17, 18, 19)) {
                        styles += density to sharpGurmukhi(GurmukhiSmallStyle.copy(fontSize = size.sp))
                    }
                }
            }
        }
        compose.waitForIdle()
        assertTrue(styles.size >= 20)
        for ((density, style) in styles) {
            val px = with(density) { style.fontSize.toPx() }
            val weight = style.fontWeight!!.weight
            assertTrue("$px at $weight", offPixel(px * lineTop(weight)) < 0.02f)
            assertTrue("$px at $weight", offPixel(px * lineBottom(weight)) < 0.03f)
            assertEquals(GurmukhiSmallStyle.lineHeight, style.lineHeight)
        }
    }

    /** The size and weight a text on screen is really drawn at; its Gurmukhi span's, if it has one. */
    private fun assertDrawnSharp(text: String, at: String) {
        val results = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText(text, useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(results) }
        val input = results.first().layoutInput
        val span = input.text.spanStyles.lastOrNull()?.item
        with(input.density) {
            val base = input.style.fontSize.toPx()
            val px = span?.fontSize?.let { if (it.isEm) it.value * base else it.toPx() } ?: base
            val weight = (span?.fontWeight ?: input.style.fontWeight)!!.weight
            assertTrue("$at, $text: $px at $weight", offPixel(px * lineTop(weight)) < 0.03f)
            assertTrue("$at, $text: $px at $weight", offPixel(px * lineBottom(weight)) < 0.04f)
        }
    }

    @Test
    fun `text is sharp as it's really drawn, at every app text and phone font size`() {
        var phone by mutableFloatStateOf(1f)
        var app by mutableFloatStateOf(1f)
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(2.8125f, phone)) {
                AppTextScale(app) {
                    MaterialTheme {
                        Column(Modifier.verticalScroll(rememberScrollState())) {
                            Text("ਜਪੁ", style = sharpGurmukhi(GurmukhiSmallStyle))
                            GurbaniLine("ਸਤਿ ਨਾਮੁ", translit = null, size = 24.7f, translation = "ਅਰਥ")
                            // The search box: typed letters, and the empty box's hint.
                            for (query in listOf("ਨਛਰ", "")) {
                                QueryField(query, InputMode.Gurmukhi, readOnly = true, showKeyboard = false, pageSettled = true, onTap = {}, onChange = {})
                            }
                        }
                        ActionsSheet("ਸਿਰਲੇਖ", emptyList(), onDismiss = {}, titleStyle = { sharpGurmukhi(GurmukhiSmallStyle) })
                    }
                }
            }
        }
        for (p in listOf(1f, 1.15f, 1.3f)) for (a in listOf(1f, 1.15f, 1.3f)) {
            phone = p
            app = a
            compose.waitForIdle()
            for (text in listOf("ਜਪੁ", "ਸਤਿ ਨਾਮੁ", "ਅਰਥ", "ਨਛਰ", "ਸਿਰਲੇਖ")) assertDrawnSharp(text, "phone $p, app $a")
        }
    }

    @Test
    fun `the search hint's Gurmukhi is sharp at every app text size`() {
        var app by mutableFloatStateOf(1f)
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(2.8125f, 1f)) {
                AppTextScale(app) {
                    MaterialTheme {
                        QueryField("", InputMode.Gurmukhi, readOnly = true, showKeyboard = false, pageSettled = true, onTap = {}, onChange = {})
                    }
                }
            }
        }
        compose.mainClock.autoAdvance = false
        compose.mainClock.advanceTimeBy(2_500) // on to the second hint
        for (a in listOf(1f, 1.15f, 1.3f)) {
            app = a
            compose.mainClock.advanceTimeBy(100)
            assertDrawnSharp("E.g. ਨਛਰ", "app $a")
        }
    }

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

    @Test
    fun `the highlight's bottom comes up with the text size, by whole pixels`() {
        // Size 36 at the S25+'s 2.8125 pixels per dp: 10 pixels, under 4dp.
        assertEquals(10, highlightTrimPx(36 * 2.8125f))
        assertEquals(20, highlightTrimPx(72 * 2.8125f))
    }
}
