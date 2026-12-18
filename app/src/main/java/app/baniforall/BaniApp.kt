package app.baniforall

import app.baniforall.data.BackupRepository
import android.app.Application
import java.io.File
import app.baniforall.data.BookmarksRepository
import app.baniforall.data.GurbaniRepository
import app.baniforall.data.HistoryRepository
import app.baniforall.data.SettingsRepository
import app.baniforall.data.TrackRepository
import app.baniforall.data.TranslationsRepository
import app.baniforall.data.user.UserDatabase

/**
 * Created once when the app process starts, before any screen. It holds
 * app-wide objects so every screen shares one repository (and one database).
 * This is hand-written dependency injection; a library like Hilt automates it.
 */
class BaniApp : Application() {
    val repository by lazy { GurbaniRepository(this) }
    val settings by lazy { SettingsRepository(this) }
    val history by lazy { HistoryRepository(this) }
    val bookmarks by lazy { BookmarksRepository { UserDatabase.open(this) } }
    val track by lazy { TrackRepository { UserDatabase.open(this) } }
    val backup by lazy { BackupRepository({ UserDatabase.open(this) }, settings, history, BuildConfig.VERSION_NAME) }
    // noBackupFilesDir: out of Android's phone backup (big files, downloadable again).
    val translations by lazy { TranslationsRepository(File(noBackupFilesDir, "translations")) }
}
