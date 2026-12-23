package app.baniforall.backup

import app.baniforall.TestData
import app.baniforall.data.BackupException
import app.baniforall.data.BackupRepository
import app.baniforall.data.BookmarksRepository
import app.baniforall.data.HistoryEntry
import app.baniforall.data.HistoryRepository
import app.baniforall.data.SettingsRepository
import app.baniforall.data.TextColor
import app.baniforall.data.ThemeMode
import app.baniforall.data.TrackRepository
import app.baniforall.data.user.UserDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Backup: export everything to one file and import it back; a section the file
 * doesn't have is left alone, an empty one empties it; a bad file changes nothing.
 */
@RunWith(RobolectricTestRunner::class)
class BackupTest {
    private lateinit var db: UserDatabase
    private lateinit var bookmarks: BookmarksRepository
    private lateinit var track: TrackRepository
    private val settings = SettingsRepository(TestData.context)
    private val history = HistoryRepository(TestData.context)
    private lateinit var backup: BackupRepository
    private val today = TrackRepository.today()

    @Before
    fun setUp() = runBlocking<Unit> {
        db = TestData.userDatabase()
        bookmarks = BookmarksRepository { db }
        track = TrackRepository { db }
        backup = BackupRepository({ db }, settings, history, "1.0.1")
        // The settings and history files outlive a test: start from defaults.
        settings.restore(emptyMap())
        history.clear()
    }

    @After
    fun tearDown() = db.close()

    /** Some of everything, as someone might have it. */
    private suspend fun fill() {
        val kirtan = bookmarks.createFolder("Kirtan", 3)
        bookmarks.createFolder("Empty", 5)
        bookmarks.save("UN3", "NBGW", kirtan)
        val japji = track.addDailyPaath("Japji Sahib", 0)
        track.setTick(japji, today, true)
        track.setTick(japji, today - 2, true)
        track.addSehajPaath("Sehaj paath", 245, "L1")
        val counter = track.addCounter("Extra Japji")
        track.changeCount(counter, 6)
        settings.setFontWeight(600)
        settings.setThemeMode(ThemeMode.DARK)
        settings.setTextColor(TextColor.SOFT)
        settings.setSukhmaniAshtpadi(9)
        history.recordOpened("A1", "L1")
        history.recordOpened("B2", "L2")
    }

    @Test
    fun `an export imported on an empty phone restores everything`() = runBlocking<Unit> {
        fill()
        val file = backup.export()

        // A new phone: nothing there yet.
        val newDb = TestData.userDatabase()
        settings.restore(emptyMap())
        history.clear()
        val fresh = BackupRepository({ newDb }, settings, history, "1.0.1")
        fresh.import(fresh.parse(file, today))

        val newBookmarks = BookmarksRepository { newDb }
        assertEquals(listOf("Kirtan" to 3, "Empty" to 5), newBookmarks.folders.first().map { it.name to it.color })
        val kirtan = newBookmarks.folders.first().first { it.name == "Kirtan" }
        assertEquals(listOf("UN3"), newBookmarks.bookmarksIn(kirtan.id).first().map { it.shabadId })
        assertEquals(6, newBookmarks.nextFolderColor()) // the color after the last folder made (orange, 5)

        val newTrack = TrackRepository { newDb }
        val daily = newTrack.dailyPaaths.first().single()
        assertEquals("Japji Sahib", daily.title)
        assertEquals(setOf(today, today - 2), newTrack.ticksSince(0).first().map { it.day }.toSet())
        assertEquals(245, newTrack.sehajPaaths.first().single().ang)
        assertEquals(6, newTrack.counters.first().single().count)

        val reader = settings.reader.first()
        assertEquals(600, reader.fontWeight)
        assertEquals(TextColor.SOFT, reader.textColor)
        assertEquals(ThemeMode.DARK, settings.themeMode.first())
        assertEquals(9, settings.sukhmaniAshtpadi.first())
        assertEquals(listOf(HistoryEntry("B2", "L2"), HistoryEntry("A1", "L1")), history.entries.first())
        newDb.close()
    }

    @Test
    fun `a file with only trackers leaves bookmarks, settings and history alone`() = runBlocking<Unit> {
        fill()
        val onlyTracker = JSONObject(backup.export()).apply {
            remove("bookmarks"); remove("settings"); remove("history")
            getJSONObject("tracker").getJSONArray("counters").getJSONObject(0).put("count", 99)
        }.toString()
        val parsed = backup.parse(onlyTracker, today)
        val (replaced, kept) = parsed.summary()
        assertEquals(1, replaced.size)
        assertEquals(listOf("bookmarks", "settings", "search history"), kept)
        assertTrue("$replaced", replaced.single().startsWith("Progress: "))
        backup.import(parsed)

        assertEquals(99, track.counters.first().single().count)
        assertEquals(1, bookmarks.count.first())
        assertEquals(600, settings.reader.first().fontWeight)
        assertEquals(2, history.entries.first().size)
    }

    @Test
    fun `a section that is there but empty empties it`() = runBlocking<Unit> {
        fill()
        val noBookmarks = JSONObject(backup.export()).apply {
            put("bookmarks", JSONObject().put("folders", org.json.JSONArray()))
            put("settings", JSONObject())
            remove("tracker"); remove("history")
        }.toString()
        backup.import(backup.parse(noBookmarks, today))

        assertEquals(0, bookmarks.count.first())
        assertTrue(bookmarks.folders.first().isEmpty())
        assertEquals(400, settings.reader.first().fontWeight) // back to the default
        assertEquals(6, track.counters.first().single().count) // trackers untouched
    }

    @Test
    fun `a file that isn't a backup, or is from a newer app, is refused`() {
        assertThrows(BackupException::class.java) { backup.parse("not json at all", today) }
        assertThrows(BackupException::class.java) { backup.parse("""{"format":"something-else","formatVersion":1}""", today) }
        val newer = assertThrows(BackupException::class.java) {
            backup.parse("""{"format":"bani-for-all-backup","formatVersion":2}""", today)
        }
        assertTrue(newer.message!!.contains("newer version"))
    }

    @Test
    fun `a damaged section refuses the whole file and changes nothing`() = runBlocking<Unit> {
        fill()
        val twice = JSONObject(backup.export()).apply {
            // The same shabad in two folders: not possible in the app.
            val folders = getJSONObject("bookmarks").getJSONArray("folders")
            folders.getJSONObject(1).put("shabads", folders.getJSONObject(0).getJSONArray("shabads"))
            getJSONObject("tracker").getJSONArray("counters").getJSONObject(0).put("count", 99)
        }.toString()
        assertThrows(BackupException::class.java) { backup.parse(twice, today) }
        assertEquals(6, track.counters.first().single().count)

        val badSetting = JSONObject(backup.export()).apply { getJSONObject("settings").put("font_weight", "heavy") }
        assertThrows(BackupException::class.java) { backup.parse(badSetting.toString(), today) }
    }

    @Test
    fun `settings a newer app has are skipped, and ticks older than 7 days are dropped`() = runBlocking<Unit> {
        val file = JSONObject(backup.export()).apply {
            getJSONObject("settings").put("some_future_setting", true).put("font_weight", 700)
            getJSONObject("tracker").put("daily", org.json.JSONArray().put(JSONObject()
                .put("title", "Sohila").put("color", 6).put("createdAt", 1)
                .put("done", org.json.JSONArray()
                    .put(java.time.LocalDate.ofEpochDay(today).toString())
                    .put(java.time.LocalDate.ofEpochDay(today - 30).toString()))))
        }.toString()
        val parsed = backup.parse(file, today)
        assertNull(parsed.settings!!["some_future_setting"])
        backup.import(parsed)
        assertEquals(700, settings.reader.first().fontWeight)
        assertEquals(listOf(today), track.ticksSince(0).first().map { it.day })
    }

    @Test
    fun `a file with numbers out of range can't break the reader`() = runBlocking<Unit> {
        val edited = JSONObject(backup.export()).apply {
            put("settings", JSONObject().put("gurmukhi_size", 900).put("font_weight", 5000).put("line_spacing", 0).put("scroll_speed", 99))
        }
        backup.import(backup.parse(edited.toString()))
        val reader = settings.reader.first()
        assertEquals(48f, reader.gurmukhiSize)
        assertEquals(800, reader.fontWeight)
        assertEquals(1.2f, reader.lineSpacing)
        assertEquals(9, reader.scrollSpeed)
    }

    @Test
    fun `every setting the app stores is in the backup`() {
        assertEquals(settings.declaredKeyCount, settings.backupKinds.size)
    }
}
