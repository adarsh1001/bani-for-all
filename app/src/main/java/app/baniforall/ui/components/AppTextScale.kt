package app.baniforall.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp

/*
 * The app text size setting (Settings > Appearance): 1x, 1.15x or 1.3x for every
 * screen except the reader, which has its own text settings.
 *
 * Every text size in Compose is in sp, and sp becomes pixels through
 * LocalDensity. Swapping in a density whose sp are bigger scales all text on
 * a screen (headings, buttons, chips, gurbani) without touching each screen.
 * Sizes in dp (icons, padding, the Gurmukhi keypad's keys) don't change.
 *
 * Not quite in proportion: ScaledTextDensity's own conversion is, but Text
 * takes only its density and font scale, and enlarges big text less than small
 * text, as Android does at larger font sizes. See drawnDensity (SharpText.kt)
 * for the size really drawn.
 */

/** The density outside [AppTextScale], so a part of the screen can opt out. */
private val LocalUnscaledDensity = staticCompositionLocalOf<Density?> { null }

/** Scales all text inside [content] by [scale]. At 1x it changes nothing. */
@Composable
fun AppTextScale(scale: Float, content: @Composable () -> Unit) {
    val base = LocalDensity.current
    val scaled = remember(base, scale) { if (scale == 1f) base else ScaledTextDensity(base, scale) }
    CompositionLocalProvider(
        LocalDensity provides scaled,
        LocalUnscaledDensity provides base,
        content = content,
    )
}

/** Undoes [AppTextScale] inside [content]: the Gurmukhi keypad keeps its size. */
@Composable
fun WithoutAppTextScale(content: @Composable () -> Unit) {
    val base = LocalUnscaledDensity.current ?: LocalDensity.current
    CompositionLocalProvider(LocalDensity provides base, content = content)
}

/**
 * How much taller one line of [style] is because of the app text size: 0 at 1x.
 * For boxes with a fixed height, such as top bars, so they can grow to fit.
 */
@Composable
fun appTextGrowth(style: TextStyle): Dp {
    val base = LocalUnscaledDensity.current ?: return 0.dp
    val scaled = LocalDensity.current
    return with(scaled) { style.lineHeight.toDp() } - with(base) { style.lineHeight.toDp() }
}

/**
 * [base] with text [scale] times bigger. sp -> dp goes through [base] first, so
 * Android's own font size setting (including its non-linear scaling of large
 * text on Android 14+) still applies, and then our factor on top.
 */
private class ScaledTextDensity(private val base: Density, private val scale: Float) : Density {
    override val density: Float get() = base.density
    override val fontScale: Float get() = base.fontScale * scale
    override fun TextUnit.toDp(): Dp = with(base) { this@toDp.toDp() } * scale
    override fun Dp.toSp(): TextUnit = with(base) { (this@toSp / scale).toSp() }
}
