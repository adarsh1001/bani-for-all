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
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import app.baniforall.data.Transliteration
import app.baniforall.ui.theme.GurbaniTextStyle
import app.baniforall.ui.theme.GurmukhiSmallStyle
import app.baniforall.ui.theme.gurmukhiFont
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * A sheet that slides up from the bottom with display settings. Changes are
 * saved immediately, so the text behind the sheet updates as you drag.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderSettingsSheet(settings: ReaderSettings, onDismiss: () -> Unit, showScrollSpeed: Boolean = false) {
    val repo = settingsRepository()
    val scope = rememberCoroutineScope()

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp)
        ) {
            Text("Text size", style = MaterialTheme.typography.titleMedium)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("ੳ", style = MaterialTheme.typography.bodyMedium)
                Slider(
                    value = settings.gurmukhiSize,
                    onValueChange = { scope.launch { repo.setGurmukhiSize(it.roundToInt().toFloat()) } },
                    valueRange = ReaderSettings.MIN_SIZE..ReaderSettings.MAX_SIZE,
                    modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                )
                Text("ੳ", style = MaterialTheme.typography.headlineMedium)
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

            // Under each line, in every reader (banis, shabads, Angs); never in search.
            Spacer(Modifier.height(16.dp))
            Text("Transliteration", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                Transliteration.entries.forEachIndexed { index, option ->
                    SegmentedButton(
                        selected = settings.transliteration == option,
                        onClick = { scope.launch { repo.setTransliteration(option) } },
                        shape = SegmentedButtonDefaults.itemShape(index, Transliteration.entries.size),
                        icon = {},
                    ) {
                        Text(
                            when (option) {
                                Transliteration.OFF -> "Off"
                                Transliteration.ENGLISH -> "English"
                                Transliteration.HINDI -> "Hindi"
                            }
                        )
                    }
                }
            }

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

            // Banis only (their Play button scrolls at this speed): one speed for
            // every bani, named by how long Japji Sahib takes at it.
            if (showScrollSpeed) {
                Spacer(Modifier.height(24.dp))
                Text("Scroll speed", style = MaterialTheme.typography.titleMedium)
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
                    "Japji Sahib in about ${ReaderSettings.SCROLL_SPEEDS[settings.scrollSpeed].japjiMinutes} min",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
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
                style = GurbaniTextStyle.copy(
                    fontFamily = gurmukhiFont(fontWeight),
                    fontWeight = FontWeight(fontWeight),
                    fontSize = 26.sp,
                    lineHeight = 34.sp,
                ),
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
