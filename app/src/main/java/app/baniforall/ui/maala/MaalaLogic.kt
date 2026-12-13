package app.baniforall.ui.maala

import kotlin.math.PI

/*
 * The simran maala's rules, apart from its drawing (see MaalaScreen), so
 * they can be tested on their own: the count, the pull, and where each bead
 * sits on the ring.
 */

/** Beads in the maala (a hand maala); one round. */
internal const val BEADS = 27

/** Places around the ring: the beads and the guru bead (sumeru) at the top. */
internal const val SLOTS = BEADS + 1

/**
 * After a bead counts, nothing more counts for this long: if the screen
 * loses the thumb for a moment mid-pull, Android sees two touches, which
 * would count two beads (and tick twice). No real pull is this quick.
 */
internal const val MIN_PULL_GAP_MS = 80L

/** The count: beads this round (0 to [BEADS]) and which round it is. */
data class MaalaCount(val beads: Int = 0, val round: Int = 1) {
    /** All [BEADS] beads of this round are done. */
    val roundComplete: Boolean get() = beads == BEADS

    /** One more bead; after a finished round, the first bead of the next. */
    fun pulled(): MaalaCount = if (roundComplete) MaalaCount(1, round + 1) else copy(beads = beads + 1)
}

/**
 * One thumb on the strip, from touch to lift: only downward movement counts,
 * a bead goes once the thumb has moved [pullLength] (one bead's length),
 * and only one bead per touch however far the thumb goes. A second count
 * within [MIN_PULL_GAP_MS] of the last is a glitch and doesn't count.
 */
internal class PullTracker(private val pullLength: Float) {
    private var moved = 0f
    private var lastCountAt: Long? = null

    /** This touch has reached a bead's length (counted or not): the rest of it is ignored. */
    var finished = false
        private set

    /** This touch counted a bead. */
    var counted = false
        private set

    /** A new touch. */
    fun down() {
        moved = 0f
        finished = false
        counted = false
    }

    /**
     * The thumb moved [dy] pixels (positive is down) at [timeMs]. Returns how
     * far the bead has gone, 0 to 1, for drawing; [counted] turns true on the
     * move that counts the bead. Does nothing once [finished].
     */
    fun move(dy: Float, timeMs: Long): Float {
        if (finished) return 1f
        moved += dy
        val progress = (moved / pullLength).coerceIn(0f, 1f)
        if (progress < 1f) return progress
        finished = true
        val last = lastCountAt
        if (last == null || timeMs - last >= MIN_PULL_GAP_MS) {
            counted = true
            lastCountAt = timeMs
        }
        return progress
    }
}

/** Where a bead sits: its angle on the ring (0 = 3 o'clock, clockwise) and how visible it is. */
internal data class BeadPlace(val angle: Float, val alpha: Float)

/**
 * Where bead [index] sits after the maala has turned [turn] beads
 * (clockwise: on the right, beads move down). Beads take the places after
 * the guru bead, which stays at the top; the bead in the last place slips
 * behind the guru bead (fading out, then in) and comes out the other side,
 * covering two places in one step, as on a real maala's string.
 */
internal fun beadPlace(index: Int, turn: Float): BeadPlace {
    val step = (2 * PI / SLOTS).toFloat()
    val top = (-PI / 2).toFloat()
    val p = (index + turn).mod(BEADS.toFloat())
    if (p < BEADS - 1) return BeadPlace(top + (p + 1) * step, 1f)
    val t = p - (BEADS - 1)
    return if (t < 0.5f) BeadPlace(top + (BEADS + 2 * t) * step, 1f - 2 * t)
    else BeadPlace(top + (2 * t - 1) * step, 2 * t - 1)
}
