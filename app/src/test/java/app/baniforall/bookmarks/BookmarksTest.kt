package app.baniforall.bookmarks

import app.baniforall.TestData
import app.baniforall.data.BookmarksRepository
import app.baniforall.data.user.UserDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Bookmarks: folders in VIBGYOR colors of the person's choice, one folder per shabad, moving, deleting. */
@RunWith(RobolectricTestRunner::class)
class BookmarksTest {
    private lateinit var db: UserDatabase
    private lateinit var bookmarks: BookmarksRepository

    @Before
    fun setUp() {
        db = TestData.userDatabase()
        bookmarks = BookmarksRepository { db }
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun `a new folder is offered the color after the last one made, violet first`() = runBlocking {
        assertEquals(0, bookmarks.nextFolderColor())
        bookmarks.createFolder("Kirtan", 3) // green picked
        assertEquals(4, bookmarks.nextFolderColor())
        bookmarks.createFolder("Red", 6)
        assertEquals(0, bookmarks.nextFolderColor()) // after red, violet again
    }

    @Test
    fun `a folder keeps the color picked for it`() = runBlocking {
        bookmarks.createFolder("A", 5)
        bookmarks.createFolder("B", 5)
        assertEquals(listOf(5, 5), bookmarks.folders.first().map { it.color })
    }

    @Test
    fun `editing a folder changes its name and color, not its bookmarks`() = runBlocking {
        val a = bookmarks.createFolder("Old", 0)
        bookmarks.save("UN3", "NBGW", a)
        bookmarks.editFolder(a, "  New  name ", 4)
        val folder = bookmarks.folders.first().single()
        assertEquals("New name", folder.name)
        assertEquals(4, folder.color)
        assertEquals(1, folder.count)
    }

    @Test
    fun `folder names are tidied to one line of at most 40 characters`() = runBlocking {
        bookmarks.createFolder("  Daily   shabads \n ", 0)
        assertEquals("Daily shabads", bookmarks.folders.first().single().name)
        assertEquals(40, BookmarksRepository.cleanName("x".repeat(60)).length)
    }

    @Test
    fun `a shabad is in one folder at most, and saving it again moves it`() = runBlocking {
        val a = bookmarks.createFolder("A", 0)
        val b = bookmarks.createFolder("B", 1)
        bookmarks.save("UN3", "NBGW", a)
        bookmarks.save("UN3", "NBGW", b)
        assertEquals(1, bookmarks.count.first())
        assertEquals(b, bookmarks.bookmark("UN3").first()?.folderId)
        assertEquals(listOf(0, 1), bookmarks.folders.first().map { it.count })
    }

    @Test
    fun `move and remove a bookmark`() = runBlocking {
        val a = bookmarks.createFolder("A", 0)
        val b = bookmarks.createFolder("B", 1)
        bookmarks.save("UN3", "NBGW", a)
        bookmarks.move("UN3", b)
        assertEquals(b, bookmarks.bookmark("UN3").first()?.folderId)
        bookmarks.remove("UN3")
        assertNull(bookmarks.bookmark("UN3").first())
    }

    @Test
    fun `deleting a folder deletes its bookmarks too`() = runBlocking {
        val a = bookmarks.createFolder("A", 0)
        bookmarks.save("S1", "L1", a)
        bookmarks.save("S2", "L2", a)
        bookmarks.deleteFolder(a)
        assertEquals(0, bookmarks.count.first())
    }

    @Test
    fun `home shows the latest bookmarks first, with their folder's color`() = runBlocking {
        val a = bookmarks.createFolder("A", 0)
        val b = bookmarks.createFolder("B", 1)
        for (i in 1..6) {
            bookmarks.save("S$i", "L$i", if (i % 2 == 0) b else a)
            Thread.sleep(2) // distinct save times
        }
        val latest = bookmarks.latest(5).first()
        assertEquals(listOf("S6", "S5", "S4", "S3", "S2"), latest.map { it.shabadId })
        assertEquals(1, latest.first().folderColor)
        assertEquals(listOf("S5", "S3", "S1"), bookmarks.bookmarksIn(a).first().map { it.shabadId })
    }
}
