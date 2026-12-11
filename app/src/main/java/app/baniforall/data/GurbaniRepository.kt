package app.baniforall.data

import android.content.Context
import app.baniforall.data.db.BaniEntity
import app.baniforall.data.db.DatabaseInstaller
import app.baniforall.data.db.GurbaniDatabase
import app.baniforall.data.db.LineEntity
import app.baniforall.data.db.SearchHit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * The single entry point screens use to read gurbani. It hides where the data
 * comes from (Room, the asset copy) behind plain suspend functions.
 */
class GurbaniRepository(private val context: Context) {
    private val mutex = Mutex()
    private var database: GurbaniDatabase? = null

    // Opened on first use, on a background thread, because the first launch
    // copies the database out of the APK.
    private suspend fun dao() = mutex.withLock {
        database ?: withContext(Dispatchers.IO) { DatabaseInstaller.open(context) }
            .also { database = it }
    }.dao()

    suspend fun banis(): List<BaniEntity> = dao().banis().filter { it.id !in HIDDEN_BANIS }.map { it.display() }

    suspend fun bani(id: String): BaniEntity? = dao().bani(id)?.display()

    private companion object {
        // We follow the SGPC (Sikh Rehat Maryada) versions where banis differ by
        // tradition, and hide Damdami Taksal's: RHRT (Rehras Sahib) and CPDT
        // (Chaupai Sahib), both with a longer Chaupai. For Chaupai, Nitnem uses
        // BNCP (Benti Chaupai Sahib).
        val HIDDEN_BANIS = setOf("RHRT", "CPDT")

        // Display names that differ from Shabad OS's:
        // - RHRS: Shabad OS marks versions with suffixes like "(S.)" for SGPC.
        //   With only one version shown, a plain name reads better.
        // - JAPJ: Shabad OS writes "Jap Ji Sahib"; "Japji Sahib" is the common spelling.
        // - TPSS: the "(Sravag Sudh)" suffix tells it apart from the other Tav Prasad
        //   Savaiye ("Deenan Ki"), which the app doesn't list.
        fun BaniEntity.display(): BaniEntity = when (id) {
            "RHRS" -> copy(nameLatn = "Rehras Sahib", nameGuru = "ਰਹਰਾਸਿ ਸਾਹਿਬ")
            "JAPJ" -> copy(nameLatn = "Japji Sahib")
            "TPSS" -> copy(nameLatn = "Tav Prasad Savaiye", nameGuru = "ਤ੍ਵ ਪ੍ਰਸਾਦਿ ਸਵਯੇ")
            else -> this
        }
    }

    suspend fun baniLines(baniId: String): List<LineEntity> = dao().baniLines(baniId)

    suspend fun shabadLines(shabadId: String): List<LineEntity> = dao().shabadLines(shabadId)

    suspend fun shabadSourceName(shabadId: String): String? = dao().shabadSourceName(shabadId)

    /**
     * The given lines as search results, in the given order. Lines missing from
     * the data (e.g. retired by a later Shabad OS update) are skipped.
     */
    suspend fun linesAsHits(lineIds: List<String>): List<SearchHit> {
        if (lineIds.isEmpty()) return emptyList()
        val byId = dao().hitsByLineIds(lineIds).associateBy { it.id }
        return lineIds.mapNotNull { byId[it] }
    }

    suspend fun dataVersion(): String? = dao().dataInfo("shabados_commit")

    /**
     * First-letter search. Gurmukhi input is matched directly; English input is
     * mapped to the Gurmukhi letters each English letter can stand for (see
     * FirstLetters.latinToGlob). Both search the same Gurmukhi first letters.
     */
    suspend fun search(query: String, limit: Int = 100): List<SearchHit> {
        val gurmukhi = FirstLetters.normalizeGurmukhi(query)
        if (gurmukhi.isNotEmpty()) return dao().searchGurmukhi(gurmukhi, limit)
        val pattern = FirstLetters.latinToGlob(query) ?: return emptyList()
        return dao().searchLatin(pattern, limit)
    }
}
