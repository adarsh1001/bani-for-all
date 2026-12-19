package app.baniforall.ui.reader

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.baniforall.ui.components.SquircleShape

/**
 * What a shabad's ⋮ offers above the reader settings (our design A, "Shabad:
 * one button for bookmark, share and settings" on the keypad canvas). Shabads
 * only: in banis and Angs ⋮ has just the settings.
 */
internal class ShabadMenu(val saved: Boolean?, val onBookmark: () -> Unit, val onShare: () -> Unit)

/**
 * The last button of every reader's top bar: ⋮, the same in shabads, banis and
 * Angs (a gear where there are only settings looked like a mistake beside it).
 */
@Composable
internal fun ReaderMenuButton(isShabad: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(
            Icons.Default.MoreVert,
            contentDescription = if (isShabad) "Bookmark, share and reader settings" else "Reader settings",
        )
    }
}

/**
 * Bookmark again, in a shabad's top bar: a shortcut, and it shows at a glance
 * whether the shabad is saved (filled) or not. Nothing until that's known.
 */
@Composable
internal fun BookmarkButton(menu: ShabadMenu) {
    val saved = menu.saved ?: return
    IconButton(onClick = menu.onBookmark) {
        Icon(
            if (saved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
            contentDescription = if (saved) "Remove bookmark" else "Bookmark",
        )
    }
}

/** Bookmark and Share side by side, lower than the settings rows under them. */
@Composable
internal fun ShabadActions(menu: ShabadMenu) {
    val saved = menu.saved == true
    Row(Modifier.fillMaxWidth().padding(bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ActionButton(
            icon = if (saved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
            label = if (saved) "Bookmarked" else "Bookmark",
            onClick = menu.onBookmark,
            active = saved,
            // For TalkBack: "Bookmarked" alone doesn't say what a tap does.
            modifier = Modifier.weight(1f).semantics {
                if (saved) onClick(label = "Remove bookmark", action = null)
            },
        )
        ActionButton(Icons.Outlined.Share, "Share", menu.onShare, Modifier.weight(1f))
    }
}

@Composable
private fun ActionButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = modifier,
        // As home's tiles; on a button this low the corners meet halfway up.
        shape = SquircleShape(38.dp),
        color = if (active) colors.primaryContainer else colors.surfaceContainerHigh,
        contentColor = if (active) colors.onPrimaryContainer else colors.onSurface,
    ) {
        Row(
            Modifier.heightIn(min = 52.dp).padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

/** A shabad's page on Shabad OS's site: their URLs use the same shabad IDs as our data. */
internal fun shabadLink(shabadId: String) = "https://shabados.com/g/$shabadId/"

/**
 * What Share sends: where the shabad is from, then its link on the next line
 * (our spec, after 1.9.2: their site gives chat apps no preview, so a bare
 * link said nothing). No gurbani: other apps' fonts don't know Sant Lipi's
 * marks. [ang] is as in the title bar, null for a source without Angs.
 */
internal fun shabadShareText(shabadId: String, source: String?, ang: String?): String {
    if (source == null) return shabadLink(shabadId)
    val from = listOfNotNull(source, ang).joinToString(", ")
    return "View shabad from $from:\n${shabadLink(shabadId)}"
}

/**
 * Opens Android's share sheet with [shabadShareText]. We never open the link
 * ourselves, so this needs no internet permission.
 */
internal fun shareShabad(context: Context, shabadId: String, source: String?, ang: String?) {
    val send = Intent(Intent.ACTION_SEND)
        .setType("text/plain")
        .putExtra(Intent.EXTRA_TEXT, shabadShareText(shabadId, source, ang))
    context.startActivity(Intent.createChooser(send, null))
}
