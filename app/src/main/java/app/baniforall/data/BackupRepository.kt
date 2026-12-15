package app.baniforall.data

import app.baniforall.data.user.BookmarkEntity
import app.baniforall.data.user.DailyPaathEntity
import app.baniforall.data.user.FOLDER_COLOR_COUNT
import app.baniforall.data.user.FolderEntity
import app.baniforall.data.user.NEXT_DAILY_COLOR
import app.baniforall.data.user.NEXT_FOLDER_COLOR
import app.baniforall.data.user.PaathCounterEntity
import app.baniforall.data.user.RestoredBookmarks
import app.baniforall.data.user.RestoredDaily
import app.baniforall.data.user.RestoredFolder
import app.baniforall.data.user.RestoredTracker
import app.baniforall.data.user.SehajPaathEntity
import app.baniforall.data.user.UserDatabase
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate

/*
 * Backup: everything the person has made or chosen, in one JSON file, to move
 * to another phone or keep a copy (Settings > Backup; our spec, Dec 2026).
 *
 * Sections: "settings" (app and reader settings, Sukhmani Sahib's ashtpadi,
 * search mode, maala sound, pinned banis), "history" (recent shabads), "bookmarks" (folders
 * and their shabads), "tracker" (daily paaths with their ticks, sehaj paaths,
 * counters). Gurbani itself is never in it: shabads and lines are Shabad OS IDs.
 *
 * Import replaces only the sections the file has. A section that's missing is
 * left alone; a section that's there but empty empties it. Our exports always
 * have every section, so importing one restores the app as it was. The whole
 * file is checked first; if anything is wrong, nothing changes.
 */

/** What's wrong with a file, in words for the person importing it. */
class BackupException(message: String) : Exception(message)

/** A checked backup, ready to import. Null sections aren't in the file and stay as they are. */
data class Backup(
    val appVersion: String?,
    val exportedAt: String?,
    val settings: Map<String, Any>?,
    val history: List<HistoryEntry>?,
    val bookmarks: RestoredBookmarks?,
    val tracker: RestoredTracker?,
) {
    /** What an import of this file will replace, and what it leaves alone, for the confirmation. */
    fun summary(): Pair<List<String>, List<String>> {
        val replaced = mutableListOf<String>()
        val kept = mutableListOf<String>()
        bookmarks?.let { b ->
            val shabads = b.folders.sumOf { it.bookmarks.size }
            replaced += "Bookmarks: ${count(shabads, "shabad")} in ${count(b.folders.size, "folder")}"
        } ?: run { kept += "bookmarks" }
        tracker?.let { t ->
            replaced += "Trackers: ${count(t.daily.size, "daily paath")}, ${count(t.sehaj.size, "sehaj paath")}, " +
                count(t.counters.size, "counter")
        } ?: run { kept += "trackers" }
        settings?.let { replaced += "Settings (app and reader)" } ?: run { kept += "settings" }
        history?.let { replaced += "Search history: ${count(it.size, "shabad")}" } ?: run { kept += "search history" }
        return replaced to kept
    }

    private fun count(n: Int, thing: String) = "$n $thing" + if (n == 1) "" else "s"
}

class BackupRepository(
    database: () -> UserDatabase,
    private val settings: SettingsRepository,
    private val history: HistoryRepository,
    private val appVersion: String,
) {
    private val dao by lazy { database().dao() }

    /** Everything, as the text of a backup file. */
    suspend fun export(now: Instant = Instant.now()): String {
        val root = JSONObject()
            .put("format", FORMAT)
            .put("formatVersion", FORMAT_VERSION)
            .put("appVersion", appVersion)
            .put("exportedAt", now.toString())

        root.put("settings", JSONObject().apply { settings.backupValues().forEach { (k, v) -> put(k, v) } })

        root.put("history", JSONArray().apply {
            history.current().forEach { put(JSONObject().put("shabad", it.shabadId).put("line", it.lineId)) }
        })

        val bookmarksByFolder = dao.allBookmarks().groupBy { it.folderId }
        root.put("bookmarks", JSONObject()
            .put("nextFolderColor", dao.counter(NEXT_FOLDER_COLOR) ?: 0)
            .put("folders", JSONArray().apply {
                dao.allFolders().forEach { folder ->
                    put(JSONObject()
                        .put("name", folder.name)
                        .put("color", folder.color)
                        .put("createdAt", folder.createdAt)
                        .put("shabads", JSONArray().apply {
                            bookmarksByFolder[folder.id].orEmpty().forEach {
                                put(JSONObject().put("shabad", it.shabadId).put("line", it.lineId).put("savedAt", it.createdAt))
                            }
                        }))
                }
            }))

        val ticksByPaath = dao.allTicks().groupBy({ it.paathId }, { it.day })
        root.put("tracker", JSONObject()
            .put("nextDailyColor", dao.counter(NEXT_DAILY_COLOR) ?: 0)
            .put("daily", JSONArray().apply {
                dao.allDailyPaaths().forEach { paath ->
                    put(JSONObject()
                        .put("title", paath.title)
                        .put("color", paath.color)
                        .put("createdAt", paath.createdAt)
                        .put("done", JSONArray().apply {
                            ticksByPaath[paath.id].orEmpty().sorted().forEach { put(LocalDate.ofEpochDay(it).toString()) }
                        }))
                }
            })
            .put("sehaj", JSONArray().apply {
                dao.allSehajPaaths().forEach {
                    put(JSONObject().put("title", it.title).put("ang", it.ang)
                        .put("line", it.lineId ?: JSONObject.NULL).put("createdAt", it.createdAt))
                }
            })
            .put("counters", JSONArray().apply {
                dao.allPaathCounters().forEach {
                    put(JSONObject().put("title", it.title).put("count", it.count).put("createdAt", it.createdAt))
                }
            }))

        return root.toString(2)
    }

    /**
     * Reads and checks a backup file without changing anything. Throws
     * [BackupException] with a message for the person if it can't be imported.
     */
    fun parse(text: String, today: Long = TrackRepository.today()): Backup {
        val root = try {
            JSONObject(text)
        } catch (e: JSONException) {
            throw BackupException(NOT_A_BACKUP)
        }
        if (root.optString("format") != FORMAT) throw BackupException(NOT_A_BACKUP)
        val version = root.optInt("formatVersion", -1)
        if (version < 1) throw BackupException(NOT_A_BACKUP)
        if (version > FORMAT_VERSION) {
            throw BackupException("This backup was made by a newer version of Bani For All. Update the app, then import it again.")
        }
        return Backup(
            appVersion = root.optString("appVersion").ifEmpty { null },
            exportedAt = root.optString("exportedAt").ifEmpty { null },
            settings = root.optJSONObject("settings")?.let(::parseSettings),
            history = root.optJSONArray("history")?.let(::parseHistory),
            bookmarks = root.optJSONObject("bookmarks")?.let(::parseBookmarks),
            tracker = root.optJSONObject("tracker")?.let { parseTracker(it, today) },
        )
    }

    /** Replaces each section the backup has (see the top of this file). */
    suspend fun import(backup: Backup) {
        // The database sections first, in one transaction: they're the ones that matter most.
        if (backup.bookmarks != null || backup.tracker != null) dao.restore(backup.bookmarks, backup.tracker)
        backup.history?.let { history.restore(it) }
        backup.settings?.let { settings.restore(it) }
    }

    private fun parseSettings(json: JSONObject): Map<String, Any> {
        val kinds = settings.backupNames
        val out = mutableMapOf<String, Any>()
        for (name in json.keys()) {
            val kind = kinds[name] ?: continue // a setting this version doesn't have: skipped
            val value = json.get(name)
            out[name] = when (kind) {
                SettingsRepository.Kind.BOOLEAN -> value as? Boolean
                SettingsRepository.Kind.INT -> (value as? Number)?.takeIf { it.toDouble() % 1.0 == 0.0 }?.toInt()
                SettingsRepository.Kind.FLOAT -> (value as? Number)?.toFloat()
                SettingsRepository.Kind.STRING -> value as? String
            } ?: throw BackupException(damaged("the setting \"$name\""))
        }
        return out
    }

    private fun parseHistory(json: JSONArray): List<HistoryEntry> =
        objects(json, "search history").map {
            HistoryEntry(id(it, "shabad", "search history"), id(it, "line", "search history"))
        }.distinctBy { it.shabadId }.take(HistoryRepository.MAX_ENTRIES)

    private fun parseBookmarks(json: JSONObject): RestoredBookmarks {
        val seen = mutableSetOf<String>()
        val folders = objects(json.optJSONArray("folders") ?: JSONArray(), "bookmarks").map { f ->
            val name = BookmarksRepository.cleanName(f.optString("name"))
            if (name.isEmpty()) throw BackupException(damaged("a bookmark folder (no name)"))
            val bookmarks = objects(f.optJSONArray("shabads") ?: JSONArray(), "bookmarks").map { b ->
                val shabad = id(b, "shabad", "bookmarks")
                // A shabad is in one folder at most, as in the app.
                if (!seen.add(shabad)) throw BackupException(damaged("bookmarks (a shabad is saved twice)"))
                BookmarkEntity(shabad, id(b, "line", "bookmarks"), folderId = 0, createdAt = time(b, "savedAt"))
            }
            RestoredFolder(FolderEntity(name = name, createdAt = time(f, "createdAt"), color = color(f, "bookmarks")), bookmarks)
        }
        return RestoredBookmarks(folders, colorOf(json, "nextFolderColor", "bookmarks"))
    }

    private fun parseTracker(json: JSONObject, today: Long): RestoredTracker {
        val daily = objects(json.optJSONArray("daily") ?: JSONArray(), "trackers").map { d ->
            val days = (d.optJSONArray("done") ?: JSONArray()).let { done ->
                (0 until done.length()).map {
                    try {
                        LocalDate.parse(done.getString(it)).toEpochDay()
                    } catch (e: Exception) {
                        throw BackupException(damaged("a daily paath's dates"))
                    }
                }
                // Only the last 7 days are kept, as in the app (TrackRepository.pruneTicks).
            }.filter { it in (today - (TrackRepository.DAYS_KEPT - 1))..today }.distinct()
            RestoredDaily(DailyPaathEntity(title = title(d), color = color(d, "trackers"), createdAt = time(d, "createdAt")), days)
        }
        val sehaj = objects(json.optJSONArray("sehaj") ?: JSONArray(), "trackers").map { s ->
            val ang = s.optInt("ang", 0)
            if (ang !in 1..TrackRepository.SGGS_ANGS) throw BackupException(damaged("a sehaj paath's Ang"))
            val line = if (s.isNull("line")) null else id(s, "line", "trackers")
            SehajPaathEntity(title = title(s), ang = ang, lineId = line, createdAt = time(s, "createdAt"))
        }
        val counters = objects(json.optJSONArray("counters") ?: JSONArray(), "trackers").map { c ->
            val count = c.optInt("count", -1)
            if (count < 0) throw BackupException(damaged("a counter's count"))
            PaathCounterEntity(title = title(c), count = count, createdAt = time(c, "createdAt"))
        }
        return RestoredTracker(daily, sehaj, counters, colorOf(json, "nextDailyColor", "trackers"))
    }

    private fun objects(array: JSONArray, section: String): List<JSONObject> =
        (0 until array.length()).map { array.optJSONObject(it) ?: throw BackupException(damaged(section)) }

    /** A Shabad OS ID: letters and digits only. */
    private fun id(json: JSONObject, key: String, section: String): String =
        json.optString(key).takeIf { ID.matches(it) } ?: throw BackupException(damaged(section))

    private fun title(json: JSONObject): String =
        TrackRepository.cleanTitle(json.optString("title")).ifEmpty { throw BackupException(damaged("a tracker (no title)")) }

    private fun color(json: JSONObject, section: String): Int =
        json.optInt("color", -1).takeIf { it in 0 until FOLDER_COLOR_COUNT } ?: throw BackupException(damaged(section))

    private fun colorOf(json: JSONObject, key: String, section: String): Int =
        json.optInt(key, 0).takeIf { it in 0 until FOLDER_COLOR_COUNT } ?: throw BackupException(damaged(section))

    /** A time in milliseconds; a missing one counts as now. */
    private fun time(json: JSONObject, key: String): Long =
        if (json.has(key)) json.optLong(key, -1).takeIf { it >= 0 } ?: throw BackupException(damaged("a date"))
        else System.currentTimeMillis()

    companion object {
        const val FORMAT = "bani-for-all-backup"
        const val FORMAT_VERSION = 1
        private val ID = Regex("[A-Za-z0-9]+")
        private const val NOT_A_BACKUP = "This file isn't a Bani For All backup."

        private fun damaged(what: String) = "This backup can't be imported: $what looks damaged. Nothing was changed."

        /** The file name an export suggests, e.g. bani-for-all-backup-2026-12-14.json. */
        fun fileName(today: LocalDate = LocalDate.now()) = "bani-for-all-backup-$today.json"
    }
}
