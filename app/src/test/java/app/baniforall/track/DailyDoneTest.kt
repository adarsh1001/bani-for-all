package app.baniforall.track

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import app.baniforall.data.user.DailyPaathEntity
import app.baniforall.ui.track.DayHeader
import app.baniforall.ui.track.doneOn
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Daily paath: each day's header shows how many paaths are done, and a finished day. */
@RunWith(RobolectricTestRunner::class)
class DailyDoneTest {
    @get:Rule
    val compose = createComposeRule()

    private val paaths = (1L..3L).map { DailyPaathEntity(id = it, title = "P$it", color = 0, createdAt = 0) }

    @Test
    fun `a day counts only its own ticks of the paaths on the list`() {
        val ticks = setOf(1L to 100L, 2L to 100L, 3L to 99L, 9L to 100L) // paath 9 was deleted
        assertEquals(2, doneOn(paaths, ticks, 100L))
        assertEquals(1, doneOn(paaths, ticks, 99L))
        assertEquals(0, doneOn(paaths, ticks, 98L))
    }

    @Test
    fun `a day with every paath ticked says all done, others how far they got`() {
        compose.setContent {
            MaterialTheme {
                androidx.compose.foundation.layout.Row {
                    DayHeader(14, "Mon", "Today", isToday = true, done = 2, total = 3)
                    DayHeader(13, "Sun", "Sunday 13", isToday = false, done = 3, total = 3)
                }
            }
        }
        compose.onNodeWithContentDescription("Today, 2 of 3 done").assertExists()
        compose.onNodeWithContentDescription("Sunday 13, all done").assertExists()
    }
}
