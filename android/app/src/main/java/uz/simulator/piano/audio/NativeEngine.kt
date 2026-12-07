package uz.simulator.piano.audio

/** The C++ audio engine (src/main/cpp/piano_engine.cpp). */
internal object NativeEngine {
    init {
        System.loadLibrary("piano_engine")
    }

    /** Hand over one decoded note. Only valid while the stream is stopped. */
    external fun loadSample(index: Int, data: ShortArray, sampleRate: Int)

    external fun start(): Boolean

    external fun stop()

    external fun noteOn(midi: Int, velocity: Float)

    external fun noteOff(midi: Int)

    external fun setSustain(enabled: Boolean)

    external fun allNotesOff()

    external fun setVolume(volume: Float)

    external fun setMetronome(enabled: Boolean, bpm: Float)
}
