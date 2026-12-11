package app.baniforall.data

import java.text.Normalizer

/**
 * Cleans up what the user typed so it matches the first-letter columns built by
 * tools/build-db/build_db.py. The mapping rules here must stay the same as the
 * ones in that script.
 */
object FirstLetters {
    // Independent vowels are searched by their carrier letter: ਅ, ੲ or ੳ.
    // Letters with a nukta dot are searched as the plain letter (ਸ਼ → ਸ).
    private val gurmukhiMap = mapOf(
        'ਆ' to 'ਅ', 'ਐ' to 'ਅ', 'ਔ' to 'ਅ',
        'ਇ' to 'ੲ', 'ਈ' to 'ੲ', 'ਏ' to 'ੲ',
        'ਉ' to 'ੳ', 'ਊ' to 'ੳ', 'ਓ' to 'ੳ',
        // ਸ਼ ਖ਼ ਗ਼ ਜ਼ ਫ਼ ਲ਼ (precomposed code points) → ਸ ਖ ਗ ਜ ਫ ਲ
        'ਸ਼' to 'ਸ', 'ਖ਼' to 'ਖ', 'ਗ਼' to 'ਗ',
        'ਜ਼' to 'ਜ', 'ਫ਼' to 'ਫ', 'ਲ਼' to 'ਲ',
    )

    /** Keeps only Gurmukhi letters, mapped as above. Returns "" if there are none. */
    fun normalizeGurmukhi(input: String): String = buildString {
        for (c in input) {
            val mapped = gurmukhiMap[c] ?: c
            if (isGurmukhiLetter(mapped)) append(mapped)
        }
    }

    /** Lowercase a–z only, with accents removed (ā → a). */
    fun normalizeLatin(input: String): String =
        Normalizer.normalize(input.lowercase(), Normalizer.Form.NFD)
            .filter { it in 'a'..'z' }

    /**
     * English search: each English letter stands for every Gurmukhi first letter
     * it could be the start of (k = ਕ or ਖ). Reference with examples:
     * docs/english-search-mapping.txt. Keep the two in sync. x is deliberately
     * unmapped, and ੴ can't be reached from English.
     */
    private val LATIN_TO_GURMUKHI = mapOf(
        'a' to "ਅ", 'b' to "ਬਭ", 'c' to "ਚਛ", 'd' to "ਡਢਦਧ", 'e' to "ੲ",
        'f' to "ਫ", 'g' to "ਗਘ", 'h' to "ਹ", 'i' to "ੲ", 'j' to "ਜਝ",
        'k' to "ਕਖ", 'l' to "ਲ", 'm' to "ਮ", 'n' to "ਨਣਙਞ", 'o' to "ੳ",
        'p' to "ਪਫ", 'q' to "ਕ", 'r' to "ਰੜ", 's' to "ਸ", 't' to "ਟਠਤਥ",
        'u' to "ੳ", 'v' to "ਵ", 'w' to "ਵ", 'y' to "ਯ", 'z' to "ਜ",
    )

    /**
     * Turns English first letters into a SQLite GLOB pattern over the Gurmukhi
     * first letters, e.g. "tk" → "[ਟਠਤਥ][ਕਖ]". A bracket group matches any one of
     * its letters, so a single query covers every combination of possible
     * Gurmukhi letters. Callers add `*` wildcards around it.
     *
     * Returns null if the input has no letters, or contains a letter with no
     * Gurmukhi equivalent (x), since nothing can match it.
     */
    fun latinToGlob(input: String): String? {
        val letters = normalizeLatin(input)
        if (letters.isEmpty()) return null
        return buildString {
            for (c in letters) {
                val options = LATIN_TO_GURMUKHI[c] ?: return null
                if (options.length == 1) append(options) else append('[').append(options).append(']')
            }
        }
    }

    private fun isGurmukhiLetter(c: Char) =
        c in 'ਅ'..'ਹ' || c in 'ੜ'..'ਫ਼' || c in 'ੲ'..'ੴ'
}
