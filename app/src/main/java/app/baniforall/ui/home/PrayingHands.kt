package app.baniforall.ui.home

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * Praying hands (folded hands), for Ardaas on the Nitnem page: our own
 * outline drawing (owner asked for 🙏), 24dp, stroked to match the outlined
 * Material icons beside it. `Icon` tints it.
 */
val PrayingHands: ImageVector by lazy {
    val builder = ImageVector.Builder("PrayingHands", 24.dp, 24.dp, 24f, 24f)
    listOf(
        "M12 6.5C11.4 4.2 10.2 3.6 9.6 5.2L8 11l-3 3.5-2 2 3.5 3.5 4-3.5c1-0.9 1.5-2 1.5-3.5z",
        "M12 6.5c0.6-2.3 1.8-2.9 2.4-1.3L16 11l3 3.5 2 2-3.5 3.5-4-3.5c-1-0.9-1.5-2-1.5-3.5z",
        "M12 6.5V13",
    ).forEach { d ->
        builder.addPath(
            pathData = addPathNodes(d),
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
    }
    builder.build()
}
