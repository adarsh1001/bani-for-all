package app.baniforall.ui.navigation

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import app.baniforall.data.TranslationsRepository
import app.baniforall.ui.bookmarks.BookmarksScreen
import app.baniforall.ui.bookmarks.FolderScreen
import app.baniforall.ui.components.AppTextScale
import app.baniforall.ui.home.HomeActions
import app.baniforall.ui.home.HomeScreen
import app.baniforall.ui.home.NitnemScreen
import app.baniforall.ui.home.OtherBanisScreen
import app.baniforall.ui.maala.MaalaScreen
import app.baniforall.ui.reader.AngScreen
import app.baniforall.ui.reader.BaniReaderScreen
import app.baniforall.ui.reader.ShabadScreen
import app.baniforall.ui.search.SearchScreen
import app.baniforall.ui.settings.AboutScreen
import app.baniforall.ui.settings.AppearanceScreen
import app.baniforall.ui.settings.BackupScreen
import app.baniforall.ui.settings.SettingsScreen
import app.baniforall.ui.settings.TranslationsScreen
import app.baniforall.ui.track.TrackScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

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

    // As state, so pages already open follow a change at once (see page below).
    val textScale = rememberUpdatedState(appTextScale)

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

    val back: () -> Unit = { backStack.removeLastOrNull() }
    val openBani: (String) -> Unit = { backStack.add(BaniRoute(it)) }
    val openShabad: (String, String) -> Unit = { shabadId, lineId -> backStack.add(ShabadRoute(shabadId, lineId)) }
    val openSearch: () -> Unit = { backStack.add(SearchRoute) }
    val openTranslations: () -> Unit = { backStack.add(TranslationsRoute) }

    NavDisplay(
        backStack = backStack,
        onBack = back,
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
            // Every screen but the readers (and the maala) follows the app text size.
            page<HomeRoute>(textScale) {
                HomeScreen(
                    HomeActions(
                        openBani = openBani,
                        openNitnem = { backStack.add(NitnemRoute) },
                        openOtherBanis = { backStack.add(OtherBanisRoute) },
                        openBookmarks = { backStack.add(BookmarksRoute) },
                        openProgress = { backStack.add(ProgressRoute) },
                        openSearch = openSearch,
                        openShabad = openShabad,
                        openSettings = { backStack.add(SettingsRoute) },
                        openMaala = { backStack.add(MaalaRoute) },
                    )
                )
            }
            page<NitnemRoute>(textScale) {
                NitnemScreen(
                    onOpenBani = openBani,
                    onBack = back,
                )
            }
            page<OtherBanisRoute>(textScale) {
                OtherBanisScreen(
                    onOpenBani = openBani,
                    onBack = back,
                )
            }
            page<BookmarksRoute>(textScale) {
                BookmarksScreen(
                    onOpenFolder = { backStack.add(FolderRoute(it.id, it.name)) },
                    onOpenSearch = openSearch,
                    onBack = back,
                    openedFile = fileForBookmarks,
                    onOpenedFileDone = openedFileDone,
                )
            }
            page<FolderRoute>(textScale) { route ->
                FolderScreen(
                    folderId = route.folderId,
                    initialName = route.name,
                    onOpenShabad = openShabad,
                    onBack = back,
                )
            }
            page<ProgressRoute>(textScale) {
                TrackScreen(onBack = back)
            }
            // Its own fixed sizes, like the readers: not scaled by the app text size.
            entry<MaalaRoute> {
                MaalaScreen(onBack = back)
            }
            page<SettingsRoute>(textScale) {
                SettingsScreen(
                    onBack = back,
                    onOpenAppearance = { backStack.add(AppearanceRoute) },
                    onOpenTranslations = openTranslations,
                    onOpenBackup = { backStack.add(BackupRoute) },
                    onOpenAbout = { backStack.add(AboutRoute) },
                )
            }
            page<AppearanceRoute>(textScale) {
                AppearanceScreen(onBack = back)
            }
            page<BackupRoute>(textScale) {
                BackupScreen(onBack = back)
            }
            page<TranslationsRoute>(textScale) {
                TranslationsScreen(
                    onBack = back,
                    openedFile = fileForTranslations,
                    onOpenedFileDone = openedFileDone,
                )
            }
            page<AboutRoute>(textScale) {
                AboutScreen(onBack = back)
            }
            page<SearchRoute>(textScale) {
                SearchScreen(
                    onBack = back,
                    onOpenShabad = openShabad,
                    onOpenAng = { sourceId, ang -> backStack.add(AngRoute(sourceId, ang)) },
                )
            }
            // The readers (Ang, bani, shabad) are left at 1x: their text follows
            // the reader's own settings (⋮) only.
            entry<AngRoute> { route ->
                AngScreen(
                    sourceId = route.sourceId,
                    startAng = route.ang,
                    onBack = back,
                    onOpenTranslations = openTranslations,
                )
            }
            entry<BaniRoute> { route ->
                BaniReaderScreen(
                    baniId = route.baniId,
                    onBack = back,
                    onOpenTranslations = openTranslations,
                )
            }
            entry<ShabadRoute> { route ->
                ShabadScreen(
                    shabadId = route.shabadId,
                    highlightLineId = route.highlightLineId,
                    onBack = back,
                    onOpenTranslations = openTranslations,
                )
            }
        },
    )
}

/**
 * A screen whose text follows the app text size ([scale]). The size comes as
 * state, read as the page draws: NavDisplay keeps an open page's content as it
 * was first made, so a plain number would change only on reopening the page.
 */
internal inline fun <reified T : NavKey> EntryProviderScope<NavKey>.page(
    scale: State<Float>,
    noinline content: @Composable (T) -> Unit,
) = entry<T> { route -> AppTextScale(scale.value) { content(route) } }

/**
 * Back to [route] if it's open already (a page can't be in the stack twice),
 * else on top, so Back returns to what was being read.
 */
internal fun MutableList<NavKey>.goTo(route: NavKey) {
    val open = indexOf(route)
    if (open < 0) add(route)
    else while (lastIndex > open) removeAt(lastIndex)
}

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
