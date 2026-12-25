package app.baniforall.reader

import android.view.View
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.junit4.createComposeRule
import app.baniforall.BaniApp
import app.baniforall.TestData
import app.baniforall.ui.reader.AngScreen
import app.baniforall.ui.reader.BaniReaderScreen
import app.baniforall.ui.reader.ShabadScreen
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The screen stays on in every reader, scrolling or not, and only there. */
@RunWith(RobolectricTestRunner::class)
class KeepScreenOnTest {
    @get:Rule
    val compose = createComposeRule()

    /** The readers take their gurbani from the app: give it one Robolectric can open. */
    @Before
    fun setUp() {
        BaniApp::class.java.getDeclaredField("repository\$delegate").apply {
            isAccessible = true
            set(TestData.context.applicationContext, lazyOf(TestData.gurbani()))
        }
    }

    private fun staysOnWhileOpen(reader: @Composable () -> Unit) {
        var open by mutableStateOf(false)
        lateinit var view: View
        compose.setContent {
            view = LocalView.current
            MaterialTheme { if (open) reader() }
        }
        compose.runOnIdle { assertFalse(view.keepScreenOn) }
        open = true
        compose.runOnIdle { assertTrue(view.keepScreenOn) }
        open = false
        compose.runOnIdle { assertFalse(view.keepScreenOn) }
    }

    @Test
    fun `in a bani`() = staysOnWhileOpen { BaniReaderScreen("JAPJ", onBack = {}) }

    @Test
    fun `in Sukhmani Sahib`() = staysOnWhileOpen { BaniReaderScreen("SKMI", onBack = {}) }

    @Test
    fun `in a shabad`() = staysOnWhileOpen { ShabadScreen("QMT", highlightLineId = null, onBack = {}) }

    @Test
    fun `on an Ang`() = staysOnWhileOpen { AngScreen("SGGS", startAng = 1, onBack = {}) }
}
