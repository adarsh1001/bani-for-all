package app.baniforall

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.baniforall.data.ThemeMode
import app.baniforall.ui.navigation.BaniNavHost
import app.baniforall.ui.theme.BaniTheme

/**
 * The app's only Activity: the window Android opens when you tap the icon.
 * Everything inside it is drawn by Compose; screens are just @Composable functions.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge() // draw behind the status and navigation bars
        val settings = (application as BaniApp).settings
        setContent {
            // null until the settings have been read from disk (a few milliseconds).
            // Drawing nothing until then avoids a flash of the wrong background.
            val amoledBlack by settings.amoledBlack.collectAsStateWithLifecycle(initialValue = null)
            val themeMode by settings.themeMode.collectAsStateWithLifecycle(initialValue = null)
            val appTextSize by settings.appTextSize.collectAsStateWithLifecycle(initialValue = null)
            val amoled = amoledBlack
            val mode = themeMode
            val textSize = appTextSize
            if (amoled != null && mode != null && textSize != null) {
                val dark = when (mode) {
                    ThemeMode.AUTO -> isSystemInDarkTheme()
                    ThemeMode.LIGHT -> false
                    ThemeMode.DARK -> true
                }
                // The status and navigation bar icons follow the app's theme, not the
                // phone's: dark icons on a light app even when the phone is in dark mode.
                LaunchedEffect(dark) {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark },
                        navigationBarStyle = SystemBarStyle.auto(LIGHT_SCRIM, DARK_SCRIM) { dark },
                    )
                }
                BaniTheme(darkTheme = dark, amoledBlack = amoled) {
                    BaniNavHost(darkTheme = dark, appTextScale = textSize.scale)
                }
            }
        }
    }
}

// The scrims enableEdgeToEdge() uses by default behind 3-button navigation.
private val LIGHT_SCRIM = Color.argb(0xe6, 0xFF, 0xFF, 0xFF)
private val DARK_SCRIM = Color.argb(0x80, 0x1b, 0x1b, 0x1b)
