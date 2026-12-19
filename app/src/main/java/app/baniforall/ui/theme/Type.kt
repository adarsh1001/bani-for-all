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

/**
 * Sant Lipi: Shabad OS's Gurmukhi typeface (SIL Open Font License), made for
 * their gurbani text, which we store exactly as they write it: its marks
 * (variation selectors on yayya, a joiner where bindi comes before bihari,
 * subscript numerals in headings) are drawn by this font alone, so every
 * Gurmukhi text in the app uses it. It is a *variable* font: one file that
 * can be drawn at any weight from thin to black, which is what the reader's
 * "Thickness" setting adjusts. It has no Latin letters; Android draws any
 * English in mixed text with the system font.
 */
const val DEFAULT_GURMUKHI_WEIGHT = 500

private val families = mutableMapOf<Int, FontFamily>()

/** The Gurmukhi font at a given weight (100 thin, 400 regular, 700 bold, 900 black). */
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
 * A bani's name: on the Nitnem and More banis pages, and the reader's title.
 * 2sp over [GurmukhiSmallStyle], as Sant Lipi's letters are smaller than
 * Noto's were (1.8.0).
 */
val BaniNameStyle = TextStyle(
    fontFamily = GurmukhiFont,
    fontWeight = FontWeight(DEFAULT_GURMUKHI_WEIGHT),
    fontSize = 21.sp,
    lineHeight = 33.sp,
)

/** Smaller Gurmukhi, e.g. in the search box and sheet titles. */
val GurmukhiSmallStyle = TextStyle(
    fontFamily = GurmukhiFont,
    fontWeight = FontWeight(DEFAULT_GURMUKHI_WEIGHT),
    fontSize = 19.sp,
    lineHeight = 30.sp,
)
