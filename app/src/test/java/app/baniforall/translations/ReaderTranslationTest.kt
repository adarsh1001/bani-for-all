package app.baniforall.translations

import android.database.sqlite.SQLiteDatabase
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.baniforall.TestData
import app.baniforall.data.ReaderSettings
import app.baniforall.data.SettingsRepository
import app.baniforall.data.Translation
import app.baniforall.data.TranslationChoice
import app.baniforall.data.TranslationScope
import app.baniforall.data.TranslationsRepository
import app.baniforall.data.translationChoice
import app.baniforall.ui.components.ReaderSettingsSheet
import app.baniforall.ui.components.TranslationMenu
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.security.MessageDigest

/**
 * Translations in the reader: one choice for shabads and Angs, another for
 * banis; what Reader settings > Translation offers for each scripture
 * (choose, download, or none yet); the text read from an imported file.
 */
@RunWith(RobolectricTestRunner::class)
class ReaderTranslationTest {
    @get:Rule
    val compose = createComposeRule()

    @get:Rule
    val folder = TemporaryFolder()

    private val teeka = TranslationsRepository.FARIDKOT_TEEKA
    private val names = mapOf("SGGS" to "Sri Guru Granth Sahib", "SDGR" to "Sri Dasam Granth")

    @Test
    fun `each scripture gets choose, download or none yet`() {
        val catalog = listOf(teeka)
        // On the phone: Guru Granth Sahib can be chosen.
        assertEquals(TranslationChoice.Choose(listOf(teeka), emptySet()), translationChoice(setOf("SGGS"), setOf("NKFT"), catalog))
        // A mixed bani: chosen, with its Dasam Granth lines uncovered.
        assertEquals(TranslationChoice.Choose(listOf(teeka), setOf("SDGR")), translationChoice(setOf("SGGS", "SDGR"), setOf("NKFT"), catalog))
        // Not on the phone, but published: point to Settings > Translations.
        assertEquals(TranslationChoice.Download, translationChoice(setOf("SGGS"), emptySet(), catalog))
        // Nothing published covers Dasam Granth, on the phone or not.
        assertEquals(TranslationChoice.Unavailable(setOf("SDGR")), translationChoice(setOf("SDGR"), setOf("NKFT"), catalog))
        assertEquals(TranslationChoice.Unavailable(setOf("SDGR")), translationChoice(setOf("SDGR"), emptySet(), catalog))
    }

    @Test
    fun `banis know which scriptures their lines come from`() = runBlocking {
        val gurbani = TestData.gurbani()
        assertEquals(setOf("SGGS"), gurbani.baniSourceIds("JAPJ"))
        assertEquals(setOf("SDGR"), gurbani.baniSourceIds("JAAP"))
        assertEquals(setOf("SGGS", "SDGR"), gurbani.baniSourceIds("RHRS"))
        assertEquals("Sri Dasam Granth", gurbani.sourceNames()["SDGR"])
    }

    @Test
    fun `shabads and banis keep separate choices, both backed up`() = runBlocking {
        val settings = SettingsRepository(TestData.context)
        settings.setTranslation(TranslationScope.SHABADS, "NKFT")
        assertEquals("NKFT", settings.translation(TranslationScope.SHABADS).first())
        assertNull(settings.translation(TranslationScope.BANIS).first())
        assertEquals("NKFT", settings.backupValues()["translation_shabads"])

        settings.setTranslation(TranslationScope.SHABADS, null)
        assertNull(settings.translation(TranslationScope.SHABADS).first())
    }

    @Test
    fun `an imported file gives each line its text`() = runBlocking {
        // A small file in our format, accepted because the catalog knows its hash.
        val made = File(folder.root, "made.sqlite")
        SQLiteDatabase.openOrCreateDatabase(made, null).use { db ->
            db.execSQL("CREATE TABLE meta (key TEXT PRIMARY KEY NOT NULL, value TEXT NOT NULL) WITHOUT ROWID")
            db.execSQL("CREATE TABLE lines (line_id TEXT PRIMARY KEY NOT NULL, text TEXT NOT NULL) WITHOUT ROWID")
            db.execSQL("INSERT INTO lines VALUES ('L1', 'ਪਹਿਲੀ'), ('L2', 'ਦੂਜੀ')")
        }
        val bytes = made.readBytes()
        val known = teeka.copy(bytes = bytes.size.toLong(), sha256 = sha256(bytes))
        val translations = TranslationsRepository(folder.newFolder(), listOf(known))

        assertEquals(emptyMap<String, String>(), translations.lookup(known, listOf("L1"))) // not imported yet
        translations.import(bytes.inputStream())
        assertEquals(mapOf("L1" to "ਪਹਿਲੀ", "L2" to "ਦੂਜੀ"), translations.lookup(known, listOf("L1", "L2", "L3")))
        // Many lines at once (a whole bani) are read in chunks.
        assertEquals(2, translations.lookup(known, (1..2000).map { "L$it" }).size)
    }

    private fun sheet(choice: TranslationChoice, active: String? = null, onSelect: (String?) -> Unit = {}, onOpen: () -> Unit = {}) {
        compose.setContent {
            MaterialTheme {
                ReaderSettingsSheet(
                    ReaderSettings(),
                    onDismiss = {},
                    translation = TranslationMenu(TranslationScope.SHABADS, choice, active, names, onSelect, onOpen),
                )
            }
        }
    }

    @Test
    fun `with no translation for the scripture, the item is grayed out and says so`() {
        sheet(TranslationChoice.Unavailable(setOf("SDGR")))
        compose.onNodeWithText("None for Sri Dasam Granth yet").assertExists()
        compose.onNode(hasClickAction() and hasText("Translation", substring = true)).assertIsNotEnabled()
    }

    @Test
    fun `with none on the phone, it points to Settings without naming one`() {
        var opened = false
        sheet(TranslationChoice.Download, onOpen = { opened = true })
        compose.onNodeWithText("Translation").performClick()
        compose.onNodeWithText("Add a translation").assertExists()
        compose.onNodeWithText("Faridkot", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Go to Translations").performClick()
        assertTrue(opened)
    }

    @Test
    fun `picking a translation saves it for this scope`() {
        var picked: String? = "unset"
        sheet(TranslationChoice.Choose(listOf(teeka), emptySet()), active = null, onSelect = { picked = it })
        compose.onNodeWithText("Off").assertExists() // the menu shows it's off
        compose.onNodeWithText("Translation").performClick()
        compose.onNodeWithText("For shabads and Angs").assertExists()
        compose.onNodeWithText(teeka.namePa).performClick()
        assertEquals("NKFT", picked)
    }

    private fun sha256(bytes: ByteArray) =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}
