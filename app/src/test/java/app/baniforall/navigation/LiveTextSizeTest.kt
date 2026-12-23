package app.baniforall.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import app.baniforall.ui.navigation.AppearanceRoute
import app.baniforall.ui.navigation.page
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Picking a text size in Appearance changes the page you're on at once, not only after reopening it (1.9.7). */
@RunWith(RobolectricTestRunner::class)
class LiveTextSizeTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `an open page follows the app text size as it changes`() {
        var appTextScale by mutableFloatStateOf(1f)
        var drawnAt = 0f
        compose.setContent { Pages(appTextScale) { drawnAt = it } }
        compose.waitForIdle()
        assertEquals(1f, drawnAt, 0.001f)

        compose.runOnIdle { appTextScale = 1.3f }
        compose.waitForIdle()
        assertEquals(1.3f, drawnAt, 0.001f)

        compose.runOnIdle { appTextScale = 1f }
        compose.waitForIdle()
        assertEquals(1f, drawnAt, 0.001f)
    }

    /** As BaniNavHost: the size comes in as a plain number, the page gets it as state. */
    @Composable
    private fun Pages(appTextScale: Float, onDrawn: (Float) -> Unit) {
        val textScale = rememberUpdatedState(appTextScale)
        val backStack = rememberNavBackStack(AppearanceRoute)
        NavDisplay(
            backStack = backStack,
            onBack = {},
            entryProvider = entryProvider {
                page<AppearanceRoute>(textScale) { onDrawn(LocalDensity.current.fontScale) }
            },
        )
    }
}
