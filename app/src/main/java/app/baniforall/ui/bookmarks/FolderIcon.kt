package app.baniforall.ui.bookmarks

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/*
 * Bookmark folders drawn like a file manager's (owner's mockup on the keypad
 * canvas, "Bookmarks: file-manager folders, VIBGYOR colors"): a darker back
 * with the tab, and a lighter front. Folders take the rainbow in the order
 * they're made (FolderEntity.color). Muted, fixed tones: they don't follow
 * the wallpaper, and are a little deeper in light mode.
 */

/** Back (with the tab) and front, per color: violet, indigo, blue, green, yellow, orange, red. */
private val DARK_FOLDERS = listOf(
    Color(0xFF6E5BA8) to Color(0xFF9C88D6),
    Color(0xFF5560A0) to Color(0xFF8591CF),
    Color(0xFF3F79AA) to Color(0xFF6EA6D6),
    Color(0xFF3F8160) to Color(0xFF6FAE8C),
    Color(0xFFA38A3C) to Color(0xFFD4BA6A),
    Color(0xFFA86A3C) to Color(0xFFD99868),
    Color(0xFFA35454) to Color(0xFFD48585),
)
private val LIGHT_FOLDERS = listOf(
    Color(0xFF5E4AA0) to Color(0xFF8470C4),
    Color(0xFF434F96) to Color(0xFF6A77BD),
    Color(0xFF2E6698) to Color(0xFF5590C4),
    Color(0xFF2F6E4E) to Color(0xFF559A73),
    Color(0xFF8C7428) to Color(0xFFBFA04A),
    Color(0xFF94592C) to Color(0xFFC88350),
    Color(0xFF8E4343) to Color(0xFFBF6B6B),
)

/** A folder's (back, front) colors for the current theme. */
@Composable
fun folderColors(color: Int): Pair<Color, Color> {
    val light = MaterialTheme.colorScheme.background.luminance() >= 0.5f
    val palette = if (light) LIGHT_FOLDERS else DARK_FOLDERS
    return palette[color.mod(palette.size)]
}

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
    val (back, front) = folderColors(color)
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
        val plus = Stroke(width = 2.5f * s, cap = StrokeCap.Round)
        drawLine(color, Offset(44 * s, 30 * s), Offset(44 * s, 46 * s), plus.width, StrokeCap.Round)
        drawLine(color, Offset(36 * s, 38 * s), Offset(52 * s, 38 * s), plus.width, StrokeCap.Round)
    }
}
