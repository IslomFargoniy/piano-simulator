package uz.simulator.piano.audio

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import uz.simulator.piano.music.Notes

/** Something notes can be sent to: the piano, or a fake in tests. */
interface NoteOutput {
    fun noteOn(midi: Int, velocity: Float)

    fun noteOff(midi: Int)
}

/**
 * The app's one piano. Sound is triggered straight from the caller (a touch
 * handler, usually); the Compose state here only drives what the keys look like.
 * Call everything from the main thread.
 */
class Piano(private val context: Context) : NoteOutput {
    enum class Status { Loading, Ready, Failed }

    var status by mutableStateOf(Status.Loading)
        private set

    var loadProgress by mutableFloatStateOf(0f)
        private set

    var activeNotes by mutableStateOf<Set<Int>>(emptySet())
        private set

    var sustain by mutableStateOf(false)
        private set

    private var foreground = false

    /** Decode the samples (a few seconds, off the main thread), then start the audio stream. */
    suspend fun load() {
        status = Status.Loading
        loadProgress = 0f

        val loaded = AtomicInteger(0)
        val decoders = Semaphore(DECODERS_AT_ONCE)

        val succeeded = runCatching {
            coroutineScope {
                (0 until SAMPLE_COUNT).map { index ->
                    async(Dispatchers.Default) {
                        val name = sampleFileName(index)
                        val sample = SampleCache.read(context.cacheDir, name) ?: decoders.withPermit {
                            SampleDecoder.decode(context.assets, "piano/$name").also {
                                SampleCache.write(context.cacheDir, name, it)
                            }
                        }
                        NativeEngine.loadSample(index, sample.pcm, sample.sampleRate)

                        val progress = loaded.incrementAndGet() / SAMPLE_COUNT.toFloat()
                        withContext(Dispatchers.Main) { loadProgress = maxOf(loadProgress, progress) }
                    }
                }.awaitAll()
            }
        }.isSuccess

        status = if (succeeded) Status.Ready else Status.Failed

        if (succeeded && foreground) {
            NativeEngine.start()
        }
    }

    /** The app came to the foreground. */
    fun resume() {
        foreground = true

        if (status == Status.Ready) {
            NativeEngine.start()
        }
    }

    /** The app left the foreground: silence it and release the audio device. */
    fun pause() {
        foreground = false

        if (status == Status.Ready) {
            allNotesOff()
            NativeEngine.stop()
        }
    }

    override fun noteOn(midi: Int, velocity: Float) {
        if (status != Status.Ready || !Notes.isPlayable(midi)) {
            return
        }

        NativeEngine.noteOn(midi, velocity)

        if (midi !in activeNotes) {
            activeNotes = activeNotes + midi
        }
    }

    override fun noteOff(midi: Int) {
        if (status != Status.Ready) {
            return
        }

        NativeEngine.noteOff(midi)

        if (midi in activeNotes) {
            activeNotes = activeNotes - midi
        }
    }

    fun allNotesOff() {
        if (status == Status.Ready) {
            NativeEngine.allNotesOff()
        }

        activeNotes = emptySet()
    }

    fun updateSustain(enabled: Boolean) {
        sustain = enabled

        if (status == Status.Ready) {
            NativeEngine.setSustain(enabled)
        }
    }

    fun setMetronome(enabled: Boolean, bpm: Int) {
        if (status == Status.Ready) {
            NativeEngine.setMetronome(enabled, bpm.toFloat())
        }
    }

    private companion object {
        const val SAMPLE_STEP = 3
        const val SAMPLE_COUNT = (Notes.MIDI_MAX - Notes.MIDI_MIN) / SAMPLE_STEP + 1
        const val DECODERS_AT_ONCE = 3

        val SAMPLE_NAMES = mapOf(0 to "C", 3 to "Ds", 6 to "Fs", 9 to "A")

        /** A0.mp3, C1.mp3, Ds1.mp3, Fs1.mp3 … C8.mp3: every third key. */
        fun sampleFileName(index: Int): String {
            val midi = Notes.MIDI_MIN + index * SAMPLE_STEP

            return "${SAMPLE_NAMES[midi % 12]}${midi / 12 - 1}.mp3"
        }
    }
}
