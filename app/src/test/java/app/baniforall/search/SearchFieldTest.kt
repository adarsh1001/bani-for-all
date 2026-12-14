package app.baniforall.search

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.TextRange
import app.baniforall.ui.search.InputMode
import app.baniforall.ui.search.QueryField
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The search box's cursor: after the last letter, also when coming back from a shabad. */
@RunWith(RobolectricTestRunner::class)
class SearchFieldTest {
    @get:Rule
    val compose = createComposeRule()

    private var query by mutableStateOf("")

    private fun show(mode: InputMode) = compose.setContent {
        MaterialTheme {
            QueryField(
                query,
                mode,
                readOnly = mode == InputMode.Gurmukhi,
                showKeyboard = false,
                pageSettled = true,
                onTap = {},
                onChange = { query = it },
            )
        }
    }

    private fun selection(text: String): TextRange =
        compose.onNodeWithText(text).fetchSemanticsNode().config[SemanticsProperties.TextSelectionRange]

    @Test
    fun `coming back to a search, the cursor is after the last letter`() {
        query = "ncr" // the box is drawn again with the earlier search
        show(InputMode.Latin)
        assertEquals(TextRange(3), selection("ncr"))
    }

    @Test
    fun `typing goes to the end, and Clear empties the box`() {
        query = "nc"
        show(InputMode.Latin)
        compose.onNodeWithText("nc").performTextInput("r")
        compose.waitForIdle()
        assertEquals("ncr", query)
        assertEquals(TextRange(3), selection("ncr"))
        query = "" // Clear
        compose.waitForIdle()
        query = "ab" // and a new search
        compose.waitForIdle()
        assertEquals(TextRange(2), selection("ab"))
    }

    @Test
    fun `letters from the Gurmukhi keypad put the cursor after them`() {
        query = "ਨ"
        show(InputMode.Gurmukhi)
        query = "ਨਛਰ"
        compose.waitForIdle()
        assertEquals(TextRange(3), selection("ਨਛਰ"))
    }
}
