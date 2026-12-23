package app.baniforall.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.SettingsBackupRestore
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.baniforall.ui.components.MenuRow
import app.baniforall.ui.components.PageScaffold
import app.baniforall.ui.components.groupShape

/**
 * The settings menu: Appearance, Translations, Backup and About, each its own
 * page. Reading settings (size, thickness) are in the reader, under ⋮.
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
            MenuRow(
                icon = Icons.Outlined.Palette,
                title = "Appearance",
                summary = "Theme, AMOLED black, text size",
                shape = groupShape(0, 4),
                onClick = onOpenAppearance,
            )
            MenuRow(
                icon = GurmukhiToEnglish,
                title = "Translations",
                summary = "Add a teeka or translation",
                shape = groupShape(1, 4),
                onClick = onOpenTranslations,
            )
            MenuRow(
                icon = Icons.Outlined.SettingsBackupRestore,
                title = "Backup",
                summary = "Export or import bookmarks, progress, settings",
                shape = groupShape(2, 4),
                onClick = onOpenBackup,
            )
            MenuRow(
                icon = Icons.Outlined.Info,
                title = "About",
                summary = "Version, source code, credits",
                shape = groupShape(3, 4),
                onClick = onOpenAbout,
            )
        }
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
