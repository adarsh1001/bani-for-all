package app.baniforall

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
            // null until the setting has been read from disk (a few milliseconds).
            // Drawing nothing until then avoids a flash of the wrong background.
            val amoledBlack by settings.amoledBlack.collectAsStateWithLifecycle(initialValue = null)
            amoledBlack?.let { amoled ->
                BaniTheme(amoledBlack = amoled) {
                    BaniNavHost()
                }
            }
        }
    }
}
