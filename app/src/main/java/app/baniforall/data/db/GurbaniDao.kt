package app.baniforall.data.db

import androidx.room.Dao
import androidx.room.Query

/** A search result: the matching line plus where it comes from. */
data class SearchHit(
    val id: String,
    val shabadId: String?,
    val gurmukhi: String,
    val translit: String?,
    val page: Int?,
    val sourceNameGuru: String?,
    val sourceNameLatn: String?,
) {
    /** Where it's from, as far as known: "Sri Guru Granth Sahib · Ang 1194". */
    val sourceAndAng: String get() = listOfNotNull(sourceNameLatn, page?.let { "Ang $it" }).joinToString(" · ")
}

/** An Ang search result: one source's Ang, previewed by its first line. */
data class AngHit(
    val sourceId: String,
    val sourceNameLatn: String,
    val ang: Int,
    val firstLine: String,
    val firstLineTranslit: String?,
)

// A DAO ("data access object") is an interface of SQL queries. Room checks the
// SQL against the tables at compile time and generates the implementation.
@Dao
interface GurbaniDao {
    @Query("SELECT * FROM banis ORDER BY ord")
    suspend fun banis(): List<BaniEntity>

    @Query("SELECT * FROM banis WHERE id = :id")
    suspend fun bani(id: String): BaniEntity?

    @Query(
        """
        SELECT l.* FROM bani_lines bl
        JOIN lines l ON l.id = bl.line_id
        WHERE bl.bani_id = :baniId
        ORDER BY bl.section_ord, bl.line_ord
        """
    )
    suspend fun baniLines(baniId: String): List<LineEntity>

    @Query("SELECT * FROM lines WHERE shabad_id = :shabadId ORDER BY ord")
    suspend fun shabadLines(shabadId: String): List<LineEntity>

    /** The source (scripture) a shabad belongs to, e.g. "Sri Guru Granth Sahib". */
    @Query(
        """
        SELECT src.name_latn FROM shabads sh
        JOIN sections sec ON sec.id = sh.section_id
        JOIN sources src ON src.id = sec.source_id
        WHERE sh.id = :shabadId
        """
    )
    suspend fun shabadSourceName(shabadId: String): String?

    /** Every source (scripture), in scripture order. */
    @Query("SELECT * FROM sources ORDER BY ord")
    suspend fun sources(): List<SourceEntity>

    // Lines whose first letters contain the query, optionally only from one
    // source (:sourceId null means all). Ranked scripture by scripture, in
    // scripture order (Sri Guru Granth Sahib first): within each, lines that
    // *start* with the query come first, then the other matches, each group in
    // reading order (by Ang, for Sri Guru Granth Sahib). Lines without a source
    // (none today) come last. A leading ੴ is ignored for ranking: it isn't
    // searchable, and it would otherwise push lines like the Mool Mantar below
    // lines that merely start with the same letters.
    @Query(
        """
        SELECT l.id, l.shabad_id AS shabadId, l.gurmukhi, l.translit, l.page,
               src.name_guru AS sourceNameGuru, src.name_latn AS sourceNameLatn
        FROM lines l
        LEFT JOIN shabads sh ON sh.id = l.shabad_id
        LEFT JOIN sections sec ON sec.id = sh.section_id
        LEFT JOIN sources src ON src.id = sec.source_id
        WHERE l.first_letters LIKE '%' || :letters || '%'
          AND (:sourceId IS NULL OR sec.source_id = :sourceId)
        ORDER BY IFNULL(src.ord, 1000000),
                 (ltrim(l.first_letters, 'ੴ') LIKE :letters || '%') DESC,
                 l.ord
        LIMIT :limit
        """
    )
    suspend fun searchGurmukhi(letters: String, sourceId: String?, limit: Int): List<SearchHit>

    @Query(
        """
        SELECT l.id, l.shabad_id AS shabadId, l.gurmukhi, l.translit, l.page,
               src.name_guru AS sourceNameGuru, src.name_latn AS sourceNameLatn
        FROM lines l
        LEFT JOIN shabads sh ON sh.id = l.shabad_id
        LEFT JOIN sections sec ON sec.id = sh.section_id
        LEFT JOIN sources src ON src.id = sec.source_id
        WHERE l.first_letters GLOB '*' || :pattern || '*'
          AND (:sourceId IS NULL OR sec.source_id = :sourceId)
        ORDER BY IFNULL(src.ord, 1000000),
                 (ltrim(l.first_letters, 'ੴ') GLOB :pattern || '*') DESC,
                 l.ord
        LIMIT :limit
        """
    )
    // English search, on the same Gurmukhi first letters, ranked the same way.
    // :pattern comes from FirstLetters.latinToGlob, e.g. "[ਟਠਤਥ][ਕਖ]": each
    // bracket group matches any one of its letters, so one query covers every
    // possible combination.
    suspend fun searchLatin(pattern: String, sourceId: String?, limit: Int): List<SearchHit>

    /** Specific lines as search results (for search history). Order is not kept. */
    @Query(
        """
        SELECT l.id, l.shabad_id AS shabadId, l.gurmukhi, l.translit, l.page,
               src.name_guru AS sourceNameGuru, src.name_latn AS sourceNameLatn
        FROM lines l
        LEFT JOIN shabads sh ON sh.id = l.shabad_id
        LEFT JOIN sections sec ON sec.id = sh.section_id
        LEFT JOIN sources src ON src.id = sec.source_id
        WHERE l.id IN (:lineIds)
        """
    )
    suspend fun hitsByLineIds(lineIds: List<String>): List<SearchHit>

    // Angs (page numbers). There is no index on lines.page (the bundled database
    // isn't changed for this), so these read through the lines like search does,
    // which is fast enough (tens of milliseconds).

    /** Every line on one Ang of one source, top of the page first. */
    @Query(
        """
        SELECT l.* FROM lines l
        JOIN shabads sh ON sh.id = l.shabad_id
        JOIN sections sec ON sec.id = sh.section_id
        WHERE l.page = :ang AND sec.source_id = :sourceId
        ORDER BY l.ord
        """
    )
    suspend fun angLines(sourceId: String, ang: Int): List<LineEntity>

    /** The last Ang of a source, e.g. 1430 for Sri Guru Granth Sahib. */
    @Query(
        """
        SELECT MAX(l.page) FROM lines l
        JOIN shabads sh ON sh.id = l.shabad_id
        JOIN sections sec ON sec.id = sh.section_id
        WHERE sec.source_id = :sourceId
        """
    )
    suspend fun lastAng(sourceId: String): Int?

    /** Ang :ang of each of the given sources that has one, in scripture order. */
    @Query(
        """
        SELECT src.id AS sourceId, src.name_latn AS sourceNameLatn, l.page AS ang,
               l.gurmukhi AS firstLine, l.translit AS firstLineTranslit
        FROM lines l
        JOIN shabads sh ON sh.id = l.shabad_id
        JOIN sections sec ON sec.id = sh.section_id
        JOIN sources src ON src.id = sec.source_id
        WHERE l.ord IN (
            SELECT MIN(l2.ord) FROM lines l2
            JOIN shabads sh2 ON sh2.id = l2.shabad_id
            JOIN sections sec2 ON sec2.id = sh2.section_id
            WHERE l2.page = :ang AND sec2.source_id IN (:sourceIds)
            GROUP BY sec2.source_id
        )
        ORDER BY src.ord
        """
    )
    suspend fun angHits(ang: Int, sourceIds: List<String>): List<AngHit>

    @Query("SELECT name_latn FROM sources WHERE id = :sourceId")
    suspend fun sourceName(sourceId: String): String?

    /** The sources (scriptures) a bani's lines come from, e.g. SGGS and SDGR for Rehras Sahib. */
    @Query(
        """
        SELECT DISTINCT sec.source_id FROM bani_lines bl
        JOIN lines l ON l.id = bl.line_id
        JOIN shabads sh ON sh.id = l.shabad_id
        JOIN sections sec ON sec.id = sh.section_id
        WHERE bl.bani_id = :baniId AND sec.source_id IS NOT NULL
        """
    )
    suspend fun baniSourceIds(baniId: String): List<String>

    /** The source a shabad belongs to, e.g. "SGGS". */
    @Query(
        """
        SELECT sec.source_id FROM shabads sh
        JOIN sections sec ON sec.id = sh.section_id
        WHERE sh.id = :shabadId
        """
    )
    suspend fun shabadSourceId(shabadId: String): String?

    /**
     * The shabad [step] places from [shabadId] in Shabad OS's order (-1 the
     * previous, 1 the next), or null past the first or last. Across
     * scriptures: after Sri Guru Granth Sahib's last comes Sri Dasam Granth's first.
     */
    @Query("SELECT id FROM shabads WHERE ord = (SELECT ord FROM shabads WHERE id = :shabadId) + :step")
    suspend fun shabadAt(shabadId: String, step: Int): String?
}
