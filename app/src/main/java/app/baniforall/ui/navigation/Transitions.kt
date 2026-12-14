package app.baniforall.ui.navigation

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.navigation3.runtime.NavEntryDecorator
import androidx.navigation3.ui.LocalNavAnimatedContentScope

// Screen-to-screen motion. Opening a page slides it in from the right edge,
// over the current page, which drifts a quarter-screen left and dims (the
// way Google's and Samsung's apps open pages). Going back is the exact
// reverse, so the back button, a back swipe (predictive back, below) and
// opening all move along the same path. Short durations matter: while a
// transition runs, the screen that's leaving is still on screen and can catch
// taps meant for the one arriving.
//
// Opening and the back button move the pages themselves, by fractions of a
// pixel ([NavSlide]). Compose's own slides move in whole pixels, and in the
// slow end of the emphasized curve that showed: steps of 4, 4, 2, 2, 2, 1 px
// a frame at 120 Hz made text sliding in look jittery as it settled (owner,
// Dec 2026). Going back the slow end happens off the right edge, unseen.
// The durations and curves follow Samsung's (see OPEN_DURATION).

// Timing and curves measured from Samsung's own Settings app on the owner's
// Galaxy S25+ (a 120 Hz screen recording, Dec 14, 2026; each fitted to
// within ~4 px over the whole slide, two openings and two closings agreeing):
// opening takes 450 ms, the back button 410 ms, both starting at full speed
// and then gliding to a stop. Our first timing (300 ms, Material's emphasized
// curve, which eases in first) felt rushed and showed its last steps.
// Most of the distance is covered in the first ~120 ms, so the page is
// usable early; the rest is the glide.
internal const val OPEN_DURATION = 450
internal val OpenEasing = CubicBezierEasing(0.2f, 0.6f, 0.05f, 1f)
internal const val BACK_DURATION = 410
internal val BackEasing = CubicBezierEasing(0.2f, 0.4f, 0.05f, 1f)

/** How far the page underneath moves: a quarter of the screen ("parallax"). */
private const val PARALLAX = 4

/** How visible the page underneath stays while covered: dimmed, more in dark mode. */
private fun dimAlpha(darkTheme: Boolean) = if (darkTheme) 0.4f else 0.7f

/** Which motion a page change is playing. */
enum class NavMotionKind { Forward, Back, PredictiveBack }

/**
 * The motion starting now, set by NavDisplay's transition specs as each page
 * change begins, and read by [NavSlide] on each page. A plain field, not
 * Compose state: each page reads it once when its own transition starts.
 */
class NavMotion {
    var kind: NavMotionKind = NavMotionKind.Forward
}

/** Opening a page: it slides in from the right, over the current one ([NavSlide] moves both). */
fun forwardTransition(darkTheme: Boolean): ContentTransform =
    EnterTransition.None
        .togetherWith(fadeOut(tween(OPEN_DURATION, easing = OpenEasing), targetAlpha = dimAlpha(darkTheme)))
        .apply {
            // The arriving page slides over the one it covers.
            targetContentZIndex = 1f
        }

/** Going back with the back button: the exact reverse ([NavSlide] moves both). */
fun backTransition(darkTheme: Boolean): ContentTransform =
    fadeIn(tween(BACK_DURATION, easing = BackEasing), initialAlpha = dimAlpha(darkTheme))
        .togetherWith(ExitTransition.None)
        .apply {
            // Keep the page being dismissed above the one it reveals.
            targetContentZIndex = -1f
        }

/**
 * Moves a page along with opening and the back button, by fractions of a pixel
 * (a graphics layer, so nothing is laid out again). Where it starts and ends
 * depends on the motion, read once as the page's transition starts; a back
 * swipe is left to [predictiveBackTransition]'s own slides.
 *
 * Its animation is part of the page's own enter/exit transition, so the page
 * stays on screen until it has finished moving.
 */
@Composable
fun NavSlide(motion: NavMotion, content: @Composable () -> Unit) {
    val transition = LocalNavAnimatedContentScope.current.transition
    val kind = remember(transition.targetState) { motion.kind }
    val offset by transition.animateFloat(
        transitionSpec = {
            if (kind == NavMotionKind.Forward) tween(OPEN_DURATION, easing = OpenEasing)
            else tween(BACK_DURATION, easing = BackEasing)
        },
        label = "page slide",
    ) { state ->
        // A fraction of the page's width.
        when (state) {
            EnterExitState.PreEnter -> when (kind) {
                NavMotionKind.Forward -> 1f
                NavMotionKind.Back -> -1f / PARALLAX
                NavMotionKind.PredictiveBack -> 0f
            }
            EnterExitState.Visible -> 0f
            EnterExitState.PostExit -> when (kind) {
                NavMotionKind.Forward -> -1f / PARALLAX
                NavMotionKind.Back -> 1f
                NavMotionKind.PredictiveBack -> 0f
            }
        }
    }
    Box(Modifier.fillMaxSize().graphicsLayer { translationX = offset * size.width }) {
        content()
    }
}

/**
 * Whether this page is at rest: false while it slides in, out or back into
 * view. Search waits for it before raising the system keyboard: rising
 * during the slide, the keyboard resized the page on every frame of it,
 * which made opening search in English jittery (Gurmukhi's keypad is part
 * of the page and slides in with it).
 */
@Composable
fun pageSettled(): Boolean {
    val transition = LocalNavAnimatedContentScope.current.transition
    return transition.currentState == EnterExitState.Visible && transition.targetState == EnterExitState.Visible
}

/** Wraps every page in [NavSlide]. */
fun <T : Any> navSlideDecorator(motion: NavMotion): NavEntryDecorator<T> =
    NavEntryDecorator(decorate = { entry -> NavSlide(motion) { entry.Content() } })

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
