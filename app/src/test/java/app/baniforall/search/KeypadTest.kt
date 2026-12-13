package app.baniforall.search

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import app.baniforall.ui.search.GurmukhiKeypad
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The Gurmukhi keypad: every key types and clicks like a keyboard; holding delete clears. */
@RunWith(RobolectricTestRunner::class)
class KeypadTest {
    @get:Rule
    val compose = createComposeRule()

    private val performed = mutableListOf<HapticFeedbackType>()
    private val typed = StringBuilder()
    private var deletes = 0
    private var clears = 0
    private var hides = 0

    @Before
    fun setUp() {
        val recorder = object : HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
                performed += hapticFeedbackType
            }
        }
        compose.setContent {
            CompositionLocalProvider(LocalHapticFeedback provides recorder) {
                MaterialTheme {
                    GurmukhiKeypad(
                        onLetter = { typed.append(it) },
                        onBackspace = { deletes++ },
                        onClear = { clears++ },
                        onHide = { hides++ },
                    )
                }
            }
        }
    }

    @Test
    fun `letters and digits type and click`() {
        compose.onNodeWithText("ਨ").performClick()
        compose.onNodeWithText("ਛ").performClick()
        compose.onNodeWithText("੧").performClick()
        compose.waitForIdle()
        assertEquals("ਨਛ੧", typed.toString())
        assertEquals(List(3) { HapticFeedbackType.KeyboardTap }, performed)
    }

    @Test
    fun `delete and hide click too`() {
        compose.onNodeWithContentDescription("Delete").performClick()
        compose.onNodeWithContentDescription("Hide keyboard").performClick()
        compose.waitForIdle()
        assertEquals(1 to 1, deletes to hides)
        assertEquals(List(2) { HapticFeedbackType.KeyboardTap }, performed)
    }

    @Test
    fun `holding delete clears the whole query with a heavier click, deleting nothing letter by letter`() {
        compose.onNodeWithContentDescription("Delete").performTouchInput { longClick() }
        compose.waitForIdle()
        assertEquals(1, clears)
        assertEquals(0, deletes)
        assertEquals(listOf(HapticFeedbackType.KeyboardTap, HapticFeedbackType.LongPress), performed)
    }
}
