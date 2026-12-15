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
 * The user's own data (bookmarks and the Track page's trackers), in its own database file,
 * user.db. Never in the bundled gurbani database: that file is replaced
 * whenever the gurbani data updates (see DatabaseInstaller), which would wipe
 * anything stored in it. Shabads and lines are referenced by their stable
 * Shabad OS IDs, so bookmarks survive data updates.
 *
 * Every schema change needs a Room migration (never
 * fallbackToDestructiveMigration: that would delete people's bookmarks).
 * Version 2 added folder colors ([MIGRATION_1_2]); version 3 the Track
 * page's tables ([MIGRATION_2_3]); version 4 a money tracker's tables,
 * which version 5 took out again ([MIGRATION_4_5]; from 3, [MIGRATION_3_5]).
 */

/** How many folder colors there are: violet, indigo, blue, green, yellow, orange, red. */
const val FOLDER_COLOR_COUNT = 7

/**
 * A bookmark folder. Folders are flat: no folders inside folders. [color] is
 * its place in the rainbow (0 = violet ... 6 = red), picked by the person
 * when it's made and changeable later. (Before 0.1.40 it was given
 * automatically, in creation order; those folders keep their colors.)
 */
@Entity(tableName = "folders")
data class FolderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(defaultValue = "0") val color: Int = 0,
)

/**
 * Small counters, by name. `next_folder_color` is the color offered for the
 * next new folder: the one after the last folder made (wrapping after red),
 * as daily paaths do. Any color can be picked instead.
 */
@Entity(tableName = "counters")
data class CounterEntity(
    @PrimaryKey val name: String,
    val value: Int,
)

const val NEXT_FOLDER_COLOR = "next_folder_color"

/** The color offered for the next daily paath: the one after the last one added. */
const val NEXT_DAILY_COLOR = "next_daily_color"

/**
 * A paath on the Track page's daily list, titled by the person, in a color
 * of their choice (0-6, the folders' rainbow).
 */
@Entity(tableName = "daily_paaths")
data class DailyPaathEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val color: Int,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)

/**
 * A tick: [paathId] was done on [day] (days since 1970-01-01 in the phone's
 * time zone; a day starts at midnight). No row means not done. Only the last
 * 7 days are kept (TrackRepository.pruneTicks).
 */
@Entity(
    tableName = "daily_ticks",
    primaryKeys = ["paath_id", "day"],
    foreignKeys = [
        ForeignKey(
            entity = DailyPaathEntity::class,
            parentColumns = ["id"],
            childColumns = ["paath_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class DailyTickEntity(
    @ColumnInfo(name = "paath_id") val paathId: Long,
    val day: Long,
)

/**
 * A sehaj paath: where to start next time, as an Ang of Sri Guru Granth
 * Sahib and one of its lines (a stable Shabad OS line ID). Set by hand only;
 * the readers never change it (no one reads sehaj paath on the phone).
 */
@Entity(tableName = "sehaj_paaths")
data class SehajPaathEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val ang: Int,
    @ColumnInfo(name = "line_id") val lineId: String?,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)

/** A count of paaths, e.g. extra Japji Sahibs. Never below 0. */
@Entity(tableName = "paath_counters")
data class PaathCounterEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val count: Int,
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

    /** Makes a folder in [color]; the next one is offered the color after it. */
    @Transaction
    suspend fun createFolder(name: String, color: Int, createdAt: Long): Long {
        val id = insertFolder(FolderEntity(name = name, createdAt = createdAt, color = color))
        setCounter(CounterEntity(NEXT_FOLDER_COLOR, (color + 1) % FOLDER_COLOR_COUNT))
        return id
    }

    /**
     * Adds a folder someone shared, with those of its shabads that aren't
     * bookmarked yet; if there are none, no folder is made. Returns how many were added.
     */
    @Transaction
    suspend fun addFolder(shared: RestoredFolder): Int {
        val saved = allBookmarks().mapTo(mutableSetOf()) { it.shabadId }
        val new = shared.bookmarks.filter { it.shabadId !in saved }
        if (new.isEmpty()) return 0
        val id = createFolder(shared.folder.name, shared.folder.color, shared.folder.createdAt)
        new.forEach { upsertBookmark(it.copy(folderId = id)) }
        return new.size
    }

    @Query("UPDATE folders SET name = :name, color = :color WHERE id = :id")
    suspend fun editFolder(id: Long, name: String, color: Int)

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

    // Track page: daily paaths and their ticks.

    @Query("SELECT * FROM daily_paaths ORDER BY created_at, id")
    fun dailyPaaths(): Flow<List<DailyPaathEntity>>

    @Query("SELECT * FROM daily_ticks WHERE day >= :fromDay")
    fun ticksSince(fromDay: Long): Flow<List<DailyTickEntity>>

    @Insert
    suspend fun insertDailyPaath(paath: DailyPaathEntity): Long

    /** Adds a daily paath; the next one is offered the color after this one's. */
    @Transaction
    suspend fun createDailyPaath(title: String, color: Int, createdAt: Long): Long {
        val id = insertDailyPaath(DailyPaathEntity(title = title, color = color, createdAt = createdAt))
        setCounter(CounterEntity(NEXT_DAILY_COLOR, (color + 1) % FOLDER_COLOR_COUNT))
        return id
    }

    @Query("UPDATE daily_paaths SET title = :title, color = :color WHERE id = :id")
    suspend fun updateDailyPaath(id: Long, title: String, color: Int)

    @Query("DELETE FROM daily_ticks WHERE paath_id = :id")
    suspend fun deleteTicksOf(id: Long)

    @Query("DELETE FROM daily_paaths WHERE id = :id")
    suspend fun deleteDailyPaathOnly(id: Long)

    /** A daily paath and its ticks, together. */
    @Transaction
    suspend fun deleteDailyPaath(id: Long) {
        deleteTicksOf(id)
        deleteDailyPaathOnly(id)
    }

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTick(tick: DailyTickEntity)

    @Query("DELETE FROM daily_ticks WHERE paath_id = :paathId AND day = :day")
    suspend fun deleteTick(paathId: Long, day: Long)

    @Query("DELETE FROM daily_ticks WHERE day < :day")
    suspend fun deleteTicksBefore(day: Long)

    // Track page: sehaj paaths.

    @Query("SELECT * FROM sehaj_paaths ORDER BY created_at, id")
    fun sehajPaaths(): Flow<List<SehajPaathEntity>>

    @Insert
    suspend fun insertSehajPaath(paath: SehajPaathEntity): Long

    @Query("UPDATE sehaj_paaths SET title = :title, ang = :ang, line_id = :lineId WHERE id = :id")
    suspend fun updateSehajPaath(id: Long, title: String, ang: Int, lineId: String?)

    @Query("DELETE FROM sehaj_paaths WHERE id = :id")
    suspend fun deleteSehajPaath(id: Long)

    // Track page: counters.

    @Query("SELECT * FROM paath_counters ORDER BY created_at, id")
    fun paathCounters(): Flow<List<PaathCounterEntity>>

    @Insert
    suspend fun insertPaathCounter(counter: PaathCounterEntity): Long

    @Query("UPDATE paath_counters SET title = :title WHERE id = :id")
    suspend fun renamePaathCounter(id: Long, title: String)

    /** Adds [delta] (+1 or -1), never going below 0. */
    @Query("UPDATE paath_counters SET count = MAX(0, count + :delta) WHERE id = :id")
    suspend fun changePaathCount(id: Long, delta: Int)

    @Query("DELETE FROM paath_counters WHERE id = :id")
    suspend fun deletePaathCounter(id: Long)

    // Backup: everything at once for export, and a full replace for import.

    @Query("SELECT * FROM folders ORDER BY created_at, id")
    suspend fun allFolders(): List<FolderEntity>

    @Query("SELECT * FROM bookmarks ORDER BY created_at, shabad_id")
    suspend fun allBookmarks(): List<BookmarkEntity>

    @Query("SELECT * FROM daily_paaths ORDER BY created_at, id")
    suspend fun allDailyPaaths(): List<DailyPaathEntity>

    @Query("SELECT * FROM daily_ticks ORDER BY paath_id, day")
    suspend fun allTicks(): List<DailyTickEntity>

    @Query("SELECT * FROM sehaj_paaths ORDER BY created_at, id")
    suspend fun allSehajPaaths(): List<SehajPaathEntity>

    @Query("SELECT * FROM paath_counters ORDER BY created_at, id")
    suspend fun allPaathCounters(): List<PaathCounterEntity>

    @Query("DELETE FROM bookmarks")
    suspend fun deleteAllBookmarks()

    @Query("DELETE FROM folders")
    suspend fun deleteAllFolders()

    @Query("DELETE FROM daily_ticks")
    suspend fun deleteAllTicks()

    @Query("DELETE FROM daily_paaths")
    suspend fun deleteAllDailyPaaths()

    @Query("DELETE FROM sehaj_paaths")
    suspend fun deleteAllSehajPaaths()

    @Query("DELETE FROM paath_counters")
    suspend fun deleteAllPaathCounters()

    /**
     * Replaces the bookmarks and/or the trackers with a backup's, in one
     * transaction: all of it lands, or none of it. A null section is left as
     * it is. Folders and paaths get new IDs; their bookmarks and ticks follow.
     */
    @Transaction
    suspend fun restore(bookmarks: RestoredBookmarks?, tracker: RestoredTracker?) {
        if (bookmarks != null) {
            deleteAllBookmarks()
            deleteAllFolders()
            for (folder in bookmarks.folders) {
                val id = insertFolder(folder.folder.copy(id = 0))
                folder.bookmarks.forEach { upsertBookmark(it.copy(folderId = id)) }
            }
            setCounter(CounterEntity(NEXT_FOLDER_COLOR, bookmarks.nextFolderColor))
        }
        if (tracker != null) {
            deleteAllTicks()
            deleteAllDailyPaaths()
            deleteAllSehajPaaths()
            deleteAllPaathCounters()
            for (daily in tracker.daily) {
                val id = insertDailyPaath(daily.paath.copy(id = 0))
                daily.days.forEach { insertTick(DailyTickEntity(id, it)) }
            }
            tracker.sehaj.forEach { insertSehajPaath(it.copy(id = 0)) }
            tracker.counters.forEach { insertPaathCounter(it.copy(id = 0)) }
            setCounter(CounterEntity(NEXT_DAILY_COLOR, tracker.nextDailyColor))
        }
    }
}

/** A folder and its bookmarks, from a backup or a shared folder (the folder ID in the bookmarks is filled in on import). */
data class RestoredFolder(val folder: FolderEntity, val bookmarks: List<BookmarkEntity>)

data class RestoredBookmarks(val folders: List<RestoredFolder>, val nextFolderColor: Int)

/** A daily paath and the days it was done. */
data class RestoredDaily(val paath: DailyPaathEntity, val days: List<Long>)

data class RestoredTracker(
    val daily: List<RestoredDaily>,
    val sehaj: List<SehajPaathEntity>,
    val counters: List<PaathCounterEntity>,
    val nextDailyColor: Int,
)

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

/**
 * 2 -> 3: the Track page's tables (daily paaths and their ticks, sehaj
 * paaths, counters). New and empty: nothing existing changes.
 */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `daily_paaths` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`title` TEXT NOT NULL, `color` INTEGER NOT NULL, `created_at` INTEGER NOT NULL)"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `daily_ticks` (`paath_id` INTEGER NOT NULL, `day` INTEGER NOT NULL, " +
                "PRIMARY KEY(`paath_id`, `day`), FOREIGN KEY(`paath_id`) REFERENCES `daily_paaths`(`id`) " +
                "ON UPDATE NO ACTION ON DELETE CASCADE )"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `sehaj_paaths` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`title` TEXT NOT NULL, `ang` INTEGER NOT NULL, `line_id` TEXT, `created_at` INTEGER NOT NULL)"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `paath_counters` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`title` TEXT NOT NULL, `count` INTEGER NOT NULL, `created_at` INTEGER NOT NULL)"
        )
    }
}

/**
 * 3 -> 5: nothing to do. Version 4 only added the money tracker's tables,
 * which version 5 took out again, so a database on version 3 skips it.
 */
val MIGRATION_3_5 = object : Migration(3, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {}
}

/**
 * 4 -> 5: the money tracker taken out of the app (0.1.41: it didn't fit a
 * bani app). Its two tables and any entries in them are dropped; the app
 * was only in pre-release, with no users relying on it.
 */
val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("DROP TABLE IF EXISTS `daswand_entries`")
        db.execSQL("DROP TABLE IF EXISTS `daswand`")
    }
}

@Database(
    entities = [
        FolderEntity::class, BookmarkEntity::class, CounterEntity::class,
        DailyPaathEntity::class, DailyTickEntity::class, SehajPaathEntity::class, PaathCounterEntity::class,
    ],
    version = 5,
    exportSchema = true,
)
abstract class UserDatabase : RoomDatabase() {
    abstract fun dao(): UserDao

    companion object {
        @Volatile private var instance: UserDatabase? = null

        /** The one shared instance (bookmarks and Track both use it). */
        fun open(context: Context): UserDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(context.applicationContext, UserDatabase::class.java, "user.db")
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_5, MIGRATION_4_5)
                    .build()
                    .also { instance = it }
            }
    }
}
