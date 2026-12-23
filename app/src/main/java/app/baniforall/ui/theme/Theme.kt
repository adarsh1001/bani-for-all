package app.baniforall.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext

/**
 * Wrap every screen in this. Material 3 components inside it (buttons, cards,
 * top bars) pick their colors and text styles from here automatically.
 *
 * Material You: dynamic*ColorScheme derives a full color palette from the
 * user's wallpaper. Our minSdk is 31 (Android 12), so it is always available.
 *
 * @param amoledBlack in dark mode, make the background pure black. Material 3
 *   paints screen backgrounds with two color roles, `background` and `surface`
 *   (top bars use `surface`), so both become black. Cards, buttons and text
 *   keep their Material You colors.
 */
@Composable
fun BaniTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    amoledBlack: Boolean = false,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colorScheme = when {
        darkTheme && amoledBlack -> dynamicDarkColorScheme(context).let { dark ->
            dark.copy(
                background = Color.Black,
                surface = Color.Black,
                // Cards (e.g. the home bani tiles) use surfaceContainerHigh. On
                // pure black that reads as too light, so use the darker tone the
                // reader's settings panel uses (surfaceContainerLow).
                surfaceContainerHigh = dark.surfaceContainerLow,
            )
        }
        darkTheme -> dynamicDarkColorScheme(context)
        else -> dynamicLightColorScheme(context)
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = BaniTypography,
        content = content,
    )
}

/** The app is showing its light theme (read from the background, so it follows Light, Dark and Auto). */
@Composable
fun isLightTheme(): Boolean =
    MaterialTheme.colorScheme.background.luminance() >= 0.5f
