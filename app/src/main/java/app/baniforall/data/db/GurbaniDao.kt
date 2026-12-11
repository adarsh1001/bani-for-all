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

    // Lines whose first letters contain the query. Lines that *start* with the
    // query rank first, then everything else in scripture order.
    @Query(
        """
        SELECT l.id, l.shabad_id AS shabadId, l.gurmukhi, l.translit, l.page,
               src.name_guru AS sourceNameGuru, src.name_latn AS sourceNameLatn
        FROM lines l
        LEFT JOIN shabads sh ON sh.id = l.shabad_id
        LEFT JOIN sections sec ON sec.id = sh.section_id
        LEFT JOIN sources src ON src.id = sec.source_id
        WHERE l.first_letters LIKE '%' || :letters || '%'
        ORDER BY (l.first_letters LIKE :letters || '%') DESC, l.ord
        LIMIT :limit
        """
    )
    suspend fun searchGurmukhi(letters: String, limit: Int): List<SearchHit>

    @Query(
        """
        SELECT l.id, l.shabad_id AS shabadId, l.gurmukhi, l.translit, l.page,
               src.name_guru AS sourceNameGuru, src.name_latn AS sourceNameLatn
        FROM lines l
        LEFT JOIN shabads sh ON sh.id = l.shabad_id
        LEFT JOIN sections sec ON sec.id = sh.section_id
        LEFT JOIN sources src ON src.id = sec.source_id
        WHERE l.first_letters_latn LIKE '%' || :letters || '%'
        ORDER BY (l.first_letters_latn LIKE :letters || '%') DESC, l.ord
        LIMIT :limit
        """
    )
    suspend fun searchLatin(letters: String, limit: Int): List<SearchHit>

    @Query("SELECT value FROM data_info WHERE `key` = :key")
    suspend fun dataInfo(key: String): String?
}
