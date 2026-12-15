package app.baniforall.ui.home

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.IconButton
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.baniforall.ui.components.groupShape
import app.baniforall.ui.components.settingsRepository
import kotlinx.coroutines.launch
import app.baniforall.ui.components.PageScaffold
import androidx.compose.ui.unit.sp
import androidx.compose.ui.draw.clip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.WbTwilight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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

/**
 * Every bani not in Nitnem (from the home page's More banis tile): Asa Ki Var,
 * Shabad Hazare, Tav Prasad Savaiye (Deenan Ki), Aarti, Sukhmani Sahib and
 * Salok Mehla 9 first, then the rest
 * in Shabad OS's order, Damdami Taksal's versions included. Any of them can be
 * pinned to the top.
 */
@Composable
fun OtherBanisScreen(onOpenBani: (String) -> Unit, onBack: () -> Unit) {
    val repo = repository()
    val settings = settingsRepository()
    val scope = rememberCoroutineScope()
    // Both ready on the first frame when home has already read them (it has),
    // so nothing pops in or moves while the page slides in.
    val banis by produceState(repo.cachedOtherBanis()) { value = repo.otherBanis() }
    val pinned by settings.pinnedBanis.collectAsStateWithLifecycle(initialValue = settings.cachedPinnedBanis())
    // Same frame as the settings pages: big centered title, then the list.
    PageScaffold("More banis", onBack) {
        OtherBanisList(
            banis = banis ?: return@PageScaffold,
            pinnedIds = pinned ?: return@PageScaffold,
            onOpenBani = onOpenBani,
            onTogglePin = { id -> scope.launch { settings.togglePinnedBani(id) } },
        )
    }
}

/**
 * More banis' list (mockup A, "More banis: pin the ones you do" on the keypad
 * canvas): a pin on every row; pinned banis move into a group of their own on
 * top, in the order they were pinned, and leave the list below. The "Pinned"
 * and "Other banis" titles show only once something is pinned, so for a new
 * user it's one plain list.
 */
@Composable
internal fun ColumnScope.OtherBanisList(
    banis: List<BaniEntity>,
    pinnedIds: List<String>,
    onOpenBani: (String) -> Unit,
    onTogglePin: (String) -> Unit,
) {
    // A pinned bani missing after a data update is skipped.
    val pinned = pinnedIds.mapNotNull { id -> banis.firstOrNull { it.id == id } }
    if (pinned.isNotEmpty()) {
        ListTitle("Pinned")
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            pinned.forEachIndexed { i, bani ->
                key(bani.id) {
                    BaniRow(bani, true, groupShape(i, pinned.size), { onOpenBani(bani.id) }, { onTogglePin(bani.id) })
                }
            }
        }
        // 24dp above it in all (the page's 12 + 12): a new group, as on home.
        if (pinned.size < banis.size) ListTitle("Other banis", Modifier.padding(top = 12.dp))
    }
    banis.filter { it !in pinned }.forEach { bani ->
        key(bani.id) {
            BaniRow(bani, false, CardDefaults.shape, { onOpenBani(bani.id) }, { onTogglePin(bani.id) })
        }
    }
}

@Composable
private fun ListTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.padding(start = 16.dp).semantics { heading() },
    )
}

/** A bani as a card: Gurmukhi name over English name, and its pin at the end. */
@Composable
private fun BaniRow(bani: BaniEntity, pinned: Boolean, shape: Shape, onOpen: () -> Unit, onTogglePin: () -> Unit) {
    Card(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Row(Modifier.padding(end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            // The names take the width the pin leaves, so a long one wraps
            // beside the pin, never under it.
            Column(Modifier.weight(1f).padding(start = 16.dp, top = 12.dp, bottom = 12.dp)) {
                Text(bani.nameGuru, style = GurmukhiSmallStyle)
                Text(
                    bani.nameLatn,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onTogglePin) {
                Icon(
                    if (pinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                    contentDescription = if (pinned) "Unpin ${bani.nameLatn}" else "Pin ${bani.nameLatn}",
                    // Quiet until pinned: there's one on every row.
                    tint = if (pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

/**
 * Nitnem's banis, in reading order (from the home page's Nitnem tile), like
 * the contents page of a gutka (mockup D, "Nitnem page: banis, not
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
    PageScaffold("Nitnem", onBack) {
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
