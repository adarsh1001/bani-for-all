package app.baniforall.data

import android.content.Context
import app.baniforall.data.user.DailyPaathEntity
import app.baniforall.data.user.DaswandEntity
import app.baniforall.data.user.DaswandEntryEntity
import app.baniforall.data.user.DailyTickEntity
import app.baniforall.data.user.FOLDER_COLOR_COUNT
import app.baniforall.data.user.NEXT_DAILY_COLOR
import app.baniforall.data.user.PaathCounterEntity
import app.baniforall.data.user.SehajPaathEntity
import app.baniforall.data.user.UserDatabase
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/**
 * The Track page (owner's spec, mockups "Track page: daily grid, wheels,
 * counters" on the keypad canvas). Everything is set by hand, nothing is
 * automatic, and nothing is dated or logged except the last 7 days of ticks:
 * - daily paaths: the person's own titles and colors, ticked per day, for
 *   today and the 6 days before;
 * - sehaj paaths: the Ang and line to start from next time;
 * - counters: + and -.
 *
 * Stored in user.db (see UserDatabase), like bookmarks.
 */
class TrackRepository(context: Context) {
    private val dao by lazy { UserDatabase.open(context).dao() }

    val dailyPaaths: Flow<List<DailyPaathEntity>> get() = dao.dailyPaaths()
    val sehajPaaths: Flow<List<SehajPaathEntity>> get() = dao.sehajPaaths()
    val counters: Flow<List<PaathCounterEntity>> get() = dao.paathCounters()

    /** Ticks from [fromDay] on (days as [today] counts them). */
    fun ticksSince(fromDay: Long): Flow<List<DailyTickEntity>> = dao.ticksSince(fromDay)

    /** The color offered for a new daily paath (0-6). */
    suspend fun nextDailyColor(): Int = (dao.counter(NEXT_DAILY_COLOR) ?: 0) % FOLDER_COLOR_COUNT

    suspend fun addDailyPaath(title: String, color: Int) =
        dao.createDailyPaath(cleanTitle(title), color.mod(FOLDER_COLOR_COUNT), System.currentTimeMillis())

    suspend fun editDailyPaath(id: Long, title: String, color: Int) =
        dao.updateDailyPaath(id, cleanTitle(title), color.mod(FOLDER_COLOR_COUNT))

    suspend fun deleteDailyPaath(id: Long) = dao.deleteDailyPaath(id)

    suspend fun setTick(paathId: Long, day: Long, done: Boolean) {
        if (done) dao.insertTick(DailyTickEntity(paathId, day)) else dao.deleteTick(paathId, day)
    }

    /** Forgets ticks older than the 7 days shown (today and the 6 before). */
    suspend fun pruneTicks(today: Long) = dao.deleteTicksBefore(today - (DAYS_KEPT - 1))

    suspend fun addSehajPaath(title: String, ang: Int, lineId: String?) =
        dao.insertSehajPaath(SehajPaathEntity(title = cleanTitle(title), ang = ang, lineId = lineId, createdAt = System.currentTimeMillis()))

    suspend fun updateSehajPaath(id: Long, title: String, ang: Int, lineId: String?) =
        dao.updateSehajPaath(id, cleanTitle(title), ang, lineId)

    suspend fun deleteSehajPaath(id: Long) = dao.deleteSehajPaath(id)

    suspend fun addCounter(title: String) =
        dao.insertPaathCounter(PaathCounterEntity(title = cleanTitle(title), count = 0, createdAt = System.currentTimeMillis()))

    suspend fun renameCounter(id: Long, title: String) = dao.renamePaathCounter(id, cleanTitle(title))

    suspend fun changeCount(id: Long, delta: Int) = dao.changePaathCount(id, delta)

    suspend fun deleteCounter(id: Long) = dao.deletePaathCounter(id)

    // Daswand: its own page. The balance is the sum of the entries, never set by hand.

    /** Null until daswand is set up. */
    val daswand: Flow<DaswandEntity?> get() = dao.daswand()

    /** Newest first. */
    val daswandEntries: Flow<List<DaswandEntryEntity>> get() = dao.daswandEntries()

    /** [startAmount] in the currency's smallest unit; it becomes the first entry, dated [day]. */
    suspend fun setUpDaswand(currency: String, startAmount: Long, day: Long) =
        dao.setUpDaswand(currency, startAmount, day, System.currentTimeMillis())

    /** [amount]: positive when set aside, negative when given. */
    suspend fun addDaswandEntry(amount: Long, day: Long, note: String?) =
        dao.insertDaswandEntry(DaswandEntryEntity(amount = amount, day = day, note = cleanNote(note), isStart = false, createdAt = System.currentTimeMillis()))

    suspend fun updateDaswandEntry(id: Long, amount: Long, day: Long, note: String?) =
        dao.updateDaswandEntry(id, amount, day, cleanNote(note))

    suspend fun deleteDaswandEntry(id: Long) = dao.deleteDaswandEntry(id)

    companion object {
        /** Days of ticks kept and shown: today and the 6 before. */
        const val DAYS_KEPT = 7

        /** Sehaj paath is of Sri Guru Granth Sahib. */
        const val SEHAJ_SOURCE = "SGGS"

        /** Sri Guru Granth Sahib's Angs: 1 to 1430. */
        const val SGGS_ANGS = 1430

        /** Today, as days since 1970-01-01 in the phone's time zone: a new day starts at midnight. */
        fun today(): Long = LocalDate.now().toEpochDay()

        fun cleanTitle(title: String): String = BookmarksRepository.cleanName(title)

        const val MAX_NOTE_LENGTH = 60

        /** One line, single spaces; null when empty. */
        fun cleanNote(note: String?): String? =
            note?.replace(Regex("\\s+"), " ")?.trim()?.take(MAX_NOTE_LENGTH)?.ifEmpty { null }
    }
}
