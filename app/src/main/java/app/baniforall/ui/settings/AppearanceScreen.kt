package app.baniforall.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.baniforall.data.AppTextSize
import app.baniforall.data.ThemeMode
import app.baniforall.ui.components.PageScaffold
import app.baniforall.ui.components.SquircleShape
import app.baniforall.ui.components.settingsRepository
import kotlinx.coroutines.launch

/** Theme (Auto, Light, Dark), AMOLED black and the app text size. */
@Composable
fun AppearanceScreen(onBack: () -> Unit) {
    val repo = settingsRepository()
    val scope = rememberCoroutineScope()
    val themeMode by repo.themeMode.collectAsStateWithLifecycle(initialValue = ThemeMode.AUTO)
    val amoledBlack by repo.amoledBlack.collectAsStateWithLifecycle(initialValue = false)
    val appTextSize by repo.appTextSize.collectAsStateWithLifecycle(initialValue = AppTextSize.DEFAULT)

    PageScaffold("Appearance", onBack) {
        SectionLabel("Theme")
        Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            for (mode in ThemeMode.entries) {
                ThemeOption(
                    mode = mode,
                    selected = mode == themeMode,
                    onSelect = { scope.launch { repo.setThemeMode(mode) } },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Text(
            "Auto follows your phone’s dark theme setting.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp),
        )

        SectionLabel("Dark mode", Modifier.padding(top = 12.dp))
        // AMOLED black does nothing in Light, so it's disabled there. The saved
        // choice is kept, and applies again on switching back to Dark or Auto.
        val amoledEnabled = themeMode != ThemeMode.LIGHT
        val textColor = MaterialTheme.colorScheme.onSurface.copy(alpha = if (amoledEnabled) 1f else 0.38f)
        val supportColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (amoledEnabled) 1f else 0.38f)
        Surface(shape = SquircleShape(38.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            // The whole row is tappable, not just the switch: easier to hit, and
            // screen readers announce it as one switch with its label.
            ListItem(
                headlineContent = { Text("AMOLED black") },
                supportingContent = {
                    Text("Pure black background. Only applies in dark mode. Saves battery on AMOLED screens.")
                },
                trailingContent = { Switch(checked = amoledBlack, onCheckedChange = null, enabled = amoledEnabled) },
                colors = ListItemDefaults.colors(
                    containerColor = Color.Transparent,
                    headlineColor = textColor,
                    supportingColor = supportColor,
                ),
                modifier = Modifier.toggleable(
                    value = amoledBlack,
                    enabled = amoledEnabled,
                    role = Role.Switch,
                    onValueChange = { scope.launch { repo.setAmoledBlack(it) } },
                ),
            )
        }
        if (!amoledEnabled) {
            Text(
                "Switch to Dark or Auto to use AMOLED black.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }

        SectionLabel("Text size", Modifier.padding(top = 12.dp))
        // The page itself follows the setting, so picking one shows it at once.
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            AppTextSize.entries.forEachIndexed { index, size ->
                SegmentedButton(
                    selected = size == appTextSize,
                    onClick = { scope.launch { repo.setAppTextSize(size) } },
                    shape = SegmentedButtonDefaults.itemShape(index, AppTextSize.entries.size),
                    // No check mark: at Large it would crowd the label.
                    icon = {},
                ) {
                    Text(
                        when (size) {
                            AppTextSize.DEFAULT -> "Default"
                            AppTextSize.MEDIUM -> "Medium"
                            AppTextSize.LARGE -> "Large"
                        }
                    )
                }
            }
        }
        Text(
            "Makes text bigger on the home, search and settings screens. " +
                "Gurbani in the reader has its own size, under ⋮ in the reader.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
}

/** One theme choice: a small preview of the app in it, with a radio button and its name. */
@Composable
private fun ThemeOption(mode: ThemeMode, selected: Boolean, onSelect: () -> Unit, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val label = when (mode) {
        ThemeMode.AUTO -> "Auto"
        ThemeMode.LIGHT -> "Light"
        ThemeMode.DARK -> "Dark"
    }
    Column(
        modifier.selectable(selected = selected, onClick = onSelect, role = Role.RadioButton),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(124.dp)
                .border(
                    width = 3.dp,
                    color = if (selected) colors.primary else Color.Transparent,
                    shape = SquircleShape(28.dp),
                )
                .padding(5.dp),
        ) {
            ThemePreview(mode)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected = selected, onClick = null) // the whole option is the button
            Text(label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 8.dp))
        }
    }
}

/** A tiny screen in the theme's own Material You colors. Auto shows half light, half dark. */
@Composable
private fun ThemePreview(mode: ThemeMode) {
    val context = LocalContext.current
    val light = remember(context) { dynamicLightColorScheme(context) }
    val dark = remember(context) { dynamicDarkColorScheme(context) }
    // Inside the selection border: 28 less 1.75 x its 5dp padding (see SquircleShape).
    val shape = SquircleShape(19.dp)
    Box(
        Modifier
            .fillMaxSize()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .padding(1.dp)
            .clip(shape),
    ) {
        when (mode) {
            ThemeMode.LIGHT -> MiniScreen(light)
            ThemeMode.DARK -> MiniScreen(dark)
            ThemeMode.AUTO -> {
                MiniScreen(light)
                MiniScreen(dark, Modifier.clip(RightHalf))
            }
        }
    }
}

private val RightHalf = GenericShape { size, _ ->
    addRect(Rect(size.width / 2, 0f, size.width, size.height))
}

/** A heading bar, two cards and two lines of text, sketched in [scheme]'s colors. */
@Composable
private fun MiniScreen(scheme: ColorScheme, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxSize()
            .background(scheme.background)
            .padding(horizontal = 7.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(Modifier.fillMaxWidth(0.6f).height(5.dp).background(scheme.primary, RoundedCornerShape(3.dp)))
        repeat(2) {
            Box(Modifier.fillMaxWidth().height(18.dp).background(scheme.surfaceContainerHigh, RoundedCornerShape(5.dp)))
        }
        Box(Modifier.fillMaxWidth(0.8f).height(4.dp).background(scheme.outlineVariant, RoundedCornerShape(2.dp)))
        Box(Modifier.fillMaxWidth(0.65f).height(4.dp).background(scheme.outlineVariant, RoundedCornerShape(2.dp)))
    }
}
