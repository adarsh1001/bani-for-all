package app.baniforall

import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.baniforall.data.ThemeMode
import app.baniforall.ui.navigation.BaniNavHost
import app.baniforall.ui.theme.BaniTheme

/**
 * The app's only Activity: the window Android opens when you tap the icon.
 * Everything inside it is drawn by Compose; screens are just @Composable functions.
 */
class MainActivity : ComponentActivity() {
    /** A file opened with the app from elsewhere (a chat, the browser), until its page has imported it. */
    private var openedFile by mutableStateOf<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Only on a fresh start: when Android recreates the activity (a theme change,
        // say) the intent is still the old one, and was already dealt with.
        if (savedInstanceState == null) openedFile = fileToOpen(intent)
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
                    BaniNavHost(
                        darkTheme = dark,
                        appTextScale = textSize.scale,
                        openedFile = openedFile,
                        onOpenedFileDone = { openedFile = null },
                    )
                }
            }
        }
    }

    /** A file opened while the app is already running (singleTask: there's only ever one of us). */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        fileToOpen(intent)?.let { openedFile = it }
    }
}

/** The file [intent] asks us to open, if any. Reopening the app from the recent apps list repeats its old intent: not a new file. */
internal fun fileToOpen(intent: Intent): Uri? = intent.data?.takeIf {
    intent.action == Intent.ACTION_VIEW && it.scheme == "content" &&
        intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY == 0
}

// The scrims enableEdgeToEdge() uses by default behind 3-button navigation.
private val LIGHT_SCRIM = Color.argb(0xe6, 0xFF, 0xFF, 0xFF)
private val DARK_SCRIM = Color.argb(0x80, 0x1b, 0x1b, 0x1b)
