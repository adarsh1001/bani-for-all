package app.baniforall.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.baniforall.ui.components.repository
import app.baniforall.ui.settings.SettingsScaffold

/**
 * Every bani not in Nitnem (from the home page's Other banis tile): Asa Ki Var,
 * Shabad Hazare, Aarti, Sukhmani Sahib and Salok Mehla 9 first, then the rest
 * in Shabad OS's order, Damdami Taksal's versions included.
 */
@Composable
fun OtherBanisScreen(onOpenBani: (String) -> Unit, onBack: () -> Unit) {
    val repo = repository()
    // Ready on the first frame when home has already read it (it has, for the
    // tile's count), so nothing pops in while the page slides in.
    val banis by produceState(repo.cachedOtherBanis()) { value = repo.otherBanis() }
    // Same frame as the settings pages: big centered title, then the list.
    SettingsScaffold("Other banis", onBack) {
        banis?.forEach { bani -> BaniCard(bani, onClick = { onOpenBani(bani.id) }) }
    }
}

/** Nitnem's banis, in reading order (from the home page's Nitnem tile). */
@Composable
fun NitnemScreen(onOpenBani: (String) -> Unit, onBack: () -> Unit) {
    val repo = repository()
    // Ready on the first frame: home has already read it (for the tile).
    val banis by produceState(repo.cachedNitnemBanis()) { value = repo.nitnemBanis() }
    SettingsScaffold("Nitnem", onBack) {
        banis?.forEach { bani -> BaniCard(bani, onClick = { onOpenBani(bani.id) }) }
    }
}

/** A page for a feature not built yet (Bookmarks, Progress): what it will do. */
@Composable
fun ComingSoonScreen(title: String, icon: ImageVector, message: String, onBack: () -> Unit) {
    SettingsScaffold(title, onBack) {
        Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Column(
                Modifier.fillMaxWidth().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    Modifier.size(56.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                }
                Text("Coming soon", style = MaterialTheme.typography.titleMedium)
                Text(
                    message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
