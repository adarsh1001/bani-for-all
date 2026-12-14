package app.baniforall.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/* Rows grouped like the home page's recent searches, and tinted icon circles. */

/**
 * Shapes for a group of rows, as in the home page's recent searches: round
 * outer corners (38), tight corners where rows meet (10).
 */
fun groupShape(index: Int, size: Int): SquircleShape {
    val outer = 38.dp
    val inner = 10.dp
    return when {
        size == 1 -> SquircleShape(outer)
        index == 0 -> SquircleShape(outer, outer, inner, inner)
        index == size - 1 -> SquircleShape(inner, inner, outer, outer)
        else -> SquircleShape(inner)
    }
}

/**
 * An icon in a lightly tinted circle of its own color: the theme's primary
 * (the page title's) unless [color] says otherwise.
 */
@Composable
fun TintedIcon(icon: ImageVector, size: Dp = 40.dp, color: Color? = null) {
    val accent = color ?: MaterialTheme.colorScheme.primary
    Box(
        Modifier.size(size).background(accent.copy(alpha = 0.16f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(size * 0.55f))
    }
}
