package app.baniforall.ui.components

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Rounded corners without a seam ("squircle"), as in Samsung One UI and iOS.
 *
 * A plain rounded corner (RoundedCornerShape) is a circular arc: the straight
 * edge stops and a full curve starts at once, which shows as a slight
 * sharpness where the roundness ends (owner's feedback). Here each corner is
 * a quarter of a superellipse, |x|^4 + |y|^4 = R^4: the bend starts at zero
 * and grows smoothly. It's what CSS `corner-shape: squircle` draws, so the
 * app matches the design mockups.
 *
 * Each value is the corner's extent R: how far the curve reaches along each
 * edge. The curve is shallower than a circular arc of the same size (about
 * 0.16 R deep on the diagonal, against 0.29 r), so R 38 looks about as round
 * as a 21dp plain corner.
 *
 * Nesting: an inner corner R_in = R_out - 1.75 x the padding between them
 * keeps the gap even all the way round (38 outer, 8 padding, 24 inner).
 */
class SquircleShape(
    private val topStart: Dp,
    private val topEnd: Dp = topStart,
    private val bottomEnd: Dp = topStart,
    private val bottomStart: Dp = topStart,
) : Shape {

    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val w = size.width
        val h = size.height
        val max = min(w, h) / 2f
        fun px(dp: Dp) = with(density) { dp.toPx() }.coerceIn(0f, max)
        val ltr = layoutDirection == LayoutDirection.Ltr
        val tl = px(if (ltr) topStart else topEnd)
        val tr = px(if (ltr) topEnd else topStart)
        val br = px(if (ltr) bottomEnd else bottomStart)
        val bl = px(if (ltr) bottomStart else bottomEnd)

        val path = Path().apply {
            moveTo(tl, 0f)
            lineTo(w - tr, 0f)
            corner(w - tr, tr, tr, sx = 1f, sy = -1f, fromEdge = false)
            lineTo(w, h - br)
            corner(w - br, h - br, br, sx = 1f, sy = 1f, fromEdge = true)
            lineTo(bl, h)
            corner(bl, h - bl, bl, sx = -1f, sy = 1f, fromEdge = false)
            lineTo(0f, tl)
            corner(tl, tl, tl, sx = -1f, sy = -1f, fromEdge = true)
            close()
        }
        return Outline.Generic(path)
    }

    /**
     * One superellipse corner around center (cx, cy), bulging towards (sx, sy).
     * Points: (cx + sx R cos(t)^1/2, cy + sy R sin(t)^1/2), t in [0, pi/2].
     * [fromEdge] true runs from the vertical edge (t = 0) to the horizontal one,
     * false the other way, so the path keeps going clockwise.
     */
    private fun Path.corner(cx: Float, cy: Float, r: Float, sx: Float, sy: Float, fromEdge: Boolean) {
        if (r <= 0f) return
        for (i in 1..STEPS) {
            // Sampled with an ease (sin^2), denser near both ends, where the
            // curve meets the edges and x or y changes fastest.
            val u = i.toFloat() / STEPS
            val s = sin(u * PI / 2).let { (it * it).toFloat() }
            val t = (if (fromEdge) s else 1f - s) * (PI / 2).toFloat()
            val x = cx + sx * r * sqrt(cos(t).coerceAtLeast(0f))
            val y = cy + sy * r * sqrt(sin(t).coerceAtLeast(0f))
            lineTo(x, y)
        }
    }

    override fun equals(other: Any?): Boolean =
        other is SquircleShape && other.topStart == topStart && other.topEnd == topEnd &&
            other.bottomEnd == bottomEnd && other.bottomStart == bottomStart

    override fun hashCode(): Int = ((topStart.hashCode() * 31 + topEnd.hashCode()) * 31 + bottomEnd.hashCode()) * 31 + bottomStart.hashCode()

    private companion object {
        // Points per corner: smooth well past what a screen can show.
        const val STEPS = 32
    }
}
