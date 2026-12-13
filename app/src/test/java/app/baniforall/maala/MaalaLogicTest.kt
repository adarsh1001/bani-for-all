package app.baniforall.maala

import app.baniforall.ui.maala.BEADS
import app.baniforall.ui.maala.MaalaCount
import app.baniforall.ui.maala.PullTracker
import app.baniforall.ui.maala.SLOTS
import app.baniforall.ui.maala.beadPlace
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI

/** The simran maala's rules: the count, one bead per downward pull, and the beads' places. */
class MaalaLogicTest {
    @Test
    fun `a round is 27 beads, then the next round starts at 1`() {
        var count = MaalaCount()
        assertEquals(MaalaCount(0, 1), count)
        repeat(26) { count = count.pulled() }
        assertFalse(count.roundComplete)
        count = count.pulled()
        assertEquals(MaalaCount(27, 1), count)
        assertTrue(count.roundComplete)
        assertEquals(MaalaCount(1, 2), count.pulled())
    }

    @Test
    fun `a bead counts once the thumb has moved one bead's length down`() {
        val pull = PullTracker(pullLength = 30f)
        pull.down()
        assertEquals(0.5f, pull.move(15f, 0), 0.001f)
        assertFalse(pull.counted)
        pull.move(15f, 10)
        assertTrue(pull.counted)
        assertTrue(pull.finished)
    }

    @Test
    fun `pulling up never counts`() {
        val pull = PullTracker(30f)
        pull.down()
        assertEquals(0f, pull.move(-100f, 0), 0.001f)
        assertFalse(pull.counted)
        // Back down from there needs the whole length again.
        pull.move(100f, 10)
        assertFalse(pull.counted)
    }

    @Test
    fun `one bead per pull, however far the thumb goes`() {
        val pull = PullTracker(30f)
        pull.down()
        pull.move(30f, 0)
        assertTrue(pull.counted)
        pull.move(300f, 10)
        assertTrue(pull.finished) // the rest of the touch is ignored
        pull.down() // lift and pull again: a new bead
        assertFalse(pull.counted)
        pull.move(30f, 500)
        assertTrue(pull.counted)
    }

    @Test
    fun `letting go too soon counts nothing`() {
        val pull = PullTracker(30f)
        pull.down()
        pull.move(29f, 0)
        assertFalse(pull.counted)
        assertFalse(pull.finished)
    }

    @Test
    fun `a second count within 80 ms is a touch glitch, not a bead`() {
        val pull = PullTracker(30f)
        pull.down(); pull.move(30f, 1_000)
        assertTrue(pull.counted)
        pull.down(); pull.move(30f, 1_050)
        assertFalse(pull.counted)
        pull.down(); pull.move(30f, 1_200)
        assertTrue(pull.counted)
    }

    @Test
    fun `the beads sit after the guru bead, which keeps the top`() {
        val step = (2 * PI / SLOTS).toFloat()
        val top = (-PI / 2).toFloat()
        for (i in 0 until BEADS) {
            val place = beadPlace(i, 0f)
            assertEquals(top + (i + 1) * step, place.angle, 0.0001f)
            assertEquals(1f, place.alpha, 0f)
        }
    }

    @Test
    fun `pulling a bead turns every bead one place clockwise`() {
        val step = (2 * PI / SLOTS).toFloat()
        for (i in 0 until BEADS - 1) {
            assertEquals(beadPlace(i, 0f).angle + step, beadPlace(i, 1f).angle, 0.0001f)
        }
    }

    @Test
    fun `the last bead slips behind the guru bead and out the other side`() {
        val last = BEADS - 1
        val top = (-PI / 2).toFloat()
        val step = (2 * PI / SLOTS).toFloat()
        // Halfway through the step it's hidden behind the guru bead at the top.
        val hidden = beadPlace(last, 0.5f)
        assertEquals(0f, hidden.alpha, 0.0001f)
        assertSamePlace(top, hidden.angle)
        // A full step later it's the first bead after the guru bead, fully visible.
        val out = beadPlace(last, 1f)
        assertEquals(1f, out.alpha, 0.0001f)
        assertSamePlace(top + step, out.angle)
    }

    /** Two angles for the same spot on the ring (e.g. −90° and 270°). */
    private fun assertSamePlace(expected: Float, actual: Float) {
        assertEquals(kotlin.math.cos(expected), kotlin.math.cos(actual), 0.0001f)
        assertEquals(kotlin.math.sin(expected), kotlin.math.sin(actual), 0.0001f)
    }
}
