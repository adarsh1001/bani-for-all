package app.baniforall.ui.components

import android.app.Activity
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

/**
 * Hides the status bar (clock, notification icons) while this is on screen,
 * so nothing distracts from the gurbani. Used by the readers. Only the status
 * bar: the navigation bar stays, so a back swipe works on the first try (in
 * full-screen mode the first swipe would only bring the bars back). Swiping
 * down from the top edge shows the status bar for a moment.
 *
 * Top bars keep the status bar's space anyway ([TopBarInsets]), so titles
 * never move up into the notch.
 */
@Composable
fun HideStatusBar() {
    val view = LocalView.current
    DisposableEffect(view) {
        val window = (view.context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.statusBars())
        onDispose { controller?.show(WindowInsetsCompat.Type.statusBars()) }
    }
}

/**
 * Insets for every top bar: exactly Material's default (system bars plus the
 * display cutout, top and sides; `TopAppBarDefaults.windowInsets`), plus the
 * status bar's height even while it's hidden. With the status bar showing
 * (home, search, settings) this is identical to the default.
 * The reader hides it; without this its title would jump up under the notch,
 * and pages underneath (seen during a back swipe) would shift when it returns.
 */
@OptIn(ExperimentalLayoutApi::class)
val TopBarInsets: WindowInsets
    @Composable get() = WindowInsets.systemBars
        .union(WindowInsets.displayCutout)
        .union(WindowInsets.statusBarsIgnoringVisibility)
        .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
