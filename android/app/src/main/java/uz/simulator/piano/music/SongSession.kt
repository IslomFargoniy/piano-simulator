package uz.simulator.piano.music

import kotlin.math.roundToInt
import uz.simulator.piano.audio.NoteOutput
import uz.simulator.piano.data.SongNote

/**
 * Listen — the app plays the song.
 * Wait   — the song stops at every note until the player presses it.
 * Rhythm — the song keeps going; notes must be hit on time.
 */
enum class PracticeMode { Listen, Wait, Rhythm }

enum class PracticeHand { Both, Right, Left }

data class SessionResult(val score: Int, val hits: Int, val wrong: Int, val missed: Int, val total: Int)

/**
 * One practice run over a song. Feed it the clock with [tick] every frame and
 * the player's key presses with [notePlayed]; it plays the accompaniment
 * through [output], keeps score and says which keys to light up.
 */
class SongSession(
    private val notes: List<SongNote>,
    private val mode: PracticeMode,
    hand: PracticeHand,
    /** Playback rate: 1 is the song's own tempo. */
    private val speed: Float,
    private val output: NoteOutput,
) {
    /** Song time in milliseconds; negative during the lead-in. */
    var timeMs: Double = -LEAD_IN_MS
        private set

    /** One NOTE_* state per song note. */
    val states = ByteArray(notes.size)

    /** Keys the player should press now. */
    var targets: Set<Int> = emptySet()
        private set

    var finished = false
        private set

    /** Set when the run finishes; null for Listen, which is not scored. */
    var result: SessionResult? = null
        private set

    private val playerNote = BooleanArray(notes.size) { index ->
        mode != PracticeMode.Listen && when (hand) {
            PracticeHand.Both -> true
            PracticeHand.Left -> notes[index].isLeftHand
            PracticeHand.Right -> !notes[index].isLeftHand
        }
    }
    private val endTime = notes.maxOfOrNull { it.start + it.duration } ?: 0
    private var lastTickMs: Long? = null
    private var next = 0
    private var missCursor = 0
    private val waiting = mutableSetOf<Int>()
    private val sounding = mutableListOf<Pair<Int, Int>>() // midi, song time to release
    private var hits = 0
    private var wrong = 0
    private var missed = 0

    /** Advance the song. [nowMs] is any steadily increasing clock. */
    fun tick(nowMs: Long) {
        if (finished) {
            return
        }

        val delta = lastTickMs?.let { (nowMs - it).coerceIn(0, MAX_FRAME_MS) } ?: 0
        lastTickMs = nowMs

        if (waiting.isEmpty()) {
            timeMs += delta * speed
        }

        sounding.removeAll { (midi, end) ->
            (end <= timeMs).also { due -> if (due) output.noteOff(midi) }
        }

        while (waiting.isEmpty() && next < notes.size && notes[next].start <= timeMs) {
            val index = next++

            if (!playerNote[index]) {
                autoPlay(index)
                continue
            }

            if (mode != PracticeMode.Wait) {
                continue
            }

            // Stop the song on this note and on the rest of its chord.
            val chordEnd = notes[index].start + CHORD_TOLERANCE_MS
            waiting += index

            while (next < notes.size && notes[next].start <= chordEnd) {
                if (playerNote[next]) waiting += next else autoPlay(next)
                next++
            }

            timeMs = notes[index].start.toDouble()
        }

        if (mode == PracticeMode.Rhythm) {
            while (missCursor < notes.size && notes[missCursor].start < timeMs - HIT_WINDOW_MS) {
                if (playerNote[missCursor] && states[missCursor] == NOTE_PENDING) {
                    states[missCursor] = NOTE_MISSED
                    missed++
                }

                missCursor++
            }
        }

        targets = currentTargets()

        if (next >= notes.size && waiting.isEmpty() && timeMs > endTime + TAIL_MS) {
            finish()
        }
    }

    /** The player pressed a key. */
    fun notePlayed(midi: Int) {
        if (finished || mode == PracticeMode.Listen) {
            return
        }

        if (mode == PracticeMode.Wait) {
            if (waiting.isEmpty()) {
                return
            }

            val match = waiting.firstOrNull { notes[it].midi == midi }

            if (match == null) {
                wrong++
            } else {
                states[match] = NOTE_HIT
                hits++
                waiting -= match
                targets = currentTargets()
            }

            return
        }

        var index = missCursor

        while (index < notes.size && notes[index].start <= timeMs + HIT_WINDOW_MS) {
            if (playerNote[index] && states[index] == NOTE_PENDING && notes[index].midi == midi) {
                states[index] = NOTE_HIT
                hits++

                return
            }

            index++
        }

        wrong++
    }

    /** Release everything the session itself is holding down. */
    fun stop() {
        sounding.forEach { (midi, _) -> output.noteOff(midi) }
        sounding.clear()
        targets = emptySet()
        finished = true
    }

    private fun autoPlay(index: Int) {
        val note = notes[index]

        output.noteOn(note.midi, AUTO_VELOCITY)
        sounding += note.midi to note.start + note.duration
        states[index] = NOTE_AUTO
    }

    private fun currentTargets(): Set<Int> = when (mode) {
        PracticeMode.Listen -> emptySet()
        PracticeMode.Wait -> waiting.mapTo(mutableSetOf()) { notes[it].midi }
        PracticeMode.Rhythm -> buildSet {
            var index = missCursor

            while (index < notes.size && notes[index].start <= timeMs + TARGET_LEAD_MS) {
                if (playerNote[index] && states[index] == NOTE_PENDING) {
                    add(notes[index].midi)
                }

                index++
            }
        }
    }

    private fun finish() {
        val total = playerNote.count { it }

        if (total > 0) {
            val earned = if (mode == PracticeMode.Wait) total else hits

            result = SessionResult(
                score = (100f * earned / (total + wrong)).roundToInt(),
                hits = hits,
                wrong = wrong,
                missed = missed,
                total = total,
            )
        }

        stop()
    }

    companion object {
        const val NOTE_PENDING: Byte = 0
        const val NOTE_HIT: Byte = 1
        const val NOTE_MISSED: Byte = 2
        const val NOTE_AUTO: Byte = 3

        const val LEAD_IN_MS = 2000.0
        private const val TAIL_MS = 600
        private const val CHORD_TOLERANCE_MS = 40
        private const val HIT_WINDOW_MS = 260
        private const val TARGET_LEAD_MS = 60
        private const val AUTO_VELOCITY = 0.7f
        private const val MAX_FRAME_MS = 100L

        /** Zero to three stars for a score out of 100. */
        fun starsFor(score: Int): Int = when {
            score >= 90 -> 3
            score >= 70 -> 2
            score >= 40 -> 1
            else -> 0
        }
    }
}
