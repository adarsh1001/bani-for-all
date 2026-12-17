package app.baniforall.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import app.baniforall.ui.bookmarks.FolderSheet
import app.baniforall.ui.track.DailyPaathSheet
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** New folder and Add daily paath open the keyboard once the sheet has finished opening, and right then. */
@RunWith(RobolectricTestRunner::class)
class SheetFocusTest {
    @get:Rule val compose = createComposeRule()

    private val box get() = compose.onNode(hasSetTextAction())

    private fun assertFocusesOnceOpen(sheet: @Composable () -> Unit) {
        compose.mainClock.autoAdvance = false
        compose.setContent { sheet() }
        repeat(4) { compose.mainClock.advanceTimeByFrame() }
        box.assertIsNotFocused() // still sliding up
        compose.mainClock.advanceTimeBy(300) // a 250 ms slide: no long wait after it
        box.assertIsFocused()
    }

    @Test
    fun `a new folder's name is focused once the sheet is open`() = assertFocusesOnceOpen {
        FolderSheet(title = "New folder", initialColor = 0, saveLabel = "Create", onSave = { _, _ -> }, onDismiss = {})
    }

    @Test
    fun `a new daily paath's title is focused once the sheet is open`() = assertFocusesOnceOpen {
        DailyPaathSheet(initialTitle = "", initialColor = 0, isNew = true, onSave = { _, _ -> }, onDismiss = {})
    }

    @Test
    fun `editing a folder doesn't open the keyboard`() {
        compose.setContent {
            FolderSheet(title = "Edit", initialName = "Mine", initialColor = 0, saveLabel = "Save", onSave = { _, _ -> }, onDismiss = {})
        }
        compose.waitForIdle()
        box.assertIsNotFocused()
    }
}
