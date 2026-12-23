package app.baniforall.bookmarks

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.layout.LastBaseline
import androidx.compose.ui.test.getAlignmentLinePosition
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import app.baniforall.TestData
import app.baniforall.ui.components.AppTextScale
import app.baniforall.ui.components.HitText
import app.baniforall.ui.components.withoutVishraams
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** A shabad's line as bookmark folders and search results both show it. */
@RunWith(RobolectricTestRunner::class)
class HitTextTest {
    @get:Rule
    val compose = createComposeRule()

    private val hit = runBlocking { TestData.gurbani().linesAsHits(listOf("NBGW")).single() }

    @Test
    fun `it shows the source and Ang under the line`() {
        compose.setContent { MaterialTheme { Column { HitText(hit) } } }
        compose.onNodeWithText(hit.sourceAndAng).assertExists()
    }

    @Test
    fun `lists name the source in full as search does, only the filter pills shorten it`() = runBlocking<Unit> {
        val gurbani = TestData.gurbani()
        val line = gurbani.angLines("SGGS", 1).first()
        assertEquals("Sri Guru Granth Sahib", gurbani.linesAsHits(listOf(line.id)).single().sourceNameLatn)
        assertEquals("Guru Granth Sahib", gurbani.searchSources().first { it.id == "SGGS" }.nameLatn)
    }

    @Test
    fun `Recent leaves the source out`() {
        compose.setContent { MaterialTheme { Column { HitText(hit, showSource = false) } } }
        compose.onNodeWithText(hit.sourceAndAng).assertDoesNotExist()
    }

    /**
     * From the gurbani's letters to the source's text box, at app text size
     * [scale]. [expected] is what home's Recent searches have there on a phone:
     * Sant Lipi's descent (0.532) at 21sp, which Android's font scaling makes
     * 21, 22.65 and 24.3dp. In numbers, as Robolectric doesn't lay out text
     * with the font's real metrics.
     */
    private fun assertGap(scale: Float, expected: Float) {
        compose.setContent { MaterialTheme { AppTextScale(scale) { Column { HitText(hit) } } } }
        val line = compose.onNodeWithText(withoutVishraams(hit.gurmukhi))
        val letters = line.getUnclippedBoundsInRoot().top + line.getAlignmentLinePosition(LastBaseline)
        val source = compose.onNodeWithText(hit.sourceAndAng).getUnclippedBoundsInRoot().top
        assertEquals(expected, (source - letters).value, 0.6f)
    }

    @Test
    fun `the source sits as far under the line as on home`() = assertGap(1f, 11.2f)

    @Test
    fun `and a little further at Medium app text`() = assertGap(1.15f, 12.05f)

    @Test
    fun `and further still at Large`() = assertGap(1.3f, 12.9f)
}
