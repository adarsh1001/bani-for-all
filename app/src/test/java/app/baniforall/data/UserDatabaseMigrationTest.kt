package app.baniforall.data

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.platform.app.InstrumentationRegistry
import app.baniforall.TestData
import app.baniforall.data.user.MIGRATION_1_2
import app.baniforall.data.user.MIGRATION_2_3
import app.baniforall.data.user.MIGRATION_3_5
import app.baniforall.data.user.MIGRATION_4_5
import app.baniforall.data.user.UserDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * user.db updates keep people's data: each migration is run on a database
 * of the older version and checked against the exported schema
 * (app/schemas), and the app then opens it.
 */
@RunWith(RobolectricTestRunner::class)
class UserDatabaseMigrationTest {
    private val name = "migration-test.db"
    private val all = arrayOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_5, MIGRATION_4_5)

    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), UserDatabase::class.java)

    @Test
    fun `bookmarks from the first version survive every update`() {
        helper.createDatabase(name, 1).apply {
            execSQL("INSERT INTO folders (id, name, created_at) VALUES (1, 'Daily', 100), (2, 'Kirtan', 200), (3, 'Old', 50)")
            execSQL("INSERT INTO bookmarks (shabad_id, line_id, folder_id, created_at) VALUES ('UN3', 'NBGW', 1, 300)")
            close()
        }
        val db = helper.runMigrationsAndValidate(name, 5, true, *all)

        // Folders colored in the order they were made: Old (50), Daily (100), Kirtan (200).
        db.query("SELECT name, color FROM folders ORDER BY created_at").use {
            val colors = buildMap { while (it.moveToNext()) put(it.getString(0), it.getInt(1)) }
            assertEquals(mapOf("Old" to 0, "Daily" to 1, "Kirtan" to 2), colors)
        }
        // The next new folder continues the rainbow after them.
        db.query("SELECT value FROM counters WHERE name = 'next_folder_color'").use {
            it.moveToFirst()
            assertEquals(3, it.getInt(0))
        }
        db.query("SELECT shabad_id, line_id, folder_id FROM bookmarks").use {
            it.moveToFirst()
            assertEquals(Triple("UN3", "NBGW", 1L), Triple(it.getString(0), it.getString(1), it.getLong(2)))
        }
        // The Track tables are there, empty.
        for (table in listOf("daily_paaths", "daily_ticks", "sehaj_paaths", "paath_counters")) {
            db.query("SELECT COUNT(*) FROM $table").use {
                it.moveToFirst()
                assertEquals(0, it.getInt(0))
            }
        }
        db.close()
    }

    @Test
    fun `each update on its own matches its schema`() {
        helper.createDatabase(name, 2).close()
        helper.runMigrationsAndValidate(name, 3, true, MIGRATION_2_3).close()
        helper.runMigrationsAndValidate(name, 5, true, MIGRATION_3_5).close()
    }

    @Test
    fun `version 4 on its own updates to its schema`() {
        helper.createDatabase(name, 4).close()
        helper.runMigrationsAndValidate(name, 5, true, MIGRATION_4_5).close()
    }

    @Test
    fun `Track data from version 3 survives every later update`() {
        helper.createDatabase(name, 3).apply {
            execSQL("INSERT INTO daily_paaths (id, title, color, created_at) VALUES (1, 'Japji Sahib', 0, 1)")
            execSQL("INSERT INTO daily_ticks (paath_id, day) VALUES (1, 20000)")
            execSQL("INSERT INTO sehaj_paaths (title, ang, line_id, created_at) VALUES ('Sehaj paath', 245, 'L1', 1)")
            execSQL("INSERT INTO paath_counters (title, count, created_at) VALUES ('Extra Japji', 6, 1)")
            close()
        }
        helper.runMigrationsAndValidate(name, 5, true, MIGRATION_3_5).close()

        val app = Room.databaseBuilder(TestData.context, UserDatabase::class.java, name)
            .addMigrations(*all)
            .allowMainThreadQueries()
            .build()
        runBlocking {
            val track = TrackRepository { app }
            assertEquals("Japji Sahib", track.dailyPaaths.first().single().title)
            assertEquals(listOf(20000L), track.ticksSince(0).first().map { it.day })
            assertEquals(245, track.sehajPaaths.first().single().ang)
            assertEquals(6, track.counters.first().single().count)
        }
        app.close()
    }

    @Test
    fun `taking the money tracker out drops its tables and entries, and keeps everything else`() {
        helper.createDatabase(name, 4).apply {
            execSQL("INSERT INTO folders (id, name, created_at, color) VALUES (1, 'Daily', 100, 3)")
            execSQL("INSERT INTO bookmarks (shabad_id, line_id, folder_id, created_at) VALUES ('UN3', 'NBGW', 1, 300)")
            execSQL("INSERT INTO paath_counters (title, count, created_at) VALUES ('Extra Japji', 6, 1)")
            execSQL("INSERT INTO daswand (id, currency, created_at) VALUES (1, 'INR', 1)")
            execSQL("INSERT INTO daswand_entries (amount, day, note, is_start, created_at) VALUES (500000, 20000, NULL, 1, 1)")
            close()
        }
        val db = helper.runMigrationsAndValidate(name, 5, true, MIGRATION_4_5)
        db.query("SELECT name FROM sqlite_master WHERE type = 'table' AND name LIKE 'daswand%'").use {
            assertEquals(0, it.count)
        }
        db.query("SELECT (SELECT COUNT(*) FROM bookmarks), (SELECT color FROM folders), (SELECT count FROM paath_counters)").use {
            it.moveToFirst()
            assertEquals(Triple(1, 3, 6), Triple(it.getInt(0), it.getInt(1), it.getInt(2)))
        }
        db.close()
    }
}
