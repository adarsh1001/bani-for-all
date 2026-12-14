package app.baniforall.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.ui.NavDisplay
import app.baniforall.ui.navigation.OPEN_DURATION
import app.baniforall.ui.navigation.BACK_DURATION
import app.baniforall.ui.navigation.NavMotion
import app.baniforall.ui.navigation.NavMotionKind
import app.baniforall.ui.navigation.backTransition
import app.baniforall.ui.navigation.forwardTransition
import app.baniforall.ui.navigation.navSlideDecorator
import app.baniforall.ui.navigation.pageSettled
import app.baniforall.ui.navigation.predictiveBackTransition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Opening a page and going back with the back button move the pages by
 * fractions of a pixel (Compose's own slides step in whole pixels, which
 * showed as jitter in the slow end of the curve), along the same paths as
 * before: in from the right over the current page, which drifts a quarter
 * of the screen left, and the exact reverse going back.
 */
@RunWith(RobolectricTestRunner::class)
class PageSlideTest {
    @get:Rule
    val compose = createComposeRule()

    private val backStack = mutableStateListOf("home")

    /** Each page's latest [pageSettled]. */
    private val settled = mutableMapOf<String, Boolean>()

    private fun setUp() {
        compose.setContent {
            val motion = remember { NavMotion() }
            NavDisplay(
                backStack = backStack,
                onBack = { backStack.removeLastOrNull() },
                entryDecorators = listOf(remember(motion) { navSlideDecorator(motion) }),
                transitionSpec = { motion.kind = NavMotionKind.Forward; forwardTransition(true) },
                popTransitionSpec = { motion.kind = NavMotionKind.Back; backTransition(true) },
                predictivePopTransitionSpec = { motion.kind = NavMotionKind.PredictiveBack; predictiveBackTransition(true) },
                entryProvider = { key ->
                    NavEntry(key) {
                        settled[key] = pageSettled()
                        Box(Modifier.fillMaxSize().testTag(key))
                    }
                },
            )
        }
        compose.waitForIdle()
    }

    private fun x(tag: String): Float? = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().firstOrNull()?.positionInRoot?.x

    private val width get() = compose.onNodeWithTag(backStack.last()).fetchSemanticsNode().size.width.toFloat()

    /** Runs a page change frame by frame, recording both pages' positions. */
    private fun play(change: () -> Unit, vararg tags: String): List<List<Float?>> {
        compose.mainClock.autoAdvance = false
        compose.runOnIdle(change)
        val frames = mutableListOf<List<Float?>>()
        // Enough 16 ms frames for the longer motion, plus a few to see it rest.
        repeat(maxOf(OPEN_DURATION, BACK_DURATION) / 16 + 6) {
            compose.mainClock.advanceTimeByFrame()
            frames += tags.map { x(it) }
        }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        return frames
    }

    private fun isWholePixel(v: Float) = abs(v - v.roundToInt()) < 0.01f

    @Test
    fun `opening slides the new page in from the right by fractions of a pixel`() {
        setUp()
        val w = width
        val frames = play({ backStack.add("page") }, "page", "home")
        val page = frames.mapNotNull { it[0] }
        val home = frames.mapNotNull { it[1] }

        // In from the right, steadily, to rest at 0.
        assertTrue("starts off to the right: ${page.first()}", page.first() > 0f && page.first() <= w)
        assertTrue("never moves back: $page", page.zipWithNext().all { (a, b) -> b <= a })
        assertEquals(0f, page.last(), 0.01f)
        // Mid-slide it sits between pixels, not on them.
        val moving = page.filter { it > 0.5f }
        assertTrue("whole pixels only: $moving", moving.count { !isWholePixel(it) } >= moving.size / 2)

        // The page underneath drifts left, towards a quarter of the screen, until it's taken away.
        assertTrue("home drifts left: $home", home.isNotEmpty() && home.all { it <= 0f } && home.last() < -w / 8)
        assertTrue("home stays above -w/4: $home", home.all { it >= -w / 4 - 0.5f })
        assertEquals("home is gone once covered", null, x("home"))
    }

    @Test
    fun `the back button is the exact reverse`() {
        setUp()
        compose.runOnIdle { backStack.add("page") }
        compose.waitForIdle()
        val w = width
        val frames = play({ backStack.removeLastOrNull() }, "page", "home")
        val page = frames.mapNotNull { it[0] }
        val home = frames.mapNotNull { it[1] }

        // The page leaves to the right, staying on screen until it has gone.
        assertTrue("page slides right: $page", page.isNotEmpty() && page.zipWithNext().all { (a, b) -> b >= a })
        assertTrue("page reaches the right edge: ${page.last()}", page.last() > w * 0.9f)
        assertEquals("page is gone after", null, x("page"))

        // Home comes back from a quarter-screen left, to rest at 0.
        assertTrue("home starts left: ${home.first()}", home.first() < 0f && home.first() >= -w / 4 - 0.5f)
        assertTrue("home never moves back: $home", home.zipWithNext().all { (a, b) -> b >= a })
        assertEquals(0f, home.last(), 0.01f)
        val moving = home.filter { it < -0.5f }
        assertTrue("whole pixels only: $moving", moving.count { !isWholePixel(it) } >= moving.size / 2)
    }

    @Test
    fun `a page is settled only once it has stopped sliding`() {
        setUp()
        compose.mainClock.autoAdvance = false
        compose.runOnIdle { backStack.add("page") }
        val during = mutableListOf<Boolean?>()
        repeat(10) {
            compose.mainClock.advanceTimeByFrame()
            during += settled["page"]
        }
        // Search raises the system keyboard on this: never while sliding in.
        assertTrue("settled while sliding: $during", during.none { it == true })
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        assertEquals(true, settled["page"])
    }
}
