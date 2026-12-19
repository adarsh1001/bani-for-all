package app.baniforall.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.FormatLineSpacing
import androidx.compose.material.icons.filled.KeyboardDoubleArrowRight
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.baniforall.data.ReaderSettings
import app.baniforall.data.TextColor
import app.baniforall.ui.theme.GurbaniTextStyle
import app.baniforall.ui.theme.GurmukhiSmallStyle
import app.baniforall.ui.theme.gurmukhiFont
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.offset
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.Button
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import app.baniforall.data.Translation
import app.baniforall.data.TranslationChoice
import app.baniforall.data.TranslationScope
import app.baniforall.ui.theme.GurmukhiFont
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Reader settings (⋮ in the reader's top bar; our design A, Dec 2026,
 * "Reader settings: one button for text and translation" on the keypad
 * canvas): a menu of Text, Translation and, in banis, Scroll speed, each
 * opening its own page inside the sheet. Changes are saved immediately, so
 * the text behind the sheet updates as you drag.
 *
 * @param translation what the Translation item offers here; null hides it.
 * @param actions shown above the menu in place of its title (a shabad's
 *   Bookmark and Share: with them it's more than settings).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderSettingsSheet(
    settings: ReaderSettings,
    onDismiss: () -> Unit,
    showScrollSpeed: Boolean = false,
    translation: TranslationMenu? = null,
    actions: (@Composable () -> Unit)? = null,
) {
    var page by rememberSaveable { mutableStateOf(SettingsPage.MENU) }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp)
        ) {
            when (page) {
                SettingsPage.MENU -> SettingsMenu(settings, showScrollSpeed, translation, actions) { page = it }
                SettingsPage.TEXT -> {
                    PageHeader("Text") { page = SettingsPage.MENU }
                    TextSettings(settings)
                }
                SettingsPage.TRANSLATION -> {
                    PageHeader("Translation") { page = SettingsPage.MENU }
                    if (translation != null) TranslationSettings(translation)
                }
                SettingsPage.SCROLL -> {
                    PageHeader("Scroll speed") { page = SettingsPage.MENU }
                    ScrollSpeedSettings(settings)
                }
            }
        }
    }
}

private enum class SettingsPage { MENU, TEXT, TRANSLATION, SCROLL }

/**
 * Reader settings > Translation, for what's being read: the [choice] for
 * its scriptures, the translation picked in [scope] ([activeId], kept even
 * where it doesn't apply), and full scripture names by ID for messages.
 */
data class TranslationMenu(
    val scope: TranslationScope,
    val choice: TranslationChoice,
    val activeId: String?,
    val sourceNames: Map<String, String>,
    val onSelect: (String?) -> Unit,
    val onOpenTranslations: () -> Unit,
) {
    /** The translation showing now, if any: picked, and on offer here. */
    val active: Translation? get() = (choice as? TranslationChoice.Choose)?.options?.firstOrNull { it.id == activeId }

    fun names(ids: Set<String>): String = ids.map { sourceNames[it] ?: it }.sorted().joinToString(" and ")
}

@Composable
private fun SettingsMenu(
    settings: ReaderSettings,
    showScrollSpeed: Boolean,
    translation: TranslationMenu?,
    actions: (@Composable () -> Unit)?,
    open: (SettingsPage) -> Unit,
) {
    if (actions != null) {
        actions()
    } else {
        Text(
            "Reader settings",
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(bottom = 16.dp),
        )
    }
    val rows = buildList<@Composable (RoundedCornerShape) -> Unit> {
        add { shape -> MenuRow(Icons.Default.TextFields, "Text", "Size, thickness, spacing, colors", shape) { open(SettingsPage.TEXT) } }
        if (translation != null) add { shape ->
            when (val choice = translation.choice) {
                is TranslationChoice.Unavailable -> MenuRow(
                    Icons.AutoMirrored.Outlined.MenuBook,
                    "Translation",
                    if (choice.sourceIds.isEmpty()) "None for this yet" else "None for ${translation.names(choice.sourceIds)} yet",
                    shape,
                    onClick = null, // grayed out: nothing to pick or get
                )
                else -> MenuRow(
                    Icons.AutoMirrored.Outlined.MenuBook,
                    "Translation",
                    translation.active?.namePa ?: if (choice is TranslationChoice.Download) "None on this phone" else "Off",
                    shape,
                    gurmukhiSummary = translation.active != null,
                ) { open(SettingsPage.TRANSLATION) }
            }
        }
        if (showScrollSpeed) add { shape ->
            MenuRow(Icons.Default.KeyboardDoubleArrowRight, "Scroll speed", japjiCaption(settings), shape) { open(SettingsPage.SCROLL) }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        rows.forEachIndexed { i, row -> row(groupCorners(i, rows.size)) }
    }
}

/** A settings group's corners: round outside, tight where rows meet. */
private fun groupCorners(index: Int, size: Int): RoundedCornerShape {
    val top = if (index == 0) 16.dp else 4.dp
    val bottom = if (index == size - 1) 16.dp else 4.dp
    return RoundedCornerShape(top, top, bottom, bottom)
}

/** A row of the menu; [onClick] null draws it grayed out and not tappable. */
@Composable
private fun MenuRow(
    icon: ImageVector,
    title: String,
    summary: String,
    shape: RoundedCornerShape,
    gurmukhiSummary: Boolean = false,
    onClick: (() -> Unit)?,
) {
    val enabled = onClick != null
    val dim = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
    Surface(
        onClick = onClick ?: {},
        enabled = enabled,
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(
                Modifier.size(40.dp).background(
                    if (enabled) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                    CircleShape,
                ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = if (enabled) MaterialTheme.colorScheme.onPrimaryContainer else dim,
                    modifier = Modifier.size(24.dp),
                )
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge, color = if (enabled) Color.Unspecified else dim)
                Text(
                    summary,
                    style = MaterialTheme.typography.bodyMedium.let { if (gurmukhiSummary) sharpGurmukhi(it) else it },
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (enabled) {
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null, // the row is the button
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** A page's title with a back arrow to the menu. */
@Composable
private fun PageHeader(title: String, onBack: () -> Unit) {
    Row(Modifier.padding(bottom = 8.dp).offset(x = (-12).dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to reader settings")
        }
        Text(title, style = MaterialTheme.typography.titleLarge)
    }
}

/** Text size, thickness, line spacing, text color and color vishraams. */
@Composable
private fun TextSettings(settings: ReaderSettings) {
    val repo = settingsRepository()
    val scope = rememberCoroutineScope()
    Text("Text size", style = MaterialTheme.typography.titleMedium)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("ੳ", style = MaterialTheme.typography.bodyMedium.copy(fontFamily = GurmukhiFont))
        Slider(
            value = settings.gurmukhiSize,
            onValueChange = { scope.launch { repo.setGurmukhiSize(it.roundToInt().toFloat()) } },
            valueRange = ReaderSettings.MIN_SIZE..ReaderSettings.MAX_SIZE,
            modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
        )
        Text("ੳ", style = MaterialTheme.typography.headlineMedium.copy(fontFamily = GurmukhiFont))
    }
    // Only offered because the font is variable: every weight is a real
    // design, not a simulated bolding.
    Text("Thickness", style = MaterialTheme.typography.titleMedium)
    Row(verticalAlignment = Alignment.CenterVertically) {
        WeightSample(ReaderSettings.MIN_WEIGHT)
        Slider(
            value = settings.fontWeight.toFloat(),
            onValueChange = { scope.launch { repo.setFontWeight((it / 50).roundToInt() * 50) } },
            valueRange = ReaderSettings.MIN_WEIGHT.toFloat()..ReaderSettings.MAX_WEIGHT.toFloat(),
            // Snap to steps of 50: 300, 350, ... 800.
            steps = (ReaderSettings.MAX_WEIGHT - ReaderSettings.MIN_WEIGHT) / 50 - 1,
            modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
        )
        WeightSample(ReaderSettings.MAX_WEIGHT)
    }

    Text("Line spacing", style = MaterialTheme.typography.titleMedium)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Default.FormatLineSpacing, contentDescription = null, modifier = Modifier.size(18.dp))
        Slider(
            value = settings.lineSpacing,
            // Snap to steps of 0.1: 1.2, 1.3, ... 2.4.
            onValueChange = { scope.launch { repo.setLineSpacing((it * 10).roundToInt() / 10f) } },
            valueRange = ReaderSettings.MIN_LINE_SPACING..ReaderSettings.MAX_LINE_SPACING,
            steps = ((ReaderSettings.MAX_LINE_SPACING - ReaderSettings.MIN_LINE_SPACING) * 10).roundToInt() - 1,
            modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
        )
        Icon(Icons.Default.FormatLineSpacing, contentDescription = null, modifier = Modifier.size(28.dp))
    }

    Spacer(Modifier.height(16.dp))
    Text("Text color", style = MaterialTheme.typography.titleMedium)
    Spacer(Modifier.height(12.dp))
    Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        TextColor.entries.forEach { option ->
            TextColorOption(
                option = option,
                selected = settings.textColor == option,
                fontWeight = settings.fontWeight,
                onClick = { scope.launch { repo.setTextColor(option) } },
                modifier = Modifier.weight(1f),
            )
        }
    }
    Text(
        when (settings.textColor) {
            TextColor.STANDARD -> "Highest contrast. The default."
            TextColor.SOFT -> "A lighter shade, gentler on the eyes."
            TextColor.TINTED -> "A shade of your wallpaper’s color."
        },
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 8.dp),
    )

    Spacer(Modifier.height(16.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        // The explanation hides behind (?) beside the title (it took 3 lines).
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Text("Color vishraams", style = MaterialTheme.typography.titleMedium)
            HelpTip(VISHRAAM_HELP)
        }
        Spacer(Modifier.width(16.dp))
        Switch(
            checked = settings.vishraamColors,
            onCheckedChange = { scope.launch { repo.setVishraamColors(it) } },
        )
    }
}

/** Banis only (their Play button scrolls at this speed): one speed for every bani, named by Japji Sahib's time. */
@Composable
private fun ScrollSpeedSettings(settings: ReaderSettings) {
    val repo = settingsRepository()
    val scope = rememberCoroutineScope()
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, modifier = Modifier.size(20.dp))
        Slider(
            value = settings.scrollSpeed.toFloat(),
            onValueChange = { scope.launch { repo.setScrollSpeed(it.roundToInt()) } },
            valueRange = 0f..ReaderSettings.SCROLL_SPEEDS.lastIndex.toFloat(),
            steps = ReaderSettings.SCROLL_SPEEDS.size - 2,
            modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
        )
        Icon(Icons.Default.KeyboardDoubleArrowRight, contentDescription = null, modifier = Modifier.size(20.dp))
    }
    Text(
        japjiCaption(settings),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

private fun japjiCaption(settings: ReaderSettings) =
    "Japji Sahib in about ${ReaderSettings.SCROLL_SPEEDS[settings.scrollSpeed].japjiMinutes} min"

/**
 * One translation at a time per scope: Off or one of those on the phone that
 * cover what's being read; or, with none on the phone, a card pointing to
 * Settings > Translations (never naming a translation, so it holds as we
 * add more).
 */
@Composable
private fun TranslationSettings(menu: TranslationMenu) {
    // Which of the two choices this is: shabads and Angs, or banis.
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier.padding(bottom = 12.dp),
    ) {
        Text(
            if (menu.scope == TranslationScope.SHABADS) "For shabads and Angs" else "For banis",
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
        )
    }
    when (val choice = menu.choice) {
        is TranslationChoice.Choose -> {
            val options = listOf<Translation?>(null) + choice.options
            Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                options.forEachIndexed { i, t ->
                    TranslationOption(t, selected = menu.active?.id == t?.id, menu, groupCorners(i, options.size)) {
                        menu.onSelect(t?.id)
                    }
                }
            }
            val notes = buildList {
                add(if (menu.scope == TranslationScope.SHABADS) "Banis have a choice of their own." else "Shabads and Angs have a choice of their own.")
                if (choice.uncovered.isNotEmpty()) {
                    val covered = choice.options.flatMap { it.sources }.toSet()
                    add("Shows under this bani’s ${menu.names(covered)} lines. None yet for its ${menu.names(choice.uncovered)} lines.")
                }
            }
            Text(
                notes.joinToString(" "),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 12.dp),
            )
            TextButton(onClick = menu.onOpenTranslations, modifier = Modifier.padding(top = 8.dp).offset(x = (-12).dp)) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Text("Add more translations", Modifier.padding(start = 8.dp))
            }
        }
        TranslationChoice.Download -> Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    Modifier.size(56.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.AutoMirrored.Outlined.MenuBook, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                }
                Text("Add a translation", style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                Text(
                    "Translations come as files: download one in Settings › Translations, import it there, then turn it on here.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Button(onClick = menu.onOpenTranslations) {
                    Text("Go to Translations")
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        modifier = Modifier.padding(start = 4.dp).size(18.dp),
                    )
                }
            }
        }
        // Not reachable: the menu row is grayed out.
        is TranslationChoice.Unavailable -> {}
    }
}

/** Off ([translation] null), or one translation with its names and what it covers. */
@Composable
private fun TranslationOption(
    translation: Translation?,
    selected: Boolean,
    menu: TranslationMenu,
    shape: RoundedCornerShape,
    onClick: () -> Unit,
) {
    Surface(shape = shape, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Row(
            Modifier
                .fillMaxWidth()
                .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            RadioButton(selected = selected, onClick = null, modifier = Modifier.size(20.dp))
            if (translation == null) {
                Text("Off", style = MaterialTheme.typography.bodyLarge)
            } else {
                Column(Modifier.weight(1f)) {
                    Text(translation.namePa, style = sharpGurmukhi(MaterialTheme.typography.bodyLarge))
                    Text(
                        "${translation.nameEn} · ${menu.names(translation.sources)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** The letter ਕ at a given weight, as a label for the ends of the thickness slider. */
@Composable
private fun WeightSample(weight: Int) {
    Text("ਕ", style = GurmukhiSmallStyle.copy(fontFamily = gurmukhiFont(weight), fontWeight = FontWeight(weight)))
}

/**
 * One text color choice: a card showing ੳਅੲ in that color on the page
 * background, with a radio button and its name underneath. The whole column is
 * one tap target, read out as a radio button.
 */
@Composable
private fun TextColorOption(
    option: TextColor,
    selected: Boolean,
    fontWeight: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = when (option) {
        TextColor.STANDARD -> "Standard"
        TextColor.SOFT -> "Soft"
        TextColor.TINTED -> "Tinted"
    }
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier
            .clip(shape)
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(64.dp)
                .clip(shape)
                .background(MaterialTheme.colorScheme.background)
                .border(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    shape = shape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "ੳਅੲ",
                style = sharpGurmukhi(GurbaniTextStyle.copy(fontSize = 26.sp, lineHeight = 34.sp), fontWeight),
                color = option.color(),
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            // onClick = null: the whole column handles the tap.
            RadioButton(selected = selected, onClick = null, modifier = Modifier.padding(top = 12.dp, bottom = 12.dp, end = 8.dp).size(20.dp))
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

internal const val VISHRAAM_HELP =
    "Highlight the word before each pause: heavy pauses in one color, lighter pauses in another."

/**
 * A (?) that shows [text] in a tooltip when tapped; it stays until the next
 * tap anywhere.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HelpTip(text: String) {
    val state = rememberTooltipState(isPersistent = true)
    val scope = rememberCoroutineScope()
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
        tooltip = { PlainTooltip { Text(text) } },
        state = state,
    ) {
        IconButton(onClick = { scope.launch { state.show() } }) {
            Icon(
                Icons.AutoMirrored.Outlined.HelpOutline,
                contentDescription = "About color vishraams",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
