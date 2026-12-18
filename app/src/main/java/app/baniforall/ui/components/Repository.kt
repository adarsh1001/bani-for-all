package app.baniforall.ui.components

import app.baniforall.data.BackupRepository
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.baniforall.BaniApp
import app.baniforall.data.BookmarksRepository
import app.baniforall.data.GurbaniRepository
import app.baniforall.data.HistoryRepository
import app.baniforall.data.ReaderSettings
import app.baniforall.data.SettingsRepository
import app.baniforall.data.TrackRepository
import app.baniforall.data.TranslationsRepository

/** The app-wide repository, for creating ViewModels inside composables. */
@Composable
fun repository(): GurbaniRepository = (LocalContext.current.applicationContext as BaniApp).repository

@Composable
fun historyRepository(): HistoryRepository = (LocalContext.current.applicationContext as BaniApp).history

@Composable
fun bookmarksRepository(): BookmarksRepository = (LocalContext.current.applicationContext as BaniApp).bookmarks

@Composable
fun trackRepository(): TrackRepository = (LocalContext.current.applicationContext as BaniApp).track

@Composable
fun backupRepository(): BackupRepository = (LocalContext.current.applicationContext as BaniApp).backup

@Composable
fun translationsRepository(): TranslationsRepository = (LocalContext.current.applicationContext as BaniApp).translations

@Composable
fun settingsRepository(): SettingsRepository = (LocalContext.current.applicationContext as BaniApp).settings

/**
 * The current reader settings, or null for the moment before they are read
 * from disk. Waiting for them avoids a visible jump from the default text size.
 */
@Composable
fun readerSettings(): State<ReaderSettings?> =
    settingsRepository().reader.collectAsStateWithLifecycle(initialValue = null)
