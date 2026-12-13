package app.baniforall.track

import app.baniforall.TestData
import app.baniforall.data.TrackRepository
import app.baniforall.data.user.UserDatabase
import app.baniforall.ui.track.DaswandState
import app.baniforall.data.Money
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Daswand: set up once, a balance made only of entries, below zero allowed. */
@RunWith(RobolectricTestRunner::class)
class DaswandTest {
    private lateinit var db: UserDatabase
    private lateinit var track: TrackRepository
    private val day = 20_000L

    @Before
    fun setUp() {
        db = TestData.userDatabase()
        track = TrackRepository { db }
    }

    @After
    fun tearDown() = db.close()

    private suspend fun balance() = DaswandState(Money("INR"), track.daswandEntries.first()).balance

    @Test
    fun `not set up at first`() = runBlocking {
        assertNull(track.daswand.first())
        assertTrue(track.daswandEntries.first().isEmpty())
    }

    @Test
    fun `setting up picks the currency once, with the starting amount as the first entry`() = runBlocking {
        track.setUpDaswand("INR", 10_000_00, day)
        track.setUpDaswand("USD", 5_00, day) // a second time changes nothing
        assertEquals("INR", track.daswand.first()?.currency)
        val start = track.daswandEntries.first().single()
        assertTrue(start.isStart)
        assertEquals(10_000_00L, start.amount)
    }

    @Test
    fun `a starting amount of 0 is fine`() = runBlocking {
        track.setUpDaswand("INR", 0, day)
        assertEquals(0L, balance())
    }

    @Test
    fun `the balance is what's set aside minus what's given`() = runBlocking {
        track.setUpDaswand("INR", 10_000_00, day - 60)
        track.addDaswandEntry(4_500_00, day - 30, "10% of salary")
        track.addDaswandEntry(-5_000_00, day - 20, "Gurdwara Bangla Sahib")
        track.addDaswandEntry(-2_100_50, day - 10, null)
        assertEquals(7_399_50L, balance())
    }

    @Test
    fun `giving more than set aside goes below zero`() = runBlocking {
        track.setUpDaswand("INR", 1_000_00, day)
        track.addDaswandEntry(-3_000_00, day, null)
        assertEquals(-2_000_00L, balance())
    }

    @Test
    fun `entries are newest first by their date, then in the order entered`() = runBlocking {
        track.setUpDaswand("INR", 100, day - 100)
        track.addDaswandEntry(1, day, "first today")
        track.addDaswandEntry(2, day - 50, "backdated")
        track.addDaswandEntry(3, day, "second today")
        assertEquals(
            listOf("second today", "first today", "backdated", null),
            track.daswandEntries.first().map { it.note },
        )
    }

    @Test
    fun `mistakes are fixed by editing or deleting the entry`() = runBlocking {
        track.setUpDaswand("INR", 1_000_00, day)
        track.addDaswandEntry(50_000_00, day, "typo")
        val typo = track.daswandEntries.first().first { it.note == "typo" }
        track.updateDaswandEntry(typo.id, 5_000_00, day - 1, "  10% of   salary ")
        val fixed = track.daswandEntries.first().first { it.id == typo.id }
        assertEquals(Triple(5_000_00L, day - 1, "10% of salary"), Triple(fixed.amount, fixed.day, fixed.note))
        assertEquals(6_000_00L, balance())
        track.deleteDaswandEntry(typo.id)
        assertEquals(1_000_00L, balance())
    }

    @Test
    fun `notes are optional, one line, at most 60 characters`() {
        assertNull(TrackRepository.cleanNote("   "))
        assertNull(TrackRepository.cleanNote(null))
        assertEquals("Gurdwara Bangla Sahib", TrackRepository.cleanNote(" Gurdwara\nBangla  Sahib "))
        assertEquals(60, TrackRepository.cleanNote("x".repeat(80))?.length)
    }
}
