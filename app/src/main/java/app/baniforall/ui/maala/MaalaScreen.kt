package app.baniforall.ui.maala

import android.app.Activity
import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import androidx.compose.ui.semantics.Role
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
import app.baniforall.data.MaalaSound
import app.baniforall.ui.components.TopBarInsets
import app.baniforall.ui.components.settingsRepository
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/*
 * Simran maala (home page, the maala icon beside Settings;
 * design C of the mockups "Simran maala: 3 designs" on the keypad canvas):
 * a 27-bead hand maala, white on pure black whatever the theme, full
 * screen (no status or navigation bar), screen kept on. The thumb pulls one
 * bead down at a time in the strip to the maala's right (or, for the left
 * hand, its left: the whole maala mirrored): only downward, one bead per
 * pull however far the thumb goes. Each bead clicks (a heavy
 * vibration) and sounds (our own Tick or Pop, res/raw/ from
 * tools/sound/bead_tick.py, or off); a finished round clicks twice. The count
 * starts from 0 every time the page opens; nothing is saved but the
 * sound and the hand.
 */

/** Between the two heavy clicks that mark a finished round. */
private const val ROUND_BUZZ_GAP_MS = 140L

private val BEAD_LIGHT = Color(0xFFFFFFFF)
private val BEAD_MID = Color(0xFFE6E6E6)
private val BEAD_SHADE = Color(0xFF8C8C8C)
private val THREAD = Color(0xFF5A5A5A)
private val DIM = Color(0xFF8A8A8A)

@Composable
fun MaalaScreen(onBack: () -> Unit) {
    val settings = settingsRepository()
    val sound by settings.maalaSound.collectAsStateWithLifecycle(initialValue = MaalaSound.TICK)
    var choosingSound by remember { mutableStateOf(false) }
    val leftHand by settings.maalaLeftHand.collectAsStateWithLifecycle(initialValue = false)
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    val ticker = rememberBeadTicker()

    FullScreen()
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    var maala by remember { mutableStateOf(MaalaCount()) }
    // Beads moved so far: whole beads, plus a part while a pull is under way.
    val turn = remember { Animatable(0f) }
    var settled by remember { mutableFloatStateOf(0f) }

    val pull: () -> Unit = {
        maala = maala.pulled()
        // The heavy click (Android's long-press strength) for every bead,
        // twice in quick succession for a finished round. Stronger than this
        // would need the vibrate permission.
        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        if (maala.roundComplete) view.postDelayed({ view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS) }, ROUND_BUZZ_GAP_MS)
        sound?.let(ticker::play)
    }
    val currentPull by rememberUpdatedState(pull)

    BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black)) {
        val density = LocalDensity.current
        val widthPx = constraints.maxWidth.toFloat()
        val heightPx = constraints.maxHeight.toFloat()
        // The maala a little off center, leaving room for the thumb on its
        // right (or, for the left hand, its left).
        val radius = min(widthPx * 0.36f, with(density) { 150.dp.toPx() })
        val center = Offset(widthPx * if (leftHand) 0.525f else 0.475f, heightPx * 0.5f)
        val step = (2 * PI / SLOTS).toFloat()
        val beadSize = radius * step * 0.82f
        // A pull counts once the thumb has moved one bead's length down.
        val pullLength = radius * step
        val tracker = remember(pullLength) { PullTracker(pullLength) }
        // The space between the maala and the screen's edge, where the strip is drawn.
        val gapInner = if (leftHand) center.x - radius - beadSize / 2 else center.x + radius + beadSize / 2
        val gapOuter = if (leftHand) 0f else widthPx
        val stripCenter = (gapInner + gapOuter) / 2

        Canvas(Modifier.fillMaxSize()) {
            drawPullStrip(Offset(stripCenter, center.y), abs(gapOuter - gapInner) / 2, radius)
            drawMaala(center, radius, beadSize, turn.value, mirrored = leftHand)
        }

        // The thumb's strip: beside the maala (overlapping its edge a little),
        // out to the screen's edge, as tall as it.
        val stripTop = center.y - radius * 1.15f
        val touchLeft = if (leftHand) 0f else center.x + radius * 0.55f
        val touchWidth = if (leftHand) center.x - radius * 0.55f else widthPx - touchLeft
        Box(
            Modifier
                .offset { IntOffset(touchLeft.toInt(), stripTop.toInt()) }
                .size(
                    with(density) { touchWidth.toDp() },
                    with(density) { (radius * 2.3f).toDp() },
                )
                .semantics {
                    contentDescription = "Pull a bead"
                    onClick { currentPull(); true }
                }
                .pointerInput(tracker) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        tracker.down()
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            if (!tracker.finished) {
                                // The maala gives a little before the bead goes.
                                val progress = tracker.move(change.positionChange().y, change.uptimeMillis)
                                if (tracker.counted) {
                                    settled += 1f
                                    currentPull()
                                    scope.launch {
                                        turn.animateTo(settled, spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow))
                                    }
                                } else {
                                    scope.launch { turn.snapTo(settled + progress * 0.6f) }
                                }
                            }
                            change.consume()
                        }
                        // Let go too soon (or a glitch that didn't count): the bead slips back.
                        if (!tracker.counted) scope.launch { turn.animateTo(settled, spring(stiffness = Spring.StiffnessMedium)) }
                    }
                },
        )

        // The count, in the middle of the maala.
        Column(
            Modifier.offset { IntOffset(center.x.toInt() - with(density) { 120.dp.roundToPx() }, (center.y - radius * 0.45f).toInt()) }
                .size(240.dp, with(density) { (radius * 0.9f).toDp() } + 60.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("${maala.beads}", color = Color.White, fontSize = 72.sp, fontWeight = FontWeight.Light, lineHeight = 76.sp)
            if (maala.roundComplete) {
                Text("Round ${maala.round} complete", color = BEAD_MID, fontSize = 15.sp)
                Text("Keep pulling to begin round ${maala.round + 1}", color = DIM, fontSize = 13.sp)
            } else {
                Text("of $BEADS", color = DIM, fontSize = 14.sp)
                Text(
                    "Round ${maala.round}",
                    color = Color(0xFFCFCFCF),
                    fontSize = 13.sp,
                    modifier = Modifier
                        .padding(top = 14.dp)
                        .border(1.dp, Color(0xFF333333), RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                )
            }
        }

        if (maala == MaalaCount()) {
            Text(
                "Pull a bead down with your thumb",
                color = Color(0xFF5C5C5C),
                fontSize = 13.sp,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 40.dp),
            )
        }

        // Close, hand, reset and sound: grey, out of the way. Placed as on
        // every other page's top bar (the status bar's space kept, a 64dp bar,
        // 4dp in from the sides), so Close sits where their back arrow does.
        Row(
            Modifier.fillMaxWidth().windowInsetsPadding(TopBarInsets).height(64.dp).padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            IconButton(onClick = onBack) { Icon(Icons.Outlined.Close, contentDescription = "Close", tint = DIM) }
            Box(Modifier.weight(1f))
            IconButton(onClick = { scope.launch { settings.setMaalaLeftHand(!leftHand) } }) {
                Icon(
                    Icons.Outlined.SwapHoriz,
                    contentDescription = if (leftHand) "Pull with the right thumb" else "Pull with the left thumb",
                    tint = DIM,
                )
            }
            IconButton(onClick = { maala = MaalaCount() }) {
                Icon(Icons.Outlined.RestartAlt, contentDescription = "Start the count again", tint = DIM)
            }
            IconButton(onClick = { choosingSound = true }) {
                Icon(
                    if (sound != null) Icons.AutoMirrored.Outlined.VolumeUp else Icons.AutoMirrored.Outlined.VolumeOff,
                    contentDescription = "Bead sound",
                    tint = DIM,
                )
            }
        }

        if (choosingSound) {
            SoundMenu(
                selected = sound,
                onPick = { picked ->
                    scope.launch { settings.setMaalaSound(picked) }
                    // Heard as it's picked; the menu stays open to compare them.
                    if (picked != null) ticker.play(picked) else choosingSound = false
                },
                onDismiss = { choosingSound = false },
            )
        }
    }
}

/**
 * The bead sounds to pick from, under the speaker button: Tick, Pop, Off. A
 * tap anywhere else or Back closes it. Drawn in the page rather than as a
 * DropdownMenu: that's a window of its own, and one taking the focus can
 * bring back the navigation bar the maala hides.
 */
@Composable
private fun SoundMenu(selected: MaalaSound?, onPick: (MaalaSound?) -> Unit, onDismiss: () -> Unit) {
    BackHandler(onBack = onDismiss)
    Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { onDismiss() } }) {
        Column(
            Modifier
                .align(Alignment.TopEnd)
                .windowInsetsPadding(TopBarInsets)
                .padding(top = 60.dp, end = 12.dp)
                .width(IntrinsicSize.Max)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF1F1F1F))
                .selectableGroup()
                .padding(vertical = 8.dp),
        ) {
            for ((sound, name) in listOf(MaalaSound.TICK to "Tick", MaalaSound.POP to "Pop", null to "Off")) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .selectable(selected = sound == selected, role = Role.RadioButton) { onPick(sound) }
                        .heightIn(min = 48.dp)
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(name, color = BEAD_MID, fontSize = 16.sp, modifier = Modifier.weight(1f).padding(end = 40.dp))
                    Box(Modifier.size(20.dp)) {
                        if (sound == selected) Icon(Icons.Outlined.Check, contentDescription = null, tint = Color.White)
                    }
                }
            }
        }
    }
}

/**
 * The maala, turned by [turn] beads (clockwise: on the right, beads move
 * down). The guru bead stays at the top; a bead reaching it slips behind it
 * and comes out the other side, as on a real maala's string. The bead at
 * the thumb (3 o'clock) glows. [mirrored] flips it left to right for the
 * left thumb (anticlockwise, the glow at 9 o'clock); the beads' light still
 * comes from the top left.
 */
private fun DrawScope.drawMaala(center: Offset, radius: Float, beadSize: Float, turn: Float, mirrored: Boolean) {
    val side = if (mirrored) -1f else 1f
    drawCircle(THREAD, radius, center, style = Stroke(width = 1.dp.toPx()))

    val beads = (0 until BEADS).map { beadPlace(it, turn) }
    val atThumb = beads.minBy { abs(atan2(sin(it.angle), cos(it.angle))) }
    for (bead in beads) {
        val (angle, alpha) = bead
        val c = Offset(center.x + side * radius * cos(angle), center.y + radius * sin(angle))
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

/**
 * Plays the bead sounds with little delay (SoundPool), at the media volume.
 * One stream only: a tick (45 ms) is always over before the next pull
 * (80 ms at least). With 4, the 3rd tick after opening the maala always
 * came out doubled ("ta-tak"), never again until the next opening, it
 * seems from the pool setting up a new stream for each of the first plays.
 * One stream, set up once, and the tick at 48 kHz fixed it (0.1.40,
 * confirmed on our Galaxy S25+).
 */
private class BeadTicker(context: Context) {
    private val pool = SoundPool.Builder()
        .setMaxStreams(1)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()
    // The tick is the higher one (0.1.32); R.raw.bead_tick is the first, kept to switch back.
    private val tick = pool.load(context, R.raw.bead_tick_high, 1)
    private val pop = pool.load(context, R.raw.bead_pop, 1)

    fun play(sound: MaalaSound) {
        val id = when (sound) {
            MaalaSound.TICK -> tick
            MaalaSound.POP -> pop
        }
        pool.play(id, 1f, 1f, 1, 0, 1f)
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
