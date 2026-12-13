package app.baniforall.search

import app.baniforall.data.FirstLetters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Search: what the person types becomes first letters. The Gurmukhi rules
 * must match tools/build-db/build_db.py, which builds the letters searched;
 * SearchTest checks them against the real data too.
 */
class FirstLettersTest {
    @Test
    fun `independent vowels are searched by their carrier letter`() {
        assertEquals("ਅਅਅ", FirstLetters.normalizeGurmukhi("ਆਐਔ"))
        assertEquals("ੲੲੲ", FirstLetters.normalizeGurmukhi("ਇਈਏ"))
        assertEquals("ੳੳੳ", FirstLetters.normalizeGurmukhi("ਉਊਓ"))
    }

    @Test
    fun `letters with a nukta are searched as the plain letter`() {
        assertEquals("ਸਖਗਜਫਲ", FirstLetters.normalizeGurmukhi("ਸ਼ਖ਼ਗ਼ਜ਼ਫ਼ਲ਼"))
    }

    @Test
    fun `only Gurmukhi letters are kept, so digits and spaces drop out`() {
        assertEquals("ਨਛਰ", FirstLetters.normalizeGurmukhi(" ਨ ਛ ਰ "))
        assertEquals("", FirstLetters.normalizeGurmukhi("੧੨੩"))
        assertEquals("", FirstLetters.normalizeGurmukhi("ncr"))
    }

    @Test
    fun `English input is lowercased and stripped of accents and other characters`() {
        assertEquals("ncr", FirstLetters.normalizeLatin("N c R"))
        assertEquals("adsach", FirstLetters.normalizeLatin("ād sach"))
        assertEquals("", FirstLetters.normalizeLatin("123"))
    }

    @Test
    fun `each English letter stands for every Gurmukhi letter it can start`() {
        assertEquals("[ਨਣਙਞ][ਚਛ][ਰੜ]", FirstLetters.latinToGlob("ncr"))
        assertEquals("[ਟਠਤਥ][ਕਖ]", FirstLetters.latinToGlob("tk"))
        assertEquals("ਸਹ", FirstLetters.latinToGlob("sh"))
        assertEquals("ਵਵ", FirstLetters.latinToGlob("vw"))
    }

    @Test
    fun `nothing can match x, or no letters at all`() {
        assertNull(FirstLetters.latinToGlob("ax"))
        assertNull(FirstLetters.latinToGlob(""))
        assertNull(FirstLetters.latinToGlob("12"))
    }
}
