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
 * page's tables ([MIGRATION_2_3]); version 4 daswand ([MIGRATION_3_4]).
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

/**
 * Daswand's setup: one row (id 1) once it's set up. [currency] is an ISO
 * 4217 code (e.g. "INR"), chosen once and never changed.
 */
@Entity(tableName = "daswand")
data class DaswandEntity(
    @PrimaryKey val id: Int = 1,
    val currency: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)

/**
 * A daswand entry: money set aside (positive [amount]) or given (negative),
 * in the currency's smallest unit (paise, cents), so sums are exact. [day]
 * is the date it happened (days since 1970-01-01), chosen by the person.
 * [isStart] marks the starting amount, the first entry. The balance is
 * always the sum of the entries: there is no balance to set by hand.
 */
@Entity(tableName = "daswand_entries")
data class DaswandEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val amount: Long,
    val day: Long,
    val note: String?,
    @ColumnInfo(name = "is_start") val isStart: Boolean,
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

    // Daswand.

    @Query("SELECT * FROM daswand WHERE id = 1")
    fun daswand(): Flow<DaswandEntity?>

    /** Newest first: by date, then the order they were entered. */
    @Query("SELECT * FROM daswand_entries ORDER BY day DESC, id DESC")
    fun daswandEntries(): Flow<List<DaswandEntryEntity>>

    /** -1 if daswand is already set up. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertDaswand(daswand: DaswandEntity): Long

    @Insert
    suspend fun insertDaswandEntry(entry: DaswandEntryEntity): Long

    /** Sets up daswand with its currency and starting amount (once; again does nothing). */
    @Transaction
    suspend fun setUpDaswand(currency: String, startAmount: Long, day: Long, now: Long) {
        if (insertDaswand(DaswandEntity(currency = currency, createdAt = now)) == -1L) return
        insertDaswandEntry(DaswandEntryEntity(amount = startAmount, day = day, note = null, isStart = true, createdAt = now))
    }

    @Query("UPDATE daswand_entries SET amount = :amount, day = :day, note = :note WHERE id = :id")
    suspend fun updateDaswandEntry(id: Long, amount: Long, day: Long, note: String?)

    @Query("DELETE FROM daswand_entries WHERE id = :id")
    suspend fun deleteDaswandEntry(id: Long)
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

/** 3 -> 4: daswand (its setup and its entries). New and empty. */
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `daswand` (`id` INTEGER NOT NULL, `currency` TEXT NOT NULL, " +
                "`created_at` INTEGER NOT NULL, PRIMARY KEY(`id`))"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `daswand_entries` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`amount` INTEGER NOT NULL, `day` INTEGER NOT NULL, `note` TEXT, `is_start` INTEGER NOT NULL, " +
                "`created_at` INTEGER NOT NULL)"
        )
    }
}

@Database(
    entities = [
        FolderEntity::class, BookmarkEntity::class, CounterEntity::class,
        DailyPaathEntity::class, DailyTickEntity::class, SehajPaathEntity::class, PaathCounterEntity::class,
        DaswandEntity::class, DaswandEntryEntity::class,
    ],
    version = 4,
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
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                    .also { instance = it }
            }
    }
}
