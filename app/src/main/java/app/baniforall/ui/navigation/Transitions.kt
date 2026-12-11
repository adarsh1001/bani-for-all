package app.baniforall.ui.navigation

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith

// Screen-to-screen motion, following Material Design's "shared axis" pattern:
// screens slide a short distance along the X axis while cross-fading. Short
// durations matter: while a transition runs, the screen that's leaving is still
// on screen and can catch taps meant for the one arriving.

private const val DURATION = 300
// The outgoing screen fades out quickly, then the incoming one fades in. They
// never sit half-transparent on top of each other.
private const val FADE_OUT = 90
private val Emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)

/** Opening a screen: the new one comes in from the right. */
fun forwardTransition(): ContentTransform =
    (slideInHorizontally(tween(DURATION, easing = Emphasized)) { it / 10 } +
        fadeIn(tween(DURATION - FADE_OUT, delayMillis = FADE_OUT, easing = LinearOutSlowInEasing)))
        .togetherWith(
            slideOutHorizontally(tween(DURATION, easing = Emphasized)) { -it / 10 } +
                fadeOut(tween(FADE_OUT, easing = FastOutLinearInEasing))
        )

/** Going back with the back button or a completed swipe: the mirror image. */
fun backTransition(): ContentTransform =
    (slideInHorizontally(tween(DURATION, easing = Emphasized)) { -it / 10 } +
        fadeIn(tween(DURATION - FADE_OUT, delayMillis = FADE_OUT, easing = LinearOutSlowInEasing)))
        .togetherWith(
            slideOutHorizontally(tween(DURATION, easing = Emphasized)) { it / 10 } +
                fadeOut(tween(FADE_OUT, easing = FastOutLinearInEasing))
        )

// --- Predictive back --------------------------------------------------------
//
// The current page slides out through the edge the swipe started from, while
// the page beneath slides in from the opposite side (a quarter-screen of
// "parallax") and brightens as it's uncovered. No shrinking.
//
// Navigation 3 scrubs this animation with the gesture: finger progress p (0 at
// the edge, 1 across the whole screen) shows the animation at time
// p × PB_DURATION. Linear easing makes the page's movement match the finger.
// On release, the rest of the timeline plays, so a short PB_DURATION also makes
// a quick back flick finish quickly.

private const val PB_DURATION = 250
/** How many times faster than the gesture the page slides. */
private const val SPEED = 2

/**
 * @param swipeEdge which screen edge the swipe started from (0 = left, 1 = right).
 * @param darkTheme how strongly to dim the revealed page while it's covered.
 */
fun predictiveBackTransition(swipeEdge: Int, darkTheme: Boolean): ContentTransform {
    // The current page leaves through the edge the swipe started from, and the
    // page beneath slides in from the opposite side. Left-edge swipe: current
    // page moves left, the revealed page comes in from the right.
    val direction = if (swipeEdge == 1) 1 else -1
    val dimAlpha = if (darkTheme) 0.4f else 0.7f

    // Speed: the current page travels SPEED screen-widths over the full gesture,
    // so it moves SPEED× as fast as the gesture and is off-screen at 1/SPEED of
    // it. The revealed page finishes its slide and brightening at the same
    // point (half the timeline), so both pages stay in step.
    val revealed = PB_DURATION / SPEED

    val enter =
        slideInHorizontally(tween(revealed, easing = LinearEasing)) { width -> -direction * width / 4 } +
            fadeIn(tween(revealed, easing = LinearEasing), initialAlpha = dimAlpha)
    val exit =
        slideOutHorizontally(tween(PB_DURATION, easing = LinearEasing)) { width -> direction * width * SPEED }

    return enter.togetherWith(exit).apply {
        // Keep the page being dismissed above the one it reveals.
        targetContentZIndex = -1f
    }
}
