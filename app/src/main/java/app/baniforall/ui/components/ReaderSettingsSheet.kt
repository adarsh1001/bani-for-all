package app.baniforall.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FormatLineSpacing
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.baniforall.data.ReaderSettings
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
fun ReaderSettingsSheet(settings: ReaderSettings, onDismiss: () -> Unit) {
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

            // Two sample lines, so changes (spacing especially) are visible even
            // when the sheet covers the text.
            for (sample in listOf("ਆਦਿ ਸਚੁ; ਜੁਗਾਦਿ ਸਚੁ ॥", "ਹੈ ਭੀ ਸਚੁ; ਨਾਨਕ ਹੋਸੀ ਭੀ ਸਚੁ ॥੧॥")) {
                GurbaniLine(
                    gurmukhi = sample,
                    translit = null,
                    size = settings.gurmukhiSize,
                    vishraamColors = settings.vishraamColors,
                    fontWeight = settings.fontWeight,
                    lineSpacing = settings.lineSpacing,
                )
            }

            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Color vishraams", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Highlight the word before each pause: heavy pauses in one color, lighter pauses in another.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(16.dp))
                Switch(
                    checked = settings.vishraamColors,
                    onCheckedChange = { scope.launch { repo.setVishraamColors(it) } },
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
