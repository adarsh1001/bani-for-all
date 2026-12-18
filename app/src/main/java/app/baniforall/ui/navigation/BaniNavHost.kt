package app.baniforall.ui.navigation

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import app.baniforall.ui.components.AppTextScale
import app.baniforall.ui.home.HomeScreen
import app.baniforall.ui.reader.AngScreen
import app.baniforall.ui.reader.BaniReaderScreen
import app.baniforall.ui.reader.ShabadScreen
import app.baniforall.ui.search.SearchScreen
import app.baniforall.ui.settings.AboutScreen
import app.baniforall.ui.settings.AppearanceScreen
import app.baniforall.ui.settings.BackupScreen
import app.baniforall.ui.settings.SettingsScreen
import app.baniforall.ui.settings.TranslationsScreen
import app.baniforall.data.TranslationsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import app.baniforall.ui.home.HomeActions
import app.baniforall.ui.home.OtherBanisScreen
import app.baniforall.ui.home.NitnemScreen
import app.baniforall.ui.bookmarks.BookmarksScreen
import app.baniforall.ui.bookmarks.FolderScreen
import app.baniforall.ui.track.TrackScreen
import app.baniforall.ui.maala.MaalaScreen

/**
 * The app's screens and how to move between them. The back stack is just a list
 * of route keys: add a key to open a screen, remove the last one to go back.
 *
 * @param darkTheme whether the app is showing dark colors (the theme setting,
 *   which may differ from the phone's).
 * @param appTextScale the app text size (Settings > Appearance): scales the text
 *   of every screen except the readers (banis, shabads, Angs), which have
 *   their own text settings.
 * @param openedFile a file opened with the app from elsewhere: a translation
 *   goes to Settings > Translations, anything else to Bookmarks (a shared
 *   folder); the page imports it and then calls [onOpenedFileDone].
 */
@Composable
fun BaniNavHost(
    darkTheme: Boolean,
    appTextScale: Float,
    openedFile: Uri? = null,
    onOpenedFileDone: () -> Unit = {},
) {
    val backStack = rememberNavBackStack(HomeRoute)
    // Which motion is playing, for the pages' own slide (Transitions.kt).
    val motion = remember { NavMotion() }

    val context = LocalContext.current
    var fileForBookmarks by remember { mutableStateOf<Uri?>(null) }
    var fileForTranslations by remember { mutableStateOf<Uri?>(null) }
    val openedFileDone = {
        fileForBookmarks = null
        fileForTranslations = null
        onOpenedFileDone()
    }
    LaunchedEffect(openedFile) {
        val file = openedFile ?: return@LaunchedEffect
        if (withContext(Dispatchers.IO) { isTranslationFile(context, file) }) {
            fileForTranslations = file
            backStack.goTo(TranslationsRoute)
        } else {
            fileForBookmarks = file
            backStack.goTo(BookmarksRoute)
        }
    }

    NavDisplay(
        backStack = backStack,
        onBack = { backStack.removeLastOrNull() },
        // Decorators give each screen its own saved UI state and its own
        // ViewModels, which are cleared when the screen leaves the back stack.
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator(),
            // Opening and the back button slide each page by fractions of a pixel.
            remember(motion) { navSlideDecorator(motion) },
        ),
        // Our own animations (see Transitions.kt); the library's defaults are
        // long, slow fades that leave the old screen catching taps.
        // Each also tells the pages which motion is starting.
        transitionSpec = {
            motion.kind = NavMotionKind.Forward
            forwardTransition(darkTheme)
        },
        popTransitionSpec = {
            motion.kind = NavMotionKind.Back
            backTransition(darkTheme)
        },
        // Same motion whichever edge the swipe starts from, so the edge is unused.
        predictivePopTransitionSpec = {
            motion.kind = NavMotionKind.PredictiveBack
            predictiveBackTransition(darkTheme)
        },
        entryProvider = entryProvider {
            // Every screen but the readers follows the app text size.
            entry<HomeRoute> {
                AppTextScale(appTextScale) {
                    HomeScreen(
                        HomeActions(
                            openBani = { backStack.add(BaniRoute(it)) },
                            openNitnem = { backStack.add(NitnemRoute) },
                            openOtherBanis = { backStack.add(OtherBanisRoute) },
                            openBookmarks = { backStack.add(BookmarksRoute) },
                            openProgress = { backStack.add(ProgressRoute) },
                            openSearch = { backStack.add(SearchRoute) },
                            openShabad = { shabadId, lineId -> backStack.add(ShabadRoute(shabadId, lineId)) },
                            openSettings = { backStack.add(SettingsRoute) },
                            openMaala = { backStack.add(MaalaRoute) },
                        )
                    )
                }
            }
            entry<NitnemRoute> {
                AppTextScale(appTextScale) {
                    NitnemScreen(
                        onOpenBani = { backStack.add(BaniRoute(it)) },
                        onBack = { backStack.removeLastOrNull() },
                    )
                }
            }
            entry<OtherBanisRoute> {
                AppTextScale(appTextScale) {
                    OtherBanisScreen(
                        onOpenBani = { backStack.add(BaniRoute(it)) },
                        onBack = { backStack.removeLastOrNull() },
                    )
                }
            }
            entry<BookmarksRoute> {
                AppTextScale(appTextScale) {
                    BookmarksScreen(
                        onOpenFolder = { backStack.add(FolderRoute(it.id, it.name)) },
                        onOpenSearch = { backStack.add(SearchRoute) },
                        onBack = { backStack.removeLastOrNull() },
                        openedFile = fileForBookmarks,
                        onOpenedFileDone = openedFileDone,
                    )
                }
            }
            entry<FolderRoute> { route ->
                AppTextScale(appTextScale) {
                    FolderScreen(
                        folderId = route.folderId,
                        initialName = route.name,
                        onOpenShabad = { shabadId, lineId -> backStack.add(ShabadRoute(shabadId, lineId)) },
                        onBack = { backStack.removeLastOrNull() },
                    )
                }
            }
            entry<ProgressRoute> {
                AppTextScale(appTextScale) {
                    TrackScreen(onBack = { backStack.removeLastOrNull() })
                }
            }
            // Its own fixed sizes, like the readers: not scaled by the app text size.
            entry<MaalaRoute> {
                MaalaScreen(onBack = { backStack.removeLastOrNull() })
            }
            entry<SettingsRoute> {
                AppTextScale(appTextScale) {
                    SettingsScreen(
                        onBack = { backStack.removeLastOrNull() },
                        onOpenAppearance = { backStack.add(AppearanceRoute) },
                        onOpenTranslations = { backStack.add(TranslationsRoute) },
                        onOpenBackup = { backStack.add(BackupRoute) },
                        onOpenAbout = { backStack.add(AboutRoute) },
                    )
                }
            }
            entry<AppearanceRoute> {
                AppTextScale(appTextScale) {
                    AppearanceScreen(onBack = { backStack.removeLastOrNull() })
                }
            }
            entry<BackupRoute> {
                AppTextScale(appTextScale) {
                    BackupScreen(onBack = { backStack.removeLastOrNull() })
                }
            }
            entry<TranslationsRoute> {
                AppTextScale(appTextScale) {
                    TranslationsScreen(
                        onBack = { backStack.removeLastOrNull() },
                        openedFile = fileForTranslations,
                        onOpenedFileDone = openedFileDone,
                    )
                }
            }
            entry<AboutRoute> {
                AppTextScale(appTextScale) {
                    AboutScreen(onBack = { backStack.removeLastOrNull() })
                }
            }
            entry<SearchRoute> {
                AppTextScale(appTextScale) {
                    SearchScreen(
                        onBack = { backStack.removeLastOrNull() },
                        onOpenShabad = { shabadId, lineId -> backStack.add(ShabadRoute(shabadId, lineId)) },
                        onOpenAng = { sourceId, ang -> backStack.add(AngRoute(sourceId, ang)) },
                    )
                }
            }
            // The readers (Ang, bani, shabad) are left at 1x: their text follows
            // the reader's own settings (Aa) only.
            entry<AngRoute> { route ->
                AngScreen(
                    sourceId = route.sourceId,
                    startAng = route.ang,
                    onBack = { backStack.removeLastOrNull() },
                    onOpenTranslations = { backStack.add(TranslationsRoute) },
                )
            }
            entry<BaniRoute> { route ->
                BaniReaderScreen(
                    baniId = route.baniId,
                    onBack = { backStack.removeLastOrNull() },
                    onOpenTranslations = { backStack.add(TranslationsRoute) },
                )
            }
            entry<ShabadRoute> { route ->
                ShabadScreen(
                    shabadId = route.shabadId,
                    highlightLineId = route.highlightLineId,
                    onBack = { backStack.removeLastOrNull() },
                    onOpenTranslations = { backStack.add(TranslationsRoute) },
                )
            }
        },
    )
}

/**
 * Back to [route] if it's open already (a page can't be in the stack twice),
 * else on top, so Back returns to what was being read.
 */
internal fun MutableList<NavKey>.goTo(route: NavKey) {
    val open = indexOf(route)
    if (open < 0) add(route)
    else while (lastIndex > open) removeAt(lastIndex)
}

internal fun MutableList<NavKey>.goToBookmarks() = goTo(BookmarksRoute)

/**
 * Whether an opened file is for Translations rather than Bookmarks. Shared
 * folders are JSON, so they start with "{"; our translations are SQLite. Any
 * other file goes to Translations too, which refuses it with a message
 * (Bookmarks would say "Couldn’t read that file", less helpful there).
 */
internal fun isTranslationFile(context: Context, file: Uri): Boolean {
    val head = runCatching {
        context.contentResolver.openInputStream(file)!!.use { input ->
            val buffer = ByteArray(16)
            var read = 0
            while (read < buffer.size) {
                val n = input.read(buffer, read, buffer.size - read)
                if (n < 0) break
                read += n
            }
            buffer.copyOf(read)
        }
    }.getOrNull() ?: return false // unreadable: Bookmarks says so, as before
    if (TranslationsRepository.looksLikeSqlite(head)) return true
    val text = head.toString(Charsets.UTF_8).trimStart('\uFEFF', ' ', '\n', '\r', '\t')
    return !text.startsWith("{")
}
