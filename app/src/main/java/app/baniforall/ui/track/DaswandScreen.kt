package app.baniforall.ui.track

import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import app.baniforall.data.Money
import app.baniforall.data.TrackRepository
import app.baniforall.data.user.DaswandEntryEntity
import app.baniforall.ui.bookmarks.groupShape
import app.baniforall.ui.components.SquircleShape
import app.baniforall.ui.components.trackRepository
import app.baniforall.ui.settings.SettingsScaffold
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/*
 * Daswand (from the Track page's Daswand card; owner's spec, mockups
 * "Daswand page" on the keypad canvas). The big number is what's set aside
 * and ready to give. Only entries change it: Add (money set aside, e.g. 10%
 * of a salary) or Give (e.g. to a gurdwara), each with an amount, a date
 * and an optional note. No balance to set by hand: a mistake is fixed by
 * editing or deleting its entry. The first time, the person picks the
 * currency (once, for good; no conversion, ever) and a starting amount,
 * which is the first entry. The balance can go below zero ("given ahead").
 * The page shows the latest 10 entries, the history page all of them; both
 * grouped by month.
 */

/** Entries on the Daswand page; the rest are on the history page. */
private const val RECENT_ENTRIES = 10

/** Daswand as loaded: [money] is null until it's set up. */
data class DaswandState(val money: Money?, val entries: List<DaswandEntryEntity>) {
    val balance: Long get() = entries.sumOf { it.amount }
}

class DaswandViewModel(track: TrackRepository) : ViewModel() {
    /** Null while loading. */
    val state: StateFlow<DaswandState?> =
        combine(track.daswand, track.daswandEntries) { daswand, entries ->
            DaswandState(daswand?.let { Money(it.currency) }, entries)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

/** The entry sheet: an entry to edit (null = a new one), and whether a new one is a gift. */
private data class EntryEdit(val entry: DaswandEntryEntity?, val give: Boolean)

@Composable
fun DaswandScreen(onOpenHistory: () -> Unit, onBack: () -> Unit) {
    val track = trackRepository()
    val vm = viewModel { DaswandViewModel(track) }
    val state by vm.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var editing by remember { mutableStateOf<EntryEdit?>(null) }

    SettingsScaffold("Daswand", onBack) {
        val s = state ?: return@SettingsScaffold // still loading: just the title
        val money = s.money
        if (money == null) {
            DaswandSetup(onStart = { currency, start ->
                scope.launch { track.setUpDaswand(currency, start, TrackRepository.today()) }
            })
            return@SettingsScaffold
        }
        val thisYear = LocalDate.now().year
        val yearEntries = s.entries.filter { !it.isStart && LocalDate.ofEpochDay(it.day).year == thisYear }
        BalanceCard(
            money = money,
            balance = s.balance,
            setAsideThisYear = yearEntries.filter { it.amount > 0 }.sumOf { it.amount },
            givenThisYear = -yearEntries.filter { it.amount < 0 }.sumOf { it.amount },
            onAdd = { editing = EntryEdit(null, give = false) },
            onGive = { editing = EntryEdit(null, give = true) },
        )
        Spacer(Modifier.height(12.dp)) // 24dp between groups, with the column's 12
        Text(
            "Recent",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 16.dp),
        )
        EntryMonths(s.entries.take(RECENT_ENTRIES), money, onEdit = { editing = EntryEdit(it, it.amount < 0) })
        if (s.entries.size > RECENT_ENTRIES) {
            OutlinedButton(onClick = onOpenHistory, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text("See all history")
            }
        }
        Hint("Tap an entry to edit or delete it.")
    }

    val s = state
    val money = s?.money
    if (s != null && money != null) {
        editing?.let { edit ->
            EntrySheetHost(edit, money, s.balance, track, onClose = { editing = null })
        }
    }
}

/** Every entry, by month (the Daswand page's "See all history"). */
@Composable
fun DaswandHistoryScreen(onBack: () -> Unit) {
    val track = trackRepository()
    val vm = viewModel { DaswandViewModel(track) }
    val state by vm.state.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<EntryEdit?>(null) }

    SettingsScaffold("History", onBack) {
        val s = state ?: return@SettingsScaffold
        val money = s.money ?: return@SettingsScaffold
        EntryMonths(s.entries, money, onEdit = { editing = EntryEdit(it, it.amount < 0) })
        Hint("Tap an entry to edit or delete it.")
    }

    val s = state
    val money = s?.money
    if (s != null && money != null) {
        editing?.let { edit ->
            EntrySheetHost(edit, money, s.balance, track, onClose = { editing = null })
        }
    }
}

/** The entry sheet, and the delete confirmation it can lead to. */
@Composable
private fun EntrySheetHost(edit: EntryEdit, money: Money, balance: Long, track: TrackRepository, onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    var confirmDelete by remember { mutableStateOf<DaswandEntryEntity?>(null) }
    if (confirmDelete == null) {
        DaswandEntrySheet(
            money = money,
            entry = edit.entry,
            initialGive = edit.give,
            balance = balance,
            onSave = { amount, day, note ->
                onClose()
                scope.launch {
                    val entry = edit.entry
                    if (entry == null) track.addDaswandEntry(amount, day, note)
                    else track.updateDaswandEntry(entry.id, amount, day, note)
                }
            },
            onDelete = edit.entry?.let { entry -> { confirmDelete = entry } },
            onDismiss = onClose,
        )
    }
    confirmDelete?.let { entry ->
        AlertDialog(
            onDismissRequest = onClose,
            title = { Text("Delete this entry?") },
            text = {
                Text("${money.signed(entry.amount)} on ${fullDate(entry.day)}. Your balance will change by this amount. This can’t be undone.")
            },
            confirmButton = {
                TextButton(onClick = {
                    onClose()
                    scope.launch { track.deleteDaswandEntry(entry.id) }
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } },
        )
    }
}

/** What's ready to give, this year's totals, and Add / Give. */
@Composable
private fun BalanceCard(
    money: Money,
    balance: Long,
    setAsideThisYear: Long,
    givenThisYear: Long,
    onAdd: () -> Unit,
    onGive: () -> Unit,
) {
    val ahead = balance < 0
    val amountColor = if (ahead) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
    Column(
        Modifier
            .fillMaxWidth()
            .clip(SquircleShape(38.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            if (ahead) "Given ahead" else "Ready to give",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        // Shrinks to fit a long amount rather than cut it off.
        BasicText(
            (if (ahead) "−" else "") + money.format(balance),
            style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.SemiBold, color = amountColor, textAlign = TextAlign.Center),
            maxLines = 1,
            autoSize = TextAutoSize.StepBased(minFontSize = 20.sp, maxFontSize = 44.sp),
        )
        Text(
            if (ahead) "You’ve given more than you’ve set aside"
            else "This year: set aside ${money.format(setAsideThisYear)} · given ${money.format(givenThisYear)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = onAdd, modifier = Modifier.weight(1f).heightIn(min = 48.dp), contentPadding = ButtonDefaults.ButtonWithIconContentPadding) {
                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Add")
            }
            FilledTonalButton(onClick = onGive, modifier = Modifier.weight(1f).heightIn(min = 48.dp), contentPadding = ButtonDefaults.ButtonWithIconContentPadding) {
                Icon(Icons.Outlined.FavoriteBorder, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Give")
            }
        }
    }
}

/** Entries (newest first) under month headings, each with the month's totals in and out. */
@Composable
private fun EntryMonths(entries: List<DaswandEntryEntity>, money: Money, onEdit: (DaswandEntryEntity) -> Unit) {
    val months = entries.groupBy { LocalDate.ofEpochDay(it.day).withDayOfMonth(1) }
    Column {
        months.entries.forEachIndexed { i, (month, rows) ->
            val added = rows.filter { it.amount > 0 }.sumOf { it.amount }
            val given = -rows.filter { it.amount < 0 }.sumOf { it.amount }
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = if (i == 0) 0.dp else 20.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    monthName(month),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    listOfNotNull(
                        if (added > 0) money.signed(added) else null,
                        if (given > 0) money.signed(-given) else null,
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                rows.forEachIndexed { j, entry ->
                    EntryRow(entry, money, groupShape(j, rows.size), onClick = { onEdit(entry) })
                }
            }
        }
    }
}

@Composable
private fun EntryRow(entry: DaswandEntryEntity, money: Money, shape: SquircleShape, onClick: () -> Unit) {
    val given = entry.amount < 0
    val title = entry.note ?: when {
        entry.isStart -> "Starting amount"
        given -> "Given"
        else -> "Added"
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(onClick = onClick)
            .heightIn(min = 64.dp)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        EntryIcon(
            if (given) Icons.Outlined.FavoriteBorder else Icons.Outlined.Add,
            if (given) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
        )
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (entry.note == null && !entry.isStart) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(shortDate(entry.day), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(
            money.signed(entry.amount),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (given) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun EntryIcon(icon: ImageVector, color: androidx.compose.ui.graphics.Color) {
    Box(Modifier.size(40.dp).background(color.copy(alpha = 0.16f), CircleShape), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun Hint(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp),
    )
}

// Dates in the phone's own style (e.g. "12 Dec" or "Dec 12").

private fun pattern(skeleton: String): DateTimeFormatter {
    val locale = Locale.getDefault()
    return DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale)
}

/** "December 2026". */
fun monthName(month: LocalDate): String = pattern("LLLLyyyy").format(month)

/** "12 Dec". */
fun shortDate(day: Long): String = pattern("dMMM").format(LocalDate.ofEpochDay(day))

/** "12 Dec 2026". */
fun fullDate(day: Long): String = pattern("dMMMyyyy").format(LocalDate.ofEpochDay(day))
