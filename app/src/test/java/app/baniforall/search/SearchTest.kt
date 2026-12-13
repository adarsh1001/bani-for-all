package app.baniforall.search

import app.baniforall.TestData
import app.baniforall.data.FirstLetters
import app.baniforall.data.GurbaniRepository
import app.baniforall.ui.search.MIN_QUERY_LENGTH
import app.baniforall.ui.search.angNumber
import app.baniforall.ui.search.hasDigits
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Search, against the real bundled gurbani data: first letters, ranking, filters, Angs. */
@RunWith(RobolectricTestRunner::class)
class SearchTest {
    private lateinit var gurbani: GurbaniRepository

    @Before
    fun setUp() {
        gurbani = TestData.gurbani()
    }

    @Test
    fun `English ncr finds Nahi Chhodo Re Baba first`() = runBlocking {
        val hits = gurbani.search("ncr")
        assertTrue(hits.first().gurmukhi.startsWith("ਨਹੀ ਛੋਡਉ. ਰੇ ਬਾਬਾ"))
        assertEquals(1194, hits.first().page)
    }

    @Test
    fun `Gurmukhi and English searches find the same top line`() = runBlocking {
        assertEquals(gurbani.search("ncr").first().id, gurbani.search("ਨਛਰ").first().id)
    }

    @Test
    fun `Sri Guru Granth Sahib comes first, and within it lines that start with the letters`() = runBlocking {
        val hits = gurbani.search("ncr")
        val sources = hits.map { it.sourceNameLatn }
        // Sources come in blocks: once results move on to another source, they never come back.
        assertEquals(sources.distinct().size - 1, sources.zipWithNext().count { it.first != it.second })
        assertEquals("Sri Guru Granth Sahib", sources.first())
        // Within Guru Granth Sahib, lines that start with the letters come first.
        val sggs = hits.filter { it.sourceNameLatn == "Sri Guru Granth Sahib" }
        val starts = sggs.map { hit ->
            val letters = FirstLetters.normalizeGurmukhi(hit.gurmukhi.split(' ').joinToString("") { it.take(1) }).trimStart('ੴ')
            letters.length >= 3 && letters[0] in "ਨਣਙਞ" && letters[1] in "ਚਛ" && letters[2] in "ਰੜ"
        }
        assertEquals(starts.sortedDescending(), starts)
    }

    @Test
    fun `a leading Ik Onkar is ignored when ranking, so the Mool Mantar comes first`() = runBlocking {
        val hits = gurbani.search("ਸਨਕਪ")
        assertTrue(hits.first().gurmukhi.startsWith("ੴ ਸਤਿ ਨਾਮੁ ਕਰਤਾ ਪੁਰਖੁ"))
        assertEquals(1, hits.first().page)
    }

    @Test
    fun `the source filter narrows results to one scripture`() = runBlocking {
        val hits = gurbani.search("ncr", sourceId = "VBGJ")
        assertTrue(hits.isNotEmpty())
        assertTrue(hits.all { it.sourceNameLatn == "Vaaran Bhai Gurdas" })
    }

    @Test
    fun `results stop at 100`() = runBlocking {
        assertEquals(100, gurbani.search("ਹਰ").size)
    }

    @Test
    fun `every first-letter string in the data is unchanged by the app's own rules`() = runBlocking {
        // So letters typed exactly as stored always match: the app and build_db.py agree.
        val db = TestData.gurbaniDatabase()
        val cursor = db.openHelper.readableDatabase.query("SELECT DISTINCT first_letters FROM lines")
        var checked = 0
        cursor.use {
            while (it.moveToNext()) {
                val letters = it.getString(0).replace("ੴ", "")
                assertEquals(letters, FirstLetters.normalizeGurmukhi(letters))
                checked++
            }
        }
        assertTrue(checked > 100_000)
    }

    @Test
    fun `an Ang number opens that page of Guru Granth Sahib and Dasam Granth`() = runBlocking {
        val hits = gurbani.angHits(1)
        assertEquals(listOf("SGGS", "SDGR"), hits.map { it.sourceId })
        assertTrue(hits.first().firstLine.startsWith("ੴ ਸਤਿ ਨਾਮੁ"))
        // Dasam Granth ends at Ang 1428, Guru Granth Sahib at 1430.
        assertEquals(listOf("SGGS"), gurbani.angHits(1429).map { it.sourceId })
        assertTrue(gurbani.angHits(1431).isEmpty())
        assertEquals(1430, gurbani.lastAng("SGGS"))
    }

    @Test
    fun `a whole Ang page lists every line on it, top first`() = runBlocking {
        val lines = gurbani.angLines("SGGS", 245)
        assertEquals(35, lines.size)
        assertEquals(lines.sortedBy { it.ord }, lines)
    }

    @Test
    fun `digits typed are read as an Ang number, Gurmukhi digits too`() {
        assertEquals(12, angNumber("12"))
        assertEquals(12, angNumber("੧੨"))
        assertEquals(12, angNumber(" 1 2 "))
        assertNull(angNumber("12a"))
        assertNull(angNumber(""))
        assertTrue(hasDigits("ab1"))
        assertTrue(hasDigits("੫"))
        assertEquals(3, MIN_QUERY_LENGTH)
    }
}
