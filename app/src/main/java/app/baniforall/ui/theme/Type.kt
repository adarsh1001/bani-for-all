package app.baniforall.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import app.baniforall.R

/** The Gurmukhi thickness outside the reader's own setting and search results. */
const val DEFAULT_GURMUKHI_WEIGHT = 500

/**
 * Sant Lipi: Shabad OS's Gurmukhi typeface (SIL Open Font License), made for
 * their gurbani text, which we store exactly as they write it: its marks
 * (variation selectors on yayya, a joiner where bindi comes before bihari,
 * subscript numerals in headings) are drawn by this font alone (the joiner in
 * another form on Android, see GurbaniText.kt), so every
 * Gurmukhi text in the app uses it. It is a *variable* font: one file that
 * can be drawn at any weight from thin to black, which is what the reader's
 * "Thickness" setting adjusts. It has no Latin letters; Android draws any
 * English in mixed text with the system font.
 *
 * This is the font at a given weight (100 thin, 400 regular, 700 bold, 900
 * black). Each weight is made once and kept.
 */
@OptIn(ExperimentalTextApi::class)
fun gurmukhiFont(weight: Int): FontFamily = families.getOrPut(weight) {
    FontFamily(
        Font(
            resId = R.font.sant_lipi,
            weight = FontWeight(weight),
            variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
        )
    )
}

private val families = mutableMapOf<Int, FontFamily>()

/** Sant Lipi at the usual weight. */
val GurmukhiFont = gurmukhiFont(DEFAULT_GURMUKHI_WEIGHT)

/** The default Material 3 type scale; Gurmukhi styles are below. */
val BaniTypography = Typography()

/** Text style for a line of gurbani in the reader. */
val GurbaniTextStyle = TextStyle(
    fontFamily = GurmukhiFont,
    fontWeight = FontWeight(DEFAULT_GURMUKHI_WEIGHT),
    fontSize = 24.sp,
    lineHeight = 38.sp,
)

/**
 * Gurmukhi everywhere outside the reader's text and search results: the
 * reader's bani title, home's lists, Track, the search box. One size for all
 * of them (but [GurmukhiNameStyle]), 21sp (17 to 19 until 1.9.3: Sant Lipi's
 * letters are smaller than Noto's were).
 */
val GurmukhiSmallStyle = TextStyle(
    fontFamily = GurmukhiFont,
    fontWeight = FontWeight(DEFAULT_GURMUKHI_WEIGHT),
    fontSize = 21.sp,
    lineHeight = 33.sp,
)

/**
 * The names (and Nitnem's numbers) on the Nitnem and More banis pages: 23sp,
 * so the English under them (14sp) clearly reads as the helper text. At Large
 * app text Android enlarges the English more than the Gurmukhi, and at 21sp
 * the two looked the same size.
 */
val GurmukhiNameStyle = GurmukhiSmallStyle.copy(fontSize = 23.sp, lineHeight = 36.sp)
