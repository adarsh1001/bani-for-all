package app.baniforall.ui.track

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.sp
import app.baniforall.data.GurbaniRepository
import app.baniforall.data.TrackRepository
import app.baniforall.data.TrackRepository.Companion.SEHAJ_SOURCE
import app.baniforall.data.TrackRepository.Companion.SGGS_ANGS
import app.baniforall.data.db.LineEntity
import app.baniforall.data.user.FOLDER_COLOR_COUNT
import app.baniforall.data.user.SehajPaathEntity
import app.baniforall.ui.components.withoutVishraams
import app.baniforall.ui.theme.GurmukhiSmallStyle

private val COLOR_NAMES = listOf("Violet", "Indigo", "Blue", "Green", "Yellow", "Orange", "Red")

/**
 * Add or edit a daily paath: its title (the person's own) and a color from
 * the folders' rainbow. A new one opens with the color after the last one
 * added; any can be picked. The title shows in the chosen color.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DailyPaathSheet(
    initialTitle: String,
    initialColor: Int,
    isNew: Boolean,
    onSave: (title: String, color: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var title by rememberSaveable { mutableStateOf(initialTitle) }
    var color by rememberSaveable { mutableIntStateOf(initialColor) }
    val clean = TrackRepository.cleanTitle(title)
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (isNew) focus.requestFocus() }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.padding(start = 24.dp, end = 24.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Text(if (isNew) "Add daily paath" else "Edit daily paath", style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(
                value = title,
                onValueChange = { if (it.length <= MAX_TITLE) title = it },
                label = { Text("Title") },
                singleLine = true,
                textStyle = LocalTextStyle.current.copy(color = paathColor(color)),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
            ColorChoice(color, onPick = { color = it })
            SheetButtons(saveLabel = if (isNew) "Add" else "Save", enabled = clean.isNotEmpty(), onCancel = onDismiss) {
                onSave(clean, color)
            }
        }
    }
}

/**
 * "Color" and the rainbow's 7 dots (violet ... red), the chosen one ringed
 * and ticked. Shared by daily paaths and bookmark folders.
 */
@Composable
fun ColorChoice(selected: Int, onPick: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Color", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            repeat(FOLDER_COLOR_COUNT) { c ->
                Swatch(paathColor(c), COLOR_NAMES[c], selected = c == selected, onClick = { onPick(c) })
            }
        }
    }
}

/** One color to pick: a dot, ringed and ticked when chosen. */
@Composable
private fun Swatch(color: Color, name: String, selected: Boolean, onClick: () -> Unit) {
    val ring = MaterialTheme.colorScheme.onSurface
    Box(
        Modifier
            .size(44.dp)
            .clip(CircleShape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = name }
            .then(if (selected) Modifier.border(2.dp, ring, CircleShape) else Modifier)
            .padding(4.dp)
            .background(color, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Icon(Icons.Outlined.Check, contentDescription = null, tint = MaterialTheme.colorScheme.surface, modifier = Modifier.size(20.dp))
        }
    }
}

/**
 * Add or update a sehaj paath: its title, and where to start next time on
 * two wheels: the Ang (1-1430), and the pankti, from every line on
 * that Ang, each shown as its start and "…". Turning the Ang wheel loads
 * that Ang's lines and starts the pankti wheel at its first line.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SehajPaathSheet(
    initial: SehajPaathEntity?,
    gurbani: GurbaniRepository,
    onSave: (title: String, ang: Int, lineId: String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var title by rememberSaveable { mutableStateOf(initial?.title ?: "Sehaj paath") }
    var ang by rememberSaveable { mutableIntStateOf(initial?.ang ?: 1) }
    var lineIndex by rememberSaveable { mutableIntStateOf(-1) } // -1: not turned yet
    val clean = TrackRepository.cleanTitle(title)

    // The lines of the Ang on the wheel, with which Ang they're for (the
    // old Ang's lines stay until the new ones arrive).
    val loaded by produceState<Pair<Int, List<LineEntity>>?>(null, ang) {
        value = ang to gurbani.angLines(SEHAJ_SOURCE, ang)
    }
    val lines = loaded?.takeIf { it.first == ang }?.second

    // Rows tall enough for a line of Gurmukhi at the app's text size.
    val gurmukhiStyle = GurmukhiSmallStyle.copy(fontSize = 18.sp, lineHeight = 28.sp)
    val rowHeight = max(44.dp, with(LocalDensity.current) { gurmukhiStyle.lineHeight.toDp() } + 16.dp)

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.padding(start = 24.dp, end = 24.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Text(if (initial == null) "Add sehaj paath" else "Update sehaj paath", style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(
                value = title,
                onValueChange = { if (it.length <= MAX_TITLE) title = it },
                label = { Text("Title") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.width(88.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    WheelLabel("Ang", Modifier.fillMaxWidth(), TextAlign.Center)
                    WheelPicker(
                        count = SGGS_ANGS,
                        initial = ang - 1,
                        onSelected = { i ->
                            if (i + 1 != ang) {
                                ang = i + 1
                                lineIndex = 0
                            }
                        },
                        rowHeight = rowHeight,
                    ) { i ->
                        Text(
                            (i + 1).toString(),
                            style = MaterialTheme.typography.titleLarge,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    WheelLabel("Start from pankti", Modifier.padding(start = 14.dp))
                    if (lines != null) {
                        // Opening on the saved Ang: start at the saved line.
                        val start = if (lineIndex >= 0) lineIndex
                        else lines.indexOfFirst { it.id == initial?.lineId }.coerceAtLeast(0)
                        key(ang) {
                            WheelPicker(
                                count = lines.size,
                                initial = start,
                                onSelected = { lineIndex = it },
                                rowHeight = rowHeight,
                            ) { i ->
                                Text(
                                    withoutVishraams(lines[i].gurmukhi),
                                    style = gurmukhiStyle,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 14.dp),
                                )
                            }
                        }
                    }
                }
            }
            SheetButtons(
                saveLabel = if (initial == null) "Add" else "Save",
                enabled = clean.isNotEmpty() && lines != null,
                onCancel = onDismiss,
            ) {
                val chosen = lines?.let { l ->
                    val i = if (lineIndex >= 0) lineIndex else l.indexOfFirst { it.id == initial?.lineId }.coerceAtLeast(0)
                    l.getOrNull(i)?.id
                }
                onSave(clean, ang, chosen)
            }
        }
    }
}

private const val MAX_TITLE = 40

@Composable
private fun WheelLabel(text: String, modifier: Modifier = Modifier, align: TextAlign = TextAlign.Start) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = align,
        modifier = modifier,
    )
}

/** Cancel and the main button, at the end of a sheet. */
@Composable
fun SheetButtons(saveLabel: String, enabled: Boolean, onCancel: () -> Unit, onSave: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
        TextButton(onClick = onCancel) { Text("Cancel") }
        Button(onClick = onSave, enabled = enabled) { Text(saveLabel) }
    }
}
