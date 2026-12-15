package app.baniforall.ui.maala

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Process
import android.util.Log
import androidx.annotation.RawRes
import app.baniforall.R
import app.baniforall.data.MaalaSound
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicReference
import kotlin.concurrent.thread

/*
 * The maala's bead sounds, played through one audio stream that runs for as
 * long as the maala is open: silence, with each bead mixed in. Until 1.3.0
 * this was SoundPool, which starts and stops an audio track for every bead;
 * on our Galaxy S25+ the Pop crackled for a few beads, then was fine again
 * (and an earlier tick came out doubled, 0.1.40). The sound itself is
 * clean, and a soft low tone shows any flaw a hard tick hides. Here nothing
 * starts or stops between beads, so every bead is the same samples.
 */

private const val RATE = 48_000 // the sounds' own rate, and most phones'
private const val CHUNK = RATE / 200 // 5 ms
private const val TAG = "BeadPlayer"

/**
 * Turns "play this now" into an unbroken run of samples: silence, plus the
 * sounds still under way. [play] may be called from any thread, [render]
 * from one only.
 */
internal class BeadMixer {
    private val next = AtomicReference<ShortArray?>(null)
    private var current: ShortArray? = null
    private var position = 0

    fun play(sound: ShortArray) = next.set(sound)

    /** Forgets anything not yet played. */
    fun clear() {
        next.set(null)
        current = null
    }

    /** Fills [out] with the next samples. */
    fun render(out: ShortArray) {
        out.fill(0)
        // A sound always plays to its end (45 ms at most; beads are 80 ms
        // apart at least): cutting it short would be a click of its own.
        var i = 0
        while (i < out.size) {
            val sound = current ?: next.getAndSet(null)?.also { current = it; position = 0 } ?: return
            val n = minOf(out.size - i, sound.size - position)
            sound.copyInto(out, i, position, position + n)
            i += n
            position += n
            if (position == sound.size) current = null
        }
    }
}

/** The samples of one of our own WAV files (16-bit mono, tools/sound/bead_tick.py). */
internal fun readWav(bytes: ByteArray): ShortArray {
    val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
    var at = 12 // past "RIFF", size, "WAVE": then chunks, each a name, a size and its data
    while (at + 8 <= bytes.size) {
        val name = String(bytes, at, 4, Charsets.US_ASCII)
        val size = buffer.getInt(at + 4)
        if (name == "data") return ShortArray(size / 2) { buffer.getShort(at + 8 + it * 2) }
        at += 8 + size + size % 2
    }
    error("No sound data")
}

/** Plays the bead sounds at the media volume. [start] while the maala is in front, [stop] when it isn't. */
internal class BeadPlayer(context: Context) {
    // The tick is the higher one (0.1.32); R.raw.bead_tick is the first, kept to switch back.
    private val tick = load(context, R.raw.bead_tick_high)
    private val pop = load(context, R.raw.bead_pop)
    private val mixer = BeadMixer()

    /** The running stream; a new one each [start], so an old thread can't be revived. */
    private class Stream { @Volatile var running = true }
    private var stream: Stream? = null

    private fun load(context: Context, @RawRes id: Int) = readWav(context.resources.openRawResource(id).use { it.readBytes() })

    /** Plays a sound now, or as soon as the stream has started. */
    fun play(sound: MaalaSound) = mixer.play(
        when (sound) {
            MaalaSound.TICK -> tick
            MaalaSound.POP -> pop
        }
    )

    fun start() {
        if (stream != null) return
        val new = Stream().also { stream = it }
        thread(name = "Bead sound") {
            Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
            try {
                // Opened again if the phone's audio restarts under it.
                while (new.running) playUntilStopped(new)
            } catch (e: RuntimeException) {
                Log.w(TAG, "No bead sound", e) // the maala works without it
            }
        }
    }

    fun stop() {
        stream?.running = false
        stream = null
    }

    private fun playUntilStopped(stream: Stream) {
        val format = AudioFormat.Builder()
            .setSampleRate(RATE)
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(format)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
            .setBufferSizeInBytes(
                maxOf(AudioTrack.getMinBufferSize(RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT), RATE / 10 * 2)
            )
            .build()
        try {
            // Samples waiting to be heard are delay, so keep about 20 ms of
            // them, and 5 ms more each time the phone ran out (a gap).
            var waiting = track.setBufferSizeInFrames(CHUNK * 4)
            var gaps = 0
            val chunk = ShortArray(CHUNK)
            track.play()
            while (stream.running) {
                mixer.render(chunk)
                // Waits until there's room: this is what paces the loop.
                if (track.write(chunk, 0, chunk.size) < 0) return
                val now = track.underrunCount
                if (now > gaps) {
                    gaps = now
                    waiting = track.setBufferSizeInFrames(waiting + CHUNK)
                }
            }
            mixer.clear()
        } finally {
            track.release()
        }
    }
}
