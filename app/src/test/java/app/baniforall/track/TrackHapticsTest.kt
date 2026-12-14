package app.baniforall.track

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.click
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import app.baniforall.data.user.PaathCounterEntity
import app.baniforall.ui.components.SquircleShape
import app.baniforall.ui.track.CounterRow
import app.baniforall.ui.track.TickCell
import app.baniforall.ui.track.WheelPicker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The Track page's haptics: ticking a day, counters' + and -, and the Ang and pankti wheels. */
@RunWith(RobolectricTestRunner::class)
class TrackHapticsTest {
    @get:Rule
    val compose = createComposeRule()

    /** Stands in for the phone's vibration, noting each feedback asked for. */
    private class Recorder : HapticFeedback {
        val performed = mutableListOf<HapticFeedbackType>()
        override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
            performed += hapticFeedbackType
        }
    }

    private val haptics = Recorder()

    private fun show(content: @Composable () -> Unit) = compose.setContent {
        CompositionLocalProvider(LocalHapticFeedback provides haptics) { MaterialTheme { content() } }
    }

    @Test
    fun `ticking a day gives a short tick, unticking a lighter one`() {
        var done by mutableStateOf(false)
        show { TickCell(done, Color.Red, "Japji Sahib, today") { done = it } }
        compose.onNodeWithContentDescription("Japji Sahib, today").performClick()
        assertTrue(done)
        compose.onNodeWithContentDescription("Japji Sahib, today").performClick()
        assertEquals(listOf(HapticFeedbackType.SegmentTick, HapticFeedbackType.SegmentFrequentTick), haptics.performed)
    }

    @Test
    fun `counter plus and minus each click`() {
        var counter by mutableStateOf(PaathCounterEntity(id = 1, title = "Extra Japji", count = 1, createdAt = 0))
        show {
            CounterRow(counter, SquircleShape(38.dp), onChange = { counter = counter.copy(count = counter.count + it) }, onMenu = {})
        }
        compose.onNodeWithContentDescription("Add one to Extra Japji").performClick()
        compose.onNodeWithContentDescription("Take one off Extra Japji").performClick()
        compose.onNodeWithContentDescription("Take one off Extra Japji").performClick()
        assertEquals(0, counter.count)
        assertEquals(List(3) { HapticFeedbackType.VirtualKey }, haptics.performed)
        // At 0, minus is off: no count change, no click.
        compose.onNodeWithContentDescription("Take one off Extra Japji").performClick()
        assertEquals(3, haptics.performed.size)
    }

    @Test
    fun `long-pressing a counter clicks once, tapping its title doesn't click`() {
        var menus = 0
        show {
            CounterRow(PaathCounterEntity(id = 1, title = "Extra Japji", count = 0, createdAt = 0), SquircleShape(38.dp), onChange = {}, onMenu = { menus++ })
        }
        // On the title, at the row's left (its middle is the - button).
        compose.onNodeWithText("Extra Japji").performTouchInput { click(Offset(30f, centerY)) }
        assertTrue(haptics.performed.isEmpty())
        compose.onNodeWithText("Extra Japji").performTouchInput { longClick(Offset(30f, centerY)) }
        compose.waitForIdle()
        assertEquals(2, menus)
        assertEquals(listOf(HapticFeedbackType.LongPress), haptics.performed)
    }

    @Test
    fun `only a counter's title side opens its menu, never the count or the buttons`() {
        var menus = 0
        show {
            CounterRow(PaathCounterEntity(id = 1, title = "Extra Japji", count = 7, createdAt = 0), SquircleShape(38.dp), onChange = {}, onMenu = { menus++ })
        }
        compose.onNodeWithText("7").performClick()
        compose.onNodeWithText("7").performTouchInput { longClick() }
        compose.onNodeWithContentDescription("Add one to Extra Japji").performClick()
        compose.onNodeWithContentDescription("Take one off Extra Japji").performClick()
        compose.waitForIdle()
        assertEquals(0, menus)
        compose.onNodeWithText("Extra Japji").performClick()
        assertEquals(1, menus)
    }

    @Test
    fun `a wheel ticks once for each row passing the middle, not on opening`() {
        show { WheelPicker(count = 100, initial = 10, onSelected = {}, rowHeight = 44.dp) { Text("Row $it") } }
        compose.waitForIdle()
        assertTrue(haptics.performed.isEmpty())
        // Tapping a row two below the middle turns the wheel to it, past one row on the way.
        compose.onNodeWithText("Row 12").performClick()
        compose.waitForIdle()
        assertEquals(List(2) { HapticFeedbackType.SegmentFrequentTick }, haptics.performed)
    }
}
