package app.baniforall.reader

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.test.junit4.createComposeRule
import app.baniforall.ui.components.vishraamColor
import app.baniforall.ui.theme.BaniTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Vishraam colors come from the wallpaper's tonal palettes at stronger steps
 * than Material's roles: tone 70 in dark mode, 50 in light; primary's hue for
 * heavy pauses, tertiary's for lighter ones.
 */
@RunWith(RobolectricTestRunner::class)
class VishraamColorTest {
    @get:Rule
    val compose = createComposeRule()

    private class Seen(val heavy: Color, val light: Color, val expectedHeavy: Color, val expectedLight: Color, val text: Color, val primary: Color)

    private fun seen(dark: Boolean): Seen {
        lateinit var seen: Seen
        compose.setContent {
            BaniTheme(darkTheme = dark) {
                seen = Seen(
                    heavy = vishraamColor(heavy = true),
                    light = vishraamColor(heavy = false),
                    expectedHeavy = colorResource(if (dark) android.R.color.system_accent1_300 else android.R.color.system_accent1_500),
                    expectedLight = colorResource(if (dark) android.R.color.system_accent3_300 else android.R.color.system_accent3_500),
                    text = MaterialTheme.colorScheme.onSurface,
                    primary = MaterialTheme.colorScheme.primary,
                )
            }
        }
        compose.waitForIdle()
        return seen
    }

    @Test
    fun `dark mode uses tone 70 of primary and tertiary, not the pale roles`() {
        val s = seen(dark = true)
        assertEquals(s.expectedHeavy, s.heavy)
        assertEquals(s.expectedLight, s.light)
        assertNotEquals(s.primary, s.heavy)
        assertNotEquals(s.text, s.heavy)
    }

    @Test
    fun `light mode uses tone 50 of primary and tertiary`() {
        val s = seen(dark = false)
        assertEquals(s.expectedHeavy, s.heavy)
        assertEquals(s.expectedLight, s.light)
        assertNotEquals(s.primary, s.heavy)
    }
}
