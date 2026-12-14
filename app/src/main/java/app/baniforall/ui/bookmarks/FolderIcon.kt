package app.baniforall.ui.bookmarks

import app.baniforall.ui.components.rainbowColors
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/*
 * Bookmark folders drawn like a file manager's (our mockup on the keypad
 * canvas, "Bookmarks: file-manager folders, VIBGYOR colors"): a darker back
 * with the tab, and a lighter front, in the folder's own color from the
 * app's rainbow (FolderEntity.color, picked by the person; see Rainbow.kt).
 */

// The drawing is on an 88 x 70 grid, scaled to the size asked for.
private const val GRID_W = 88f
private const val GRID_H = 70f

/** The folder's back: rounded, with the tab at the top left. */
private fun backPath(s: Float) = Path().apply {
    moveTo(4 * s, 12 * s)
    quadraticTo(4 * s, 6 * s, 10 * s, 6 * s)
    lineTo(30 * s, 6 * s)
    lineTo(37 * s, 13 * s)
    lineTo(78 * s, 13 * s)
    quadraticTo(84 * s, 13 * s, 84 * s, 19 * s)
    lineTo(84 * s, 25 * s)
    lineTo(4 * s, 25 * s)
    close()
}

/** A colored folder, [width] wide. */
@Composable
fun FolderIcon(color: Int, width: Dp = 88.dp) {
    val (back, front) = rainbowColors(color)
    Canvas(Modifier.size(width, width * (GRID_H / GRID_W))) {
        val s = size.width / GRID_W
        drawPath(backPath(s), back)
        drawRoundRect(front, Offset(4 * s, 18 * s), Size(80 * s, 48 * s), CornerRadius(7 * s))
        // A faint highlight along the front's top edge.
        drawRoundRect(Color.White.copy(alpha = 0.18f), Offset(4 * s, 18 * s), Size(80 * s, 2 * s), CornerRadius(1 * s))
    }
}

/** "New folder": a dashed folder outline with a plus, in [color]. */
@Composable
fun NewFolderIcon(color: Color, width: Dp = 88.dp) {
    Canvas(Modifier.size(width, width * (GRID_H / GRID_W))) {
        val s = size.width / GRID_W
        val outline = Path().apply {
            moveTo(10 * s, 6 * s)
            lineTo(30 * s, 6 * s)
            lineTo(37 * s, 13 * s)
            lineTo(78 * s, 13 * s)
            quadraticTo(84 * s, 13 * s, 84 * s, 19 * s)
            lineTo(84 * s, 60 * s)
            quadraticTo(84 * s, 66 * s, 78 * s, 66 * s)
            lineTo(10 * s, 66 * s)
            quadraticTo(4 * s, 66 * s, 4 * s, 60 * s)
            lineTo(4 * s, 12 * s)
            quadraticTo(4 * s, 6 * s, 10 * s, 6 * s)
            close()
        }
        drawPath(
            outline,
            color,
            style = Stroke(width = 2 * s, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5 * s, 4 * s))),
        )
        val plusWidth = 2.5f * s
        drawLine(color, Offset(44 * s, 30 * s), Offset(44 * s, 46 * s), plusWidth, StrokeCap.Round)
        drawLine(color, Offset(36 * s, 38 * s), Offset(52 * s, 38 * s), plusWidth, StrokeCap.Round)
    }
}
