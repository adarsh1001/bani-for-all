package app.baniforall.bookmarks

import android.app.Activity
import android.content.Intent
import android.net.Uri
import app.baniforall.MainActivity
import app.baniforall.TestData
import app.baniforall.fileToOpen
import app.baniforall.data.BackupException
import app.baniforall.data.BackupRepository
import app.baniforall.data.BookmarksRepository
import app.baniforall.data.HistoryRepository
import app.baniforall.data.SettingsRepository
import app.baniforall.data.user.UserDatabase
import app.baniforall.ui.bookmarks.shareFolder
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

/**
 * Sharing a bookmark folder as a file and importing it: always a new folder,
 * without the shabads already bookmarked; each kind of file points to its own
 * place when opened in the other's.
 */
@RunWith(RobolectricTestRunner::class)
class SharedFolderTest {
    private val settings = SettingsRepository(TestData.context)
    private val history = HistoryRepository(TestData.context)

    // Two phones: the one that shares, and the one that imports.
    private lateinit var theirDb: UserDatabase
    private lateinit var myDb: UserDatabase
    private lateinit var theirs: BookmarksRepository
    private lateinit var mine: BookmarksRepository
    private lateinit var theirFiles: BackupRepository
    private lateinit var myFiles: BackupRepository

    @Before
    fun setUp() {
        theirDb = TestData.userDatabase()
        myDb = TestData.userDatabase()
        theirs = BookmarksRepository { theirDb }
        mine = BookmarksRepository { myDb }
        theirFiles = BackupRepository({ theirDb }, settings, history, "1.4.0")
        myFiles = BackupRepository({ myDb }, settings, history, "1.4.0")
    }

    @After
    fun tearDown() {
        theirDb.close()
        myDb.close()
    }

    /** A green folder of S1, S2, S3 (saved in that order), shared. */
    private suspend fun sharedKirtan(): String {
        val id = theirs.createFolder("Kirtan", 3)
        for (i in 1..3) {
            theirs.save("S$i", "L$i", id)
            Thread.sleep(2) // distinct save times
        }
        val other = theirs.createFolder("Private", 0)
        theirs.save("P1", "L9", other)
        return theirFiles.exportFolder(id)!!
    }

    @Test
    fun `a shared folder arrives with its name, color, shabads and order`() = runBlocking {
        val shared = myFiles.parseFolder(sharedKirtan())
        assertEquals(listOf("This adds a new folder with 3 shabads."), shared.summary())
        assertEquals(3, myFiles.importFolder(shared))

        val folder = mine.folders.first().single()
        assertEquals("Kirtan", folder.name)
        assertEquals(3, folder.color)
        val saved = mine.bookmarksIn(folder.id).first()
        assertEquals(listOf("S3", "S2", "S1"), saved.map { it.shabadId }) // newest first, as on their phone
        assertEquals(listOf("L3", "L2", "L1"), saved.map { it.lineId })
    }

    @Test
    fun `the file holds only that folder, and no dates`() = runBlocking {
        val file = sharedKirtan()
        assertFalse(file.contains("Private") || file.contains("P1"))
        assertFalse(file.contains("createdAt") || file.contains("savedAt") || file.contains("exportedAt"))
    }

    @Test
    fun `shabads already bookmarked are left out and stay where they are`() = runBlocking {
        val myFolder = mine.createFolder("Mine", 0)
        mine.save("S2", "MY", myFolder)
        val shared = myFiles.parseFolder(sharedKirtan())
        assertEquals(1, shared.alreadySaved)
        assertTrue(shared.summary()[0].contains("2 shabads"))
        assertTrue(shared.summary()[1].startsWith("1 shabad is left out"))
        assertEquals(2, myFiles.importFolder(shared))

        assertEquals(myFolder, mine.bookmark("S2").first()?.folderId)
        assertEquals("MY", mine.bookmark("S2").first()?.lineId)
        assertEquals(listOf("Mine" to 1, "Kirtan" to 2), mine.folders.first().map { it.name to it.count })
    }

    @Test
    fun `with every shabad already bookmarked, nothing is added, not even a folder`() = runBlocking {
        val file = sharedKirtan()
        myFiles.importFolder(myFiles.parseFolder(file))
        val again = myFiles.parseFolder(file)
        assertEquals(0, again.newShabads)
        assertTrue(again.summary().single().startsWith("All 3 of its shabads are already in your bookmarks"))
        assertEquals(0, myFiles.importFolder(again))
        assertEquals(1, mine.folders.first().size)
        assertEquals(3, mine.count.first())
    }

    @Test
    fun `a folder of the same name stays separate`() = runBlocking {
        mine.createFolder("Kirtan", 5)
        myFiles.importFolder(myFiles.parseFolder(sharedKirtan()))
        assertEquals(listOf(5 to 0, 3 to 3), mine.folders.first().map { it.color to it.count })
    }

    @Test
    fun `each kind of file opened in the other's place says where it belongs`() = runBlocking<Unit> {
        val folderFile = sharedKirtan()
        val inBackup = assertThrows(BackupException::class.java) { myFiles.parse(folderFile) }
        assertTrue(inBackup.message!!.contains("go to Bookmarks"))
        val backupFile = theirFiles.export()
        val inBookmarks = assertThrows(BackupException::class.java) { runBlocking { myFiles.parseFolder(backupFile) } }
        assertTrue(inBookmarks.message!!.contains("go to Settings"))
    }

    @Test
    fun `other, newer, damaged and empty files are refused`() = runBlocking<Unit> {
        val good = sharedKirtan()
        fun refused(text: String): String =
            assertThrows(BackupException::class.java) { runBlocking { myFiles.parseFolder(text) } }.message!!
        fun changed(change: JSONObject.() -> Unit) = JSONObject(good).apply(change).toString()

        refused("not json at all")
        refused("""{"format":"something-else","formatVersion":1}""")
        assertTrue(refused(changed { put("formatVersion", 2) }).contains("newer version"))
        refused(changed { remove("folder") })
        refused(changed { getJSONObject("folder").put("name", " ") })
        refused(changed { getJSONObject("folder").put("color", 7) })
        refused(changed { getJSONObject("folder").getJSONArray("shabads").getJSONObject(0).put("shabad", "S2") }) // twice
        assertTrue(refused(changed { getJSONObject("folder").put("shabads", JSONArray()) }).contains("no shabads"))
    }

    @Test
    fun `the file is named after the folder`() {
        assertEquals("Morning kirtan.json", BackupRepository.folderFileName("Morning kirtan"))
        assertEquals("ਕੀਰਤਨ.json", BackupRepository.folderFileName("ਕੀਰਤਨ"))
        assertEquals("a b c.json", BackupRepository.folderFileName("../a/b\\c"))
        assertEquals("Bookmarks.json", BackupRepository.folderFileName("???"))
    }

    @Test
    fun `sharing opens the share sheet with a file the other app can read`() = runBlocking {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        val json = sharedKirtan()
        shareFolder(activity, "Kirtan", json)
        val chooser = shadowOf(activity).nextStartedActivity
        assertEquals(Intent.ACTION_CHOOSER, chooser.action)
        val send = chooser.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)!!
        assertEquals(Intent.ACTION_SEND, send.action)
        assertTrue(send.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        val uri = send.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)!!
        assertEquals("Kirtan.json", uri.lastPathSegment)
        assertEquals(json, activity.contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() })
    }

    @Test
    fun `Android offers us for JSON files, and only those`() {
        fun offered(type: String): Boolean {
            val intent = Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse("content://chat/item/1"), type)
                .addCategory(Intent.CATEGORY_DEFAULT)
            return TestData.context.packageManager.queryIntentActivities(intent, 0)
                .any { it.activityInfo.name == MainActivity::class.java.name }
        }
        assertTrue(offered("application/json"))
        assertFalse(offered("text/plain"))
        assertFalse(offered("application/pdf"))
    }

    @Test
    fun `a file is opened once, not again from recent apps or a normal start`() {
        val file = Uri.parse("content://chat/item/1")
        val view = Intent(Intent.ACTION_VIEW).setDataAndType(file, "application/json")
        assertEquals(file, fileToOpen(view))
        assertNull(fileToOpen(Intent(view).addFlags(Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY)))
        assertNull(fileToOpen(Intent(Intent.ACTION_MAIN)))
        assertNull(fileToOpen(Intent(Intent.ACTION_VIEW, Uri.parse("file:///sdcard/a.json"))))
    }

    @Test
    fun `the message after importing says what was left out`() = runBlocking {
        val file = sharedKirtan()
        assertEquals("“Kirtan” imported", myFiles.parseFolder(file).importedMessage())
        mine.save("S2", "MY", mine.createFolder("Mine", 0))
        assertEquals("“Kirtan” imported, without 1 shabad you already have", myFiles.parseFolder(file).importedMessage())
    }

    @Test
    fun `a folder that's gone has nothing to share`() = runBlocking {
        assertNull(theirFiles.exportFolder(99))
    }
}
