package app.baniforall.banis

import app.baniforall.TestData
import app.baniforall.data.GurbaniRepository
import app.baniforall.data.GurbaniRepository.Companion.MORNING_NITNEM
import app.baniforall.data.GurbaniRepository.Companion.NITNEM
import app.baniforall.data.GurbaniRepository.Companion.OTHER_BANIS_FIRST
import app.baniforall.data.GurbaniRepository.Companion.nextInMorningNitnem
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Nitnem, More banis and the morning Nitnem's Next, against the real data. */
@RunWith(RobolectricTestRunner::class)
class BanisTest {
    private lateinit var gurbani: GurbaniRepository

    @Before
    fun setUp() {
        gurbani = TestData.gurbani()
    }

    @Test
    fun `Nitnem lists its 8 banis in reading order, SGPC versions`() = runBlocking {
        val nitnem = gurbani.nitnemBanis()
        assertEquals(listOf("JAPJ", "JAAP", "TPSS", "BNCP", "ANND", "RHRS", "SHLA", "ARDS"), nitnem.map { it.id })
        assertEquals(NITNEM, nitnem.map { it.id })
    }

    @Test
    fun `the home tile counts 7 daily banis, since Ardaas is a prayer`() {
        assertEquals(7, NITNEM.count { it != "ARDS" })
    }

    @Test
    fun `banis show the names people know`() = runBlocking {
        val names = gurbani.nitnemBanis().associate { it.id to it.nameLatn }
        assertEquals("Japji Sahib", names["JAPJ"])
        assertEquals("Rehras Sahib", names["RHRS"])
        assertEquals("Tav Prasad Savaiye", names["TPSS"])
        assertEquals("Chaupai Sahib", names["BNCP"])
        assertEquals("ਚੌਪਈ ਸਾਹਿਬ", gurbani.nitnemBanis().first { it.id == "BNCP" }.nameGuru)
    }

    @Test
    fun `More banis has every other bani, the owner's six first`() = runBlocking {
        val others = gurbani.otherBanis()
        assertEquals(22, others.size)
        assertEquals(OTHER_BANIS_FIRST, others.take(6).map { it.id })
        assertTrue(others.none { it.id in NITNEM })
    }

    @Test
    fun `the Taksal versions are in More banis only, under Shabad OS's own names`() = runBlocking {
        val others = gurbani.otherBanis().associate { it.id to it.nameLatn }
        assertEquals("Rehras Sahib (T.)", others["RHRT"])
        assertEquals("Chaupai Sahib (T.)", others["CPDT"])
        assertEquals("Tav Prasad Savaiye (Deenan Ki)", others["TPDK"])
        assertFalse("RHRT" in NITNEM || "CPDT" in NITNEM)
    }

    @Test
    fun `the morning Nitnem ends each bani with Next, except Anand Sahib`() {
        assertEquals(listOf("JAPJ", "JAAP", "TPSS", "BNCP", "ANND"), MORNING_NITNEM)
        assertEquals("JAAP", nextInMorningNitnem("JAPJ"))
        assertEquals("TPSS", nextInMorningNitnem("JAAP"))
        assertEquals("BNCP", nextInMorningNitnem("TPSS"))
        assertEquals("ANND", nextInMorningNitnem("BNCP"))
        assertNull(nextInMorningNitnem("ANND"))
        assertNull(nextInMorningNitnem("RHRS"))
        assertNull(nextInMorningNitnem("SKMI"))
    }

    @Test
    fun `every bani has its lines`() = runBlocking {
        for (bani in gurbani.banis()) {
            assertTrue("${bani.id} has no lines", gurbani.baniLines(bani.id).isNotEmpty())
        }
    }
}
