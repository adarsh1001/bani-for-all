package app.baniforall.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** A shabad opened from search, remembered by its stable Shabad OS IDs. */
data class HistoryEntry(val shabadId: String, val lineId: String)

// Kept on the device only, in its own file, separate from settings. Never in the
// bundled gurbani database: that is replaced whenever the gurbani data updates.
private val Context.historyStore by preferencesDataStore(name = "search_history")

/**
 * Recently opened search results, most recent first, at most [MAX_ENTRIES].
 * Only shabads the user actually opens are stored, never what they typed.
 */
class HistoryRepository(private val context: Context) {
    private val key = stringPreferencesKey("opened_shabads")

    /** Emits the history now, then again whenever it changes. */
    val entries: Flow<List<HistoryEntry>> = context.historyStore.data.map { decode(it[key]) }

    /**
     * Puts a shabad at the top. If it was already in the history, it moves up
     * rather than appearing twice (keeping the line opened most recently).
     */
    suspend fun recordOpened(shabadId: String, lineId: String) {
        context.historyStore.edit { prefs ->
            val others = decode(prefs[key]).filterNot { it.shabadId == shabadId }
            prefs[key] = encode((listOf(HistoryEntry(shabadId, lineId)) + others).take(MAX_ENTRIES))
        }
    }

    suspend fun clear() {
        context.historyStore.edit { it.remove(key) }
    }

    /** The history now, for a backup. */
    suspend fun current(): List<HistoryEntry> = entries.first()

    /** Replaces the whole history (from a backup), most recent first. */
    suspend fun restore(restored: List<HistoryEntry>) {
        context.historyStore.edit { prefs ->
            if (restored.isEmpty()) prefs.remove(key) else prefs[key] = encode(restored.take(MAX_ENTRIES))
        }
    }

    // Stored as one string, an entry per line: "<shabadId> <lineId>". Shabad OS
    // IDs are short alphanumeric codes, so a space can't appear inside them.
    private fun encode(entries: List<HistoryEntry>) = entries.joinToString("\n") { "${it.shabadId} ${it.lineId}" }

    private fun decode(stored: String?): List<HistoryEntry> =
        stored.orEmpty().lines().mapNotNull { line ->
            val parts = line.split(' ')
            if (parts.size == 2) HistoryEntry(parts[0], parts[1]) else null
        }

    companion object {
        const val MAX_ENTRIES = 10
    }
}
