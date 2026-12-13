package app.baniforall.ui.home

import androidx.compose.foundation.background
import androidx.compose.ui.unit.sp
import androidx.compose.ui.draw.clip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.WbTwilight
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
import app.baniforall.data.db.BaniEntity
import app.baniforall.ui.components.repository
import app.baniforall.ui.theme.GurmukhiSmallStyle
import app.baniforall.ui.settings.SettingsScaffold

/**
 * Every bani not in Nitnem (from the home page's More banis tile): Asa Ki Var,
 * Shabad Hazare, Tav Prasad Savaiye (Deenan Ki), Aarti, Sukhmani Sahib and
 * Salok Mehla 9 first, then the rest
 * in Shabad OS's order, Damdami Taksal's versions included.
 */
@Composable
fun OtherBanisScreen(onOpenBani: (String) -> Unit, onBack: () -> Unit) {
    val repo = repository()
    // Ready on the first frame when home has already read it (it has, for the
    // tile's count), so nothing pops in while the page slides in.
    val banis by produceState(repo.cachedOtherBanis()) { value = repo.otherBanis() }
    // Same frame as the settings pages: big centered title, then the list.
    SettingsScaffold("More banis", onBack) {
        banis?.forEach { bani -> BaniCard(bani, onClick = { onOpenBani(bani.id) }) }
    }
}

/**
 * Nitnem's banis, in reading order (from the home page's Nitnem tile), like
 * the contents page of a gutka (owner's mockup D, "Nitnem page: banis, not
 * folders" on the keypad canvas): each row is its place in Nitnem (੧-੮), the
 * Gurmukhi name over the English one, and a time-of-day icon at the end, with
 * thin lines between and no cards (tiles looked like folders that open to
 * more).
 */
@Composable
fun NitnemScreen(onOpenBani: (String) -> Unit, onBack: () -> Unit) {
    val repo = repository()
    // Ready on the first frame: home has already read it (for the tile).
    val banis by produceState(repo.cachedNitnemBanis()) { value = repo.nitnemBanis() }
    SettingsScaffold("Nitnem", onBack) {
        banis?.let { NitnemContents(it, onOpenBani) }
    }
}

/** Each Nitnem bani's icon: when it's read (morning, evening, night), and Ardaas. */
private fun nitnemIcon(id: String): ImageVector = when (id) {
    "RHRS" -> Icons.Outlined.WbTwilight
    "SHLA" -> Icons.Outlined.DarkMode
    "ARDS" -> PrayingHands
    else -> Icons.Outlined.WbSunny
}

@Composable
private fun NitnemContents(banis: List<BaniEntity>, onOpenBani: (String) -> Unit) {
    Column {
        banis.forEachIndexed { i, bani ->
            if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 64.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onOpenBani(bani.id) }
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    gurmukhiNumber(i + 1),
                    style = GurmukhiSmallStyle.copy(fontSize = 18.sp, lineHeight = 24.sp),
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(min = 24.dp),
                )
                Column(Modifier.weight(1f)) {
                    Text(bani.nameGuru, style = GurmukhiSmallStyle)
                    Text(
                        bani.nameLatn,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(
                    nitnemIcon(bani.id),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

/** [n] in Gurmukhi digits (੧, ੨, ...). */
private fun gurmukhiNumber(n: Int): String = n.toString().map { '੦' + (it - '0') }.joinToString("")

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
