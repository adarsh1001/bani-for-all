package app.baniforall.data.user

import android.content.Context
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

/*
 * The user's own data (bookmarks for now), in its own database file,
 * user.db. Never in the bundled gurbani database: that file is replaced
 * whenever the gurbani data updates (see DatabaseInstaller), which would wipe
 * anything stored in it. Shabads and lines are referenced by their stable
 * Shabad OS IDs, so bookmarks survive data updates.
 *
 * Every schema change needs a Room migration (never
 * fallbackToDestructiveMigration: that would delete people's bookmarks).
 * Version 2 added folder colors ([MIGRATION_1_2]).
 */

/** How many folder colors there are: violet, indigo, blue, green, yellow, orange, red. */
const val FOLDER_COLOR_COUNT = 7

/**
 * A bookmark folder. Folders are flat: no folders inside folders. [color] is
 * its place in the rainbow (0 = violet ... 6 = red), given when it's made.
 */
@Entity(tableName = "folders")
data class FolderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(defaultValue = "0") val color: Int = 0,
)

/**
 * Small counters, by name. `next_folder_color` is the color the next new
 * folder gets: it only moves forward (wrapping after red), so deleting a
 * folder doesn't give its color back (owner's rule).
 */
@Entity(tableName = "counters")
data class CounterEntity(
    @PrimaryKey val name: String,
    val value: Int,
)

const val NEXT_FOLDER_COLOR = "next_folder_color"

/**
 * A bookmarked shabad. The shabad ID is the key, so a shabad can be
 * bookmarked only once, in one folder. [lineId] is the line it was saved
 * from (the line searched for), shown in lists and highlighted on opening.
 */
@Entity(
    tableName = "bookmarks",
    foreignKeys = [
        ForeignKey(
            entity = FolderEntity::class,
            parentColumns = ["id"],
            childColumns = ["folder_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("folder_id")],
)
data class BookmarkEntity(
    @PrimaryKey @ColumnInfo(name = "shabad_id") val shabadId: String,
    @ColumnInfo(name = "line_id") val lineId: String,
    @ColumnInfo(name = "folder_id") val folderId: Long,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)

/** A folder with how many shabads it holds. */
data class FolderSummary(val id: Long, val name: String, val count: Int, val color: Int = 0)

/** A bookmark with its folder's name (for the home page's cards). */
data class BookmarkInFolder(
    val shabadId: String,
    val lineId: String,
    val folderId: Long,
    val folderName: String,
    val folderColor: Int,
)

@Dao
interface UserDao {
    /** Folders in the order they were made, with their counts. */
    @Query(
        """
        SELECT f.id AS id, f.name AS name, COUNT(b.shabad_id) AS count, f.color AS color
        FROM folders f LEFT JOIN bookmarks b ON b.folder_id = f.id
        GROUP BY f.id ORDER BY f.created_at, f.id
        """
    )
    fun folders(): Flow<List<FolderSummary>>

    @Query("SELECT * FROM folders WHERE id = :id")
    fun folder(id: Long): Flow<FolderEntity?>

    /** A folder's bookmarks, most recently saved first. */
    @Query("SELECT * FROM bookmarks WHERE folder_id = :folderId ORDER BY created_at DESC")
    fun bookmarksIn(folderId: Long): Flow<List<BookmarkEntity>>

    /** The most recently saved bookmarks, with their folders. */
    @Query(
        """
        SELECT b.shabad_id AS shabadId, b.line_id AS lineId, b.folder_id AS folderId, f.name AS folderName, f.color AS folderColor
        FROM bookmarks b JOIN folders f ON f.id = b.folder_id
        ORDER BY b.created_at DESC LIMIT :limit
        """
    )
    fun latest(limit: Int): Flow<List<BookmarkInFolder>>

    @Query("SELECT COUNT(*) FROM bookmarks")
    fun count(): Flow<Int>

    @Query("SELECT * FROM bookmarks WHERE shabad_id = :shabadId")
    fun bookmark(shabadId: String): Flow<BookmarkEntity?>

    @Insert
    suspend fun insertFolder(folder: FolderEntity): Long

    @Query("SELECT value FROM counters WHERE name = :name")
    suspend fun counter(name: String): Int?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun setCounter(counter: CounterEntity)

    /** Makes a folder in the next rainbow color, and moves the color on. */
    @Transaction
    suspend fun createFolder(name: String, createdAt: Long): Long {
        val color = (counter(NEXT_FOLDER_COLOR) ?: 0) % FOLDER_COLOR_COUNT
        val id = insertFolder(FolderEntity(name = name, createdAt = createdAt, color = color))
        setCounter(CounterEntity(NEXT_FOLDER_COLOR, (color + 1) % FOLDER_COLOR_COUNT))
        return id
    }

    @Query("UPDATE folders SET name = :name WHERE id = :id")
    suspend fun renameFolder(id: Long, name: String)

    @Query("DELETE FROM bookmarks WHERE folder_id = :id")
    suspend fun deleteBookmarksIn(id: Long)

    @Query("DELETE FROM folders WHERE id = :id")
    suspend fun deleteFolderOnly(id: Long)

    /** A folder and its bookmarks, together. */
    @Transaction
    suspend fun deleteFolder(id: Long) {
        deleteBookmarksIn(id)
        deleteFolderOnly(id)
    }

    /** Saves a shabad; if it was already saved, it moves to the new folder. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBookmark(bookmark: BookmarkEntity)

    @Query("DELETE FROM bookmarks WHERE shabad_id = :shabadId")
    suspend fun removeBookmark(shabadId: String)

    @Query("UPDATE bookmarks SET folder_id = :folderId WHERE shabad_id = :shabadId")
    suspend fun moveBookmark(shabadId: String, folderId: Long)
}

/**
 * 1 -> 2: folder colors. Existing folders get colors in the order they were
 * made, from violet, and the counter continues after the last of them.
 */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `folders` ADD COLUMN `color` INTEGER NOT NULL DEFAULT 0")
        db.execSQL(
            """
            UPDATE folders SET color = (
                SELECT COUNT(*) FROM folders f
                WHERE f.created_at < folders.created_at
                   OR (f.created_at = folders.created_at AND f.id < folders.id)
            ) % $FOLDER_COLOR_COUNT
            """
        )
        db.execSQL("CREATE TABLE IF NOT EXISTS `counters` (`name` TEXT NOT NULL, `value` INTEGER NOT NULL, PRIMARY KEY(`name`))")
        db.execSQL(
            "INSERT INTO counters (name, value) SELECT '$NEXT_FOLDER_COLOR', COUNT(*) % $FOLDER_COLOR_COUNT FROM folders"
        )
    }
}

@Database(entities = [FolderEntity::class, BookmarkEntity::class, CounterEntity::class], version = 2, exportSchema = true)
abstract class UserDatabase : RoomDatabase() {
    abstract fun dao(): UserDao

    companion object {
        fun open(context: Context): UserDatabase =
            Room.databaseBuilder(context, UserDatabase::class.java, "user.db")
                .addMigrations(MIGRATION_1_2)
                .build()
    }
}
