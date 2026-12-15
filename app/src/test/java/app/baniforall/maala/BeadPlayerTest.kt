package app.baniforall.maala

import app.baniforall.R
import app.baniforall.TestData
import app.baniforall.ui.maala.BeadMixer
import app.baniforall.ui.maala.readWav
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.math.abs

/** The maala's bead sounds: every bead is the same samples, whole, with silence between. */
@RunWith(RobolectricTestRunner::class)
class BeadPlayerTest {
    private fun sound(id: Int) = readWav(TestData.context.resources.openRawResource(id).use { it.readBytes() })
    private val pop = sound(R.raw.bead_pop)
    private val tick = sound(R.raw.bead_tick_high)

    /** Renders [chunks] chunks of 240 samples (5 ms), as the player does. */
    private fun BeadMixer.run(chunks: Int): ShortArray =
        (0 until chunks).flatMap { ShortArray(240).also(::render).asList() }.toShortArray()

    @Test
    fun `the sounds are read whole`() {
        assertEquals(1152, pop.size) // 24 ms at 48 kHz
        assertEquals(2160, tick.size) // 45 ms
    }

    @Test
    fun `the pop starts and ends in silence, so it can't click`() {
        assertTrue(abs(pop.first().toInt()) < 50 && abs(pop.last().toInt()) < 50)
    }

    @Test
    fun `50 beads in a row all sound the same`() {
        val mixer = BeadMixer()
        repeat(50) {
            mixer.play(pop)
            val heard = mixer.run(16) // 80 ms, the quickest beads can be
            assertArrayEquals(pop, heard.copyOf(pop.size))
            assertTrue(heard.drop(pop.size).all { it == 0.toShort() })
        }
    }

    @Test
    fun `a sound is never cut short by the next one`() {
        val mixer = BeadMixer()
        mixer.play(tick)
        val start = mixer.run(2)
        mixer.play(pop)
        assertArrayEquals(tick + pop, (start + mixer.run(20)).copyOf(tick.size + pop.size))
    }

    @Test
    fun `silence when nothing is played, or it was cleared`() {
        val mixer = BeadMixer()
        assertTrue(mixer.run(4).all { it == 0.toShort() })
        mixer.play(pop)
        mixer.clear()
        assertTrue(mixer.run(4).all { it == 0.toShort() })
    }
}
