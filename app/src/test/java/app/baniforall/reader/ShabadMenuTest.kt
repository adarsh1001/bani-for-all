package app.baniforall.reader

import android.app.Activity
import android.content.Intent
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.baniforall.data.ReaderSettings
import app.baniforall.ui.components.ReaderSettingsSheet
import app.baniforall.ui.reader.BookmarkButton
import app.baniforall.ui.reader.ReaderMenuButton
import app.baniforall.ui.reader.ShabadActions
import app.baniforall.ui.reader.ShabadMenu
import app.baniforall.ui.reader.shabadShareText
import app.baniforall.ui.reader.shareShabad
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

/** A shabad's ⋮: Bookmark and Share above the reader settings, and what Share sends. */
@RunWith(RobolectricTestRunner::class)
class ShabadMenuTest {
    @get:Rule
    val compose = createComposeRule()

    private val taps = mutableListOf<String>()
    private fun menu(saved: Boolean?) = ShabadMenu(saved, { taps += "bookmark" }, { taps += "share" })

    private fun sheet(saved: Boolean) = compose.setContent {
        MaterialTheme {
            ReaderSettingsSheet(ReaderSettings(), onDismiss = {}, actions = { ShabadActions(menu(saved)) })
        }
    }

    @Test
    fun `Bookmark and Share come above the settings, in place of the title`() {
        sheet(saved = false)
        compose.onNodeWithText("Reader settings").assertDoesNotExist()
        compose.onNodeWithText("Text").assertIsDisplayed()
        compose.onNodeWithText("Bookmark").performClick()
        compose.onNodeWithText("Share").performClick()
        assertEquals(listOf("bookmark", "share"), taps)
        // They belong to the menu, not to the pages it opens.
        compose.onNodeWithText("Text").performClick()
        compose.onNodeWithText("Share").assertDoesNotExist()
    }

    @Test
    fun `a saved shabad says Bookmarked`() {
        sheet(saved = true)
        compose.onNodeWithText("Bookmark").assertDoesNotExist()
        compose.onNodeWithText("Bookmarked").performClick()
        assertEquals(listOf("bookmark"), taps)
    }

    @Test
    fun `the top bar's Bookmark shows whether the shabad is saved, once known`() {
        var saved by mutableStateOf<Boolean?>(null)
        compose.setContent { MaterialTheme { BookmarkButton(menu(saved)) } }
        compose.onNodeWithContentDescription("Bookmark").assertDoesNotExist()
        saved = false
        compose.onNodeWithContentDescription("Bookmark").performClick()
        saved = true
        compose.onNodeWithContentDescription("Bookmark").assertDoesNotExist()
        compose.onNodeWithContentDescription("Remove bookmark").performClick()
        assertEquals(listOf("bookmark", "bookmark"), taps)
    }

    @Test
    fun `the menu button says what it holds, Bookmark and Share only for shabads`() {
        var shabad by mutableStateOf(true)
        compose.setContent { MaterialTheme { ReaderMenuButton(shabad) { taps += "open" } } }
        compose.onNodeWithContentDescription("Reader settings").assertDoesNotExist()
        compose.onNodeWithContentDescription("Bookmark, share and reader settings").performClick()
        shabad = false
        compose.onNodeWithContentDescription("Bookmark, share and reader settings").assertDoesNotExist()
        compose.onNodeWithContentDescription("Reader settings").performClick()
        assertEquals(listOf("open", "open"), taps)
    }

    @Test
    fun `sharing sends where the shabad is from, then its link`() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        shareShabad(activity, "8K4", "Sri Guru Granth Sahib", "Ang 212–213")
        val chooser = shadowOf(activity).nextStartedActivity
        @Suppress("DEPRECATION")
        val send = chooser.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)!!
        assertEquals(Intent.ACTION_SEND, send.action)
        assertEquals("text/plain", send.type)
        assertEquals("View shabad from Sri Guru Granth Sahib, Ang 212–213:\nhttps://shabados.com/g/8K4/", send.getStringExtra(Intent.EXTRA_TEXT))
        assertNull(send.getStringExtra(Intent.EXTRA_SUBJECT))
    }

    @Test
    fun `a source without Angs is shared by its name alone`() {
        assertEquals("View shabad from Ardaas:\nhttps://shabados.com/g/CSQ/", shabadShareText("CSQ", "Ardaas", null))
    }
}
