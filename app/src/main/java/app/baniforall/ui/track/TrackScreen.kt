package app.baniforall.ui.track

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.baniforall.data.TrackRepository.Companion.SGGS_ANGS
import app.baniforall.data.user.DailyPaathEntity
import app.baniforall.data.user.PaathCounterEntity
import app.baniforall.data.user.SehajPaathEntity
import app.baniforall.ui.components.ActionsSheet
import app.baniforall.ui.components.PageScaffold
import app.baniforall.ui.components.SheetAction
import app.baniforall.ui.components.SquircleShape
import app.baniforall.ui.components.TintedIcon
import app.baniforall.ui.components.groupShape
import app.baniforall.ui.components.repository
import app.baniforall.ui.components.sharpGurmukhi
import app.baniforall.ui.components.trackRepository
import app.baniforall.ui.components.withoutVishraams
import app.baniforall.ui.theme.GurmukhiSmallStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.ZoneId
import java.time.ZonedDateTime

/*
 * The Track page (home page's Track tile; our spec and mockups "Track
 * page: daily grid, wheels, counters" on the keypad canvas). Three sections,
 * each empty until the person adds something:
 * - Daily paath: a grid like a habit tracker's: the
 *   person's paaths as rows, in their own titles and colors; days as
 *   columns, today first, then the 6 days before (3 on screen, swipe for
 *   the rest). Tick or -, by hand. A day starts at midnight on the phone,
 *   so a paath done after midnight is ticked in yesterday's column.
 * - Sehaj paath: the Ang and pankti to start from next time, picked on two
 *   wheels. Nothing in the readers changes it.
 * - Counters: + and -.
 * Long-press (or tap) anything to edit or delete it.
 */

/** Something on the page that can be long-pressed. */
private sealed interface TrackItem {
    val title: String

    data class Daily(val paath: DailyPaathEntity) : TrackItem {
        override val title: String get() = paath.title
    }

    data class Sehaj(val paath: SehajPaathEntity) : TrackItem {
        override val title: String get() = paath.title
    }

    data class Counter(val counter: PaathCounterEntity) : TrackItem {
        override val title: String get() = counter.title
    }
}

/** The daily paath sheet: a paath to edit (null = a new one) and the color it opens with. */
private data class DailyEdit(val paath: DailyPaathEntity?, val color: Int)

/** The sehaj paath sheet: a paath to update (null = a new one). */
private data class SehajEdit(val paath: SehajPaathEntity?)

@Composable
fun TrackScreen(onBack: () -> Unit) {
    val track = trackRepository()
    val gurbani = repository()
    val vm = viewModel { TrackViewModel(track, gurbani) }
    val state by vm.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    // A new day starts at midnight: check on coming back to the page, and at midnight while it's open.
    LifecycleResumeEffect(vm) {
        vm.refreshToday()
        onPauseOrDispose {}
    }
    // The midnight timer runs only while the page is on screen (never in the background).
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(vm, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                delay(millisToMidnight())
                vm.refreshToday()
            }
        }
    }

    var menuFor by remember { mutableStateOf<TrackItem?>(null) }
    var deleting by remember { mutableStateOf<TrackItem?>(null) }
    var dailySheet by remember { mutableStateOf<DailyEdit?>(null) }
    var sehajSheet by remember { mutableStateOf<SehajEdit?>(null) }
    var addingCounter by remember { mutableStateOf(false) }
    var renamingCounter by remember { mutableStateOf<PaathCounterEntity?>(null) }

    // A long-press clicks (combinedClickable does that); a tap on a title opens the menu quietly.
    val openMenu: (TrackItem) -> Unit = { menuFor = it }
    val addDaily: () -> Unit = { scope.launch { dailySheet = DailyEdit(null, track.nextDailyColor()) } }
    val addSehaj: () -> Unit = { sehajSheet = SehajEdit(null) }
    val addCounter: () -> Unit = { addingCounter = true }

    PageScaffold("Track", onBack) {
        val s = state ?: return@PageScaffold // still loading: just the title

        SectionHeader("Daily paath", onAdd = addDaily)
        if (s.daily.isEmpty()) {
            EmptyHint("Keep track of the paaths you do every day", onClick = addDaily)
        } else {
            DailyGrid(
                paaths = s.daily,
                ticks = s.ticks,
                today = s.today,
                onToggle = vm::setTick,
                onMenu = { openMenu(TrackItem.Daily(it)) },
            )
        }

        Spacer(Modifier.height(12.dp)) // 24dp between groups, with the column's 12
        SectionHeader("Sehaj paath", onAdd = addSehaj)
        if (s.sehaj.isEmpty()) {
            EmptyHint("Track your sehaj paaths: the Ang and pankti to start from next time", onClick = addSehaj)
        } else {
            s.sehaj.forEach { row ->
                SehajCard(
                    row = row,
                    onUpdate = { sehajSheet = SehajEdit(row.paath) },
                    onMenu = { openMenu(TrackItem.Sehaj(row.paath)) },
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        SectionHeader("Counters", onAdd = addCounter)
        if (s.counters.isEmpty()) {
            EmptyHint("Count extra paaths, like 10 Japji Sahib", onClick = addCounter)
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                s.counters.forEachIndexed { i, counter ->
                    CounterRow(
                        counter = counter,
                        shape = groupShape(i, s.counters.size),
                        onChange = { vm.changeCount(counter.id, it) },
                        onMenu = { openMenu(TrackItem.Counter(counter)) },
                    )
                }
            }
        }
    }

    menuFor?.let { item ->
        val edit = when (item) {
            is TrackItem.Daily -> SheetAction(Icons.Outlined.Edit, "Edit title and color") {
                menuFor = null; dailySheet = DailyEdit(item.paath, item.paath.color)
            }
            is TrackItem.Sehaj -> SheetAction(Icons.Outlined.Edit, "Update") {
                menuFor = null; sehajSheet = SehajEdit(item.paath)
            }
            is TrackItem.Counter -> SheetAction(Icons.Outlined.Edit, "Rename") {
                menuFor = null; renamingCounter = item.counter
            }
        }
        ActionsSheet(
            title = item.title,
            actions = listOf(
                edit,
                SheetAction(Icons.Outlined.Delete, "Delete", destructive = true) { menuFor = null; deleting = item },
            ),
            onDismiss = { menuFor = null },
        )
    }
    deleting?.let { item ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete “${item.title}”?") },
            text = {
                Text(
                    when (item) {
                        is TrackItem.Daily -> "Its ticks will be deleted too."
                        is TrackItem.Sehaj -> "Your place in it (Ang ${item.paath.ang}) will be lost."
                        is TrackItem.Counter -> "Its count (${item.counter.count}) will be lost."
                    } + " This can’t be undone."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    deleting = null
                    scope.launch {
                        when (item) {
                            is TrackItem.Daily -> track.deleteDailyPaath(item.paath.id)
                            is TrackItem.Sehaj -> track.deleteSehajPaath(item.paath.id)
                            is TrackItem.Counter -> track.deleteCounter(item.counter.id)
                        }
                    }
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } },
        )
    }
    dailySheet?.let { edit ->
        DailyPaathSheet(
            initialTitle = edit.paath?.title.orEmpty(),
            initialColor = edit.color,
            isNew = edit.paath == null,
            onSave = { title, color ->
                dailySheet = null
                scope.launch {
                    if (edit.paath == null) track.addDailyPaath(title, color)
                    else track.editDailyPaath(edit.paath.id, title, color)
                }
            },
            onDismiss = { dailySheet = null },
        )
    }
    sehajSheet?.let { edit ->
        SehajPaathSheet(
            initial = edit.paath,
            gurbani = gurbani,
            onSave = { title, ang, lineId ->
                sehajSheet = null
                scope.launch {
                    if (edit.paath == null) track.addSehajPaath(title, ang, lineId)
                    else track.updateSehajPaath(edit.paath.id, title, ang, lineId)
                }
            },
            onDismiss = { sehajSheet = null },
        )
    }
    if (addingCounter) {
        TitleDialog(
            title = "New counter",
            confirmLabel = "Add",
            onConfirm = { title ->
                addingCounter = false
                scope.launch { track.addCounter(title) }
            },
            onDismiss = { addingCounter = false },
        )
    }
    renamingCounter?.let { counter ->
        TitleDialog(
            title = "Rename counter",
            initial = counter.title,
            confirmLabel = "Rename",
            onConfirm = { title ->
                renamingCounter = null
                scope.launch { track.renameCounter(counter.id, title) }
            },
            onDismiss = { renamingCounter = null },
        )
    }
}

/**
 * Milliseconds until the next midnight on the phone (and a little after, to
 * be past it). In the phone's time zone, so a day with a clock change (23 or
 * 25 hours) is counted right.
 */
private fun millisToMidnight(): Long {
    val zone = ZoneId.systemDefault()
    val now = ZonedDateTime.now(zone)
    val midnight = now.toLocalDate().plusDays(1).atStartOfDay(zone)
    return Duration.between(now, midnight).toMillis() + 500
}

/** A section's title (16dp in, like home's) and its Add button. */
@Composable
private fun SectionHeader(title: String, onAdd: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onAdd, contentPadding = ButtonDefaults.TextButtonWithIconContentPadding) {
            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Add")
        }
    }
}

/** An empty section: a dashed outline with what it's for. Tapping it adds, like Add. */
@Composable
private fun EmptyHint(text: String, onClick: () -> Unit) {
    val shape = SquircleShape(38.dp)
    val line = MaterialTheme.colorScheme.outlineVariant
    Box(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .drawBehind {
                drawOutline(
                    shape.createOutline(size, layoutDirection, this),
                    color = line,
                    style = Stroke(
                        width = 2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx())),
                    ),
                )
            }
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/** A sehaj paath: its title, the Ang and pankti to start from, and how far through it is. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SehajCard(row: SehajRow, onUpdate: () -> Unit, onMenu: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(SquircleShape(38.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .combinedClickable(onClick = onUpdate, onLongClick = onMenu)
            // A little more room under the progress bar than above the title.
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            TintedIcon(Icons.AutoMirrored.Outlined.MenuBook, 44.dp)
            Text(
                row.paath.title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            FilledTonalButton(onClick = onUpdate, contentPadding = ButtonDefaults.ButtonWithIconContentPadding) {
                Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Update")
            }
        }
        Column {
            Text(
                "Start from",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Ang ${row.paath.ang}",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
                if (row.line != null) {
                    Text(
                        withoutVishraams(row.line),
                        style = sharpGurmukhi(GurmukhiSmallStyle),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
        LinearProgressIndicator(
            progress = { row.paath.ang.toFloat() / SGGS_ANGS },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/**
 * A counter: its title, then -, the count and +, each press with a click you
 * feel. Only the title side (everything left of -, full height) opens the
 * menu; the count and the gaps around the buttons do nothing, so a slightly
 * missed + never opens it (our rule, 0.1.40).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun CounterRow(counter: PaathCounterEntity, shape: SquircleShape, onChange: (Int) -> Unit, onMenu: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    val change: (Int) -> Unit = {
        haptics.performHapticFeedback(HapticFeedbackType.VirtualKey)
        onChange(it)
    }
    Row(
        Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .combinedClickable(onClick = onMenu, onLongClick = onMenu)
                .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(
                counter.title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(
            Modifier.padding(end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            OutlinedIconButton(onClick = { change(-1) }, enabled = counter.count > 0) {
                Icon(Icons.Outlined.Remove, contentDescription = "Take one off ${counter.title}")
            }
            Text(
                counter.count.toString(),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(min = 52.dp),
            )
            FilledIconButton(onClick = { change(1) }, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Outlined.Add, contentDescription = "Add one to ${counter.title}")
            }
        }
    }
}
