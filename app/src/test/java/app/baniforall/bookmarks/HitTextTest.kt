package app.baniforall.bookmarks

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import app.baniforall.TestData
import app.baniforall.ui.components.HitText
import kotlinx.coroutines.runBlocking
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
    fun `Recent leaves the source out`() {
        compose.setContent { MaterialTheme { Column { HitText(hit, showSource = false) } } }
        compose.onNodeWithText(hit.sourceAndAng).assertDoesNotExist()
    }
}
