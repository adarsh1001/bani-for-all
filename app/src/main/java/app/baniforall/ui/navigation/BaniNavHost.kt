package app.baniforall.ui.navigation

import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import app.baniforall.ui.home.HomeScreen
import app.baniforall.ui.reader.AngScreen
import app.baniforall.ui.reader.BaniReaderScreen
import app.baniforall.ui.reader.ShabadScreen
import app.baniforall.ui.search.SearchScreen
import app.baniforall.ui.settings.AboutScreen
import app.baniforall.ui.settings.AppearanceScreen
import app.baniforall.ui.settings.SettingsScreen

/**
 * The app's screens and how to move between them. The back stack is just a list
 * of route keys: add a key to open a screen, remove the last one to go back.
 *
 * @param darkTheme whether the app is showing dark colors (the theme setting,
 *   which may differ from the phone's).
 */
@Composable
fun BaniNavHost(darkTheme: Boolean) {
    val backStack = rememberNavBackStack(HomeRoute)

    NavDisplay(
        backStack = backStack,
        onBack = { backStack.removeLastOrNull() },
        // Decorators give each screen its own saved UI state and its own
        // ViewModels, which are cleared when the screen leaves the back stack.
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator(),
        ),
        // Our own animations (see Transitions.kt); the library's defaults are
        // long, slow fades that leave the old screen catching taps.
        transitionSpec = { forwardTransition() },
        popTransitionSpec = { backTransition() },
        // Same motion whichever edge the swipe starts from, so the edge is unused.
        predictivePopTransitionSpec = { predictiveBackTransition(darkTheme) },
        entryProvider = entryProvider {
            entry<HomeRoute> {
                HomeScreen(
                    onOpenBani = { backStack.add(BaniRoute(it)) },
                    onOpenSearch = { backStack.add(SearchRoute) },
                    onOpenSettings = { backStack.add(SettingsRoute) },
                )
            }
            entry<SettingsRoute> {
                SettingsScreen(
                    onBack = { backStack.removeLastOrNull() },
                    onOpenAppearance = { backStack.add(AppearanceRoute) },
                    onOpenAbout = { backStack.add(AboutRoute) },
                )
            }
            entry<AppearanceRoute> {
                AppearanceScreen(onBack = { backStack.removeLastOrNull() })
            }
            entry<AboutRoute> {
                AboutScreen(onBack = { backStack.removeLastOrNull() })
            }
            entry<SearchRoute> {
                SearchScreen(
                    onBack = { backStack.removeLastOrNull() },
                    onOpenShabad = { shabadId, lineId -> backStack.add(ShabadRoute(shabadId, lineId)) },
                    onOpenAng = { sourceId, ang -> backStack.add(AngRoute(sourceId, ang)) },
                )
            }
            entry<AngRoute> { route ->
                AngScreen(
                    sourceId = route.sourceId,
                    startAng = route.ang,
                    onBack = { backStack.removeLastOrNull() },
                )
            }
            entry<BaniRoute> { route ->
                BaniReaderScreen(baniId = route.baniId, onBack = { backStack.removeLastOrNull() })
            }
            entry<ShabadRoute> { route ->
                ShabadScreen(
                    shabadId = route.shabadId,
                    highlightLineId = route.highlightLineId,
                    onBack = { backStack.removeLastOrNull() },
                )
            }
        },
    )
}
