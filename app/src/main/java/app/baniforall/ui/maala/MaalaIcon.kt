package app.baniforall.ui.maala

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

/**
 * The simran maala's icon (home page, beside Settings): a ring of beads
 * with the guru bead and its tassel at the top. Our own drawing.
 */
val MaalaIcon: ImageVector by lazy {
    ImageVector.Builder("Maala", 24.dp, 24.dp, 24f, 24f).apply {
        val cx = 12f
        val cy = 13.5f
        val ring = 7.5f
        val beads = 11 // plus the guru bead, 12 places around the ring
        path(fill = SolidColor(Color.Black)) {
            for (i in 1..beads) {
                val a = -Math.PI / 2 + i * 2 * Math.PI / (beads + 1)
                dot(cx + ring * cos(a).toFloat(), cy + ring * sin(a).toFloat(), 1.35f)
            }
            dot(cx, cy - ring, 1.9f) // the guru bead
        }
        path(stroke = SolidColor(Color.Black), strokeLineWidth = 1.2f, strokeLineCap = StrokeCap.Round) {
            // The tassel, above the guru bead.
            moveTo(cx, cy - ring - 1.9f); lineTo(cx, cy - ring - 3.6f)
            moveTo(cx, cy - ring - 3.6f); lineTo(cx - 1.4f, cy - ring - 5.2f)
            moveTo(cx, cy - ring - 3.6f); lineTo(cx + 1.4f, cy - ring - 5.2f)
        }
    }.build()
}

/** A filled circle, as two half arcs. */
private fun PathBuilder.dot(x: Float, y: Float, r: Float) {
    moveTo(x - r, y)
    arcTo(r, r, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = x + r, y1 = y)
    arcTo(r, r, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = x - r, y1 = y)
    close()
}
