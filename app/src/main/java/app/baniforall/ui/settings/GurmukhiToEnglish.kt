package app.baniforall.ui.settings

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * Translations' icon: ੳ to A, the first letters of both alphabets, laid out
 * like Material's Translate icon (whose first letter is 文). The ੳ is Sant
 * Lipi's own outline at weight 650, to match the A, and 1.2x bigger (as tall
 * as the A it looked smaller, its loop taking part of the height); the A is
 * Material's.
 * 24dp; `Icon` tints it.
 */
val GurmukhiToEnglish: ImageVector by lazy {
    ImageVector.Builder("GurmukhiToEnglish", 24.dp, 24.dp, 24f, 24f)
        // Bigger, moved up and left so it stays inside the icon and off the A.
        .addGroup(scaleX = 1.2f, scaleY = 1.2f, translationX = -1f, translationY = -1.7f)
        .addPath(addPathNodes(OORA), fill = SolidColor(Color.Black))
        .clearGroup()
        .addPath(addPathNodes(LATIN_A), pathFillType = PathFillType.EvenOdd, fill = SolidColor(Color.Black))
        .build()
}

private const val OORA =
    "M6.75 15Q7.72 15 8.47 14.68Q9.22 14.36 9.66 13.76Q10.09 13.15 10.09 12.31Q10.09 11.36 9.67 10.8Q9.24 10.25 8.72 10.05Q9.24 9.8 9.68 9.35Q10.12 8.9 10.42 8.26Q10.72 7.62 10.74 6.84H11.52V5.53H10.72Q10.68 4.43 10.16 3.64Q9.64 2.85 8.79 2.43Q7.94 2 6.89 2Q5.88 2 5.01 2.39Q4.15 2.78 3.54 3.56Q2.93 4.34 2.66 5.53H1V6.84H2.45Q2.41 7.26 2.38 7.76Q2.35 8.26 2.35 8.74Q2.35 10.55 2.71 11.75Q3.07 12.96 3.69 13.68Q4.31 14.39 5.1 14.7Q5.89 15 6.75 15Z" +
    "M4.02 9.31 4.01 8.7Q4.01 8.24 4.04 7.74Q4.08 7.25 4.13 6.84H9.03Q8.96 7.59 8.66 8.14Q8.35 8.7 7.82 9Q7.3 9.31 6.54 9.31Z" +
    "M6.74 13.68Q5.64 13.68 4.96 12.87Q4.28 12.06 4.14 10.57H6.72Q7.5 10.57 7.95 11.03Q8.4 11.49 8.4 12.19Q8.4 12.9 7.93 13.29Q7.46 13.68 6.74 13.68Z" +
    "M4.36 5.53Q4.5 4.95 4.82 4.45Q5.15 3.96 5.66 3.66Q6.18 3.36 6.88 3.36Q7.84 3.36 8.44 3.97Q9.05 4.58 9.07 5.53Z"

private const val LATIN_A =
    "M18.5,10h-2L12,22h2l1.12,-3h4.75L21,22h2L18.5,10zM15.88,17l1.62,-4.33L19.12,17h-3.24z"
