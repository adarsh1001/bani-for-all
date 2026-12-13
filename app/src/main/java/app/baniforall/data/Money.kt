package app.baniforall.data

import android.icu.text.DecimalFormatSymbols
import android.icu.text.NumberFormat
import android.icu.util.Currency
import java.math.BigDecimal
import java.util.Date
import java.util.Locale

/**
 * Amounts in one currency (daswand's, chosen once). Amounts are whole
 * numbers of the currency's smallest unit (paise, cents), so sums are
 * exact; this turns them into text and back. Grouping and the decimal mark
 * follow the phone's settings (₹1,00,000 in India, 100.000 € in Germany),
 * from Android's own data: nothing is hand-written per currency. No
 * conversion between currencies, ever (offline; owner).
 */
class Money(val currencyCode: String, private val locale: Locale = Locale.getDefault()) {
    val currency: Currency = Currency.getInstance(currencyCode)

    /** Decimal places the currency uses: 2 for ₹ and $, 0 for yen, 3 for the Kuwaiti dinar. */
    val digits: Int = currency.defaultFractionDigits.coerceAtLeast(0)

    /** "₹", "$", "CA$", or the code ("AED") where there's no symbol of its own. */
    val symbol: String = currency.getSymbol(locale)

    /** The decimal mark people type in this locale ("." or ","). */
    val decimalMark: Char = DecimalFormatSymbols.getInstance(locale).monetaryDecimalSeparator

    /**
     * "₹12,000", "₹12,000.50": decimals only when the amount has some.
     * Always without a sign; callers add + or − ([signed]).
     */
    fun format(minor: Long): String {
        val value = BigDecimal.valueOf(minor, digits).abs()
        val format = NumberFormat.getCurrencyInstance(locale)
        format.currency = currency
        val whole = value.stripTrailingZeros().scale() <= 0
        format.minimumFractionDigits = if (whole) 0 else digits
        format.maximumFractionDigits = if (whole) 0 else digits
        return format.format(value)
    }

    /** "+₹4,500" or "−₹5,000" (a real minus sign). */
    fun signed(minor: Long): String = (if (minor < 0) "−" else "+") + format(minor)

    /** The amount as typed into the box, for editing ("4500", "12.5"): no grouping. */
    fun toInput(minor: Long): String {
        val value = BigDecimal.valueOf(minor, digits).abs().stripTrailingZeros()
        val plain = (if (value.scale() < 0) value.setScale(0) else value).toPlainString()
        return plain.replace('.', decimalMark)
    }

    /**
     * Keeps only what an amount can hold: digits and one decimal mark (the
     * phone's own, [decimalMark]), with at most [digits] decimals. Any other
     * separator is taken for digit grouping and dropped, so "4,500" in India
     * is 4500, never 4.50.
     */
    fun cleanInput(text: String): String {
        val out = StringBuilder()
        var marked = false
        var decimals = 0
        var whole = 0
        for (c in text) {
            // No decimals in this currency (yen): nothing after the mark counts.
            if (c == decimalMark && digits == 0) break
            when {
                c.isDigit() && !marked && whole < MAX_WHOLE_DIGITS -> { out.append(c); whole++ }
                c.isDigit() && marked && decimals < digits -> { out.append(c); decimals++ }
                c == decimalMark && !marked && digits > 0 -> { out.append(decimalMark); marked = true }
            }
        }
        return out.toString()
    }

    /** The typed amount in the smallest unit, or null if it isn't a number. */
    fun parse(text: String): Long? {
        val clean = cleanInput(text).replace(decimalMark, '.')
        if (clean.isEmpty() || clean == ".") return null
        return runCatching { BigDecimal(clean).movePointRight(digits).setScale(0).longValueExact() }.getOrNull()
    }

    companion object {
        /** Up to 999,999,999,999 (twelve digits) before the decimals. */
        private const val MAX_WHOLE_DIGITS = 12

        /** The currency of the phone's region, if it has one. */
        fun regionCurrency(locale: Locale = Locale.getDefault()): String? =
            runCatching { Currency.getInstance(locale)?.currencyCode }.getOrNull()

        /**
         * Every currency in use somewhere today (none of the old ones, nor
         * gold, test or accounting codes), by name, the phone's region first.
         */
        fun allCurrencies(locale: Locale = Locale.getDefault()): List<Currency> {
            val now = Date()
            val codes = Locale.getISOCountries()
                .flatMap { region -> Currency.getAvailableCurrencyCodes(Locale("", region), now)?.toList().orEmpty() }
                .toSet()
            val all = codes.mapNotNull { runCatching { Currency.getInstance(it) }.getOrNull() }
                .sortedBy { it.getDisplayName(locale).lowercase(locale) }
            val mine = regionCurrency(locale)
            return all.filter { it.currencyCode == mine } + all.filter { it.currencyCode != mine }
        }
    }
}
