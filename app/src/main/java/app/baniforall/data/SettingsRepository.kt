package app.baniforall.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** How gurbani is displayed. Saved on the device and kept across launches. */
data class ReaderSettings(
    /** Gurmukhi font size in sp. Transliteration scales with it. */
    val gurmukhiSize: Float = DEFAULT_SIZE,
    /** Color the word before each vishraam (pause) mark. */
    val vishraamColors: Boolean = DEFAULT_VISHRAAM_COLORS,
    /** Gurmukhi font weight, 300 (light) to 800 (extra bold). The font is variable. */
    val fontWeight: Int = DEFAULT_WEIGHT,
    /** Line height as a multiple of the text size. Also sets the gap between lines. */
    val lineSpacing: Float = DEFAULT_LINE_SPACING,
    /** Gurbani text color, one of three Material You roles. */
    val textColor: TextColor = TextColor.STANDARD,
    /** Auto-scroll speed in banis: a step of [SCROLL_SPEEDS]. */
    val scrollSpeed: Int = DEFAULT_SCROLL_SPEED,
) {
    /** Auto-scroll speed in words a minute. */
    val wordsPerMinute: Float get() = SCROLL_SPEEDS[scrollSpeed.coerceIn(SCROLL_SPEEDS.indices)].wordsPerMinute

    /**
     * One auto-scroll speed, named by how long Japji Sahib takes at it. Speed is
     * in words a minute so it holds at any text size or line spacing, and one
     * speed serves every bani (we chose no per-bani speeds).
     */
    data class ScrollSpeed(val japjiMinutes: Int) {
        val wordsPerMinute: Float get() = JAPJI_WORDS / japjiMinutes.toFloat()
    }

    companion object {
        const val DEFAULT_SIZE = 38f
        const val DEFAULT_VISHRAAM_COLORS = false
        const val MIN_SIZE = 18f
        const val MAX_SIZE = 48f
        const val DEFAULT_WEIGHT = 400
        const val MIN_WEIGHT = 300
        const val MAX_WEIGHT = 800
        const val DEFAULT_LINE_SPACING = 1.3f
        const val MIN_LINE_SPACING = 1.2f
        const val MAX_LINE_SPACING = 2.4f

        /** Words in Japji Sahib (2,150, counted from the bundled data, Dec 2026). */
        const val JAPJI_WORDS = 2150

        /**
         * Our range: Japji Sahib in 22 minutes at the slowest (about 98
         * words a minute), 15 by default (about 143), 8 at the fastest (about
         * 269), in 10 steps.
         */
        val SCROLL_SPEEDS = listOf(22, 20, 18, 16, 15, 13, 12, 10, 9, 8).map { ScrollSpeed(it) }
        const val DEFAULT_SCROLL_SPEED = 4 // 15 minutes
    }
}

/**
 * Gurbani text color in the reader (never in search). Each is a Material You color
 * role, so it has a light and a dark version and follows the wallpaper:
 * STANDARD = onSurface (highest contrast, the default), SOFT = onSurfaceVariant,
 * TINTED = onPrimaryContainer (a deep, or in dark mode pale, shade of the
 * wallpaper's main color).
 */
enum class TextColor { STANDARD, SOFT, TINTED }

/**
 * Text size for every screen except the reader (home, search, settings): each
 * text keeps its own size, multiplied by [scale]. The reader has its own size.
 * Medium and Large match Android's own font size steps (1.15x, 1.3x); 1.5x
 * and 2x proved far too big. Saved by name: an old "LARGEST" (2x,
 * 0.1.7 only) reads back as DEFAULT.
 */
enum class AppTextSize(val scale: Float) { DEFAULT(1f), MEDIUM(1.15f), LARGE(1.3f) }

/**
 * Where a translation choice applies (our spec, Dec 2026): people mostly read
 * translations with what they search, and do paath without, so shabads and
 * Angs (from search, Recent, Bookmarks) have one choice and banis (Nitnem,
 * More banis) another, like Scroll speed, which only banis have.
 */
enum class TranslationScope { SHABADS, BANIS }

/** The sound each bead of the simran maala makes. */
enum class MaalaSound { TICK, POP }

/** Light or dark colors. AUTO follows the phone's dark theme setting. */
enum class ThemeMode { AUTO, LIGHT, DARK }

// DataStore is Android's small key-value store for settings: a file in the app's
// private storage, read and written asynchronously.
private val Context.dataStore by preferencesDataStore(name = "settings")

class SettingsRepository(private val context: Context) {
    private object Keys {
        val gurmukhiSize = floatPreferencesKey("gurmukhi_size")
        val vishraamColors = booleanPreferencesKey("vishraam_colors")
        val fontWeight = intPreferencesKey("font_weight")
        val amoledBlack = booleanPreferencesKey("amoled_black")
        val maalaSound = booleanPreferencesKey("maala_sound")
        val maalaSoundChoice = stringPreferencesKey("maala_sound_choice")
        val maalaLeftHand = booleanPreferencesKey("maala_left_hand")
        val lineSpacing = floatPreferencesKey("line_spacing")
        val searchMode = stringPreferencesKey("search_mode")
        val themeMode = stringPreferencesKey("theme_mode")
        val textColor = stringPreferencesKey("text_color")
        val appTextSize = stringPreferencesKey("app_text_size")
        val sukhmaniAshtpadi = intPreferencesKey("sukhmani_ashtpadi")
        val scrollSpeed = intPreferencesKey("scroll_speed")
        val pinnedBanis = stringPreferencesKey("pinned_banis")
        val translationShabads = stringPreferencesKey("translation_shabads")
        val translationBanis = stringPreferencesKey("translation_banis")
    }

    // --- Reader -----------------------------------------------------------------

    /**
     * Emits the current settings, then again whenever they change. Numbers are
     * kept in range: an edited backup file could hold any (a line spacing of
     * 0, say, which text can't be laid out with).
     */
    val reader: Flow<ReaderSettings> = context.dataStore.data.map { prefs ->
        ReaderSettings(
            gurmukhiSize = (prefs[Keys.gurmukhiSize] ?: ReaderSettings.DEFAULT_SIZE)
                .coerceIn(ReaderSettings.MIN_SIZE, ReaderSettings.MAX_SIZE),
            vishraamColors = prefs[Keys.vishraamColors] ?: ReaderSettings.DEFAULT_VISHRAAM_COLORS,
            fontWeight = (prefs[Keys.fontWeight] ?: ReaderSettings.DEFAULT_WEIGHT)
                .coerceIn(ReaderSettings.MIN_WEIGHT, ReaderSettings.MAX_WEIGHT),
            lineSpacing = (prefs[Keys.lineSpacing] ?: ReaderSettings.DEFAULT_LINE_SPACING)
                .coerceIn(ReaderSettings.MIN_LINE_SPACING, ReaderSettings.MAX_LINE_SPACING),
            textColor = prefs.choice(Keys.textColor) ?: TextColor.STANDARD,
            scrollSpeed = (prefs[Keys.scrollSpeed] ?: ReaderSettings.DEFAULT_SCROLL_SPEED)
                .coerceIn(ReaderSettings.SCROLL_SPEEDS.indices),
        )
    }

    suspend fun setGurmukhiSize(size: Float) = set(Keys.gurmukhiSize, size)

    suspend fun setFontWeight(weight: Int) = set(Keys.fontWeight, weight)

    suspend fun setLineSpacing(spacing: Float) = set(Keys.lineSpacing, spacing)

    suspend fun setTextColor(color: TextColor) = set(Keys.textColor, color.name)

    suspend fun setVishraamColors(enabled: Boolean) = set(Keys.vishraamColors, enabled)

    suspend fun setScrollSpeed(step: Int) = set(Keys.scrollSpeed, step.coerceIn(ReaderSettings.SCROLL_SPEEDS.indices))

    /** The translation shown in [scope] (its ID, see TranslationsRepository), or null for none. */
    fun translation(scope: TranslationScope): Flow<String?> =
        context.dataStore.data.map { it[translationKey(scope)] }

    suspend fun setTranslation(scope: TranslationScope, id: String?) {
        context.dataStore.edit { prefs ->
            if (id == null) prefs.remove(translationKey(scope)) else prefs[translationKey(scope)] = id
        }
    }

    private fun translationKey(scope: TranslationScope) = when (scope) {
        TranslationScope.SHABADS -> Keys.translationShabads
        TranslationScope.BANIS -> Keys.translationBanis
    }

    /**
     * The Sukhmani Sahib ashtpadi (1-24) to open at next time: the one last
     * opened, or 1 again once the end of the last one has been read.
     */
    val sukhmaniAshtpadi: Flow<Int> = context.dataStore.data.map { it[Keys.sukhmaniAshtpadi] ?: 1 }

    suspend fun setSukhmaniAshtpadi(ashtpadi: Int) = set(Keys.sukhmaniAshtpadi, ashtpadi)

    // --- Appearance -------------------------------------------------------------

    /** Light, dark or the phone's setting (the default). */
    val themeMode: Flow<ThemeMode> = context.dataStore.data.map { it.choice(Keys.themeMode) ?: ThemeMode.AUTO }

    suspend fun setThemeMode(mode: ThemeMode) = set(Keys.themeMode, mode.name)

    /** Pure black background in dark mode, for AMOLED screens. */
    val amoledBlack: Flow<Boolean> = context.dataStore.data.map { it[Keys.amoledBlack] ?: false }

    suspend fun setAmoledBlack(enabled: Boolean) = set(Keys.amoledBlack, enabled)

    /** Text size outside the reader. */
    val appTextSize: Flow<AppTextSize> = context.dataStore.data.map { it.choice(Keys.appTextSize) ?: AppTextSize.DEFAULT }

    suspend fun setAppTextSize(size: AppTextSize) = set(Keys.appTextSize, size.name)

    // --- Home, search and the maala ---------------------------------------------

    /**
     * The banis pinned to the top of More banis (Shabad OS IDs), in the order
     * they were pinned. Stored as one comma-separated string: the IDs are
     * plain letters and digits, and a string set would lose the order.
     */
    val pinnedBanis: Flow<List<String>> = context.dataStore.data.map { prefs ->
        pinnedIn(prefs).also { pinnedBanisCache = it }
    }

    // So More banis can draw its pins on the first frame (home reads them
    // first), like GurbaniRepository.cachedOtherBanis.
    @Volatile private var pinnedBanisCache: List<String>? = null

    /** [pinnedBanis] if already read, without waiting; null otherwise. */
    fun cachedPinnedBanis(): List<String>? = pinnedBanisCache

    private fun pinnedIn(prefs: Preferences): List<String> =
        prefs[Keys.pinnedBanis].orEmpty().split(',').filter { it.isNotBlank() }.distinct()

    /** Pins a bani after the ones already pinned, or unpins it. */
    suspend fun togglePinnedBani(id: String) {
        val saved = context.dataStore.edit { prefs ->
            val pinned = pinnedIn(prefs)
            prefs[Keys.pinnedBanis] = (if (id in pinned) pinned - id else pinned + id).joinToString(",")
        }
        pinnedBanisCache = pinnedIn(saved)
    }

    /**
     * The search input last used ("Gurmukhi" or "Latin"), so search reopens in the
     * same mode. Null until the user has switched modes at least once.
     */
    val searchMode: Flow<String?> = context.dataStore.data.map { it[Keys.searchMode] }

    suspend fun setSearchMode(mode: String) = set(Keys.searchMode, mode)

    /**
     * The simran maala's bead sound (its speaker button): the tick by
     * default, null when turned off. Stored as on/off plus which one, so
     * anyone who turned the sound off before there was a choice keeps it off.
     */
    val maalaSound: Flow<MaalaSound?> = context.dataStore.data.map { prefs ->
        if (prefs[Keys.maalaSound] == false) null else prefs.choice(Keys.maalaSoundChoice) ?: MaalaSound.TICK
    }

    /** Picks the bead sound; null turns it off. */
    suspend fun setMaalaSound(sound: MaalaSound?) {
        context.dataStore.edit { prefs ->
            prefs[Keys.maalaSound] = sound != null
            if (sound != null) prefs[Keys.maalaSoundChoice] = sound.name
        }
    }

    /** The simran maala for the left thumb (strip left of the maala); off by default. */
    val maalaLeftHand: Flow<Boolean> = context.dataStore.data.map { it[Keys.maalaLeftHand] ?: false }

    suspend fun setMaalaLeftHand(enabled: Boolean) = set(Keys.maalaLeftHand, enabled)

    // --- Reading and writing ----------------------------------------------------

    private suspend fun <T> set(key: Preferences.Key<T>, value: T) {
        context.dataStore.edit { it[key] = value }
    }

    /** A choice stored by its enum name; null if never made, or if it's one we no longer have. */
    private inline fun <reified E : Enum<E>> Preferences.choice(key: Preferences.Key<String>): E? =
        this[key]?.let { saved -> enumValues<E>().firstOrNull { it.name == saved } }

    // --- Backup ---------------------------------------------------------------

    /** What kind of value a setting holds, so a backup can be read back typed. */
    enum class Kind { BOOLEAN, INT, FLOAT, STRING }

    /**
     * Every setting, by its stored name: the backup's "settings" section.
     * A new setting must be added here too (BackupTest checks).
     */
    internal val backupKinds: Map<Preferences.Key<*>, Kind> = mapOf(
        Keys.gurmukhiSize to Kind.FLOAT,
        Keys.vishraamColors to Kind.BOOLEAN,
        Keys.fontWeight to Kind.INT,
        Keys.amoledBlack to Kind.BOOLEAN,
        Keys.maalaSound to Kind.BOOLEAN,
        Keys.maalaSoundChoice to Kind.STRING,
        Keys.maalaLeftHand to Kind.BOOLEAN,
        Keys.lineSpacing to Kind.FLOAT,
        Keys.searchMode to Kind.STRING,
        Keys.themeMode to Kind.STRING,
        Keys.textColor to Kind.STRING,
        Keys.appTextSize to Kind.STRING,
        Keys.sukhmaniAshtpadi to Kind.INT,
        Keys.scrollSpeed to Kind.INT,
        Keys.pinnedBanis to Kind.STRING,
        Keys.translationShabads to Kind.STRING,
        Keys.translationBanis to Kind.STRING,
    )

    /** How many keys [Keys] declares, for the test that [backupKinds] has them all. */
    internal val declaredKeyCount: Int
        get() = Keys::class.java.declaredFields.count { Preferences.Key::class.java.isAssignableFrom(it.type) }

    /** The settings that have been changed from their defaults (the rest aren't stored). */
    suspend fun backupValues(): Map<String, Any> {
        val prefs = context.dataStore.data.first()
        return backupKinds.keys.mapNotNull { key -> prefs[key]?.let { key.name to it } }.toMap()
    }

    /** Which settings a backup may hold, and what kind each is. */
    val backupNames: Map<String, Kind> get() = backupKinds.mapKeys { it.key.name }

    /**
     * Replaces every setting with [values] (already checked, see Backup): any
     * setting not in it goes back to its default.
     */
    @Suppress("UNCHECKED_CAST")
    suspend fun restore(values: Map<String, Any>) {
        val saved = context.dataStore.edit { prefs ->
            prefs.clear()
            for ((key, kind) in backupKinds) {
                val value = values[key.name] ?: continue
                when (kind) {
                    Kind.BOOLEAN -> prefs[key as Preferences.Key<Boolean>] = value as Boolean
                    Kind.INT -> prefs[key as Preferences.Key<Int>] = value as Int
                    Kind.FLOAT -> prefs[key as Preferences.Key<Float>] = value as Float
                    Kind.STRING -> prefs[key as Preferences.Key<String>] = value as String
                }
            }
        }
        pinnedBanisCache = pinnedIn(saved)
    }
}
