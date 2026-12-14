package app.baniforall.data

import app.baniforall.data.user.BookmarkEntity
import app.baniforall.data.user.BookmarkInFolder
import app.baniforall.data.user.FOLDER_COLOR_COUNT
import app.baniforall.data.user.FolderEntity
import app.baniforall.data.user.FolderSummary
import app.baniforall.data.user.NEXT_FOLDER_COLOR
import app.baniforall.data.user.UserDatabase
import kotlinx.coroutines.flow.Flow

/**
 * Bookmarked shabads, in folders (one level, no folders inside folders).
 * Only shabads opened from search can be bookmarked; not banis, not Angs.
 * A shabad is in at most one folder.
 *
 * Stored in the user's own database (user.db), never in the bundled gurbani
 * database, which is replaced on every data update.
 */
class BookmarksRepository(database: () -> UserDatabase) {
    private val dao by lazy { database().dao() }

    val folders: Flow<List<FolderSummary>> get() = dao.folders()
    val count: Flow<Int> get() = dao.count()

    fun folder(id: Long): Flow<FolderEntity?> = dao.folder(id)
    fun bookmarksIn(folderId: Long): Flow<List<BookmarkEntity>> = dao.bookmarksIn(folderId)
    fun latest(limit: Int): Flow<List<BookmarkInFolder>> = dao.latest(limit)

    /** The shabad's bookmark, or null if it isn't bookmarked. */
    fun bookmark(shabadId: String): Flow<BookmarkEntity?> = dao.bookmark(shabadId)

    /** The color offered for a new folder: the one after the last folder made. */
    suspend fun nextFolderColor(): Int = (dao.counter(NEXT_FOLDER_COLOR) ?: 0) % FOLDER_COLOR_COUNT

    /** Makes a folder in [color] (0-6, the rainbow) and returns its ID. */
    suspend fun createFolder(name: String, color: Int): Long =
        dao.createFolder(cleanName(name), color.mod(FOLDER_COLOR_COUNT), System.currentTimeMillis())

    /** Renames a folder and/or changes its color. */
    suspend fun editFolder(id: Long, name: String, color: Int) =
        dao.editFolder(id, cleanName(name), color.mod(FOLDER_COLOR_COUNT))

    /** Deletes a folder and every bookmark in it. */
    suspend fun deleteFolder(id: Long) = dao.deleteFolder(id)

    suspend fun save(shabadId: String, lineId: String, folderId: Long) =
        dao.upsertBookmark(BookmarkEntity(shabadId, lineId, folderId, System.currentTimeMillis()))

    suspend fun remove(shabadId: String) = dao.removeBookmark(shabadId)

    suspend fun move(shabadId: String, folderId: Long) = dao.moveBookmark(shabadId, folderId)

    companion object {
        const val MAX_NAME_LENGTH = 40

        /** One line, single spaces, at most [MAX_NAME_LENGTH] characters. */
        fun cleanName(name: String): String =
            name.replace(Regex("\\s+"), " ").trim().take(MAX_NAME_LENGTH)
    }
}
