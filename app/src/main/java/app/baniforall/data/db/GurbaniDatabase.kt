package app.baniforall.data.db

import androidx.room.Database
import androidx.room.RoomDatabase

/**
 * The bundled, read-only gurbani database.
 *
 * The app never creates or migrates this database itself. It is built by
 * tools/build-db and shipped in assets/db/. See [DatabaseInstaller].
 */
@Database(
    entities = [
        SourceEntity::class,
        SectionEntity::class,
        AuthorEntity::class,
        ShabadEntity::class,
        LineEntity::class,
        BaniEntity::class,
        BaniLineEntity::class,
        DataInfoEntity::class,
    ],
    // 2 (Dec 2026): lines.translit_hi. No migrations: every data build is a
    // fresh file (DatabaseInstaller), so a new version simply replaces the old.
    version = 2,
    exportSchema = true,
)
abstract class GurbaniDatabase : RoomDatabase() {
    abstract fun dao(): GurbaniDao
}
