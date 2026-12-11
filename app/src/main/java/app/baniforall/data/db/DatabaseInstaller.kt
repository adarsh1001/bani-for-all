package app.baniforall.data.db

import android.content.Context
import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.Dispatchers
import java.io.File

/**
 * Copies the bundled database out of the APK on first launch, and again after an
 * app update that ships newer data.
 *
 * Each data build has a version (the Shabad OS commit it came from), stored next
 * to the database as assets/db/gurbani.version. The installed copy is named after
 * that version, so new data means a new file, and older copies are deleted.
 *
 * Call [open] off the main thread: the first copy takes a moment.
 */
object DatabaseInstaller {
    private const val ASSET_DB = "db/gurbani.db"
    private const val ASSET_VERSION = "db/gurbani.version"
    private const val FILE_PREFIX = "gurbani-"

    fun open(context: Context): GurbaniDatabase {
        val file = install(context)
        return Room.databaseBuilder(context, GurbaniDatabase::class.java, file.absolutePath)
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()
    }

    private fun install(context: Context): File {
        val version = context.assets.open(ASSET_VERSION).bufferedReader().use { it.readText().trim() }
        val target = context.getDatabasePath("$FILE_PREFIX$version.db")

        if (!target.exists()) {
            target.parentFile?.mkdirs()
            // Copy to a temporary file first, so an interrupted copy (e.g. the app
            // is killed) never leaves a half-written database behind.
            val tmp = File(target.parentFile, "${target.name}.tmp")
            context.assets.open(ASSET_DB).use { input ->
                tmp.outputStream().use { output -> input.copyTo(output) }
            }
            check(tmp.renameTo(target)) { "Could not move database into place" }
        }

        // Remove databases from older data versions, plus their SQLite side files.
        target.parentFile?.listFiles()
            ?.filter { it.name.startsWith(FILE_PREFIX) && !it.name.startsWith(target.name) }
            ?.forEach { it.delete() }

        return target
    }
}
