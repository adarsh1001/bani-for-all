package app.baniforall.reader

import androidx.compose.ui.graphics.Color
import app.baniforall.TestData
import app.baniforall.data.ReaderSettings
import app.baniforall.data.db.LineEntity
import app.baniforall.ui.components.keepMarkersTogether
import app.baniforall.ui.components.translationText
import app.baniforall.ui.components.withVishraamColors
import app.baniforall.ui.components.withoutVishraams
import app.baniforall.ui.reader.SUKHMANI_ID
import app.baniforall.ui.reader.ashtpadiStarts
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The readers: text display rules, Sukhmani Sahib's pages, reader defaults and auto-scroll speeds. */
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
    fun `a teeka keeps its verse numbers whole and shows its breaks as new lines`() {
        // The Faridkot Teeka's number is stuck to the last word: they move together.
        assertEquals("ਭਇਆ ਹੈ॥${joiner}੨੧॥\nਕਲਿਜੁਗ ਕਾ ਪਰਕਾਰ ਕਹਿਤੇ ਹੈਂ:", translationText("ਭਇਆ ਹੈ॥੨੧॥☬ਕਲਿਜੁਗ ਕਾ ਪਰਕਾਰ ਕਹਿਤੇ ਹੈਂ:"))
        assertEquals("ਲੇਵੋ॥${joiner}੪॥${joiner}੧੩॥${joiner}੨੦॥", translationText("ਲੇਵੋ॥੪॥੧੩॥੨੦॥"))
    }

    @Test
    fun `gurbani is stored exactly as Shabad OS writes it, Sant Lipi marks included`() = runBlocking {
        val db = TestData.gurbaniDatabase().openHelper.readableDatabase
        fun text(id: String) = db.query("SELECT gurmukhi FROM lines WHERE id = ?", arrayOf(id)).use { c -> c.moveToFirst(); c.getString(0) }
        // The open yayya (VS2), bindi before bihari (a joiner), a mark after
        // bindi (VS1) and a heading's subscript numeral: none converted.
        assertEquals("ਕਬ ਸ\uFE01ਯਾਮ ਕਵਿੱਤਨ ਮੱਧ ਕਥ\uFE01ਯੋ ॥", text("00AA"))
        assertEquals("ਸਗਲਂ\u200Dੀ ਸਉਦਂ\u200Dੀ; ਤੋਟਾ ਆਵੈ ॥", text("0QM8"))
        assertEquals("ਕਬੀਰ. ਭਲੀ ਭਈ ਜੋ ਭਉ ਪਰਿਆ; ਦਿਸਾ ਗਈਂ\uFE00 ਸਭ ਭੂਲਿ ॥", text("0FJ0"))
        assertEquals("ਗਉੜੀ₂ ਮਹਲਾ ੫ ॥", text("J88V"))
    }

    @Test
    fun `display rules leave the Sant Lipi marks alone`() {
        // Hiding vishraams drops only ; , . and keeps the marks for the font.
        assertEquals("ਦਿਸਾ ਗਈਂ\uFE00 ਸਭ ਭੂਲਿ ॥", withoutVishraams("ਦਿਸਾ ਗਈਂ\uFE00; ਸਭ ਭੂਲਿ ॥"))
        assertEquals("ਕਬ ਸ\uFE01ਯਾਮ ਕਥ\uFE01ਯੋ ॥", keepMarkersTogether("ਕਬ ਸ\uFE01ਯਾਮ ਕਥ\uFE01ਯੋ ॥"))
        assertEquals("ਗਉੜੀ₂ ਮਹਲਾ ੫ ॥", keepMarkersTogether("ਗਉੜੀ₂ ਮਹਲਾ ੫ ॥"))
    }

    @Test
    fun `bindi before bihari is shown in the form Android can draw`() {
        // Bihari, bindi, VS1 instead of bindi, joiner, bihari: with the joiner
        // Android draws a dotted circle.
        val stored = "ਸਗਲ\u0A02\u200D\u0A40 ਸਉਦ\u0A02\u200D\u0A40; ਤੋਟਾ ਆਵੈ ॥"
        val shown = "ਸਗਲ\u0A40\u0A02\uFE00 ਸਉਦ\u0A40\u0A02\uFE00 ਤੋਟਾ ਆਵੈ ॥"
        assertEquals(shown, withoutVishraams(stored))
        val colored = withVishraamColors(stored, heavy = Color.Red, light = Color.Blue)
        assertEquals(shown, colored.text)
        val span = colored.spanStyles.single()
        assertEquals("ਸਉਦ\u0A40\u0A02\uFE00", colored.text.substring(span.start, span.end))
    }

    @Test
    fun `no line of gurbani is shown with a joiner`() {
        val db = TestData.gurbaniDatabase().openHelper.readableDatabase
        val lines = db.query("SELECT gurmukhi FROM lines WHERE instr(gurmukhi, char(8205)) > 0").use { c ->
            buildList { while (c.moveToNext()) add(c.getString(0)) }
        }
        assertTrue(lines.isNotEmpty())
        for (line in lines) {
            val shown = withoutVishraams(line)
            assertFalse(line, '\u200D' in shown)
            // VS1 right before a yayya would turn it into a half yayya.
            assertFalse(line, "\u0A40\u0A02\uFE00\u0A2F" in shown)
        }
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
    fun `a shabad's Previous and Next follow Shabad OS's order, across scriptures`() = runBlocking {
        val repo = TestData.gurbani()
        // Bilaval Mahala 4, Ang 800: ASQ, then 1V5, both as Shabad OS orders them.
        assertEquals("1V5", repo.nextShabad("ASQ"))
        assertEquals("ASQ", repo.previousShabad("1V5"))
        // Every shabad, in order: Next walks through all of them, then stops.
        val db = TestData.gurbaniDatabase().openHelper.readableDatabase
        val all = db.query("SELECT id FROM shabads ORDER BY ord").use { c ->
            buildList { while (c.moveToNext()) add(c.getString(0)) }
        }
        assertNull(repo.previousShabad(all.first()))
        assertNull(repo.nextShabad(all.last()))
        // Sri Guru Granth Sahib's last shabad (Raag Mala) leads on to Sri Dasam Granth.
        val lastOfSggs = db.query(
            "SELECT sh.id FROM shabads sh JOIN sections sec ON sec.id = sh.section_id " +
                "WHERE sec.source_id = 'SGGS' ORDER BY sh.ord DESC LIMIT 1",
        ).use { c -> c.moveToFirst(); c.getString(0) }
        assertEquals("SDGR", repo.nextShabad(lastOfSggs)?.let { repo.shabadSourceId(it) })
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
        assertEquals(38f, defaults.gurmukhiSize)
        assertEquals(400, defaults.fontWeight)
        assertEquals(1.3f, defaults.lineSpacing)
        assertFalse(defaults.vishraamColors)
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
        id = "L$ord", shabadId = "S", ord = ord, gurmukhi = text, translit = null,
        firstLetters = "", firstLettersLatn = null, page = 262, lineNo = ord,
    )
}
