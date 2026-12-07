package uz.simulator.piano.music

object Notes {
    const val MIDI_MIN = 21 // A0
    const val MIDI_MAX = 108 // C8
    const val MIDDLE_C = 60

    private val NAMES = listOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")
    private val BLACK_PITCH_CLASSES = setOf(1, 3, 6, 8, 10)

    fun isBlack(midi: Int): Boolean = midi % 12 in BLACK_PITCH_CLASSES

    fun isPlayable(midi: Int): Boolean = midi in MIDI_MIN..MIDI_MAX

    /** "C4", "F#3". */
    fun name(midi: Int): String = "${NAMES[midi % 12]}${midi / 12 - 1}"

    /** "C", "F#": the name without its octave. */
    fun pitchClass(midi: Int): String = NAMES[midi % 12]

    /** Every white key of an 88-key piano, lowest first (52 keys). */
    val WHITE_KEYS: List<Int> = (MIDI_MIN..MIDI_MAX).filterNot(::isBlack)

    val MIDDLE_C_WHITE_INDEX: Int = WHITE_KEYS.indexOf(MIDDLE_C)

    fun whiteIndexAtOrBelow(midi: Int): Int =
        WHITE_KEYS.indexOf(if (isBlack(midi)) midi - 1 else midi).coerceIn(0, WHITE_KEYS.lastIndex)

    fun whiteIndexAtOrAbove(midi: Int): Int =
        WHITE_KEYS.indexOf(if (isBlack(midi)) midi + 1 else midi).coerceIn(0, WHITE_KEYS.lastIndex)
}
