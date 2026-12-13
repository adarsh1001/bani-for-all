package app.baniforall.ui.maala

import android.app.Activity
import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.baniforall.R
import app.baniforall.ui.components.settingsRepository
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/*
 * Simran maala (home page, the maala icon beside Settings; owner's idea,
 * design C of the mockups "Simran maala: 3 designs" on the keypad canvas):
 * a 27-bead hand maala, white on pure black whatever the theme, full
 * screen (no status or navigation bar), screen kept on. The thumb pulls one
 * bead down at a time in the strip to the maala's right: only downward,
 * one bead per pull however far the thumb goes. Each bead clicks (a heavy
 * vibration) and ticks (our own sound, res/raw/bead_tick_high.wav from
 * tools/sound/bead_tick.py); a finished round clicks twice. The count
 * starts from 0 every time the page opens (owner); nothing is saved but the
 * sound on/off.
 */

/** Beads in the maala (a hand maala); one round. */
private const val BEADS = 27

/**
 * After a bead counts, nothing more counts for this long: if the screen
 * loses the thumb for a moment mid-pull, Android sees two touches, which
 * would count two beads (and tick twice). No real pull is this quick.
 */
private const val MIN_PULL_GAP_MS = 80L

/** Between the two heavy clicks that mark a finished round. */
private const val ROUND_BUZZ_GAP_MS = 140L

/** Places around the ring: the beads and the guru bead (sumeru) at the top. */
private const val SLOTS = BEADS + 1

private val BEAD_LIGHT = Color(0xFFFFFFFF)
private val BEAD_MID = Color(0xFFE6E6E6)
private val BEAD_SHADE = Color(0xFF8C8C8C)
private val THREAD = Color(0xFF5A5A5A)
private val DIM = Color(0xFF8A8A8A)

@Composable
fun MaalaScreen(onBack: () -> Unit) {
    val settings = settingsRepository()
    val soundOn by settings.maalaSound.collectAsStateWithLifecycle(initialValue = true)
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    val ticker = rememberBeadTicker()

    FullScreen()
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    var count by remember { mutableIntStateOf(0) } // beads this round, 0..27
    var round by remember { mutableIntStateOf(1) }
    // Beads moved so far: whole beads, plus a part while a pull is under way.
    val turn = remember { Animatable(0f) }
    var settled by remember { mutableFloatStateOf(0f) }
    var lastPullAt by remember { mutableLongStateOf(0L) }

    val pull: () -> Unit = {
        if (count == BEADS) {
            count = 1
            round++
        } else {
            count++
        }
        // The heavy click (Android's long-press strength) for every bead,
        // twice in quick succession for a finished round. Stronger than this
        // would need the vibrate permission.
        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        if (count == BEADS) view.postDelayed({ view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS) }, ROUND_BUZZ_GAP_MS)
        if (soundOn) ticker.play()
    }
    val currentPull by rememberUpdatedState(pull)

    BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black)) {
        val density = LocalDensity.current
        val widthPx = constraints.maxWidth.toFloat()
        val heightPx = constraints.maxHeight.toFloat()
        // The maala a little left of center, leaving room for the thumb on its right.
        val radius = min(widthPx * 0.36f, with(density) { 150.dp.toPx() })
        val center = Offset(widthPx * 0.475f, heightPx * 0.5f)
        val step = (2 * PI / SLOTS).toFloat()
        val beadSize = radius * step * 0.82f
        // A pull counts once the thumb has moved one bead's length down.
        val pullLength = radius * step
        val stripLeft = center.x + radius + beadSize / 2
        val stripCenter = (stripLeft + widthPx) / 2

        Canvas(Modifier.fillMaxSize()) {
            drawPullStrip(Offset(stripCenter, center.y), (widthPx - stripLeft) / 2, radius)
            drawMaala(center, radius, beadSize, turn.value)
        }

        // The thumb's strip: right of the maala, as tall as it.
        val stripTop = center.y - radius * 1.15f
        Box(
            Modifier
                .offset { IntOffset((center.x + radius * 0.55f).toInt(), stripTop.toInt()) }
                .size(
                    with(density) { (widthPx - center.x - radius * 0.55f).toDp() },
                    with(density) { (radius * 2.3f).toDp() },
                )
                .semantics {
                    contentDescription = "Pull a bead"
                    onClick { currentPull(); true }
                }
                .pointerInput(pullLength) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        var moved = 0f
                        var counted = false
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            if (!counted) {
                                moved += change.positionChange().y
                                // Only downward; the maala gives a little before the bead goes.
                                val progress = (moved / pullLength).coerceIn(0f, 1f)
                                scope.launch { turn.snapTo(settled + progress * 0.6f) }
                                if (progress >= 1f && change.uptimeMillis - lastPullAt < MIN_PULL_GAP_MS) {
                                    counted = true // too soon after the last bead: a glitch, not a pull
                                } else if (progress >= 1f) {
                                    counted = true
                                    lastPullAt = change.uptimeMillis
                                    settled += 1f
                                    currentPull()
                                    scope.launch {
                                        turn.animateTo(settled, spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow))
                                    }
                                }
                            }
                            change.consume()
                        }
                        // Let go too soon: the bead slips back.
                        if (!counted) scope.launch { turn.animateTo(settled, spring(stiffness = Spring.StiffnessMedium)) }
                    }
                },
        )

        // The count, in the middle of the maala.
        Column(
            Modifier.offset { IntOffset(center.x.toInt() - with(density) { 120.dp.roundToPx() }, (center.y - radius * 0.45f).toInt()) }
                .size(240.dp, with(density) { (radius * 0.9f).toDp() } + 60.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("$count", color = Color.White, fontSize = 72.sp, fontWeight = FontWeight.Light, lineHeight = 76.sp)
            if (count == BEADS) {
                Text("Round $round complete", color = BEAD_MID, fontSize = 15.sp)
                Text("Keep pulling to begin round ${round + 1}", color = DIM, fontSize = 13.sp)
            } else {
                Text("of $BEADS", color = DIM, fontSize = 14.sp)
                Text(
                    "Round $round",
                    color = Color(0xFFCFCFCF),
                    fontSize = 13.sp,
                    modifier = Modifier
                        .padding(top = 14.dp)
                        .border(1.dp, Color(0xFF333333), RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                )
            }
        }

        if (count == 0 && round == 1) {
            Text(
                "Pull a bead down with your thumb",
                color = Color(0xFF5C5C5C),
                fontSize = 13.sp,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 40.dp),
            )
        }

        // Close, reset and sound: grey, out of the way.
        Row(
            Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.displayCutout).padding(horizontal = 8.dp, vertical = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            IconButton(onClick = onBack) { Icon(Icons.Outlined.Close, contentDescription = "Close", tint = DIM) }
            Box(Modifier.weight(1f))
            IconButton(onClick = { count = 0; round = 1 }) {
                Icon(Icons.Outlined.RestartAlt, contentDescription = "Start the count again", tint = DIM)
            }
            IconButton(onClick = { scope.launch { settings.setMaalaSound(!soundOn) } }) {
                Icon(
                    if (soundOn) Icons.AutoMirrored.Outlined.VolumeUp else Icons.AutoMirrored.Outlined.VolumeOff,
                    contentDescription = if (soundOn) "Turn the bead sound off" else "Turn the bead sound on",
                    tint = DIM,
                )
            }
        }
    }
}

/**
 * The maala, turned by [turn] beads (clockwise: on the right, beads move
 * down). The guru bead stays at the top; a bead reaching it slips behind it
 * and comes out the other side, as on a real maala's string. The bead at
 * the thumb (3 o'clock) glows.
 */
private fun DrawScope.drawMaala(center: Offset, radius: Float, beadSize: Float, turn: Float) {
    val step = (2 * PI / SLOTS).toFloat()
    val top = (-PI / 2).toFloat()
    drawCircle(THREAD, radius, center, style = Stroke(width = 1.dp.toPx()))

    val beads = (0 until BEADS).map { i ->
        val p = (i + turn).mod(BEADS.toFloat())
        if (p < BEADS - 1) {
            Triple(top + (p + 1) * step, 1f, i)
        } else {
            // The last stretch passes behind the guru bead: two places in one step.
            val t = p - (BEADS - 1)
            if (t < 0.5f) Triple(top + (BEADS + 2 * t) * step, 1f - 2 * t, i)
            else Triple(top + (2 * t - 1) * step, 2 * t - 1, i)
        }
    }
    val atThumb = beads.minBy { (angle, _, _) -> abs(atan2(sin(angle), cos(angle))) }
    for (bead in beads) {
        val (angle, alpha, _) = bead
        val c = Offset(center.x + radius * cos(angle), center.y + radius * sin(angle))
        val r = beadSize / 2 * if (bead == atThumb) 1.08f else 1f
        if (bead == atThumb) {
            drawCircle(
                Brush.radialGradient(listOf(Color.White.copy(alpha = 0.22f), Color.Transparent), c, beadSize * 1.6f),
                beadSize * 1.6f,
                c,
            )
        }
        drawBead(c, r, alpha)
    }

    // The guru bead and its tassel.
    val guru = Offset(center.x, center.y - radius)
    val tasselTop = guru.y - beadSize * 3.2f
    val stroke = 1.2.dp.toPx()
    drawLine(Color(0xFF9A9A9A), guru, Offset(guru.x, tasselTop), stroke)
    for (k in -3..3) {
        drawLine(Color(0xFF9A9A9A), Offset(guru.x, tasselTop), Offset(guru.x + k * beadSize * 0.35f, guru.y - beadSize * 5.4f), 1.dp.toPx(), StrokeCap.Round)
    }
    drawBead(guru, beadSize * 0.8f, 1f)
}

/** A white bead lit from the top left. */
private fun DrawScope.drawBead(c: Offset, r: Float, alpha: Float) {
    if (alpha <= 0f) return
    drawCircle(
        Brush.radialGradient(
            0f to BEAD_LIGHT, 0.55f to BEAD_MID, 1f to BEAD_SHADE,
            center = Offset(c.x - r * 0.3f, c.y - r * 0.36f),
            radius = r * 1.4f,
        ),
        r,
        c,
        alpha = alpha,
    )
}

/** Where the thumb goes: a faint column with chevrons pointing down. */
private fun DrawScope.drawPullStrip(center: Offset, halfWidth: Float, radius: Float) {
    val w = min(halfWidth, 34.dp.toPx())
    val h = radius * 1.6f
    drawRoundRect(
        Brush.verticalGradient(
            0f to Color.White.copy(alpha = 0f), 0.5f to Color.White.copy(alpha = 0.06f), 1f to Color.White.copy(alpha = 0f),
            startY = center.y - h / 2, endY = center.y + h / 2,
        ),
        topLeft = Offset(center.x - w, center.y - h / 2),
        size = androidx.compose.ui.geometry.Size(w * 2, h),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(w, w),
    )
    val s = 8.dp.toPx()
    listOf(-22.dp to 0.15f, -6.dp to 0.3f, 10.dp to 0.5f).forEach { (dy, a) ->
        val y = center.y + dy.toPx()
        val color = Color.White.copy(alpha = a)
        val width = 2.dp.toPx()
        drawLine(color, Offset(center.x - s, y), Offset(center.x, y + s), width, StrokeCap.Round)
        drawLine(color, Offset(center.x, y + s), Offset(center.x + s, y), width, StrokeCap.Round)
    }
}

/**
 * Hides the status and navigation bars while the maala is open (full
 * screen; a swipe from an edge shows them for a moment), and brings them
 * back when it closes.
 */
@Composable
private fun FullScreen() {
    val view = LocalView.current
    DisposableEffect(view) {
        val window = (view.context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose { controller?.show(WindowInsetsCompat.Type.systemBars()) }
    }
}

/** Plays the bead tick with little delay (SoundPool), at the media volume. */
private class BeadTicker(context: Context) {
    private val pool = SoundPool.Builder()
        .setMaxStreams(4)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()
    // The higher tick (owner, 0.1.32); R.raw.bead_tick is the first one, kept to switch back.
    private val tick = pool.load(context, R.raw.bead_tick_high, 1)

    fun play() {
        pool.play(tick, 1f, 1f, 1, 0, 1f)
    }

    fun release() = pool.release()
}

@Composable
private fun rememberBeadTicker(): BeadTicker {
    val context = LocalContext.current
    val ticker = remember { BeadTicker(context.applicationContext) }
    DisposableEffect(ticker) { onDispose { ticker.release() } }
    return ticker
}
