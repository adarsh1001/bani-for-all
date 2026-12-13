package app.baniforall.maala

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import app.baniforall.ui.maala.MaalaScreen
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The simran maala's screen, driven by swipes on the thumb's strip, as a thumb would. */
@RunWith(RobolectricTestRunner::class)
class MaalaScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Before
    fun setUp() {
        compose.setContent { MaalaScreen(onBack = {}) }
    }

    private fun pull() = compose.onNodeWithContentDescription("Pull a bead").performTouchInput { swipeDown() }

    @Test
    fun `it starts from 0, round 1`() {
        compose.onNodeWithText("0").assertExists()
        compose.onNodeWithText("of 27").assertExists()
        compose.onNodeWithText("Round 1").assertExists()
        compose.onNodeWithText("Pull a bead down with your thumb").assertExists()
    }

    @Test
    fun `a pull down counts one bead`() {
        pull()
        compose.onNodeWithText("1").assertExists()
        compose.onNodeWithText("Pull a bead down with your thumb").assertDoesNotExist()
    }

    @Test
    fun `a pull up counts nothing`() {
        compose.onNodeWithContentDescription("Pull a bead").performTouchInput { swipeUp() }
        compose.onNodeWithText("0").assertExists()
    }

    @Test
    fun `each pull is one bead`() {
        repeat(3) { pull() }
        compose.onNodeWithText("3").assertExists()
    }

    @Test
    fun `after 27 beads the round is complete, and the next pull starts round 2`() {
        repeat(27) { pull() }
        compose.onNodeWithText("27").assertExists()
        compose.onNodeWithText("Round 1 complete").assertExists()
        pull()
        compose.onNodeWithText("1").assertExists()
        compose.onNodeWithText("Round 2").assertExists()
    }

    @Test
    fun `reset starts the count again`() {
        repeat(2) { pull() }
        compose.onNodeWithContentDescription("Start the count again").performClick()
        compose.onNodeWithText("0").assertExists()
        compose.onNodeWithText("Round 1").assertExists()
    }
}
