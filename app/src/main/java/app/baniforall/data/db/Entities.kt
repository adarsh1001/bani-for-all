package app.baniforall.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

// Each class below is one table in the bundled gurbani database. Room exports
// these definitions to app/schemas/, and tools/build-db creates the database
// from that export. If you change a table here: rebuild the app, then re-run
// the data pipeline.

/** A scripture or text, e.g. Sri Guru Granth Sahib, Dasam Granth. */
@Entity(tableName = "sources")
data class SourceEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "name_latn") val nameLatn: String,
    @ColumnInfo(name = "name_guru") val nameGuru: String,
    val ord: Int,
)

/** A division of a source, e.g. a raag in Sri Guru Granth Sahib. */
@Entity(tableName = "sections", indices = [Index("source_id")])
data class SectionEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "source_id") val sourceId: String?,
    @ColumnInfo(name = "name_latn") val nameLatn: String?,
    @ColumnInfo(name = "name_guru") val nameGuru: String?,
    val ord: Int,
)

@Entity(tableName = "authors")
data class AuthorEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "name_latn") val nameLatn: String?,
    @ColumnInfo(name = "name_guru") val nameGuru: String?,
)

/** A shabad: a group of lines (a "line group" in Shabad OS terms). */
@Entity(tableName = "shabads", indices = [Index("section_id")])
data class ShabadEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "section_id") val sectionId: String?,
    @ColumnInfo(name = "author_id") val authorId: String?,
    val ord: Int,
)

/** One line of gurbani. */
@Entity(
    tableName = "lines",
    indices = [Index("shabad_id"), Index(value = ["ord"], unique = true)],
)
data class LineEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "shabad_id") val shabadId: String?,
    /** Position of the line across all sources, for reading in order. */
    val ord: Int,
    /** Unicode Gurmukhi with Sant Lipi markup and vishraam marks (; , .). */
    val gurmukhi: String,
    /**
     * English (Latin) transliteration, the sangat style of Shabad OS's
     * `gurmukhi` library (Script.LATIN), made by tools/build-db.
     */
    val translit: String?,
    /** Hindi (Devanagari) transliteration, from the same library (Script.DEVANAGARI). */
    @ColumnInfo(name = "translit_hi") val translitHi: String?,
    /** First Gurmukhi letter of each word, e.g. "ਸਨਕਪ". Used for search. */
    @ColumnInfo(name = "first_letters") val firstLetters: String,
    /**
     * Unused and always empty: English search maps letters onto [firstLetters]
     * instead (FirstLetters.LATIN_TO_GURMUKHI). Kept so the schema stays as it was.
     */
    @ColumnInfo(name = "first_letters_latn") val firstLettersLatn: String?,
    /** Ang (page) number in the source, where known. */
    val page: Int?,
    @ColumnInfo(name = "line_no") val lineNo: Int?,
)

/** A bani for daily reading, e.g. Japji Sahib. */
@Entity(tableName = "banis")
data class BaniEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "name_latn") val nameLatn: String,
    @ColumnInfo(name = "name_guru") val nameGuru: String,
    val ord: Int,
)

/** Which lines a bani contains, in reading order. */
@Entity(
    tableName = "bani_lines",
    primaryKeys = ["bani_id", "section_ord", "line_ord"],
    indices = [Index("line_id")],
)
data class BaniLineEntity(
    @ColumnInfo(name = "bani_id") val baniId: String,
    @ColumnInfo(name = "section_ord") val sectionOrd: Int,
    @ColumnInfo(name = "line_ord") val lineOrd: Int,
    @ColumnInfo(name = "line_id") val lineId: String,
)

/** Key/value facts about the data build, e.g. the Shabad OS commit it came from. */
@Entity(tableName = "data_info")
data class DataInfoEntity(
    @PrimaryKey val key: String,
    val value: String,
)
