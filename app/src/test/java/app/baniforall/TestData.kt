package app.baniforall

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.baniforall.data.GurbaniRepository
import app.baniforall.data.db.GurbaniDatabase
import app.baniforall.data.user.UserDatabase
import java.io.File

/**
 * Databases for the feature tests, opened the way Robolectric can (Android's
 * own SQLite, not the app's bundled driver, whose native library is for
 * phones only).
 */
object TestData {
    val context: Context get() = ApplicationProvider.getApplicationContext()

    /** The real bundled gurbani data (assets/db/gurbani.db), copied once per test run. */
    private val gurbaniFile: File by lazy {
        val file = File.createTempFile("gurbani-test", ".db")
        file.deleteOnExit()
        context.assets.open("db/gurbani.db").use { input -> file.outputStream().use { input.copyTo(it) } }
        file
    }

    fun gurbaniDatabase(): GurbaniDatabase =
        Room.databaseBuilder(context, GurbaniDatabase::class.java, gurbaniFile.absolutePath)
            .allowMainThreadQueries()
            .build()

    /** The app's gurbani repository, reading the real data. */
    fun gurbani(): GurbaniRepository {
        val db = gurbaniDatabase()
        return GurbaniRepository(context) { db }
    }

    /** An empty user database (bookmarks, Track, daswand), in memory: gone after the test. */
    fun userDatabase(): UserDatabase =
        Room.inMemoryDatabaseBuilder(context, UserDatabase::class.java)
            .allowMainThreadQueries()
            .build()
}
