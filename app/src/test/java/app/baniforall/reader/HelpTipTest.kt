package app.baniforall.reader

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.baniforall.ui.components.HelpTip
import app.baniforall.ui.components.VISHRAAM_HELP
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Reader settings' Color vishraams: its explanation shows only when (?) is tapped. */
@RunWith(RobolectricTestRunner::class)
class HelpTipTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `the vishraam explanation shows when (?) is tapped`() {
        compose.setContent { MaterialTheme { HelpTip("color vishraams", VISHRAAM_HELP) } }
        compose.onNodeWithText(VISHRAAM_HELP).assertDoesNotExist()
        compose.onNodeWithContentDescription("About color vishraams").performClick()
        compose.waitForIdle()
        compose.onNodeWithText(VISHRAAM_HELP).assertIsDisplayed()
    }
}
