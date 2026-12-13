package app.baniforall.track

import app.baniforall.data.Money
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.Locale

/** Daswand amounts in any currency, written the phone's way. */
@RunWith(RobolectricTestRunner::class)
class MoneyTest {
    private val india = Locale("en", "IN")
    private val us = Locale("en", "US")
    private val germany = Locale("de", "DE")

    @Test
    fun `rupees in India use lakh grouping, decimals only when there are paise`() {
        val inr = Money("INR", india)
        assertEquals("₹1,00,000", inr.format(1_00_000_00))
        assertEquals("₹4,500.50", inr.format(4_500_50))
        assertEquals("₹0", inr.format(0))
    }

    @Test
    fun `dollars in the US group by thousands`() {
        assertEquals("$12,345.67", Money("USD", us).format(12_345_67))
    }

    @Test
    fun `each currency keeps its own decimals`() {
        assertEquals(2, Money("INR", india).digits)
        assertEquals(0, Money("JPY", us).digits)
        assertEquals(3, Money("KWD", us).digits)
    }

    @Test
    fun `signs are added by the app, with a real minus`() {
        val inr = Money("INR", india)
        assertEquals("+₹4,500", inr.signed(4_500_00))
        assertEquals("−₹5,000", inr.signed(-5_000_00))
        assertEquals("₹2,000", inr.format(-2_000_00))
    }

    @Test
    fun `typed amounts become exact paise or cents`() {
        val inr = Money("INR", india)
        assertEquals(4_500_00L, inr.parse("4500"))
        assertEquals(4_500_50L, inr.parse("4500.5"))
        // In India a comma groups digits: "4,500" is four thousand five hundred.
        assertEquals(4_500_00L, inr.parse("4,500"))
        assertEquals(0L, inr.parse("0"))
        assertNull(inr.parse(""))
        assertNull(inr.parse("."))
        assertEquals(1_000L, Money("JPY", us).parse("1000"))
    }

    @Test
    fun `typing keeps only digits, one decimal mark and the currency's decimals`() {
        val inr = Money("INR", india)
        assertEquals("4500.55", inr.cleanInput("4,500.559"))
        assertEquals("12.5", inr.cleanInput("1a2.5."))
        assertEquals("1000", Money("JPY", us).cleanInput("1000.5"))
        assertEquals("123456789012", inr.cleanInput("1234567890123"))
    }

    @Test
    fun `the decimal mark follows the phone`() {
        val eur = Money("EUR", germany)
        assertEquals(',', eur.decimalMark)
        assertEquals("1250,5", eur.cleanInput("1.250,5"))
        assertEquals(12_50L, eur.parse("12,5"))
        assertEquals("12,5", eur.toInput(12_50))
        assertEquals("4500", Money("INR", india).toInput(4_500_00))
    }

    @Test
    fun `the region's currency comes first, and only currencies in use are offered`() {
        assertEquals("INR", Money.regionCurrency(india))
        assertNull(Money.regionCurrency(Locale("en")))
        val all = Money.allCurrencies(india).map { it.currencyCode }
        assertEquals("INR", all.first())
        assertTrue(all.containsAll(listOf("USD", "GBP", "EUR", "CAD", "AUD", "JPY", "AED")))
        for (gone in listOf("XAU", "XTS", "DEM", "XXX")) assertFalse(gone in all)
        assertEquals(all.size, all.toSet().size)
    }
}
