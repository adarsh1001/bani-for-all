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

    private fun isGurmukhiLetter(c: Char) =
        c in 'ਅ'..'ਹ' || c in 'ੜ'..'ਫ਼' || c in 'ੲ'..'ੴ'
}
