package uz.simulator.piano.music

import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Which slice of the 88 keys is on screen.
 *
 * @property fits false when a song's range is wider than the screen can show.
 */
data class KeyWindow(val firstWhite: Int, val whiteCount: Int, val fits: Boolean = true) {
    val lowestMidi: Int get() = Notes.WHITE_KEYS[firstWhite]
    val highestMidi: Int get() = Notes.WHITE_KEYS[firstWhite + whiteCount - 1]
    val canShiftDown: Boolean get() = firstWhite > 0
    val canShiftUp: Boolean get() = firstWhite < Notes.WHITE_KEYS.size - whiteCount

    /** The same window moved by whole octaves, kept on the keyboard. */
    fun shiftedBy(octaves: Int): KeyWindow = copy(
        firstWhite = (firstWhite + octaves * WHITE_KEYS_PER_OCTAVE).coerceIn(0, Notes.WHITE_KEYS.size - whiteCount),
    )

    companion object {
        private const val WHITE_KEYS_PER_OCTAVE = 7
        private const val MIN_WHITE_KEYS = 8
        private const val TARGET_KEY_WIDTH_DP = 56f
        private const val MIN_KEY_WIDTH_DP = 24f
        private const val MAX_KEY_WIDTH_DP = 72f

        /** Free play: as many comfortable keys as fit, centred around middle C. */
        fun forWidth(widthDp: Float): KeyWindow {
            val count = (widthDp / TARGET_KEY_WIDTH_DP).roundToInt().coerceIn(MIN_WHITE_KEYS, Notes.WHITE_KEYS.size)
            val first = Notes.MIDDLE_C_WHITE_INDEX - WHITE_KEYS_PER_OCTAVE * (count / WHITE_KEYS_PER_OCTAVE / 2)

            return KeyWindow(first.coerceIn(0, Notes.WHITE_KEYS.size - count), count)
        }

        /** Song mode: the song's whole range with a spare key each side, squeezing keys if needed. */
        fun fitting(widthDp: Float, lowMidi: Int, highMidi: Int): KeyWindow {
            val low = Notes.whiteIndexAtOrBelow(lowMidi)
            val needed = Notes.whiteIndexAtOrAbove(highMidi) - low + 1
            val mostKeys = floor(widthDp / MIN_KEY_WIDTH_DP).toInt().coerceIn(MIN_WHITE_KEYS, Notes.WHITE_KEYS.size)
            val count = maxOf(needed + 2, (widthDp / MAX_KEY_WIDTH_DP).roundToInt(), MIN_WHITE_KEYS).coerceAtMost(mostKeys)
            val first = low - maxOf(0, (count - needed) / 2)

            return KeyWindow(first.coerceIn(0, Notes.WHITE_KEYS.size - count), count, fits = needed <= count)
        }
    }
}
