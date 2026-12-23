package app.baniforall.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import app.baniforall.ui.components.PillShape
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.math.abs

/** The search page's pills: round ends that ease into the straight edges. */
@RunWith(RobolectricTestRunner::class)
class PillShapeTest {
    private fun outline(width: Float, height: Float) =
        PillShape.createOutline(Size(width, height), LayoutDirection.Ltr, Density(1f)) as Outline.Generic

    /** The outline's corner points, as Android itself reports them. */
    private fun points(width: Float, height: Float): List<Offset> =
        outline(width, height).path.asAndroidPath().approximate(0.1f).toList().chunked(3) { (_, x, y) -> Offset(x, y) }

    @Test
    fun `it fills its box, wide or narrow`() {
        for ((w, h) in listOf(1000f to 160f, 160f to 90f, 100f to 90f)) {
            val bounds = outline(w, h).path.getBounds()
            assertEquals(0f, bounds.left, 0.5f)
            assertEquals(0f, bounds.top, 0.5f)
            assertEquals(w, bounds.right, 0.5f)
            assertEquals(h, bounds.bottom, 0.5f)
        }
    }

    @Test
    fun `the edge leaves the straight slowly, unlike a half circle's`() {
        // Half height 80, so the ends reach 120. 30 in from there the edge has
        // dropped about 1; a circle of radius 80 has dropped 5.8 by then.
        val drop = points(1000f, 160f).filter { it.y < 80f && abs(it.x - 90f) < 5f }.maxOf { it.y }
        assertTrue("$drop", drop in 0.3f..2f)
    }
}
