package app.baniforall.ui.navigation

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith

// Screen-to-screen motion. Opening a page slides it in from the right edge,
// over the current page, which drifts a quarter-screen left and dims (the
// way Google's and Samsung's apps open pages). Going back is the exact
// reverse, so the back button, a back swipe (predictive back, below) and
// opening all move along the same path. Short durations matter: while a
// transition runs, the screen that's leaving is still on screen and can catch
// taps meant for the one arriving.

private const val DURATION = 300
// Material's "emphasized" curve: quick start, long gentle settle.
private val Emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)

/** How far the page underneath moves: a quarter of the screen ("parallax"). */
private const val PARALLAX = 4

/** How visible the page underneath stays while covered: dimmed, more in dark mode. */
private fun dimAlpha(darkTheme: Boolean) = if (darkTheme) 0.4f else 0.7f

/**
 * Opening a page waits this long before it moves. The new page is built
 * (composed and laid out) in its first frame, and settings-style pages
 * (Settings, Nitnem, More banis, Bookmarks, Track) build all their content
 * at once: that took longer than a frame, so the slide's first frames were
 * dropped and the page jumped instead of gliding. Readers didn't show it:
 * their first frame is just a spinner. Waiting a few frames lets the page
 * build off-screen; the slide then has nothing else to do. Going back needs
 * no wait: the page underneath already exists.
 */
private const val OPEN_DELAY = 40

/** Opening a page: it slides in from the right, over the current one (after [OPEN_DELAY]). */
fun forwardTransition(darkTheme: Boolean): ContentTransform =
    slideInHorizontally(tween(DURATION, OPEN_DELAY, Emphasized)) { width -> width }
        .togetherWith(
            slideOutHorizontally(tween(DURATION, OPEN_DELAY, Emphasized)) { width -> -width / PARALLAX } +
                fadeOut(tween(DURATION, OPEN_DELAY, Emphasized), targetAlpha = dimAlpha(darkTheme))
        ).apply {
            // The arriving page slides over the one it covers.
            targetContentZIndex = 1f
        }

/** Going back with the back button or a completed swipe: the exact reverse. */
fun backTransition(darkTheme: Boolean): ContentTransform =
    (slideInHorizontally(tween(DURATION, easing = Emphasized)) { width -> -width / PARALLAX } +
        fadeIn(tween(DURATION, easing = Emphasized), initialAlpha = dimAlpha(darkTheme)))
        .togetherWith(
            slideOutHorizontally(tween(DURATION, easing = Emphasized)) { width -> width }
        ).apply {
            // Keep the page being dismissed above the one it reveals.
            targetContentZIndex = -1f
        }

// --- Predictive back --------------------------------------------------------
//
// The current page always slides out to the right, whichever edge the swipe
// started from (as in Google's and Samsung's apps), while the page beneath
// slides in from the left (a quarter-screen of "parallax") and brightens as
// it's uncovered. No shrinking.
//
// Navigation 3 scrubs this animation with the gesture: finger progress p (0 at
// the edge, 1 across the whole screen) shows the animation at time
// p × PB_DURATION. Linear easing makes the page's movement match the finger.
// On release, the rest of the timeline plays, so a short PB_DURATION also makes
// a quick back flick finish quickly.

private const val PB_DURATION = 250
/** How many times faster than the gesture the page slides. */
private const val SPEED = 2

/** @param darkTheme how strongly to dim the revealed page while it's covered. */
fun predictiveBackTransition(darkTheme: Boolean): ContentTransform {
    val dimAlpha = dimAlpha(darkTheme)

    // Speed: the current page travels SPEED screen-widths over the full gesture,
    // so it moves SPEED× as fast as the gesture and is off-screen at 1/SPEED of
    // it. The revealed page finishes its slide and brightening at the same
    // point (half the timeline), so both pages stay in step.
    val revealed = PB_DURATION / SPEED

    val enter =
        slideInHorizontally(tween(revealed, easing = LinearEasing)) { width -> -width / PARALLAX } +
            fadeIn(tween(revealed, easing = LinearEasing), initialAlpha = dimAlpha)
    val exit =
        slideOutHorizontally(tween(PB_DURATION, easing = LinearEasing)) { width -> width * SPEED }

    return enter.togetherWith(exit).apply {
        // Keep the page being dismissed above the one it reveals.
        targetContentZIndex = -1f
    }
}
