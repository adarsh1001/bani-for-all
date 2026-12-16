package app.baniforall.bookmarks

import android.net.Uri
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation3.runtime.NavKey
import app.baniforall.BaniApp
import app.baniforall.TestData
import app.baniforall.ui.bookmarks.BookmarksScreen
import app.baniforall.ui.navigation.BaniRoute
import app.baniforall.ui.navigation.BookmarksRoute
import app.baniforall.ui.navigation.FolderRoute
import app.baniforall.ui.navigation.HomeRoute
import app.baniforall.ui.navigation.goToBookmarks
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowToast

/** A shared folder's file tapped in a chat and opened with our app. */
@RunWith(RobolectricTestRunner::class)
class OpenSharedFileTest {
    // The v2 rule keeps coroutines on the main thread, as on a phone; toasts need it.
    @get:Rule
    val compose = createComposeRule()

    private var opened by mutableStateOf<Uri?>(null)

    private fun open(text: String) {
        val uri = Uri.parse("content://chat/item/1")
        shadowOf(TestData.context.contentResolver).registerInputStream(uri, text.byteInputStream())
        compose.runOnIdle { opened = uri }
        compose.waitUntil(10_000) {
            shadowOf(Looper.getMainLooper()).idle()
            opened == null
        }
    }

    @Test
    fun `opening a file imports it once, and anything else is refused`() {
        val bookmarks = (TestData.context.applicationContext as BaniApp).bookmarks
        fun folders() = runBlocking { bookmarks.folders.first().map { it.name to it.count } }
        val file = """{"format":"bani-for-all-folder","formatVersion":1,
            "folder":{"name":"Kirtan","color":3,"shabads":[{"shabad":"S1","line":"L1"},{"shabad":"S2","line":"L2"}]}}"""
        compose.setContent {
            BookmarksScreen(onOpenFolder = {}, onOpenSearch = {}, onBack = {}, openedFile = opened, onOpenedFileDone = { opened = null })
        }

        open(file)
        assertEquals(listOf("Kirtan" to 2), folders())
        assertEquals("“Kirtan” imported", ShadowToast.getTextOfLatestToast())

        // The same file again: nothing to add, and the dialog says so.
        open(file)
        compose.onNodeWithText("already in your bookmarks", substring = true).assertExists()
        compose.onNodeWithText("OK").performClick()
        assertEquals(listOf("Kirtan" to 2), folders())

        open("""{"some":"other app's file"}""")
        compose.onNodeWithText("Can’t import").assertExists()
        assertEquals(listOf("Kirtan" to 2), folders())
    }

    @Test
    fun `it goes to Bookmarks from any page, never twice in the stack`() {
        fun from(vararg pages: NavKey) = pages.toMutableList().apply { goToBookmarks() }
        assertEquals(listOf(HomeRoute, BookmarksRoute), from(HomeRoute))
        // Back returns to the bani being read.
        assertEquals(listOf(HomeRoute, BaniRoute("JAPJ"), BookmarksRoute), from(HomeRoute, BaniRoute("JAPJ")))
        assertEquals(listOf(HomeRoute, BookmarksRoute), from(HomeRoute, BookmarksRoute))
        assertEquals(listOf(HomeRoute, BookmarksRoute), from(HomeRoute, BookmarksRoute, FolderRoute(1, "Kirtan")))
    }
}
