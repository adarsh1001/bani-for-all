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
import kotlinx.coroutines.flow.Flow

/*
 * The user's own data (bookmarks for now), in its own database file,
 * user.db. Never in the bundled gurbani database: that file is replaced
 * whenever the gurbani data updates (see DatabaseInstaller), which would wipe
 * anything stored in it. Shabads and lines are referenced by their stable
 * Shabad OS IDs, so bookmarks survive data updates.
 *
 * Version 1. A future schema change needs a Room migration (never
 * fallbackToDestructiveMigration: that would delete people's bookmarks).
 */

/** A bookmark folder. Folders are flat: no folders inside folders. */
@Entity(tableName = "folders")
data class FolderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)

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
data class FolderSummary(val id: Long, val name: String, val count: Int)

/** A bookmark with its folder's name (for the home page's cards). */
data class BookmarkInFolder(
    val shabadId: String,
    val lineId: String,
    val folderId: Long,
    val folderName: String,
)

@Dao
interface UserDao {
    /** Folders in the order they were made, with their counts. */
    @Query(
        """
        SELECT f.id AS id, f.name AS name, COUNT(b.shabad_id) AS count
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
        SELECT b.shabad_id AS shabadId, b.line_id AS lineId, b.folder_id AS folderId, f.name AS folderName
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

@Database(entities = [FolderEntity::class, BookmarkEntity::class], version = 1, exportSchema = true)
abstract class UserDatabase : RoomDatabase() {
    abstract fun dao(): UserDao

    companion object {
        fun open(context: Context): UserDatabase =
            Room.databaseBuilder(context, UserDatabase::class.java, "user.db").build()
    }
}
