package app.baniforall.banis

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import app.baniforall.TestData
import app.baniforall.data.SettingsRepository
import app.baniforall.data.db.BaniEntity
import app.baniforall.ui.home.OtherBanisList
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/** More banis: pinning banis to the top. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE) // real text widths, for the wrapping test
class PinnedBanisTest {
    @get:Rule
    val compose = createComposeRule()

    private val settings = SettingsRepository(TestData.context)
    private val long = "Sri Guru Granth Sahib Paath Bhog (Mundavnni)"
    private val banis = listOf(
        BaniEntity("ASKV", "Asa Ki Var", "ਆਸਾ ਕੀ ਵਾਰ", 0),
        BaniEntity("MDVI", long, "ਸ੍ਰੀ ਗੁਰੂ ਗ੍ਰੰਥ ਸਾਹਿਬ ਦੇ ਪਾਠ ਦਾ ਭੋਗ (ਮੁੰਦਾਵਣੀ)", 1),
        BaniEntity("SKMI", "Sukhmani Sahib", "ਸੁਖਮਨੀ ਸਾਹਿਬ", 2),
    )
    private var pinned by mutableStateOf(emptyList<String>())
    private val opened = mutableListOf<String>()

    @Before
    fun setUp() = runBlocking<Unit> { settings.restore(emptyMap()) }

    private fun show(width: Int = 320) = compose.setContent {
        MaterialTheme {
            Column(Modifier.width(width.dp)) {
                OtherBanisList(banis, pinned, { opened += it }, { pinned = if (it in pinned) pinned - it else pinned + it })
            }
        }
    }

    private fun top(text: String) = compose.onNodeWithText(text, useUnmergedTree = true).getUnclippedBoundsInRoot().top

    @Test
    fun `pins are saved in the order pinned, and a second tap unpins`() = runBlocking<Unit> {
        settings.togglePinnedBani("SKMI")
        settings.togglePinnedBani("ASKV")
        assertEquals(listOf("SKMI", "ASKV"), settings.pinnedBanis.first())
        assertEquals(listOf("SKMI", "ASKV"), settings.cachedPinnedBanis())
        settings.togglePinnedBani("SKMI")
        assertEquals(listOf("ASKV"), settings.pinnedBanis.first())
        settings.togglePinnedBani("ASKV")
        assertEquals(emptyList<String>(), settings.pinnedBanis.first())
    }

    @Test
    fun `a backup brings the pins back`() = runBlocking<Unit> {
        settings.togglePinnedBani("SKMI")
        settings.togglePinnedBani("ASKV")
        val saved = settings.backupValues()
        settings.restore(emptyMap())
        assertEquals(emptyList<String>(), settings.cachedPinnedBanis())
        settings.restore(saved)
        assertEquals(listOf("SKMI", "ASKV"), settings.pinnedBanis.first())
    }

    @Test
    fun `the titles show only once something is pinned`() {
        show()
        compose.onNodeWithText("Pinned").assertDoesNotExist()
        compose.onNodeWithText("Other banis").assertDoesNotExist()

        compose.onNodeWithContentDescription("Pin Sukhmani Sahib").performClick()
        compose.onNodeWithText("Pinned").assertIsDisplayed()
        compose.onNodeWithText("Other banis").assertIsDisplayed()
        // Moved above the rest, and (one node found) not shown twice.
        assertTrue(top("Sukhmani Sahib") < top("Other banis"))
        assertTrue(top("Asa Ki Var") > top("Other banis"))
        assertEquals(emptyList<String>(), opened) // the pin doesn't open the bani

        compose.onNodeWithContentDescription("Unpin Sukhmani Sahib").performClick()
        compose.onNodeWithText("Pinned").assertDoesNotExist()
        assertTrue(top("Sukhmani Sahib") > top("Asa Ki Var"))
    }

    @Test
    fun `the first pinned stays on top, each later one goes below it`() {
        show()
        compose.onNodeWithContentDescription("Pin Sukhmani Sahib").performClick()
        compose.onNodeWithContentDescription("Pin Asa Ki Var").performClick()
        assertTrue(top("Sukhmani Sahib") < top("Asa Ki Var"))
        assertTrue(top("Asa Ki Var") < top("Other banis"))
    }

    @Test
    fun `pinning and unpinning glide the row to its place instead of jumping`() {
        show()
        fun glides(pin: String) {
            val from = top("Sukhmani Sahib")
            compose.mainClock.autoAdvance = false
            compose.onNodeWithContentDescription(pin).performClick()
            val steps = List(40) { compose.mainClock.advanceTimeByFrame(); top("Sukhmani Sahib") }
            compose.mainClock.autoAdvance = true
            compose.waitForIdle()
            val to = top("Sukhmani Sahib")
            assertTrue("it moves", from != to)
            val between = steps.filter { it > minOf(from, to) + 1.dp && it < maxOf(from, to) - 1.dp }
            assertTrue("only ${between.size} steps on the way", between.distinct().size > 8)
            // One way all along, up or down: no bounce, no flicker back.
            assertEquals(if (to < from) steps.sortedDescending() else steps.sorted(), steps)
        }
        glides("Pin Sukhmani Sahib")
        glides("Unpin Sukhmani Sahib")
    }

    @Test
    fun `tapping a row opens its bani, pinned or not`() {
        pinned = listOf("SKMI")
        show()
        compose.onNodeWithText("Sukhmani Sahib", useUnmergedTree = true).performClick()
        compose.onNodeWithText("Asa Ki Var", useUnmergedTree = true).performClick()
        assertEquals(listOf("SKMI", "ASKV"), opened)
    }

    @Test
    fun `a name long enough to wrap stops before the pin`() {
        show(width = 240)
        val pin = compose.onNodeWithContentDescription("Pin $long").getUnclippedBoundsInRoot()
        for (name in listOf(long, banis[1].nameGuru)) {
            val text = compose.onNodeWithText(name, useUnmergedTree = true).getUnclippedBoundsInRoot()
            assertTrue("$name runs under the pin", text.right <= pin.left)
            assertTrue("$name should wrap here", text.bottom - text.top > (if (name == long) 30.dp else 45.dp))
        }
        assertTrue(pin.right <= 240.dp)
    }

    @Test
    fun `a pinned bani no longer in the data is skipped`() {
        pinned = listOf("GONE")
        show()
        compose.onNodeWithText("Pinned").assertDoesNotExist()
    }
}
