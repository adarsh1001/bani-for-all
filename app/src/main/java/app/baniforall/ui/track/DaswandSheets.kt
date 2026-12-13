package app.baniforall.ui.track

import android.icu.util.Currency
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.baniforall.data.Money
import app.baniforall.data.TrackRepository
import app.baniforall.data.user.DaswandEntryEntity
import app.baniforall.ui.bookmarks.TintedIcon
import app.baniforall.ui.components.SquircleShape
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

/** A day's length in milliseconds: the date picker counts in UTC milliseconds. */
private const val DAY_MS = 86_400_000L

/**
 * The first time: the currency (the phone region's by default; any
 * currency; can't be changed later, owner) and what's already set aside.
 */
@Composable
fun DaswandSetup(onStart: (currency: String, startAmount: Long) -> Unit) {
    var currency by rememberSaveable { mutableStateOf(Money.regionCurrency()) }
    var amount by rememberSaveable { mutableStateOf("") }
    var picking by remember { mutableStateOf(false) }
    val money = currency?.let { Money(it) }

    Column(
        Modifier
            .fillMaxWidth()
            .clip(SquircleShape(38.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            TintedIcon(Icons.Outlined.AccountBalanceWallet, 56.dp)
            Text("Set up daswand", style = MaterialTheme.typography.titleLarge)
            Text(
                "Keep track of what you set aside and what you give.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        PickerField(
            label = "Currency",
            value = money?.let { "${it.currency.getDisplayName(Locale.getDefault())} (${it.symbol})" }.orEmpty(),
            icon = Icons.Outlined.ArrowDropDown,
            supporting = "It can’t be changed later.",
            onClick = { picking = true },
        )
        OutlinedTextField(
            value = amount,
            onValueChange = { amount = money?.cleanInput(it) ?: "" },
            label = { Text("Starting amount") },
            prefix = { money?.let { Text(it.symbol + " ") } },
            placeholder = { Text("0") },
            supportingText = { Text("What you already have set aside. 0 is fine.") },
            singleLine = true,
            enabled = money != null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth(),
        )
        Button(
            onClick = { if (money != null) onStart(money.currencyCode, money.parse(amount) ?: 0L) },
            enabled = money != null,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) { Text("Start") }
    }

    if (picking) {
        CurrencySheet(
            selected = currency,
            onPick = { currency = it; amount = ""; picking = false },
            onDismiss = { picking = false },
        )
    }
}

/** Every currency, searchable by name, code or symbol; the phone region's first. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CurrencySheet(selected: String?, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    val locale = Locale.getDefault()
    val all by produceState<List<Currency>?>(null) {
        value = withContext(Dispatchers.Default) { Money.allCurrencies(locale) }
    }
    var query by rememberSaveable { mutableStateOf("") }
    val shown = all.orEmpty().filter { c ->
        query.isBlank() || listOf(c.getDisplayName(locale), c.currencyCode, c.getSymbol(locale))
            .any { it.contains(query.trim(), ignoreCase = true) }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxHeight(0.85f)) {
            Text("Currency", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 24.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search currencies") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp),
            )
            LazyColumn {
                items(shown, key = { it.currencyCode }) { c ->
                    val isSelected = c.currencyCode == selected
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { onPick(c.currencyCode) }
                            .then(if (isSelected) Modifier.background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)) else Modifier)
                            .heightIn(min = 56.dp)
                            .padding(horizontal = 24.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Text(
                            c.getSymbol(locale),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.width(56.dp),
                        )
                        Column(Modifier.weight(1f)) {
                            Text(c.getDisplayName(locale), style = MaterialTheme.typography.bodyLarge)
                            Text(c.currencyCode, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (isSelected) Icon(Icons.Outlined.Check, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}

/**
 * Add, Give, or edit an entry: the amount, an optional note, and the date
 * (today by default; never in the future). The starting amount has no
 * Add/Give switch and may be 0. Shows what the balance will be after.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DaswandEntrySheet(
    money: Money,
    entry: DaswandEntryEntity?,
    initialGive: Boolean,
    balance: Long,
    onSave: (amount: Long, day: Long, note: String?) -> Unit,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    val today = TrackRepository.today()
    val isStart = entry?.isStart == true
    var give by rememberSaveable { mutableStateOf(initialGive) }
    var amount by rememberSaveable { mutableStateOf(entry?.let { money.toInput(it.amount) } ?: "") }
    var note by rememberSaveable { mutableStateOf(entry?.note.orEmpty()) }
    var day by rememberSaveable { mutableLongStateOf(entry?.day ?: today) }
    var pickingDate by remember { mutableStateOf(false) }

    val parsed = money.parse(amount)
    val valid = if (isStart) parsed == null || parsed >= 0 else parsed != null && parsed > 0
    val signed = (parsed ?: 0L).let { if (give && !isStart) -it else it }
    val after = balance - (entry?.amount ?: 0L) + signed

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.padding(start = 24.dp, end = 24.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                when {
                    isStart -> "Starting amount"
                    entry != null -> "Edit entry"
                    give -> "Give"
                    else -> "Add"
                },
                style = MaterialTheme.typography.titleLarge,
            )
            if (!isStart) {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    listOf(false to "Add", true to "Give").forEachIndexed { i, (isGive, label) ->
                        SegmentedButton(
                            selected = give == isGive,
                            onClick = { give = isGive },
                            shape = SegmentedButtonDefaults.itemShape(i, 2),
                        ) { Text(label) }
                    }
                }
            }
            OutlinedTextField(
                value = amount,
                onValueChange = { amount = money.cleanInput(it) },
                label = { Text("Amount") },
                prefix = { Text(money.symbol + " ") },
                placeholder = { Text("0") },
                singleLine = true,
                textStyle = LocalTextStyle.current.merge(MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Medium)),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = note,
                onValueChange = { if (it.length <= TrackRepository.MAX_NOTE_LENGTH) note = it },
                label = { Text("Note (optional)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth(),
            )
            PickerField(
                label = "Date",
                value = (if (day == today) "Today, " else "") + fullDate(day),
                icon = Icons.Outlined.CalendarToday,
                onClick = { pickingDate = true },
            )
            Text(
                (if (after < 0) "Given ahead after this: " else "Ready to give after this: ") + money.format(after),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp),
            )
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (onDelete != null) {
                    TextButton(onClick = onDelete) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                }
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Button(onClick = { onSave(signed, day, note) }, enabled = valid) { Text("Save") }
                }
            }
        }
    }

    if (pickingDate) {
        // The picker counts days in UTC milliseconds; dates go in and out as
        // whole UTC days, so the day never shifts with the phone's time zone.
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = day * DAY_MS,
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = Math.floorDiv(utcTimeMillis, DAY_MS) <= today
                override fun isSelectableYear(year: Int) = year <= java.time.LocalDate.ofEpochDay(today).year
            },
        )
        DatePickerDialog(
            onDismissRequest = { pickingDate = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { day = Math.floorDiv(it, DAY_MS) }
                    pickingDate = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickingDate = false }) { Text("Cancel") } },
        ) { DatePicker(pickerState) }
    }
}

/** A read-only field that opens a picker when tapped (the currency, the date). */
@Composable
private fun PickerField(label: String, value: String, icon: androidx.compose.ui.graphics.vector.ImageVector, supporting: String? = null, onClick: () -> Unit) {
    Box {
        OutlinedTextField(
            value = value,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { Icon(icon, contentDescription = null) },
            supportingText = supporting?.let { { Text(it) } },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        // The field itself would take the tap to place a cursor; this takes it instead.
        Box(Modifier.matchParentSize().padding(top = 8.dp, bottom = if (supporting != null) 24.dp else 0.dp).clip(SquircleShape(4.dp)).clickable(onClick = onClick))
    }
}
