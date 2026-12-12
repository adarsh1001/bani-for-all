package app.baniforall.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.max

/*
 * One-handed page titles (home, Settings, Appearance), after Samsung's One UI:
 * a page opens with its title large and centered in a tall empty header, so
 * the content starts lower, within thumb reach. Scrolling moves the big title
 * up under the top bar, and the small title fades into the bar at the top left.
 *
 * The big title is the first item of the page's scrolling content, not part
 * of the top bar: Material's large top bar pins its title to the bottom left
 * and can't center it.
 */

/** Links a page's [BigTitle] to the small title in its top bar. */
@Stable
class BigTitleState {
    /** 0 while the big title is clear of the top bar, 1 once it has scrolled under it. */
    var collapsed by mutableFloatStateOf(0f)
        internal set
}

@Composable
fun rememberBigTitleState(): BigTitleState = remember { BigTitleState() }

/**
 * The first item's visible top sits this far down the screen: 34.1%, where
 * Samsung's Settings app starts its first card (owner's request, measured on
 * a Galaxy S25+: 799px of 2340). Samsung centers its title the same way we
 * do, so the title lands where Samsung's does too. A share of the height, so
 * it looks the same on any phone. (Was 27.5%, from an earlier mockup.)
 */
private const val CONTENT_TOP_FRACTION = 799f / 2340f

/**
 * The page title, large and centered: horizontally, and vertically halfway
 * between the top of the screen and the top of the first item below it.
 *
 * Measured from the top of the screen, the first item's visible top is at
 * [CONTENT_TOP_FRACTION] of the screen's height on every page: this item
 * ends [firstItemInset] above that, since the first item has that much empty
 * space at its top (e.g. the settings pages' 8dp top padding).
 *
 * @param topBarBottom where this item starts: below the status bar and top bar
 *   (the Scaffold's top padding).
 * @param spacingAfter space the list adds after this item (its arrangement),
 *   so the next item still starts at the header's bottom.
 * @param firstItemInset empty space at the top of the first item before what
 *   you see, e.g. a heading's top padding.
 */
@Composable
fun BigTitle(
    title: String,
    state: BigTitleState,
    topBarBottom: Dp,
    spacingAfter: Dp = 0.dp,
    firstItemInset: Dp = 0.dp,
) {
    val density = LocalDensity.current
    val screenHeight = with(density) { LocalWindowInfo.current.containerSize.height.toDp() }
    val contentTop = screenHeight * CONTENT_TOP_FRACTION
    val headerBottom = contentTop - firstItemInset
    val itemHeight = headerBottom - spacingAfter - topBarBottom
    // The title's center, from the top of this item.
    val titleCenter = contentTop / 2 - topBarBottom

    // Scrolled far enough that the list dropped this item: fully collapsed.
    DisposableEffect(state) { onDispose { state.collapsed = 1f } }

    Layout(
        content = {
            Text(
                title,
                // 34sp: the size of Samsung's Settings title (owner's request,
                // measured from screenshots: 1.2x Material's 28sp headlineMedium).
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontSize = 34.sp,
                    lineHeight = 42.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
                modifier = Modifier.onGloballyPositioned { coords ->
                    // How much of the title has slid under the top bar.
                    val under = with(density) { topBarBottom.toPx() } - coords.positionInWindow().y
                    state.collapsed = (under / max(1, coords.size.height)).coerceIn(0f, 1f)
                },
            )
        },
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    ) { measurables, constraints ->
        val text = measurables.single().measure(constraints.copy(minWidth = 0, minHeight = 0))
        // Taller than planned only if the title itself doesn't fit (large text).
        val height = max(itemHeight.roundToPx(), text.height)
        val top = (titleCenter.roundToPx() - text.height / 2).coerceIn(0, height - text.height)
        layout(constraints.maxWidth, height) {
            text.place((constraints.maxWidth - text.width) / 2, top)
        }
    }
}

/** The small title in the top bar: fades in as the [BigTitle] scrolls under the bar. */
@Composable
fun SmallTitle(title: String, state: BigTitleState) {
    Text(
        title,
        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.primary,
        // Read in the draw phase only, so scrolling doesn't recompose the bar.
        modifier = Modifier.graphicsLayer { alpha = state.collapsed },
    )
}
