package app.baniforall.maala

import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import app.baniforall.TestData
import app.baniforall.data.MaalaSound
import app.baniforall.data.SettingsRepository
import app.baniforall.ui.maala.MaalaScreen
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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

    @Test
    fun `the speaker offers Tick (the default), Pop and Off, and the pick is saved`() = runBlocking<Unit> {
        val settings = SettingsRepository(TestData.context)
        settings.restore(emptyMap())
        val speaker = compose.onNodeWithContentDescription("Bead sound")
        speaker.performClick()
        compose.onNodeWithText("Tick").assertIsSelected()

        // Picking a sound keeps the menu open, to compare them.
        compose.onNodeWithText("Pop").performClick()
        compose.waitUntil(5_000) { runBlocking { settings.maalaSound.first() } == MaalaSound.POP }
        compose.onNodeWithText("Pop").assertIsSelected()
        compose.onNodeWithText("Tick").assertIsNotSelected()

        // Off closes it.
        compose.onNodeWithText("Off").performClick()
        compose.waitUntil(5_000) { runBlocking { settings.maalaSound.first() } == null }
        compose.onNodeWithText("Off").assertDoesNotExist()
        pull()
        compose.onNodeWithText("1").assertExists()

        // A tap elsewhere closes it too, and pulls no bead.
        speaker.performClick()
        compose.onNodeWithText("Off").assertIsSelected()
        compose.onRoot().performTouchInput { click(center) }
        compose.onNodeWithText("Off").assertDoesNotExist()
        compose.onNodeWithText("1").assertExists()
        settings.restore(emptyMap())
    }

    @Test
    fun `sound turned off before there was a choice stays off`() = runBlocking<Unit> {
        val settings = SettingsRepository(TestData.context)
        settings.restore(mapOf("maala_sound" to false))
        assertNull(settings.maalaSound.first())
        settings.restore(mapOf("maala_sound" to true))
        assertEquals(MaalaSound.TICK, settings.maalaSound.first())
        settings.restore(emptyMap())
    }

    @Test
    fun `the hand button moves the strip to the other side, and pulls still count`() {
        val strip = compose.onNodeWithContentDescription("Pull a bead")
        val half = compose.onRoot().getBoundsInRoot().right / 2
        assertTrue("strip on the right", strip.getBoundsInRoot().left > half)

        compose.onNodeWithContentDescription("Pull with the left thumb").performClick()
        // The setting is saved on a background thread, which waitForIdle doesn't wait for.
        compose.waitUntil("strip on the left", 5_000) { strip.getBoundsInRoot().right < half }
        pull()
        compose.onNodeWithText("1").assertExists()

        // Back to the right hand (the setting is saved, and other tests start right-handed).
        compose.onNodeWithContentDescription("Pull with the right thumb").performClick()
        compose.waitUntil("strip on the right again", 5_000) { strip.getBoundsInRoot().left > half }
    }
}
