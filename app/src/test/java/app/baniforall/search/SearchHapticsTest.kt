package app.baniforall.search

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.baniforall.ui.search.InputMode
import app.baniforall.ui.search.ModeSwitch
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The search bar's ਗੁਰਮੁਖੀ / ABC switch clicks when the mode changes. */
@RunWith(RobolectricTestRunner::class)
class SearchHapticsTest {
    @get:Rule
    val compose = createComposeRule()

    private val performed = mutableListOf<HapticFeedbackType>()
    private val recorder = object : HapticFeedback {
        override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
            performed += hapticFeedbackType
        }
    }

    @Test
    fun `switching between Gurmukhi and ABC clicks, tapping the one already on doesn't`() {
        var mode by mutableStateOf(InputMode.Gurmukhi)
        compose.setContent {
            CompositionLocalProvider(LocalHapticFeedback provides recorder) {
                MaterialTheme { ModeSwitch(mode) { mode = it } }
            }
        }
        compose.onNodeWithText("ABC").performClick()
        assertEquals(InputMode.Latin, mode)
        compose.onNodeWithText("ABC").performClick() // already on
        compose.onNodeWithText("ਗੁਰਮੁਖੀ").performClick()
        assertEquals(InputMode.Gurmukhi, mode)
        assertEquals(List(2) { HapticFeedbackType.VirtualKey }, performed)
    }
}
