package app.baniforall.data

import android.database.sqlite.SQLiteDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import java.security.MessageDigest
import java.util.Locale

/*
 * Teekas and translations, as add-on files (our spec, Dec 2026). The app
 * never goes online, so each comes as one SQLite file from our releases at
 * github.com/adarsh1001/bani-for-all-translations: the person downloads it in
 * the browser and imports it in Settings > Translations (or opens it with the
 * app from their downloads).
 *
 * We accept only the exact files we released: each is known here by its
 * SHA-256, and anything else is refused, so a changed file can never show
 * text as if it came from us. A new release of a file means a new hash here,
 * in an app update.
 *
 * Imported files live in noBackupFilesDir/translations: kept out of Android's
 * phone backup (25 MB limit per app, and they can be downloaded again).
 */

/** One translation we publish. [bytes] and [sha256] identify our released file. */
data class Translation(
    /** Shabad OS's ID for the source, also the file's name on the phone. */
    val id: String,
    val nameEn: String,
    val namePa: String,
    /** The script it's written in, for the page's sections: "Gurmukhi", later "English" etc. */
    val script: String,
    /** The sources (scriptures) it covers, by Shabad OS ID, e.g. "SGGS". */
    val sources: Set<String>,
    /** A few sentences about it, for the Translations page. */
    val about: String,
    val downloadUrl: String,
    val bytes: Long,
    val sha256: String,
)

/** An import that can't go ahead; [message] is for the person. */
class TranslationException(message: String) : Exception(message)

class TranslationsRepository(
    private val dir: File,
    val catalog: List<Translation> = CATALOG,
) {
    private val _installed = MutableStateFlow(scan())

    /** The translations on this phone, by ID, with their file sizes. */
    val installed: StateFlow<Map<String, Long>> = _installed.asStateFlow()

    /** Where [translation] is kept once imported. */
    fun file(translation: Translation) = File(dir, "${translation.id}.sqlite")

    /**
     * Copies the file in [input] in if it's one of ours, byte for byte, and
     * returns which one; throws [TranslationException] otherwise, keeping
     * nothing. Importing one that's already here replaces it (same bytes).
     */
    suspend fun import(input: InputStream): Translation = withContext(Dispatchers.IO) {
        dir.mkdirs()
        val temp = File(dir, "importing.tmp")
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            val limit = catalog.maxOf { it.bytes }
            var total = 0L
            temp.outputStream().use { out ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    total += n
                    // Bigger than any of ours: stop reading, it can't match.
                    if (total > limit) throw TranslationException(NOT_OURS)
                    digest.update(buffer, 0, n)
                    out.write(buffer, 0, n)
                }
            }
            val hash = digest.digest().joinToString("") { "%02x".format(it) }
            val match = catalog.firstOrNull { it.bytes == total && it.sha256 == hash }
                ?: throw TranslationException(NOT_OURS)
            val target = file(match)
            target.delete()
            if (!temp.renameTo(target)) throw TranslationException("Couldn’t save the file on this phone.")
            _installed.value = scan()
            match
        } finally {
            temp.delete()
        }
    }

    /**
     * [translation]'s text for each of [lineIds] that has one, by line ID.
     * Empty if it isn't on the phone. Opens the file read-only, with
     * Android's own SQLite, for each call (a few milliseconds), so a deleted
     * file is never held open.
     */
    suspend fun lookup(translation: Translation, lineIds: Collection<String>): Map<String, String> =
        withContext(Dispatchers.IO) {
            val path = file(translation)
            if (!path.isFile || lineIds.isEmpty()) return@withContext emptyMap()
            val found = HashMap<String, String>()
            SQLiteDatabase.openDatabase(path.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
                // In chunks: SQLite caps the number of ? in one query.
                for (chunk in lineIds.distinct().chunked(500)) {
                    val marks = chunk.joinToString(",") { "?" }
                    db.rawQuery("SELECT line_id, text FROM lines WHERE line_id IN ($marks)", chunk.toTypedArray()).use { c ->
                        while (c.moveToNext()) found[c.getString(0)] = c.getString(1)
                    }
                }
            }
            found
        }

    suspend fun delete(translation: Translation) = withContext(Dispatchers.IO) {
        file(translation).delete()
        _installed.value = scan()
    }

    /** Only verified files are ever renamed into place, so being there is enough. */
    private fun scan(): Map<String, Long> =
        catalog.mapNotNull { t -> file(t).takeIf { it.isFile }?.let { t.id to it.length() } }.toMap()

    companion object {
        const val NOT_OURS = "This isn’t a translation file from Bani For All, or it has been changed. " +
            "Download it from this page and try again."

        val FARIDKOT_TEEKA = Translation(
            id = "NKFT",
            nameEn = "Faridkot Wala Teeka",
            namePa = "ਫਰੀਦਕੋਟ ਵਾਲਾ ਟੀਕਾ",
            script = "Gurmukhi",
            sources = setOf("SGGS"),
            about = "The first complete teeka of Sri Guru Granth Sahib Ji, in the Nirmala tradition, by Giani " +
                "Badan Singh and the scholars of Faridkot (written 1877–1883). Digital edition by Bhai Baljinder " +
                "Singh (Rara Sahib), text from Shabad OS. Public domain.",
            downloadUrl = "https://github.com/adarsh1001/bani-for-all-translations/releases/download/v1/faridkot-teeka.sqlite",
            bytes = 15_605_760,
            sha256 = "e2bac23acffe9f2482d20fa9a811c27687a5f002cd13524b30f1f741a897067f",
        )

        /** Every translation the app knows, in the page's order. */
        val CATALOG = listOf(FARIDKOT_TEEKA)

        /** Whether [head], a file's first bytes, starts like a SQLite database (as our files do). */
        fun looksLikeSqlite(head: ByteArray): Boolean = head.size >= SQLITE_HEADER.size &&
            SQLITE_HEADER.indices.all { head[it] == SQLITE_HEADER[it] }

        private val SQLITE_HEADER = "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII)
    }
}

/**
 * What Reader settings > Translation can offer for what's being read, from
 * the scriptures it comes from (our spec, Dec 2026):
 * - [Choose]: translations on the phone cover it; [uncovered] lists the
 *   scriptures of a mixed bani that none of them covers (Rehras Sahib's Sri
 *   Dasam Granth lines, with the Faridkot Teeka).
 * - [Download]: none on the phone covers it, but one we publish does: point
 *   to Settings > Translations, never to a particular translation.
 * - [Unavailable]: nothing we publish covers it yet (Sri Dasam Granth today).
 */
sealed interface TranslationChoice {
    data class Choose(val options: List<Translation>, val uncovered: Set<String>) : TranslationChoice
    data object Download : TranslationChoice
    data class Unavailable(val sourceIds: Set<String>) : TranslationChoice

    /** The translation picked ([id]), if it's on offer here. */
    fun picked(id: String?): Translation? = (this as? Choose)?.options?.firstOrNull { it.id == id }
}

/** The [TranslationChoice] for text from [sourceIds], given the IDs [installed] and all we publish ([catalog]). */
fun translationChoice(sourceIds: Set<String>, installed: Set<String>, catalog: List<Translation>): TranslationChoice {
    val options = catalog.filter { it.id in installed && it.sources.any { s -> s in sourceIds } }
    if (options.isNotEmpty()) {
        val covered = options.flatMap { it.sources }.toSet()
        return TranslationChoice.Choose(options, sourceIds - covered)
    }
    if (catalog.any { t -> t.sources.any { it in sourceIds } }) return TranslationChoice.Download
    return TranslationChoice.Unavailable(sourceIds)
}

/** "15.6 MB", as the release page gives sizes. */
fun fileSize(bytes: Long): String = "%.1f MB".format(Locale.ENGLISH, bytes / 1_000_000.0)
