package app.baniforall.reader

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.baniforall.data.db.SearchHit
import app.baniforall.ui.reader.AshtpadiButton
import app.baniforall.ui.reader.PageTurnButtons
import app.baniforall.ui.reader.ShabadTurnButtons
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Previous / Next after an Ang page, a shabad or a Sukhmani Sahib ashtpadi, its ashtpadi button, and where a line is from. */
@RunWith(RobolectricTestRunner::class)
class PageTurnButtonsTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `Previous and Next turn the page, and a missing side shows nothing`() {
        val turned = mutableListOf<String>()
        compose.setContent {
            MaterialTheme {
                PageTurnButtons(previous = null, onPrevious = { turned += "prev" }, next = "Ang 2", onNext = { turned += "next" })
            }
        }
        compose.onNodeWithText("Ang 2").performClick()
        compose.onNodeWithText("Ang 0").assertDoesNotExist()
        assertEquals(listOf("next"), turned)
    }

    @Test
    fun `a shabad's Previous and Next are arrows, with no words on screen`() {
        val turned = mutableListOf<String>()
        compose.setContent {
            MaterialTheme {
                ShabadTurnButtons(onPrevious = { turned += "prev" }, onNext = { turned += "next" })
            }
        }
        compose.onNodeWithText("Previous").assertDoesNotExist()
        compose.onNodeWithText("Next").assertDoesNotExist()
        compose.onNodeWithContentDescription("Previous shabad").performClick()
        compose.onNodeWithContentDescription("Next shabad").performClick()
        assertEquals(listOf("prev", "next"), turned)
    }

    @Test
    fun `at the very last shabad there is no Next`() {
        compose.setContent { MaterialTheme { ShabadTurnButtons(onPrevious = {}, onNext = null) } }
        compose.onNodeWithContentDescription("Previous shabad").assertExists()
        compose.onNodeWithContentDescription("Next shabad").assertDoesNotExist()
    }

    @Test
    fun `Sukhmani Sahib's last page offers Start from 1`() {
        var started = false
        compose.setContent {
            MaterialTheme {
                PageTurnButtons(previous = "Ashtpadi 23", onPrevious = {}, next = "Start from 1", onNext = { started = true }, nextArrow = false)
            }
        }
        compose.onNodeWithText("Ashtpadi 23").assertExists()
        compose.onNodeWithText("Start from 1").performClick()
        assertEquals(true, started)
    }

    @Test
    fun `Sukhmani Sahib's ashtpadi is a button that opens Go to`() {
        var opened = 0
        compose.setContent { MaterialTheme { AshtpadiButton(9) { opened++ } } }
        compose.onNodeWithText("Ashtpadi 9").assertExists()
        compose.onNodeWithContentDescription("Ashtpadi 9. Go to another ashtpadi").assertHasClickAction().performClick()
        assertEquals(1, opened)
        // Not padded to 48dp: that left a big gap under the Gurmukhi title.
        val height = compose.onNodeWithContentDescription("Ashtpadi 9. Go to another ashtpadi").getUnclippedBoundsInRoot().height
        assertTrue("pill is $height tall", height < 40.dp)
    }

    @Test
    fun `a line shows its source and Ang, as far as known`() {
        fun hit(source: String?, page: Int?) = SearchHit("L", "S", "ਸਚੁ", null, page, null, source)
        assertEquals("Sri Guru Granth Sahib · Ang 1194", hit("Sri Guru Granth Sahib", 1194).sourceAndAng)
        assertEquals("Vaaran Bhai Gurdas", hit("Vaaran Bhai Gurdas", null).sourceAndAng)
        assertEquals("", hit(null, null).sourceAndAng)
    }
}
