package app.baniforall.data

import android.content.Context
import app.baniforall.data.db.AngHit
import app.baniforall.data.db.BaniEntity
import app.baniforall.data.db.DatabaseInstaller
import app.baniforall.data.db.GurbaniDatabase
import app.baniforall.data.db.LineEntity
import app.baniforall.data.db.SearchHit
import app.baniforall.data.db.SourceEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * The single entry point screens use to read gurbani. It hides where the data
 * comes from (Room, the asset copy) behind plain suspend functions.
 */
class GurbaniRepository(
    private val context: Context,
    // How the database is opened: the installed copy of the bundled data.
    // Tests open the same data their own way.
    private val openDatabase: () -> GurbaniDatabase = { DatabaseInstaller.open(context) },
) {
    private val mutex = Mutex()
    private var database: GurbaniDatabase? = null

    // Opened on first use, on a background thread, because the first launch
    // copies the database out of the APK.
    private suspend fun dao() = mutex.withLock {
        database ?: withContext(Dispatchers.IO) { openDatabase() }
            .also { database = it }
    }.dao()

    /** Every bani in the data, in Shabad OS's order, with our display names. */
    suspend fun banis(): List<BaniEntity> = dao().banis().map { it.display() }

    suspend fun bani(id: String): BaniEntity? = dao().bani(id)?.display()

    companion object {
        // Nitnem, in reading order. It follows the SGPC (Sikh Rehat Maryada)
        // versions where banis differ by tradition: RHRS for Rehras Sahib, and
        // BNCP (Benti Chaupai Sahib) for Chaupai. Damdami Taksal's versions,
        // RHRT and CPDT (both with a longer Chaupai), are under More banis
        // with Shabad OS's own names, "(T.)" included (our choice).
        val NITNEM = listOf("JAPJ", "JAAP", "TPSS", "BNCP", "ANND", "RHRS", "SHLA", "ARDS")

        /**
         * The morning Nitnem banis, read in one sitting: each ends with a
         * Next button to the following one. Anand Sahib, the last, has none.
         */
        val MORNING_NITNEM = listOf("JAPJ", "JAAP", "TPSS", "BNCP", "ANND")

        /** The bani that follows [id] in the morning Nitnem, if any. */
        fun nextInMorningNitnem(id: String): String? =
            MORNING_NITNEM.zipWithNext().firstOrNull { it.first == id }?.second

        // More banis start with these, in this order (our choice); the
        // rest follow in Shabad OS's order.
        val OTHER_BANIS_FIRST = listOf("ASKV", "SHZR", "TPDK", "ARTI", "SKMI", "SLK9")

        // Sources that can be opened by Ang: Sri Guru Granth Sahib and Sri Dasam
        // Granth. (Ganj Nama also has page numbers, 1-10, but nobody looks it up
        // by page, so it's left out.)
        private val ANG_SOURCES = listOf("SGGS", "SDGR")

        // Display names that differ from Shabad OS's:
        // - RHRS: Shabad OS marks versions with suffixes like "(S.)" for SGPC.
        //   With only one version shown, a plain name reads better.
        // - JAPJ: Shabad OS writes "Jap Ji Sahib"; "Japji Sahib" is the common spelling.
        // - TPSS: the "(Sravag Sudh)" suffix tells it apart from the other Tav Prasad
        //   Savaiye; Nitnem's is this one, and "Tav Prasad Savaiye (Deenan Ki)"
        //   keeps its suffix under More banis.
        // - BNCP: "Chaupai Sahib", as gutkas and other apps call it.
        //   Taksal's CPDT keeps Shabad OS's "Chaupai Sahib (T.)", so they differ.
        private fun BaniEntity.display(): BaniEntity = when (id) {
            "RHRS" -> copy(nameLatn = "Rehras Sahib", nameGuru = "ਰਹਰਾਸਿ ਸਾਹਿਬ")
            "JAPJ" -> copy(nameLatn = "Japji Sahib")
            "TPSS" -> copy(nameLatn = "Tav Prasad Savaiye", nameGuru = "ਤ੍ਵ ਪ੍ਰਸਾਦਿ ਸਵਯੇ")
            "BNCP" -> copy(nameLatn = "Chaupai Sahib", nameGuru = "ਚੌਪਈ ਸਾਹਿਬ")
            else -> this
        }

        // Short source names for the search filter pills, by Shabad OS source ID.
        // The full names (e.g. "Divan-i-Goya, Bhai Nand Lal") are too long for a
        // pill. Sources not listed here show their full name.
        private val SHORT_SOURCE_NAMES = mapOf(
            "SGGS" to "Guru Granth Sahib",
            "SDGR" to "Dasam Granth",
            "VBGJ" to "Vaaran Bhai Gurdas",
            "KSBG" to "Kabitt Savaiye",
            "GZNL" to "Divan-i-Goya",
            "ZNNL" to "Zindagi Nama",
            "JBNL" to "Jot Bigas",
            "GJNL" to "Ganj Nama",
            "SRBL" to "Sarabloh Granth",
            "ARDS" to "Ardaas",
        )
    }

    /** Nitnem's banis in reading order ([NITNEM]). */
    suspend fun nitnemBanis(): List<BaniEntity> {
        val byId = banis().associateBy { it.id }
        return NITNEM.mapNotNull { byId[it] }.also { nitnemCache = it }
    }

    @Volatile private var nitnemCache: List<BaniEntity>? = null

    /** [nitnemBanis] if already read (home reads it), without waiting; null otherwise. */
    fun cachedNitnemBanis(): List<BaniEntity>? = nitnemCache

    /** Every bani not in Nitnem: [OTHER_BANIS_FIRST], then the rest in Shabad OS's order. */
    suspend fun otherBanis(): List<BaniEntity> {
        val others = banis().filter { it.id !in NITNEM }
        val first = OTHER_BANIS_FIRST.mapNotNull { id -> others.firstOrNull { it.id == id } }
        return (first + others.filter { it.id !in OTHER_BANIS_FIRST }).also { otherBanisCache = it }
    }

    // The home page reads More banis (for its count) before anyone opens the
    // page, so the page can show the list on its very first frame instead of
    // popping it in mid-slide. The bundled data never changes while running.
    @Volatile private var otherBanisCache: List<BaniEntity>? = null

    /** [otherBanis] if already read, without waiting; null otherwise. */
    fun cachedOtherBanis(): List<BaniEntity>? = otherBanisCache

    /** Sources (scriptures) in scripture order, with short names for the search filter. */
    suspend fun searchSources(): List<SourceEntity> =
        dao().sources().map { src -> SHORT_SOURCE_NAMES[src.id]?.let { src.copy(nameLatn = it) } ?: src }

    suspend fun baniLines(baniId: String): List<LineEntity> = dao().baniLines(baniId)

    suspend fun shabadLines(shabadId: String): List<LineEntity> = dao().shabadLines(shabadId)

    suspend fun shabadSourceName(shabadId: String): String? = dao().shabadSourceName(shabadId)

    /**
     * The given lines as search results (full source names included, as in
     * search), in the given order. Lines missing from
     * the data (e.g. retired by a later Shabad OS update) are skipped.
     */
    suspend fun linesAsHits(lineIds: List<String>): List<SearchHit> {
        if (lineIds.isEmpty()) return emptyList()
        val byId = dao().hitsByLineIds(lineIds).associateBy { it.id }
        return lineIds.mapNotNull { byId[it] }
    }

    /** Ang [ang] of Sri Guru Granth Sahib and of Sri Dasam Granth, where they have one. */
    suspend fun angHits(ang: Int): List<AngHit> = dao().angHits(ang, ANG_SOURCES)

    suspend fun angLines(sourceId: String, ang: Int): List<LineEntity> = dao().angLines(sourceId, ang)

    suspend fun lastAng(sourceId: String): Int? = dao().lastAng(sourceId)

    suspend fun sourceName(sourceId: String): String? = dao().sourceName(sourceId)

    /** The sources a bani's lines come from (for which translations cover it). */
    suspend fun baniSourceIds(baniId: String): Set<String> = dao().baniSourceIds(baniId).toSet()

    suspend fun shabadSourceId(shabadId: String): String? = dao().shabadSourceId(shabadId)

    /** The shabad before [shabadId] in Shabad OS's order, null for the very first. */
    suspend fun previousShabad(shabadId: String): String? = dao().shabadAt(shabadId, -1)

    /** The shabad after [shabadId] in Shabad OS's order, null for the very last. */
    suspend fun nextShabad(shabadId: String): String? = dao().shabadAt(shabadId, 1)

    /** Every source's full name by ID, e.g. "SDGR" to "Sri Dasam Granth". */
    suspend fun sourceNames(): Map<String, String> = dao().sources().associate { it.id to it.nameLatn }

    /**
     * First-letter search. Gurmukhi input is matched directly; English input is
     * mapped to the Gurmukhi letters each English letter can stand for (see
     * FirstLetters.latinToGlob). Both search the same Gurmukhi first letters.
     * [sourceId] limits results to one source (scripture); null searches all.
     */
    suspend fun search(query: String, sourceId: String? = null, limit: Int = 100): List<SearchHit> {
        val gurmukhi = FirstLetters.normalizeGurmukhi(query)
        if (gurmukhi.isNotEmpty()) return dao().searchGurmukhi(gurmukhi, sourceId, limit)
        val pattern = FirstLetters.latinToGlob(query) ?: return emptyList()
        return dao().searchLatin(pattern, sourceId, limit)
    }
}
