package app.baniforall.track

import app.baniforall.TestData
import app.baniforall.data.TrackRepository
import app.baniforall.data.user.UserDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The Track page: daily paaths and their 7 days of ticks, sehaj paaths, counters. */
@RunWith(RobolectricTestRunner::class)
class TrackTest {
    private lateinit var db: UserDatabase
    private lateinit var track: TrackRepository
    private val today = 20_000L // a day number, as TrackRepository.today() gives

    @Before
    fun setUp() {
        db = TestData.userDatabase()
        track = TrackRepository { db }
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun `every section starts empty`() = runBlocking {
        assertTrue(track.dailyPaaths.first().isEmpty())
        assertTrue(track.sehajPaaths.first().isEmpty())
        assertTrue(track.counters.first().isEmpty())
    }

    @Test
    fun `a new daily paath is offered the color after the last one added`() = runBlocking {
        assertEquals(0, track.nextDailyColor())
        track.addDailyPaath("Japji Sahib", 0)
        assertEquals(1, track.nextDailyColor())
        track.addDailyPaath("Jaap Sahib", 5) // picked orange instead
        assertEquals(6, track.nextDailyColor())
        track.addDailyPaath("Sohila", 6)
        assertEquals(0, track.nextDailyColor()) // after red, violet again
        assertEquals(listOf("Japji Sahib", "Jaap Sahib", "Sohila"), track.dailyPaaths.first().map { it.title })
    }

    @Test
    fun `a day is ticked or not, and ticking twice is still one tick`() = runBlocking {
        track.addDailyPaath("Japji Sahib", 0)
        val id = track.dailyPaaths.first().single().id
        track.setTick(id, today, true)
        track.setTick(id, today, true)
        track.setTick(id, today - 1, true)
        assertEquals(setOf(today, today - 1), track.ticksSince(today - 6).first().map { it.day }.toSet())
        track.setTick(id, today, false)
        assertEquals(listOf(today - 1), track.ticksSince(today - 6).first().map { it.day })
    }

    @Test
    fun `only today and the 6 days before are kept`() = runBlocking {
        track.addDailyPaath("Japji Sahib", 0)
        val id = track.dailyPaaths.first().single().id
        for (day in today - 10..today) track.setTick(id, day, true)
        track.pruneTicks(today)
        assertEquals((today - 6..today).toList(), track.ticksSince(0).first().map { it.day }.sorted())
    }

    @Test
    fun `editing keeps the ticks, deleting takes them too`() = runBlocking {
        track.addDailyPaath("Japji Sahib", 0)
        val id = track.dailyPaaths.first().single().id
        track.setTick(id, today, true)
        track.editDailyPaath(id, "Japji", 3)
        val edited = track.dailyPaaths.first().single()
        assertEquals("Japji" to 3, edited.title to edited.color)
        assertEquals(1, track.ticksSince(0).first().size)
        track.deleteDailyPaath(id)
        assertTrue(track.dailyPaaths.first().isEmpty())
        assertTrue(track.ticksSince(0).first().isEmpty())
    }

    @Test
    fun `a sehaj paath keeps the Ang and pankti to start from`() = runBlocking {
        track.addSehajPaath("Sehaj paath", 245, "LINE1")
        val paath = track.sehajPaaths.first().single()
        assertEquals(245 to "LINE1", paath.ang to paath.lineId)
        track.updateSehajPaath(paath.id, "Family paath", 246, "LINE2")
        val updated = track.sehajPaaths.first().single()
        assertEquals(Triple("Family paath", 246, "LINE2"), Triple(updated.title, updated.ang, updated.lineId))
        track.deleteSehajPaath(paath.id)
        assertTrue(track.sehajPaaths.first().isEmpty())
    }

    @Test
    fun `counters go up and down, never below 0`() = runBlocking {
        track.addCounter("Extra Japji Sahib")
        val id = track.counters.first().single().id
        repeat(3) { track.changeCount(id, 1) }
        track.changeCount(id, -1)
        assertEquals(2, track.counters.first().single().count)
        repeat(5) { track.changeCount(id, -1) }
        assertEquals(0, track.counters.first().single().count)
        track.renameCounter(id, "Japji")
        assertEquals("Japji", track.counters.first().single().title)
    }

    @Test
    fun `titles are tidied like folder names`() = runBlocking {
        track.addCounter("  Extra   Japji \n")
        assertEquals("Extra Japji", track.counters.first().single().title)
    }
}
