package app.baniforall.ui.settings

import app.baniforall.ui.components.PageScaffold
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.SettingsBackupRestore
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The settings menu: Appearance, Translations, Backup and About, each its own page. Reading settings
 * (size, thickness) live in the reader's Aa sheet.
 */
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenAppearance: () -> Unit,
    onOpenTranslations: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenAbout: () -> Unit,
) {
    PageScaffold("Settings", onBack) {
        // One rounded group: the outer corners are round, the inner ones tight.
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            SettingsLink(
                icon = Icons.Outlined.Palette,
                title = "Appearance",
                summary = "Theme, AMOLED black",
                shape = RoundedCornerShape(16.dp, 16.dp, 4.dp, 4.dp),
                onClick = onOpenAppearance,
            )
            SettingsLink(
                icon = Icons.Outlined.Translate,
                title = "Translations",
                summary = "Add a teeka or translation",
                shape = RoundedCornerShape(4.dp),
                onClick = onOpenTranslations,
            )
            SettingsLink(
                icon = Icons.Outlined.SettingsBackupRestore,
                title = "Backup",
                summary = "Export or import bookmarks, trackers, settings",
                shape = RoundedCornerShape(4.dp),
                onClick = onOpenBackup,
            )
            SettingsLink(
                icon = Icons.Outlined.Info,
                title = "About",
                summary = "Version, source code, credits",
                shape = RoundedCornerShape(4.dp, 4.dp, 16.dp, 16.dp),
                onClick = onOpenAbout,
            )
        }
    }
}

/** A row that opens a settings page. */
@Composable
internal fun SettingsLink(icon: ImageVector, title: String, summary: String, shape: Shape, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = shape, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            IconBadge(icon, 40.dp)
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge)
                Text(
                    summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null, // the row is the button
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** An icon in a tinted circle, as on the settings rows and About cards. */
@Composable
internal fun IconBadge(icon: ImageVector, size: Dp) {
    Box(
        Modifier.size(size).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = null, // decorative: a title always sits beside it
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(if (size < 40.dp) 20.dp else 24.dp),
        )
    }
}

/** A small heading over a group of settings, e.g. "Theme". */
@Composable
internal fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.padding(horizontal = 4.dp),
    )
}
