package app.baniforall.translations

import android.content.Intent
import android.net.Uri
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.navigation3.runtime.NavKey
import app.baniforall.MainActivity
import app.baniforall.TestData
import app.baniforall.data.Translation
import app.baniforall.data.TranslationException
import app.baniforall.data.TranslationsRepository
import app.baniforall.ui.navigation.BaniRoute
import app.baniforall.ui.navigation.HomeRoute
import app.baniforall.ui.navigation.SettingsRoute
import app.baniforall.ui.navigation.TranslationsRoute
import app.baniforall.ui.navigation.goTo
import app.baniforall.ui.navigation.isTranslationFile
import app.baniforall.ui.settings.TranslationsScreen
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.security.MessageDigest

/**
 * Settings > Translations: only our exact released files are imported (by
 * SHA-256), anything else is refused and leaves nothing behind; imported ones
 * are listed with their size and can be deleted; a file opened with the app
 * goes to the right page.
 */
@RunWith(RobolectricTestRunner::class)
class TranslationsTest {
    @get:Rule
    val compose = createComposeRule()

    @get:Rule
    val folder = TemporaryFolder()

    /** A stand-in for one of our released files, and a catalog that knows it. */
    private val ours = "SQLite format 3\u0000".toByteArray() + ByteArray(5000) { (it * 31 % 251).toByte() }
    private val known = Translation(
        id = "TEST", nameEn = "Test Teeka", namePa = "ਟੈਸਟ", script = "Gurmukhi", sources = setOf("SGGS"), about = "",
        downloadUrl = "https://example.invalid/test.sqlite", bytes = ours.size.toLong(), sha256 = sha256(ours),
    )

    private fun repository() = TranslationsRepository(folder.newFolder(), listOf(known))

    @Test
    fun `our file is imported, listed with its size, and can be deleted`() = runBlocking {
        val translations = repository()
        assertEquals(emptyMap<String, Long>(), translations.installed.value)

        assertEquals(known, translations.import(ours.inputStream()))
        assertEquals(mapOf("TEST" to ours.size.toLong()), translations.installed.value)
        assertTrue(translations.file(known).readBytes().contentEquals(ours))

        // Importing it again is fine: same file.
        translations.import(ours.inputStream())
        assertEquals(mapOf("TEST" to ours.size.toLong()), translations.installed.value)

        translations.delete(known)
        assertEquals(emptyMap<String, Long>(), translations.installed.value)
        assertFalse(translations.file(known).exists())
    }

    @Test
    fun `a changed, shorter or bigger file is refused and leaves nothing behind`() = runBlocking {
        val translations = repository()
        val changed = ours.copyOf().also { it[100] = (it[100] + 1).toByte() } // one byte
        val tries = listOf(changed, ours.copyOf(ours.size - 1), ours + byteArrayOf(0), "{}".toByteArray())
        for (file in tries) {
            val e = assertThrows(TranslationException::class.java) { runBlocking { translations.import(file.inputStream()) } }
            assertEquals(TranslationsRepository.NOT_OURS, e.message)
        }
        assertEquals(emptyMap<String, Long>(), translations.installed.value)
        assertEquals(emptyList<String>(), translations.file(known).parentFile!!.list()!!.toList())
    }

    @Test
    fun `the app knows each released file by its exact size and SHA-256`() {
        val catalog = TranslationsRepository.CATALOG
        assertEquals(catalog.size, catalog.map { it.id }.toSet().size)
        for (t in catalog) {
            assertTrue(t.id, Regex("[0-9a-f]{64}").matches(t.sha256))
            assertTrue(t.id, t.bytes > 0)
            // A fixed release, never "latest": its file must stay the one we know.
            assertTrue(t.id, t.downloadUrl.startsWith("https://github.com/adarsh1001/bani-for-all-translations/releases/download/v"))
            assertTrue(t.id, t.downloadUrl.endsWith(".sqlite"))
        }
        assertEquals("e2bac23acffe9f2482d20fa9a811c27687a5f002cd13524b30f1f741a897067f", TranslationsRepository.FARIDKOT_TEEKA.sha256)
    }

    @Test
    fun `an opened file goes to Translations unless it's JSON`() {
        fun opened(bytes: ByteArray): Boolean {
            val uri = Uri.parse("content://downloads/item/${bytes.contentHashCode()}")
            shadowOf(TestData.context.contentResolver).registerInputStream(uri, bytes.inputStream())
            return isTranslationFile(TestData.context, uri)
        }
        assertTrue(opened(ours))
        assertTrue(opened("PK\u0003\u0004 a zip".toByteArray())) // refused there, with a message
        assertFalse(opened("""{"format":"bani-for-all-folder"}""".toByteArray()))
        assertFalse(opened("\uFEFF\n  {\"format\":1}".toByteArray()))

        fun from(vararg pages: NavKey) = pages.toMutableList().apply { goTo(TranslationsRoute) }
        assertEquals(listOf(HomeRoute, BaniRoute("JAPJ"), TranslationsRoute), from(HomeRoute, BaniRoute("JAPJ")))
        assertEquals(listOf(HomeRoute, SettingsRoute, TranslationsRoute), from(HomeRoute, SettingsRoute, TranslationsRoute))
    }

    @Test
    fun `Android offers us for downloaded SQLite files`() {
        fun offered(type: String): Boolean {
            val intent = Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse("content://downloads/item/1"), type)
                .addCategory(Intent.CATEGORY_DEFAULT)
            return TestData.context.packageManager.queryIntentActivities(intent, 0)
                .any { it.activityInfo.name == MainActivity::class.java.name }
        }
        assertTrue(offered("application/vnd.sqlite3"))
        assertTrue(offered("application/x-sqlite3"))
        assertTrue(offered("application/octet-stream")) // how GitHub serves it
        assertFalse(offered("text/plain"))
        assertFalse(offered("image/jpeg"))
    }

    @Test
    fun `a file opened with the app that isn't ours is refused with a message`() {
        var opened by mutableStateOf<Uri?>(null)
        compose.setContent { TranslationsScreen(onBack = {}, openedFile = opened, onOpenedFileDone = { opened = null }) }
        val uri = Uri.parse("content://downloads/item/fake")
        shadowOf(TestData.context.contentResolver).registerInputStream(uri, ours.inputStream())
        compose.runOnIdle { opened = uri }
        compose.waitUntil(10_000) {
            shadowOf(Looper.getMainLooper()).idle()
            opened == null
        }
        compose.onNodeWithText("Can’t import").assertExists()
        compose.onNodeWithText("Download", substring = false).assertExists() // still not added
    }

    private fun sha256(bytes: ByteArray) =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}
