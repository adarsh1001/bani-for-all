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
    version = 1,
    exportSchema = true,
)
abstract class GurbaniDatabase : RoomDatabase() {
    abstract fun dao(): GurbaniDao
}
