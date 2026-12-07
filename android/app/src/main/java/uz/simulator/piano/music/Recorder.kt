package uz.simulator.piano.music

import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import uz.simulator.piano.audio.Piano

/**
 * Records what is played in free play (notes and pedal, timed from the first
 * event) and plays the take back through the same piano.
 */
class Recorder(private val piano: Piano, private val scope: CoroutineScope) {
    enum class State { Idle, Recording, Playing }

    private sealed interface Event {
        val timeMs: Long

        data class NoteOn(override val timeMs: Long, val midi: Int, val velocity: Float) : Event
        data class NoteOff(override val timeMs: Long, val midi: Int) : Event
        data class Pedal(override val timeMs: Long, val down: Boolean) : Event
    }

    var state by mutableStateOf(State.Idle)
        private set

    var hasTake by mutableStateOf(false)
        private set

    /** Milliseconds into the recording or playback, for the timer on screen. */
    var elapsedMs by mutableLongStateOf(0L)
        private set

    private val buffer = mutableListOf<Event>()
    private var take: List<Event> = emptyList()
    private var clockStart: Long? = null
    private var job: Job? = null

    fun startRecording() {
        stopPlayback()
        buffer.clear()
        clockStart = null
        elapsedMs = 0
        state = State.Recording
        job = scope.launch {
            while (true) {
                delay(TIMER_STEP_MS)
                elapsedMs = clockStart?.let { SystemClock.elapsedRealtime() - it } ?: 0
            }
        }
    }

    fun stopRecording() {
        if (state != State.Recording) {
            return
        }

        job?.cancel()

        val stopTime = clockStart?.let { SystemClock.elapsedRealtime() - it } ?: 0
        // Keys still held when recording stops get a note-off at the stop time.
        val open = mutableSetOf<Int>()
        buffer.forEach { event ->
            when (event) {
                is Event.NoteOn -> open += event.midi
                is Event.NoteOff -> open -= event.midi
                is Event.Pedal -> Unit
            }
        }

        take = buffer.toList() + open.map { Event.NoteOff(stopTime, it) }
        hasTake = take.isNotEmpty()
        elapsedMs = stopTime
        state = State.Idle
    }

    fun noteOn(midi: Int, velocity: Float) = capture { Event.NoteOn(it, midi, velocity) }

    fun noteOff(midi: Int) = capture { Event.NoteOff(it, midi) }

    fun pedal(down: Boolean) = capture { Event.Pedal(it, down) }

    fun play() {
        if (take.isEmpty() || state == State.Recording) {
            return
        }

        stopPlayback()
        state = State.Playing
        job = scope.launch {
            val start = SystemClock.elapsedRealtime()

            for (event in take) {
                val wait = event.timeMs - (SystemClock.elapsedRealtime() - start)

                if (wait > 0) {
                    delay(wait)
                }

                elapsedMs = event.timeMs

                when (event) {
                    is Event.NoteOn -> piano.noteOn(event.midi, event.velocity)
                    is Event.NoteOff -> piano.noteOff(event.midi)
                    is Event.Pedal -> piano.updateSustain(event.down)
                }
            }

            delay(TAIL_MS)
            finishPlayback()
        }
    }

    fun stopPlayback() {
        if (state == State.Playing) {
            job?.cancel()
            finishPlayback()
        }
    }

    fun clear() {
        stopPlayback()
        take = emptyList()
        hasTake = false
        elapsedMs = 0
    }

    private fun finishPlayback() {
        piano.updateSustain(false)
        piano.allNotesOff()
        elapsedMs = take.lastOrNull()?.timeMs ?: 0
        state = State.Idle
    }

    private inline fun capture(event: (Long) -> Event) {
        if (state != State.Recording) {
            return
        }

        val now = SystemClock.elapsedRealtime()
        val start = clockStart ?: now.also { clockStart = it }
        buffer += event(now - start)
    }

    private companion object {
        const val TIMER_STEP_MS = 200L
        const val TAIL_MS = 600L
    }
}
