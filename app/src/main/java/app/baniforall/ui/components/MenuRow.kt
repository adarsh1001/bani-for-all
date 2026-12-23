package app.baniforall.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.baniforall.ui.theme.GurmukhiSmallStyle

/**
 * A row that opens something (a page of Settings, of Reader settings, or a
 * file picker): an icon, a title and a line about it. [onClick] null draws it
 * grayed out and not tappable.
 */
@Composable
fun MenuRow(
    icon: ImageVector,
    title: String,
    summary: String,
    shape: Shape,
    gurmukhiSummary: Boolean = false,
    onClick: (() -> Unit)?,
) {
    val enabled = onClick != null
    val dim = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
    Surface(
        onClick = onClick ?: {},
        enabled = enabled,
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            IconBadge(icon, 40.dp, enabled)
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge, color = if (enabled) Color.Unspecified else dim)
                Text(
                    summary,
                    // Smaller than other Gurmukhi (21sp): it sits under a 16sp title.
                    style = if (gurmukhiSummary) {
                        sharpGurmukhi(GurmukhiSmallStyle.copy(fontSize = 18.sp, lineHeight = 27.sp))
                    } else {
                        MaterialTheme.typography.bodyMedium
                    },
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (enabled) {
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null, // the row is the button
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * An icon in a filled circle, as on the settings rows and About cards.
 * [enabled] false grays it out.
 */
@Composable
fun IconBadge(icon: ImageVector, size: Dp, enabled: Boolean = true) {
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier.size(size).background(
            if (enabled) colors.primaryContainer else colors.onSurface.copy(alpha = 0.08f),
            CircleShape,
        ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = null, // decorative: a title always sits beside it
            tint = if (enabled) colors.onPrimaryContainer else colors.onSurface.copy(alpha = 0.38f),
            modifier = Modifier.size(if (size < 40.dp) 20.dp else 24.dp),
        )
    }
}
