package app.baniforall.ui.home

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.animateBounds
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LookaheadScope
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.baniforall.data.db.BaniEntity
import app.baniforall.ui.components.PageScaffold
import app.baniforall.ui.components.SquircleShape
import app.baniforall.ui.components.repository
import app.baniforall.ui.components.settingsRepository
import kotlinx.coroutines.launch

/**
 * Every bani not in Nitnem (from the home page's More banis tile): Asa Ki Var,
 * Shabad Hazare, Tav Prasad Savaiye (Deenan Ki), Aarti, Sukhmani Sahib and
 * Salok Mehla 9 first, then the rest in Shabad OS's order, Damdami Taksal's
 * versions included. Any of them can be pinned to the top.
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

/** One thing in More banis' list: a title or a bani, each keeping its [key] wherever it moves. */
private sealed interface ListEntry { val key: String }
private class TitleEntry(val text: String, val visible: Boolean, val space: Dp) : ListEntry { override val key = "title:$text" }
private class BaniEntry(val bani: BaniEntity, val pinned: Boolean, val space: Dp, val top: Dp, val bottom: Dp) : ListEntry {
    override val key = bani.id
}

/**
 * The list in order, with the space above each entry and the corners of each
 * row: pinned rows are one group (as groupShape: 38 outside, 10 where they
 * meet, 2dp apart), the rest are cards of their own.
 */
private fun listEntries(pinned: List<BaniEntity>, others: List<BaniEntity>): List<ListEntry> = buildList {
    add(TitleEntry("Pinned", visible = pinned.isNotEmpty(), space = 0.dp))
    pinned.forEachIndexed { i, bani ->
        add(BaniEntry(
            bani, true,
            space = if (i == 0) 12.dp else 2.dp,
            top = if (i == 0) 38.dp else 10.dp,
            bottom = if (i == pinned.lastIndex) 38.dp else 10.dp,
        ))
    }
    // 24dp above it: a new group, as on home.
    add(TitleEntry("Other banis", visible = pinned.isNotEmpty() && others.isNotEmpty(), space = 24.dp))
    others.forEachIndexed { i, bani ->
        // 22 looks like Material's plain 12dp card corner, and can grow into the group's.
        add(BaniEntry(bani, false, space = if (i == 0 && pinned.isEmpty()) 0.dp else 12.dp, top = 22.dp, bottom = 22.dp))
    }
}

/** A row's glide to its new place when a bani is pinned or unpinned. */
private const val MOVE_MS = 450
private fun <T> moveSpec() = tween<T>(MOVE_MS, easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)) // Material's emphasized

/**
 * More banis' list (mockup A, "More banis: pin the ones you do" on the keypad
 * canvas): a pin on every row; pinned banis move into a group of their own on
 * top, in the order they were pinned, and leave the list below. The "Pinned"
 * and "Other banis" titles show only once something is pinned, so for a new
 * user it's one plain list.
 *
 * Pinning glides the row to its new place, over the others, while they make
 * room and the titles fade. For that every row has to stay the same row when
 * it changes group, so the list is one flat run of keyed entries.
 */
@Composable
internal fun OtherBanisList(
    banis: List<BaniEntity>,
    pinnedIds: List<String>,
    onOpenBani: (String) -> Unit,
    onTogglePin: (String) -> Unit,
) {
    // A pinned bani missing after a data update is skipped.
    val pinned = pinnedIds.mapNotNull { id -> banis.firstOrNull { it.id == id } }
    var lastMoved by remember { mutableStateOf<String?>(null) }
    LookaheadScope {
        Column {
            for (entry in listEntries(pinned, banis - pinned.toSet())) {
                key(entry.key) {
                    when (entry) {
                        is TitleEntry -> ListTitle(entry, this@LookaheadScope)
                        is BaniEntry -> BaniRow(
                            entry,
                            onOpen = { onOpenBani(entry.bani.id) },
                            onTogglePin = {
                                lastMoved = entry.bani.id
                                onTogglePin(entry.bani.id)
                            },
                            modifier = Modifier
                                .zIndex(if (entry.bani.id == lastMoved) 1f else 0f)
                                .padding(top = entry.space)
                                .glide(this@LookaheadScope),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun Modifier.glide(scope: LookaheadScope): Modifier = animateBounds(scope, boundsTransform = { _, _ -> moveSpec() })

/** A group's title. It fades in and out, giving up its space at once so the rows can start moving. */
@Composable
private fun ListTitle(entry: TitleEntry, scope: LookaheadScope) {
    val alpha by animateFloatAsState(if (entry.visible) 1f else 0f, moveSpec(), label = "title")
    if (!entry.visible && alpha == 0f) return
    Text(
        entry.text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .layout { measurable, constraints ->
                val text = measurable.measure(constraints)
                layout(text.width, if (entry.visible) text.height else 0) { text.place(0, 0) }
            }
            .graphicsLayer { this.alpha = alpha }
            .padding(top = entry.space)
            .glide(scope)
            .padding(start = 16.dp)
            .semantics { heading() },
    )
}

/** A bani as a card: Gurmukhi name over English name, and its pin at the end. */
@Composable
private fun BaniRow(entry: BaniEntry, onOpen: () -> Unit, onTogglePin: () -> Unit, modifier: Modifier) {
    val bani = entry.bani
    val top by animateDpAsState(entry.top, moveSpec(), label = "top corners")
    val bottom by animateDpAsState(entry.bottom, moveSpec(), label = "bottom corners")
    Card(
        onClick = onOpen,
        modifier = modifier.fillMaxWidth(),
        shape = SquircleShape(top, top, bottom, bottom),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Row(Modifier.padding(end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            // The names take the width the pin leaves, so a long one wraps
            // beside the pin, never under it.
            BaniListNames(bani, Modifier.weight(1f).padding(start = 16.dp, top = 12.dp, bottom = 12.dp))
            IconButton(onClick = onTogglePin) {
                Icon(
                    if (entry.pinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                    contentDescription = if (entry.pinned) "Unpin ${bani.nameLatn}" else "Pin ${bani.nameLatn}",
                    // Quiet until pinned: there's one on every row.
                    tint = if (entry.pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}
