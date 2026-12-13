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

/** Bookmarks: folders in VIBGYOR colors, one folder per shabad, moving, deleting. */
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
    fun `folders take the rainbow in order, violet first, starting again after red`() = runBlocking {
        repeat(8) { bookmarks.createFolder("Folder $it") }
        assertEquals(listOf(0, 1, 2, 3, 4, 5, 6, 0), bookmarks.folders.first().map { it.color })
    }

    @Test
    fun `deleting a folder never gives its color back`() = runBlocking {
        val violet = bookmarks.createFolder("Violet")
        bookmarks.createFolder("Indigo")
        bookmarks.deleteFolder(violet)
        bookmarks.createFolder("Next")
        assertEquals(listOf(1, 2), bookmarks.folders.first().map { it.color })
    }

    @Test
    fun `folder names are tidied to one line of at most 40 characters`() = runBlocking {
        bookmarks.createFolder("  Daily   shabads \n ")
        assertEquals("Daily shabads", bookmarks.folders.first().single().name)
        assertEquals(40, BookmarksRepository.cleanName("x".repeat(60)).length)
    }

    @Test
    fun `a shabad is in one folder at most, and saving it again moves it`() = runBlocking {
        val a = bookmarks.createFolder("A")
        val b = bookmarks.createFolder("B")
        bookmarks.save("UN3", "NBGW", a)
        bookmarks.save("UN3", "NBGW", b)
        assertEquals(1, bookmarks.count.first())
        assertEquals(b, bookmarks.bookmark("UN3").first()?.folderId)
        assertEquals(listOf(0, 1), bookmarks.folders.first().map { it.count })
    }

    @Test
    fun `move and remove a bookmark`() = runBlocking {
        val a = bookmarks.createFolder("A")
        val b = bookmarks.createFolder("B")
        bookmarks.save("UN3", "NBGW", a)
        bookmarks.move("UN3", b)
        assertEquals(b, bookmarks.bookmark("UN3").first()?.folderId)
        bookmarks.remove("UN3")
        assertNull(bookmarks.bookmark("UN3").first())
    }

    @Test
    fun `deleting a folder deletes its bookmarks too`() = runBlocking {
        val a = bookmarks.createFolder("A")
        bookmarks.save("S1", "L1", a)
        bookmarks.save("S2", "L2", a)
        bookmarks.deleteFolder(a)
        assertEquals(0, bookmarks.count.first())
    }

    @Test
    fun `home shows the latest bookmarks first, with their folder's color`() = runBlocking {
        val a = bookmarks.createFolder("A")
        val b = bookmarks.createFolder("B")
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
