package app.baniforall.ui.components

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/**
 * A pill without a seam: fully round ends, like CircleShape's, but the straight
 * edges bend into them gradually. CircleShape's ends are half circles, where a
 * full curve starts at once, which shows as a slight corner where the
 * roundness ends (the same problem [SquircleShape] solves for cards; its own
 * curve would make a pill's ends look boxy).
 *
 * Each end is |x / a|^3 + |y / r|^2 = 1, with r half the height and a = 1.5 r:
 * no bend at all where it meets the straight edges, and at the tip exactly as
 * round as a circle of radius r. For wide shapes: on a pill narrower than
 * 1.5x its height the ends are squeezed to fit.
 */
object PillShape : Shape {

    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val r = size.height / 2f
        val a = min(REACH * r, size.width / 2f)
        val path = Path().apply {
            moveTo(a, 0f)
            // Right end from top to bottom, then the left one back up.
            for (i in 0..STEPS) end(size.width - a, r, a, r, i, side = 1f)
            for (i in 0..STEPS) end(a, r, a, r, i, side = -1f)
            close()
        }
        return Outline.Generic(path)
    }

    /** Point [i] of an end centered at (cx, cy): clockwise, so down on the right ([side] 1) and up on the left (-1). */
    private fun Path.end(cx: Float, cy: Float, a: Float, r: Float, i: Int, side: Float) {
        val t = i.toFloat() / STEPS * PI.toFloat() // 0 to 180 degrees
        val x = a * sin(t).coerceAtLeast(0f).pow(2f / 3f)
        lineTo(cx + side * x, cy - side * r * cos(t))
    }

    // How far an end reaches along the straight edges, in half heights.
    private const val REACH = 1.5f

    // Points per end: smooth well past what a screen can show.
    private const val STEPS = 96
}
