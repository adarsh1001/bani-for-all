package app.baniforall.ui.track

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ChevronRight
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
import androidx.compose.material3.ripple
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import app.baniforall.data.GurbaniRepository
import app.baniforall.data.Money
import app.baniforall.data.TrackRepository
import app.baniforall.data.TrackRepository.Companion.DAYS_KEPT
import app.baniforall.data.TrackRepository.Companion.SGGS_ANGS
import app.baniforall.data.user.DailyPaathEntity
import app.baniforall.data.user.PaathCounterEntity
import app.baniforall.data.user.SehajPaathEntity
import app.baniforall.ui.bookmarks.ActionsSheet
import app.baniforall.ui.bookmarks.FolderNameDialog
import app.baniforall.ui.bookmarks.SheetAction
import app.baniforall.ui.bookmarks.TintedIcon
import app.baniforall.ui.bookmarks.folderColors
import app.baniforall.ui.bookmarks.groupShape
import app.baniforall.ui.components.SquircleShape
import app.baniforall.ui.components.repository
import app.baniforall.ui.components.trackRepository
import app.baniforall.ui.components.withoutVishraams
import app.baniforall.ui.settings.SettingsScaffold
import app.baniforall.ui.theme.GurmukhiSmallStyle
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.Duration
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.TextStyle as DateTextStyle
import java.util.Locale

/*
 * The Track page (home page's Track tile; our spec and mockups "Track
 * page: daily grid, wheels, counters" on the keypad canvas). Three sections,
 * each empty until the person adds something, then a card to Daswand, which
 * has its own page:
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

/** Width of one day's column in the daily grid. */
private val DAY_WIDTH = 64.dp

/** Day columns on screen at once (today and the 2 days before); the rest scroll. */
private const val VISIBLE_DAYS = 3

/** A sehaj paath with its line's text (null if the line is gone after a data update). */
data class SehajRow(val paath: SehajPaathEntity, val line: String?)

data class TrackState(
    val today: Long,
    val daily: List<DailyPaathEntity>,
    /** (paath ID, day) for every tick in the days shown. */
    val ticks: Set<Pair<Long, Long>>,
    val sehaj: List<SehajRow>,
    val counters: List<PaathCounterEntity>,
    /** "₹12,000 ready to give", or null before daswand is set up. */
    val daswand: String?,
)

@OptIn(ExperimentalCoroutinesApi::class)
class TrackViewModel(private val track: TrackRepository, gurbani: GurbaniRepository) : ViewModel() {
    private val today = MutableStateFlow(TrackRepository.today())

    /** Checks the date again (on returning to the page, and at midnight). */
    fun refreshToday() {
        today.value = TrackRepository.today()
    }

    init {
        // Only 7 days are ever kept.
        viewModelScope.launch { today.collect { track.pruneTicks(it) } }
    }

    private val ticks = today.flatMapLatest { day ->
        track.ticksSince(day - (DAYS_KEPT - 1)).map { list -> day to list.map { it.paathId to it.day }.toSet() }
    }

    private val sehaj = track.sehajPaaths.mapLatest { list ->
        val lines = gurbani.linesAsHits(list.mapNotNull { it.lineId }).associateBy { it.id }
        list.map { SehajRow(it, it.lineId?.let { id -> lines[id]?.gurmukhi }) }
    }

    private val daswand = combine(track.daswand, track.daswandEntries) { daswand, entries ->
        daswand?.let {
            val money = Money(it.currency)
            val balance = entries.sumOf { e -> e.amount }
            money.format(balance) + if (balance < 0) " given ahead" else " ready to give"
        }
    }

    /** Null while loading. */
    val state: StateFlow<TrackState?> =
        combine(track.dailyPaaths, ticks, sehaj, track.counters, daswand) { daily, (day, tickSet), sehaj, counters, daswand ->
            TrackState(day, daily, tickSet, sehaj, counters, daswand)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setTick(paathId: Long, day: Long, done: Boolean) {
        viewModelScope.launch { track.setTick(paathId, day, done) }
    }

    fun changeCount(id: Long, delta: Int) {
        viewModelScope.launch { track.changeCount(id, delta) }
    }
}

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
fun TrackScreen(onOpenDaswand: () -> Unit, onBack: () -> Unit) {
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

    SettingsScaffold("Track", onBack) {
        val s = state ?: return@SettingsScaffold // still loading: just the title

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

        Spacer(Modifier.height(12.dp))
        DaswandCard(s.daswand, onOpenDaswand)

        if (s.daily.isNotEmpty() || s.sehaj.isNotEmpty() || s.counters.isNotEmpty()) {
            Text(
                "Long-press a paath or counter to edit or delete it.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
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
        FolderNameDialog(
            title = "New counter",
            label = "Title",
            confirmLabel = "Add",
            onConfirm = { title ->
                addingCounter = false
                scope.launch { track.addCounter(title) }
            },
            onDismiss = { addingCounter = false },
        )
    }
    renamingCounter?.let { counter ->
        FolderNameDialog(
            title = "Rename counter",
            label = "Title",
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

/**
 * A daily paath's color (0-6, the folders' rainbow) for text and ticks: the
 * folder's lighter front in dark mode, its deeper back in light mode, so
 * it reads on the page.
 */
@Composable
fun paathColor(color: Int): Color {
    val (back, front) = folderColors(color)
    return if (MaterialTheme.colorScheme.background.luminance() >= 0.5f) back else front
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

/**
 * The daily paaths as a habit tracker's grid: titles on the left, then a
 * column per day, today first. Every row's days scroll together (one
 * [ScrollState]), the titles stay put.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DailyGrid(
    paaths: List<DailyPaathEntity>,
    ticks: Set<Pair<Long, Long>>,
    today: Long,
    onToggle: (paathId: Long, day: Long, done: Boolean) -> Unit,
    onMenu: (DailyPaathEntity) -> Unit,
) {
    val scroll = rememberScrollState()
    val days = remember(today) { (0 until DAYS_KEPT).map { LocalDate.ofEpochDay(today - it) } }
    val locale = Locale.getDefault()
    Column {
        Row(verticalAlignment = Alignment.Bottom) {
            Spacer(Modifier.weight(1f))
            Row(Modifier.width(DAY_WIDTH * VISIBLE_DAYS).edgeFade(scroll).horizontalScroll(scroll)) {
                days.forEachIndexed { i, date ->
                    DayHeader(
                        dayOfMonth = date.dayOfMonth,
                        shortName = date.dayOfWeek.getDisplayName(DateTextStyle.SHORT, locale),
                        fullName = if (i == 0) "Today" else date.dayOfWeek.getDisplayName(DateTextStyle.FULL, locale) + " " + date.dayOfMonth,
                        isToday = i == 0,
                        done = doneOn(paaths, ticks, date.toEpochDay()),
                        total = paaths.size,
                    )
                }
            }
        }
        paaths.forEach { paath ->
            val color = paathColor(paath.color)
            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    paath.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 19.sp, lineHeight = 26.sp),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    color = color,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .combinedClickable(onClick = { onMenu(paath) }, onLongClick = { onMenu(paath) })
                        .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                )
                Row(Modifier.width(DAY_WIDTH * VISIBLE_DAYS).edgeFade(scroll).horizontalScroll(scroll)) {
                    days.forEachIndexed { i, date ->
                        val day = date.toEpochDay()
                        val done = (paath.id to day) in ticks
                        val dayName = if (i == 0) "today" else date.dayOfWeek.getDisplayName(DateTextStyle.FULL, locale) + " " + date.dayOfMonth
                        TickCell(
                            done = done,
                            color = color,
                            description = "${paath.title}, $dayName",
                            onToggle = { onToggle(paath.id, day, it) },
                        )
                    }
                }
            }
        }
    }
}

/** How many of [paaths] are ticked on [day]. */
internal fun doneOn(paaths: List<DailyPaathEntity>, ticks: Set<Pair<Long, Long>>, day: Long): Int =
    paaths.count { (it.id to day) in ticks }

/**
 * "Done" green: one fixed tone (like the folder colors, not the
 * wallpaper's), so a finished day always looks the same. Deeper in light
 * mode; the date on it is dark green in dark mode, white in light.
 */
@Composable
private fun doneGreen(): Pair<Color, Color> =
    if (MaterialTheme.colorScheme.background.luminance() >= 0.5f) Color(0xFF2E8B4E) to Color.White
    else Color(0xFF5CC27D) to Color(0xFF0E2A17)

/**
 * A day's column header (design C of "Daily paath: a day with everything
 * done" on the keypad canvas): its date in a thin ring that fills as the
 * day's paaths are ticked, and once every one is, a solid green circle with
 * the day's name in green, so a finished day shows at a glance.
 */
@Composable
internal fun DayHeader(dayOfMonth: Int, shortName: String, fullName: String, isToday: Boolean, done: Int, total: Int) {
    val complete = total > 0 && done == total
    val fraction by animateFloatAsState(if (total > 0) done.toFloat() / total else 0f, label = "day progress")
    val (green, onGreen) = doneGreen()
    val track = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.22f)
    val dateColor = when {
        complete -> onGreen
        isToday -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurface
    }
    Column(
        Modifier
            .width(DAY_WIDTH)
            .padding(bottom = 4.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = if (complete) "$fullName, all done" else "$fullName, $done of $total done"
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(DAY_RING)
                .drawBehind {
                    if (complete) {
                        drawCircle(green)
                    } else {
                        val width = 3.dp.toPx()
                        val inset = width / 2
                        val arcSize = Size(size.width - width, size.height - width)
                        drawArc(track, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(width))
                        if (fraction > 0f) {
                            drawArc(
                                green, -90f, 360f * fraction, false, Offset(inset, inset), arcSize,
                                style = Stroke(width, cap = StrokeCap.Round),
                            )
                        }
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                dayOfMonth.toString(),
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp, lineHeight = 22.sp),
                fontWeight = if (complete) FontWeight.Bold else FontWeight.SemiBold,
                color = dateColor,
            )
        }
        Text(
            shortName,
            style = MaterialTheme.typography.labelLarge,
            color = when {
                complete -> green
                isToday -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}

/** The ring around each day's date. */
private val DAY_RING = 40.dp

/** How wide the fade at an edge of the day columns is. */
private val EDGE_FADE = 28.dp

/**
 * Fades the day columns out at an edge that has more days beyond it (left
 * once scrolled from today, right until the oldest day), so it's clear they
 * scroll and which way. The fade grows in over the first [EDGE_FADE] of
 * scrolling. Goes before horizontalScroll, so the fade stays at the edges.
 */
private fun Modifier.edgeFade(scroll: ScrollState): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val fade = EDGE_FADE.toPx()
        val left = (scroll.value / fade).coerceIn(0f, 1f)
        val right = ((scroll.maxValue - scroll.value) / fade).coerceIn(0f, 1f)
        if (left > 0f) {
            drawRect(
                Brush.horizontalGradient(listOf(Color.Black.copy(alpha = 1f - left), Color.Black), startX = 0f, endX = fade),
                size = Size(fade, size.height),
                blendMode = BlendMode.DstIn,
            )
        }
        if (right > 0f) {
            drawRect(
                Brush.horizontalGradient(
                    listOf(Color.Black, Color.Black.copy(alpha = 1f - right)),
                    startX = size.width - fade,
                    endX = size.width,
                ),
                topLeft = Offset(size.width - fade, 0f),
                size = Size(fade, size.height),
                blendMode = BlendMode.DstIn,
            )
        }
    }

/**
 * One day of one paath: a tick in its color, or a dash. Tap to switch, with
 * a short tick you feel (no sound).
 */
@Composable
internal fun TickCell(done: Boolean, color: Color, description: String, onToggle: (Boolean) -> Unit) {
    val haptics = LocalHapticFeedback.current
    Box(
        Modifier
            .width(DAY_WIDTH)
            .height(48.dp)
            .toggleable(
                value = done,
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = false, radius = 24.dp),
                role = Role.Checkbox,
                onValueChange = {
                    // Short ticks: Android's switch on / off clicks felt too long
                    // here (0.1.34). Ticking is a crisp tick, unticking a lighter one.
                    haptics.performHapticFeedback(if (it) HapticFeedbackType.SegmentTick else HapticFeedbackType.SegmentFrequentTick)
                    onToggle(it)
                },
            )
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        if (done) {
            Icon(Icons.Outlined.Check, contentDescription = null, tint = color, modifier = Modifier.size(30.dp))
        } else {
            Box(
                Modifier
                    .size(width = 14.dp, height = 2.5.dp)
                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f), RoundedCornerShape(2.dp)),
            )
        }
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
                        style = GurmukhiSmallStyle.copy(fontSize = 17.sp, lineHeight = 26.sp),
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

/** Opens the Daswand page (its own page). */
@Composable
private fun DaswandCard(summary: String?, onOpen: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(SquircleShape(38.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(onClick = onOpen)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        TintedIcon(Icons.Outlined.AccountBalanceWallet, 44.dp, MaterialTheme.colorScheme.tertiary)
        Column(Modifier.weight(1f)) {
            Text("Daswand", style = MaterialTheme.typography.titleMedium)
            Text(
                summary ?: "Track what’s due and what you’ve given",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
