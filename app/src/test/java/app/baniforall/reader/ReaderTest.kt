package app.baniforall.reader

import app.baniforall.TestData
import app.baniforall.data.ReaderSettings
import app.baniforall.data.Transliteration
import app.baniforall.data.db.LineEntity
import app.baniforall.ui.components.keepMarkersTogether
import app.baniforall.ui.components.withoutVishraams
import app.baniforall.ui.reader.SUKHMANI_ID
import app.baniforall.ui.reader.ashtpadiStarts
import app.baniforall.ui.reader.transliteration
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The readers: text display rules, Sukhmani Sahib's pages, reader defaults, transliteration and auto-scroll speeds. */
@RunWith(RobolectricTestRunner::class)
class ReaderTest {
    private val joiner = '⁠'

    @Test
    fun `verse-number markers never break halfway`() {
        // A joiner after each ॥ that continues a marker.
        assertEquals("ਸਚੁ ॥${joiner}੪॥${joiner}੨॥", keepMarkersTogether("ਸਚੁ ॥੪॥੨॥"))
        // Dasam Granth chapter endings: a number closed by ॥ and followed by letters.
        assertEquals("॥${joiner}੧॥${joiner}੪੮॥${joiner}ਅਫਜੂੰ॥", keepMarkersTogether("॥੧॥੪੮॥ਅਫਜੂੰ॥"))
    }

    @Test
    fun `a lone double danda and Rahau wrap as before`() {
        assertEquals("ਸਚੁ ॥", keepMarkersTogether("ਸਚੁ ॥"))
        assertEquals("ਸਚੁ ॥ ਰਹਾਉ ॥", keepMarkersTogether("ਸਚੁ ॥ ਰਹਾਉ ॥"))
        assertEquals("ਸਚੁ॥ਸਚੁ", keepMarkersTogether("ਸਚੁ॥ਸਚੁ"))
        assertFalse(joiner in keepMarkersTogether("ਆਦਿ ਸਚੁ ਜੁਗਾਦਿ ਸਚੁ"))
    }

    @Test
    fun `vishraam marks can be hidden without touching anything else`() {
        assertEquals("ਆਦਿ ਸਚੁ ਜੁਗਾਦਿ ਸਚੁ ॥", withoutVishraams("ਆਦਿ ਸਚੁ; ਜੁਗਾਦਿ ਸਚੁ ॥"))
        assertEquals("ਨਹੀ ਛੋਡਉ ਰੇ ਬਾਬਾ ਰਾਮ ਨਾਮ ॥", withoutVishraams("ਨਹੀ ਛੋਡਉ. ਰੇ ਬਾਬਾ; ਰਾਮ ਨਾਮ ॥"))
    }

    @Test
    fun `Sukhmani Sahib opens as 24 ashtpadis, each from its salok`() = runBlocking {
        val lines = TestData.gurbani().baniLines(SUKHMANI_ID)
        val starts = ashtpadiStarts(lines)
        assertEquals(24, starts.size)
        assertEquals(0, starts.first())
        assertTrue(starts.drop(1).all { withoutVishraams(lines[it].gurmukhi).trim() == "ਸਲੋਕੁ ॥" })
        assertEquals(starts.sorted(), starts)
    }

    @Test
    fun `without its salok headings, Sukhmani Sahib falls back to one page`() {
        val lines = listOf(line("ਗਉੜੀ ਸੁਖਮਨੀ ਮਃ ੫ ॥", 1), line("ਸਲੋਕੁ ॥", 2), line("ਆਦਿ ਗੁਰਏ ਨਮਹ ॥", 3))
        assertEquals(listOf(0), ashtpadiStarts(lines))
    }

    @Test
    fun `reader defaults are the ones we chose`() {
        val defaults = ReaderSettings()
        assertEquals(36f, defaults.gurmukhiSize)
        assertEquals(450, defaults.fontWeight)
        assertEquals(1.4f, defaults.lineSpacing)
        assertFalse(defaults.vishraamColors)
        assertEquals(Transliteration.OFF, defaults.transliteration)
    }

    @Test
    fun `every line has English and Hindi transliteration, made without the vishraam marks`() = runBlocking {
        val japji = TestData.gurbani().baniLines("JAPJ")
        assertTrue(japji.all { !it.translit.isNullOrBlank() && !it.translitHi.isNullOrBlank() })
        val line = japji.first { it.gurmukhi == "ਆਦਿ ਸਚੁ; ਜੁਗਾਦਿ ਸਚੁ ॥" }
        assertEquals("ād sac jugād sac ‖", line.translit)
        assertEquals("आदि सचु जुगादि सचु ॥", line.translitHi)
    }

    @Test
    fun `the reader shows the transliteration the setting asks for, or none`() {
        val line = line("ਆਦਿ ਸਚੁ ॥", 1).copy(translit = "ād sac ‖", translitHi = "आदि सचु ॥")
        assertEquals(null, line.transliteration(Transliteration.OFF))
        assertEquals("ād sac ‖", line.transliteration(Transliteration.ENGLISH))
        assertEquals("आदि सचु ॥", line.transliteration(Transliteration.HINDI))
    }

    @Test
    fun `auto-scroll speeds run from Japji Sahib in 22 minutes to 8, 15 by default`() {
        assertEquals(listOf(22, 20, 18, 16, 15, 13, 12, 10, 9, 8), ReaderSettings.SCROLL_SPEEDS.map { it.japjiMinutes })
        assertEquals(15, ReaderSettings.SCROLL_SPEEDS[ReaderSettings().scrollSpeed].japjiMinutes)
        assertEquals(2150f / 15, ReaderSettings().wordsPerMinute, 0.001f)
        // A saved step out of range is clamped, never a crash.
        assertEquals(2150f / 8, ReaderSettings(scrollSpeed = 99).wordsPerMinute, 0.001f)
    }

    private fun line(text: String, ord: Int) = LineEntity(
        id = "L$ord", shabadId = "S", ord = ord, gurmukhi = text, translit = null, translitHi = null,
        firstLetters = "", firstLettersLatn = null, page = 262, lineNo = ord,
    )
}
